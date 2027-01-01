package com.dessalines.thumbkey.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.security.MessageDigest

internal const val MANIFEST_LIMIT = 4 * 1024 * 1024
internal const val ASSET_LIMIT = 24 * 1024 * 1024
internal const val PACKAGE_LIMIT = 48 * 1024 * 1024
private const val SCHEMA = 1

internal enum class SyncCategory(
    val title: String,
) {
    LAYOUTS("Keyboard layouts"),
    THEMES("Themes & gradients"),
    TOOLS("Custom tools & gestures"),
    EFFECTS("Sounds & visual effects"),
    KAOMOJI("Kaomoji & favorites"),
    GENERAL("General preferences"),
    DEVICE("Device-only size, position, vibration & performance"),
    PRIVATE("Custom text, Tasker actions & URLs"),
}

@Serializable
internal data class ConfigRecord(
    val value: JsonElement,
    val assets: List<String> = emptyList(),
)

@Serializable
internal data class Configuration(
    val schema: Int = SCHEMA,
    val covered: Set<SyncCategory> = emptySet(),
    val records: Map<String, ConfigRecord> = emptyMap(),
) {
    fun validate(): Configuration {
        require(schema in 0..SCHEMA) { "This configuration needs a newer version of Keywi" }
        require(
            records.size <= 4096 &&
                records.all { (key, value) ->
                    key.length <= 180 && key.matches(Regex("[a-zA-Z0-9_:./-]+")) &&
                        categoryOf(key) in covered && value.assets.size <= 32 &&
                        value.assets.distinct().size == value.assets.size && value.assets.all(::isDigest)
                },
        ) { "Invalid configuration manifest" }
        return copy(schema = SCHEMA, covered = covered.sortedBy { it.name }.toSet(), records = records.toSortedMap())
    }

    fun select(categories: Set<SyncCategory>): Configuration =
        copy(covered = covered intersect categories, records = records.filterKeys { categoryOf(it) in categories })

    fun replacing(other: Configuration): Configuration =
        copy(
            covered = covered + other.covered,
            records = records.filterKeys { categoryOf(it) !in other.covered } + other.records,
        ).validate()

    fun assets(): Set<String> = records.values.flatMapTo(sortedSetOf()) { it.assets }

    fun encode(): ByteArray =
        json.encodeToString(validate()).toByteArray().also {
            require(it.size <= MANIFEST_LIMIT) { "Configuration manifest is too large" }
        }

    companion object {
        fun decode(data: ByteArray): Configuration {
            require(data.size <= MANIFEST_LIMIT) { "Configuration manifest is too large" }
            return json.decodeFromString<Configuration>(data.decodeToString(throwOnInvalidSequence = true)).validate()
        }
    }
}

internal val json = Json { encodeDefaults = true }

internal fun categoryOf(key: String): SyncCategory = SyncCategory.valueOf(key.substringBefore('/'))

internal fun sha256(data: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

internal fun isDigest(value: String): Boolean = value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }

@Serializable
internal data class Revision(
    val parents: List<String>,
    val manifest: String,
) {
    fun bytes(): ByteArray = json.encodeToString(this).encodeToByteArray()

    fun id(): String = sha256(bytes())
}

/** Immutable objects must become readable before a revision referring to them is published. */
internal interface SyncProvider {
    fun revisions(): Map<String, Revision>

    fun readBlob(
        digest: String,
        limit: Int,
    ): ByteArray?

    fun hasBlob(digest: String): Boolean = readBlob(digest, ASSET_LIMIT) != null

    fun writeBlob(
        digest: String,
        data: ByteArray,
    )

    fun publish(revision: Revision)
}

internal class AuthorizationRequired : IOException()

internal class RetrySync(
    message: String,
) : IOException(message)

internal class InvalidSync(
    message: String,
) : IllegalArgumentException(message)

internal enum class InitialSync { UPLOAD, RESTORE, RECONCILE }

internal enum class Side { DEVICE, CLOUD }

