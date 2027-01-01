package com.dessalines.thumbkey.backup

import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.serialization.decodeFromString
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.concurrent.TimeUnit

private const val BLOB_PREFIX = "keywi-blob-"
private const val REV_PREFIX = "keywi-revision-"
private val BINARY = "application/octet-stream".toMediaType()
private val XML = "application/xml; charset=UTF-8".toMediaType()

/** User-owned, existing dedicated WebDAV folder, via HTTPS only. No redirects or stored passwords. */
internal class WebDavProvider(
    endpoint: String,
    private val user: String,
    password: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(40, TimeUnit.SECONDS)
        .build(),
) : SyncProvider {
    private val base = normalizeWebDavEndpoint(endpoint)
    private val auth = Credentials.basic(user, password, Charsets.UTF_8)
    val baselineKey = sha256((base.toString() + "\u0000" + user).encodeToByteArray())

    private fun child(name: String) = base.newBuilder().addPathSegment(name).build()

    private fun request(url: HttpUrl) = Request.Builder().url(url).header("Authorization", auth)

    private fun failure(status: Int): Nothing =
        when (status) {
            401, 403 -> throw AuthorizationRequired()
            404 -> throw InvalidSync("WebDAV folder not found. Create the folder first and enter its full HTTPS URL.")
            429, in 500..599 -> throw RetrySync("WebDAV server temporarily unavailable (HTTP $status).")
            in 300..399 -> throw InvalidSync("WebDAV redirected the request. Enter the final HTTPS folder URL.")
            else -> throw InvalidSync("WebDAV request failed (HTTP $status).")
        }

    override fun revisions(): Map<String, Revision> {
        val xml = """<?xml version="1.0" encoding="UTF-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/></d:prop></d:propfind>"""
        val call = request(base).header("Depth", "1").method("PROPFIND", xml.toRequestBody(XML)).build()
        val data = client.newCall(call).execute().use { response ->
            if (response.code != 207) failure(response.code)
            requireNotNull(response.body).byteStream().readBounded(4 * MANIFEST_LIMIT)
        }
        val names = revisionNames(data)
        require(names.size <= 5000) { "Cloud revision history exceeds supported size" }
        return names.associateWith { id ->
            val bytes = read("$REV_PREFIX$id", MANIFEST_LIMIT) ?: throw RetrySync("A revision is missing; retry after the other device finishes.")
            require(sha256(bytes) == id) { "Cloud revision failed its integrity check" }
            json.decodeFromString<Revision>(bytes.decodeToString())
        }
    }

    private fun read(name: String, limit: Int): ByteArray? =
        client.newCall(request(child(name)).get().build()).execute().use { response ->
            when (response.code) {
                200 -> requireNotNull(response.body).byteStream().readBounded(limit)
                404 -> null
                else -> failure(response.code)
            }
        }

    private fun write(name: String, bytes: ByteArray, limit: Int) {
        val call = request(child(name)).header("If-None-Match", "*").put(bytes.toRequestBody(BINARY)).build()
        client.newCall(call).execute().use { response ->
            if (response.code !in 200..299 && response.code != 412) failure(response.code)
        }
        require(read(name, limit)?.contentEquals(bytes) == true) { "WebDAV stored a damaged or conflicting object" }
    }

    override fun readBlob(digest: String, limit: Int): ByteArray? {
        require(isDigest(digest))
        return read("$BLOB_PREFIX$digest", limit)?.also {
            require(sha256(it) == digest) { "Cloud blob failed its integrity check" }
        }
    }

    override fun writeBlob(digest: String, data: ByteArray) {
        require(isDigest(digest) && data.size <= ASSET_LIMIT && sha256(data) == digest)
        write("$BLOB_PREFIX$digest", data, ASSET_LIMIT)
    }

    override fun publish(revision: Revision) =
        write("$REV_PREFIX${revision.id()}", revision.bytes(), MANIFEST_LIMIT)
}

internal fun normalizeWebDavEndpoint(raw: String): HttpUrl {
    val url = raw.trim().toHttpUrlOrNull() ?: throw InvalidSync("Enter a valid HTTPS WebDAV folder URL.")
    require(url.isHttps && url.username.isEmpty() && url.password.isEmpty() && url.query == null && url.fragment == null) {
        "Use HTTPS with no login, query or fragment in the folder URL."
    }
    return if (url.encodedPath.endsWith("/")) url else url.newBuilder().addPathSegment("").build()
}

/** Only digest-shaped child filenames are used; never request a server-supplied URL. */
internal fun revisionNames(data: ByteArray): Set<String> {
    val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
    parser.setInput(data.inputStream(), "UTF-8")
    val names = linkedSetOf<String>()
    while (true) {
        val event = parser.nextToken()
        if (event == XmlPullParser.END_DOCUMENT) break
        require(event != XmlPullParser.DOCDECL && event != XmlPullParser.ENTITY_REF) { "Invalid WebDAV response XML" }
        if (event == XmlPullParser.START_TAG && parser.namespace == "DAV:" && parser.name == "href") {
            val href = parser.nextText()
            val child = href.substringAfterLast('/')
            if (child.startsWith(REV_PREFIX)) {
                val id = child.removePrefix(REV_PREFIX)
                require(isDigest(id)) { "Invalid cloud revision filename" }
                names.add(id)
                require(names.size <= 5000)
            }
        }
    }
    return names
}
