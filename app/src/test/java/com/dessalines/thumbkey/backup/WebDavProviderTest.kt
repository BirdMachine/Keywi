package com.dessalines.thumbkey.backup

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WebDavProviderTest {
    @Test
    fun providerRoundTripUsesConditionalWritesAndReadBackVerification() {
        val files = mutableMapOf<String, ByteArray>()
        val calls = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertTrue(request.url.isHttps)
            assertTrue(request.header("Authorization")?.startsWith("Basic ") == true)
            val filename = request.url.pathSegments.last()
            val method = request.method
            calls.add(method)
            var body = byteArrayOf()
            val code = when (method) {
                "PROPFIND" -> {
                    assertEquals("1", request.header("Depth"))
                    body = ("<d:multistatus xmlns:d=\"DAV:\">" +
                        files.keys.joinToString("") { "<d:response><d:href>/nest/$it</d:href></d:response>" } +
                        "</d:multistatus>").encodeToByteArray()
                    207
                }
                "PUT" -> {
                    assertEquals("*", request.header("If-None-Match"))
                    val bytes = Buffer().also { requireNotNull(request.body).writeTo(it) }.readByteArray()
                    if (files.putIfAbsent(filename, bytes) == null) 201 else 412
                }
                "GET" -> {
                    files[filename]?.let { body = it; 200 } ?: 404
                }
                else -> 405
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("test")
                .body(body.toResponseBody("application/octet-stream".toMediaType())).build()
        }.build()
        val provider = WebDavProvider("https://example.org/nest/", "test", "app-password", client)
        val payload = "test manifest".encodeToByteArray()
        val digest = sha256(payload)
        provider.writeBlob(digest, payload)
        provider.writeBlob(digest, payload)
        val revision = Revision(emptyList(), digest)
        provider.publish(revision)
        assertEquals(mapOf(revision.id() to revision), provider.revisions())
        assertTrue(provider.readBlob(digest, ASSET_LIMIT)!!.contentEquals(payload))
        assertTrue("PROPFIND" in calls && "PUT" in calls && "GET" in calls)
        files["keywi-blob-$digest"] = "tampered".encodeToByteArray()
        assertThrows(IllegalArgumentException::class.java) { provider.readBlob(digest, ASSET_LIMIT) }
    }

    @Test
    fun endpointRequiresHttpsAndSeparateCredentials() {
        assertEquals("https://example.org/remote/keywi/", normalizeWebDavEndpoint("https://example.org/remote/keywi").toString())
        assertThrows(IllegalArgumentException::class.java) { normalizeWebDavEndpoint("http://example.org/keywi") }
        assertThrows(IllegalArgumentException::class.java) { normalizeWebDavEndpoint("https://secret:pw@example.org/keywi") }
        assertThrows(IllegalArgumentException::class.java) { normalizeWebDavEndpoint("https://example.org/keywi?secret=x") }
    }

    @Test
    fun revisionListingIgnoresUnrelatedFilesAndRejectsMalformedHashes() {
        val digest = "a".repeat(64)
        val xml = """<?xml version="1.0" encoding="UTF-8"?><d:multistatus xmlns:d="DAV:">
            <d:response><d:href>/keywi/</d:href></d:response>
            <d:response><d:href>/keywi/keywi-revision-$digest</d:href></d:response>
            <d:response><d:href>/keywi/other.txt</d:href></d:response>
            </d:multistatus>"""
        assertEquals(setOf(digest), revisionNames(xml.encodeToByteArray()))
        assertThrows(IllegalArgumentException::class.java) { revisionNames(xml.replace(digest, "bad").encodeToByteArray()) }
    }
}