internal data class SyncConflict(
    val key: String,
    val device: ConfigRecord?,
    val cloud: ConfigRecord?,
)

internal sealed interface SyncPlan {
    data object ChooseInitial : SyncPlan

    data class Resolve(
        val conflicts: List<SyncConflict>,
    ) : SyncPlan

    data class Ready(
        val incoming: Configuration,
        val remote: Configuration,
        val revision: Revision?,
        val wire: Configuration,
        val privatePayloads: Map<String, ByteArray> = emptyMap(),
    ) : SyncPlan
}

internal class SyncEngine(
    private val provider: SyncProvider,
) {
    fun plan(
        local: Configuration,
        baseline: Configuration?,
        initial: InitialSync? = null,
        choices: Map<String, Side> = emptyMap(),
    ): SyncPlan {
        val graph = provider.revisions()
        require(graph.size <= 5000) { "Cloud revision history exceeds the supported size" }
        graph.forEach { (id, revision) ->
            require(
                id == revision.id() && isDigest(revision.manifest) &&
                    revision.parents == revision.parents.distinct().sorted() && revision.parents.size <= 128 &&
                    revision.parents.all(graph::containsKey),
            ) { "Cloud revision history is incomplete or damaged" }
        }
        val tips = (graph.keys - graph.values.flatMap { it.parents }.toSet()).sorted()
        require(graph.isEmpty() || tips.isNotEmpty()) { "Cloud revision history has no head" }
        if (baseline == null && graph.isNotEmpty() && initial == null) return SyncPlan.ChooseInitial

        val manifests = mutableMapOf<String, Configuration>()

        fun configuration(id: String): Configuration =
            manifests.getOrPut(id) {
                val wire = Configuration.decode(checkedBlob(graph.getValue(id).manifest, MANIFEST_LIMIT))
                if (SyncCategory.PRIVATE !in local.covered) {
                    wire
                } else {
                    wire.copy(
                        records =
                            wire.records.mapValues { (key, record) ->
                                if (categoryOf(key) != SyncCategory.PRIVATE) {
                                    record
                                } else {
                                    val digest = requireNotNull(privateReference(record)) { "Invalid private cloud record" }
                                    val bytes = checkedBlob(digest, MANIFEST_LIMIT)
                                    json.decodeFromString<ConfigRecord>(bytes.decodeToString(throwOnInvalidSequence = true)).also {
                                        require(it.assets.all(::isDigest) && it.assets.size <= 32) { "Invalid private assets" }
                                    }
                                }
                            },
                    )
                }
            }

        fun ancestors(ids: Iterable<String>): Set<String> {
            val seen = mutableSetOf<String>()
            val queue = ArrayDeque(ids.toList())
            while (queue.isNotEmpty()) {
                val id = queue.removeFirst()
                if (seen.add(id)) queue.addAll(graph.getValue(id).parents)
            }
            return seen
        }

        val conflicts = linkedMapOf<String, SyncConflict>()
        var remote = Configuration()
        val merged = mutableListOf<String>()
        for (tip in tips) {
            val current = configuration(tip)
            if (merged.isEmpty()) {
                remote = current
            } else {
                val common = ancestors(merged) intersect ancestors(listOf(tip))
                val best = common - common.flatMap { graph.getValue(it).parents }.toSet()
                // Criss-cross history has multiple merge bases. Without one unambiguous
                // base, treat unequal records as concurrent edits and ask for a choice.
                val base = best.singleOrNull()?.let(::configuration) ?: Configuration()
                remote = merge(base, remote, current, choices, conflicts, "branches/$tip/")
            }
            merged += tip
        }
        val remoteSelected = remote.select(local.covered)
        val incoming =
            when {
                initial == InitialSync.UPLOAD -> local
                initial == InitialSync.RESTORE -> local.replacing(remoteSelected)
                else -> merge(baseline ?: Configuration(), local, remoteSelected, choices, conflicts)
            }
        if (conflicts.isNotEmpty()) return SyncPlan.Resolve(conflicts.values.toList())
        val outgoing = remote.replacing(incoming)
        val privatePayloads = linkedMapOf<String, ByteArray>()
        val wire =
            outgoing.copy(
                records =
                    outgoing.records.mapValues { (key, record) ->
                        if (categoryOf(key) != SyncCategory.PRIVATE || SyncCategory.PRIVATE !in local.covered) {
                            record
                        } else {
                            val bytes = json.encodeToString(record).encodeToByteArray()
                            require(bytes.size <= MANIFEST_LIMIT)
                            val digest = sha256(bytes)
                            privatePayloads[digest] = bytes
                            ConfigRecord(JsonObject(mapOf("private_sha256" to JsonPrimitive(digest))))
                        }
                    },
            )
        val manifest = sha256(wire.encode())
        val revision =
            if ((tips.size == 1 && graph.getValue(tips.single()).manifest == manifest) || outgoing.covered.isEmpty()) {
                null
            } else {
                Revision(tips, manifest)
            }
        return SyncPlan.Ready(incoming, outgoing, revision, wire, privatePayloads)
    }

    fun checkedBlob(
        digest: String,
        limit: Int,
    ): ByteArray {
        val bytes = provider.readBlob(digest, limit) ?: throw RetrySync("A cloud file is missing. Retry after the other device finishes.")
        require(bytes.size <= limit && sha256(bytes) == digest) { "A cloud file failed its integrity check" }
        return bytes
    }

    fun publish(
        plan: SyncPlan.Ready,
        asset: (String) -> ByteArray,
    ) {
        val revision = plan.revision ?: return
        for (digest in plan.remote.assets()) {
            if (provider.hasBlob(digest)) continue
            val bytes = asset(digest)
            require(bytes.size <= ASSET_LIMIT && sha256(bytes) == digest) { "Invalid local asset" }
            provider.writeBlob(digest, bytes)
        }
        for ((digest, bytes) in plan.privatePayloads) {
            if (!provider.hasBlob(digest)) provider.writeBlob(digest, bytes)
        }
        provider.writeBlob(revision.manifest, plan.wire.encode())
        provider.publish(revision)
    }
}

