package com.dessalines.thumbkey.backup

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.decodeFromString
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
private const val DRIVE = "https://www.googleapis.com/drive/v3"
private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
private const val REVISION_PREFIX = "keywi-revision-"
private const val BLOB_PREFIX = "keywi-blob-"

internal data class DriveAccount(
    val email: String,
    val permissionId: String,
)

internal class DriveAuthorization(
    context: Context,
) {
    private val client = Identity.getAuthorizationClient(context)

    suspend fun request(email: String? = null): AuthorizationResult =
        client
            .authorize(
                AuthorizationRequest
                    .builder()
                    .setRequestedScopes(listOf(Scope(SCOPE)))
                    .setOptOutIncludingGrantedScopes(true)
                    .apply {
                        if (email != null) setAccount(Account(email, "com.google"))
                    }.build(),
            ).awaitResult()

    fun resolve(intent: Intent): AuthorizationResult = client.getAuthorizationResultFromIntent(intent)

    suspend fun token(email: String): String {
        val result = request(email)
        if (result.hasResolution()) throw AuthorizationRequired()
        return result.accessToken ?: throw AuthorizationRequired()
    }

    suspend fun clear(token: String) {
        client.clearToken(ClearTokenRequest.builder().setToken(token).build()).awaitResult()
    }
}

private suspend fun <T> Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            when {
                task.isCanceled -> continuation.cancel()
                task.isSuccessful -> continuation.resume(task.result)
                else -> continuation.resumeWithException(task.exception ?: IOException("Google authorization failed"))
            }
        }
    }

/**
 * Drive filenames are not unique. All revisions and blobs use immutable, hashed names;
 * duplicate creates are harmless, and concurrent publications are visible as separate heads.
 */
