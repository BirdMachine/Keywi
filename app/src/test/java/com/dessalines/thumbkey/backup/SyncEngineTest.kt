package com.dessalines.thumbkey.backup

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SyncEngineTest {
    private val first = "THEMES/theme/first"
    private val second = "THEMES/theme/second"
    private val geometry = "GENERAL/height"
    private val provider = MemoryProvider()
    private val engine = SyncEngine(provider)
    private val themes = setOf(SyncCategory.THEMES)

    @Test
    fun firstConnectionRequiresChoiceAndReconcilesIndependentData() {
        val cloud = config(first to "Cloud theme")
        publish(engine.plan(cloud, null))
        val device = config(second to "Device theme")
        assertEquals(SyncPlan.ChooseInitial, engine.plan(device, null))
        assertEquals(cloud, ready(engine.plan(device, null, InitialSync.RESTORE)).incoming)
        assertEquals(device, ready(engine.plan(device, null, InitialSync.UPLOAD)).incoming)
        assertEquals(
            config(first to "Cloud theme", second to "Device theme"),
            ready(engine.plan(device, null, InitialSync.RECONCILE)).incoming,
        )
    }

    @Test
    fun concurrentHeadsReconcileIndependentEditsAndSurviveOfflineReconnection() {
        val start = config(first to "Original", second to "Original")
        publish(engine.plan(start, null))
        val a = ready(engine.plan(config(first to "Bird A", second to "Original"), start))
        val b = ready(engine.plan(config(first to "Original", second to "Bird B"), start))
        publish(a)
        publish(b)
        val combined = config(first to "Bird A", second to "Bird B")
        val merge = ready(engine.plan(a.incoming, a.incoming))
        assertEquals(combined, merge.incoming)
        assertEquals(2, merge.revision?.parents?.size)
        publish(merge)
        assertEquals(combined, ready(engine.plan(b.incoming, b.incoming)).incoming)
    }

    @Test
    fun simultaneousConflictsRequireChoiceAndBindToTheShownValues() {
        val start = config(first to "Original")
        publish(engine.plan(start, null))
        val device = config(first to "Local")
        publish(engine.plan(config(first to "Remote"), start))
        val conflict = (engine.plan(device, start) as SyncPlan.Resolve).conflicts.single()
        assertEquals(ConfigRecord(JsonPrimitive("Local")), conflict.device)
        assertEquals(ConfigRecord(JsonPrimitive("Remote")), conflict.cloud)
        assertEquals(device, ready(engine.plan(device, start, choices = mapOf(conflict.key to Side.DEVICE))).incoming)
        assertTrue(
            engine.plan(
                config(first to "New local change"),
                start,
                choices = mapOf(conflict.key to Side.DEVICE),
            ) is SyncPlan.Resolve,
        )
    }

    @Test
    fun themeDeletionReachesAnOfflineDeviceAndDoesNotResurrect() {
        val start = config(first to "Remove me", second to "Original")
        publish(engine.plan(start, null))
        publish(engine.plan(config(second to "Original"), start))
        val stale = config(first to "Remove me", second to "Edited offline")
        val merged = ready(engine.plan(stale, start))
        assertEquals(config(second to "Edited offline"), merged.incoming)
        publish(merged)
        assertEquals(config(second to "Edited offline"), ready(engine.plan(start, start)).incoming)
    }

    @Test
    fun disabledCategoryNeverReplacesLocalValuesOrDeletesTheCloudCategory() {
        val cloud =
            Configuration(
                covered = setOf(SyncCategory.GENERAL, SyncCategory.THEMES),
                records = mapOf(first to ConfigRecord(JsonPrimitive("Original")), geometry to ConfigRecord(JsonPrimitive(52))),
            )
        publish(engine.plan(cloud, null))
        val plan = ready(engine.plan(config(first to "New theme"), cloud.select(themes)))
        assertEquals(null, plan.incoming.records[geometry])
        assertEquals(cloud.records[geometry], plan.remote.records[geometry])
    }

    @Test
    fun disabledSensitiveCategoryDoesNotDownloadPrivatePayloads() {
        val key = "PRIVATE/tool-snippets"
        val local = config(first to "Shared theme")
        val sensitive =
            Configuration(
                covered = themes + SyncCategory.PRIVATE,
                records = local.records + (key to ConfigRecord(JsonPrimitive("private snippet"))),
            )
        val plan = ready(engine.plan(sensitive, null))
        val privateBlob = plan.privatePayloads.keys.single()
        publish(plan)
        provider.reads.clear()
        val downloaded = ready(engine.plan(local, null, InitialSync.RESTORE))
        assertEquals(local, downloaded.incoming)
        assertTrue(privateBlob !in provider.reads)
        assertEquals(sensitive, ready(engine.plan(sensitive, null, InitialSync.RESTORE)).incoming)
        assertTrue(privateBlob in provider.reads)
    }

    @Test
    fun interruptedPublicationAndDuplicateRetriesAreSafe() {
        val bytes = "sample theme package".encodeToByteArray()
        val digest = sha256(bytes)
        val state = Configuration(covered = themes, records = mapOf(first to ConfigRecord(JsonPrimitive("One"), listOf(digest))))
        val plan = ready(engine.plan(state, null))
        provider.interruptPublish = true
        assertThrows(IOException::class.java) { engine.publish(plan) { bytes } }
        assertTrue(provider.revisions().isEmpty())
        assertEquals(1, provider.writes[digest])
        provider.interruptPublish = false
        repeat(2) { engine.publish(plan) { bytes } }
        assertEquals(1, provider.revisions().size)
        assertEquals(1, provider.writes[digest])
    }

    @Test
    fun missingCorruptAndRevokedProviderAccessAreDistinguishable() {
        val payload = "data".encodeToByteArray()
        val digest = sha256(payload)
        assertThrows(RetrySync::class.java) { engine.checkedBlob(digest, ASSET_LIMIT) }
        provider.blobs[digest] = byteArrayOf(0)
        assertThrows(IllegalArgumentException::class.java) { engine.checkedBlob(digest, ASSET_LIMIT) }
        provider.revoked = true
        assertThrows(AuthorizationRequired::class.java) { engine.plan(config(), null) }
    }

    @Test
    fun portableArchiveWorksWithoutProviderAndCanRestoreAnEarlierSnapshot() {
        val bytes = "media".encodeToByteArray()
        val digest = sha256(bytes)
        val old = Configuration(covered = themes, records = mapOf(first to ConfigRecord(JsonPrimitive("Old"), listOf(digest))))
        val archived = ByteArrayOutputStream()
        BackupArchive.write(archived, old) { bytes }
        val restoredAssets = mutableMapOf<String, ByteArray>()
        val restored = BackupArchive.read(archived.toByteArray().inputStream()) { hash, data -> restoredAssets[hash] = data }
        assertEquals(old, config(first to "New").replacing(restored))
        assertTrue(bytes.contentEquals(restoredAssets.getValue(digest)))
    }

    @Test
    fun olderSchemaMigratesAndUnknownSchemaIsRejected() {
        val older = Configuration.decode("""{"schema":0,"covered":["THEMES"],"records":{}}""".encodeToByteArray())
        assertEquals(config(), older)
        assertThrows(IllegalArgumentException::class.java) {
            Configuration.decode("""{"schema":2,"covered":[],"records":{}}""".encodeToByteArray())
        }
    }

    @Test
    fun rejectsTraversalDuplicateEntriesUnexpectedAssetsAndOversizedManifest() {
        fun archive(vararg names: String): ByteArray =
            ByteArrayOutputStream()
                .also { buffer ->
                    ZipOutputStream(buffer).use { zip ->
                        for (name in names) {
                            zip.putNextEntry(ZipEntry(name))
                            zip.write(if (name == "configuration.json") config().encode() else byteArrayOf(1))
                            zip.closeEntry()
                        }
                    }
                }.toByteArray()
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchive.read(archive("../configuration.json").inputStream()) { _, _ -> error("Unsafe input accepted") }
        }
        val duplicate = archive("configuration.json", "configuratioN.json")
        val needle = "configuratioN.json".encodeToByteArray()
        for (offset in 0..duplicate.size - needle.size) {
            if (needle.indices.all { duplicate[offset + it] == needle[it] }) duplicate[offset + 12] = 'n'.code.toByte()
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchive.read(duplicate.inputStream()) { _, _ -> }
        }
        val unexpected = sha256(byteArrayOf(1))
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchive.read(archive("configuration.json", "assets/$unexpected").inputStream()) { _, _ -> }
        }
        assertThrows(IllegalArgumentException::class.java) {
            Configuration.decode(ByteArray(MANIFEST_LIMIT + 1))
        }
    }

    private fun config(vararg entries: Pair<String, String>) =
        Configuration(covered = themes, records = entries.associate { (key, value) -> key to ConfigRecord(JsonPrimitive(value)) })

    private fun ready(plan: SyncPlan) = plan as SyncPlan.Ready

    private fun publish(plan: SyncPlan) = engine.publish(ready(plan)) { error("Unexpected asset") }

    private class MemoryProvider : SyncProvider {
        val blobs = mutableMapOf<String, ByteArray>()
        val writes = mutableMapOf<String, Int>()
        val reads = mutableListOf<String>()
        private val revisions = mutableMapOf<String, Revision>()
        var interruptPublish = false
        var revoked = false

        override fun revisions(): Map<String, Revision> {
            if (revoked) throw AuthorizationRequired()
            return revisions.toMap()
        }

        override fun readBlob(
            digest: String,
            limit: Int,
        ): ByteArray? {
            reads += digest
            return blobs[digest]
        }

        override fun writeBlob(
            digest: String,
            data: ByteArray,
        ) {
            if (blobs.putIfAbsent(digest, data.copyOf()) == null) writes[digest] = (writes[digest] ?: 0) + 1
        }

        override fun publish(revision: Revision) {
            if (interruptPublish) throw IOException("Interrupted before revision publication")
            revisions[revision.id()] = revision
        }
    }
}