private fun privateReference(record: ConfigRecord): String? {
    val value = record.value as? JsonObject ?: return null
    val digest = (value["private_sha256"] as? JsonPrimitive)?.content ?: return null
    return digest.takeIf { isDigest(it) && record.assets.isEmpty() && value.size == 1 }
}

private fun merge(
    base: Configuration,
    device: Configuration,
    cloud: Configuration,
    choices: Map<String, Side>,
    conflicts: MutableMap<String, SyncConflict>,
    prefix: String = "",
): Configuration {
    val result = mutableMapOf<String, ConfigRecord>()
    for (key in (base.records.keys + device.records.keys + cloud.records.keys).sorted()) {
        val category = categoryOf(key)
        val before = base.records[key]
        val local = device.records[key]
        val remote = cloud.records[key]
        val decision =
            when {
                category !in device.covered -> {
                    remote
                }

                category !in cloud.covered -> {
                    local
                }

                local == remote -> {
                    local
                }

                category in base.covered && local == before -> {
                    remote
                }

                category in base.covered && remote == before -> {
                    local
                }

                category !in base.covered && local == null -> {
                    remote
                }

                category !in base.covered && remote == null -> {
                    local
                }

                else -> {
                    // Bind the decision to the exact values shown in the confirmation.
                    val conflictId = prefix + key + "#" + sha256(json.encodeToString(listOf(local, remote)).encodeToByteArray())
                    when (choices[conflictId]) {
                        Side.DEVICE -> {
                            local
                        }

                        Side.CLOUD -> {
                            remote
                        }

                        null -> {
                            conflicts[conflictId] = SyncConflict(conflictId, local, remote)
                            local
                        }
                    }
                }
            }
        if (decision != null) result[key] = decision
    }
    return Configuration(covered = device.covered + cloud.covered, records = result).validate()
}