internal class DriveProvider(
    private val token: String,
) : SyncProvider {
    private data class Entry(
        val id: String,
        val name: String,
        val description: String,
    )

    private val known = mutableMapOf<String, List<Entry>>()

    fun account(): DriveAccount {
        val user = JSONObject(response("$DRIVE/about?fields=user(emailAddress,permissionId)").decodeToString()).getJSONObject("user")
        val email = user.optString("emailAddress")
        val id = user.optString("permissionId")
        require(email.isNotBlank() && id.isNotBlank()) { "Google Drive did not return the connected account identity" }
        return DriveAccount(email, id)
    }

    override fun revisions(): Map<String, Revision> {
        val entries = list("name contains '$REVISION_PREFIX'")
        require(entries.size <= 6000) { "Cloud revision history exceeds the supported size" }
        val graph = linkedMapOf<String, Revision>()
        for (entry in entries) {
            val id = entry.name.removePrefix(REVISION_PREFIX)
            require(entry.name == "$REVISION_PREFIX$id" && isDigest(id)) { "Invalid cloud revision name" }
            val value = json.decodeFromString<Revision>(entry.description)
            require(id == value.id()) { "Cloud revision integrity check failed" }
            graph[id] = value
        }
        return graph
    }

    override fun hasBlob(digest: String): Boolean = find("$BLOB_PREFIX$digest").isNotEmpty()

    override fun readBlob(
        digest: String,
        limit: Int,
    ): ByteArray? {
        require(isDigest(digest))
        val entries = find("$BLOB_PREFIX$digest")
        for (entry in entries) {
            val data =
                try {
                    response("$DRIVE/files/${encode(entry.id)}?alt=media", limit = limit)
                } catch (error: MissingDriveFile) {
                    continue
                }
            if (sha256(data) == digest) return data
        }
        if (entries.isNotEmpty()) throw InvalidSync("A Drive file failed its integrity check")
        return null
    }

    override fun writeBlob(
        digest: String,
        data: ByteArray,
    ) {
        require(isDigest(digest) && sha256(data) == digest)
        val name = "$BLOB_PREFIX$digest"
        if (find(name).isNotEmpty()) return
        if (data.size > 5_000_000) {
            uploadLargeMedia(name, data)
            known.remove(name)
            return
        }
        val boundary = "keywi-${UUID.randomUUID()}"
        val meta = metadata(name).toString()
        val header =
            (
                "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
                    "--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n"
            ).encodeToByteArray()
        val trailer = "\r\n--$boundary--\r\n".encodeToByteArray()
        response(
            "$UPLOAD/files?uploadType=multipart&fields=id",
            type = "multipart/related; boundary=$boundary",
            parts = listOf(header, data, trailer),
        )
        known.remove(name)
    }

    private fun uploadLargeMedia(
        name: String,
        data: ByteArray,
    ) {
        var location: String? = null
        response(
            "$UPLOAD/files?uploadType=resumable&fields=id",
            type = "application/json",
            parts = listOf(metadata(name).toString().encodeToByteArray()),
            headers =
                mapOf(
                    "X-Upload-Content-Type" to "application/octet-stream",
                    "X-Upload-Content-Length" to data.size.toString(),
                ),
            receiveLocation = { location = it },
        )
        val session = URL(location ?: throw RetrySync("Drive did not return an upload session"))
        require(
            session.protocol == "https" && session.host in setOf("www.googleapis.com", "content.googleapis.com") &&
                session.userInfo == null && session.port in setOf(-1, 443),
        ) { "Invalid Drive upload destination" }
        response(session.toExternalForm(), type = "application/octet-stream", parts = listOf(data), method = "PUT")
    }

    override fun publish(revision: Revision) {
        val name = "$REVISION_PREFIX${revision.id()}"
        if (find(name).isNotEmpty()) return
        val metadata = metadata(name).put("description", revision.bytes().decodeToString())
        response("$DRIVE/files?fields=id", type = "application/json", parts = listOf(metadata.toString().encodeToByteArray()))
        known.remove(name)
    }

    private fun metadata(name: String): JSONObject =
        JSONObject().put("name", name).put("parents", org.json.JSONArray().put("appDataFolder"))

    private fun find(name: String): List<Entry> = known.getOrPut(name) { list("name = '$name'") }

    private fun list(filter: String): List<Entry> {
        val found = mutableListOf<Entry>()
        var next = ""
        do {
            val query = encode(filter)
            val fields = encode("nextPageToken,files(id,name,description)")
            val url =
                "$DRIVE/files?spaces=appDataFolder&pageSize=100&fields=$fields&q=$query" +
                    if (next.isBlank()) "" else "&pageToken=${encode(next)}"
            val result = JSONObject(response(url).decodeToString())
            val items = result.optJSONArray("files")
            if (items != null) {
                for (index in 0 until items.length()) {
                    val entry = items.getJSONObject(index)
                    found += Entry(entry.getString("id"), entry.getString("name"), entry.optString("description"))
                }
            }
            require(found.size <= 6000) { "Too many cloud files match the request" }
            next = result.optString("nextPageToken")
        } while (next.isNotBlank())
        return found
    }

    private fun response(
        url: String,
        type: String? = null,
        parts: List<ByteArray> = emptyList(),
        limit: Int = MANIFEST_LIMIT,
        method: String = if (type == null) "GET" else "POST",
        headers: Map<String, String> = emptyMap(),
        receiveLocation: ((String?) -> Unit)? = null,
    ): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.requestMethod = method
            headers.forEach(connection::setRequestProperty)
            if (type != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", type)
                connection.setFixedLengthStreamingMode(parts.sumOf { it.size })
                connection.outputStream.use { output -> parts.forEach(output::write) }
            }
            return when (val status = connection.responseCode) {
                in 200..299 -> {
                    receiveLocation?.invoke(connection.getHeaderField("Location"))
                    connection.inputStream.use { it.readBounded(limit) }
                }

                308 -> {
                    throw RetrySync("Drive is still waiting for media. The incomplete file will be retried.")
                }

                401 -> {
                    throw AuthorizationRequired()
                }

                403 -> {
                    val details =
                        connection.errorStream
                            ?.use { it.readBounded(64 * 1024) }
                            ?.decodeToString()
                            .orEmpty()
                    when {
                        "rateLimitExceeded" in details || "userRateLimitExceeded" in details -> throw RetrySync(
                            "Drive is rate limiting requests",
                        )

                        "storageQuotaExceeded" in details -> throw InvalidSync("Google Drive storage is full")

                        "insufficientPermissions" in details -> throw AuthorizationRequired()

                        else -> throw InvalidSync("Drive denied access. Check the OAuth app registration and permitted accounts.")
                    }
                }

                404 -> {
                    throw MissingDriveFile()
                }

                429, in 500..599 -> {
                    throw RetrySync("Drive is temporarily unavailable")
                }

                else -> {
                    throw InvalidSync("Drive rejected the request (HTTP $status)")
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}

private class MissingDriveFile : IOException()

private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
