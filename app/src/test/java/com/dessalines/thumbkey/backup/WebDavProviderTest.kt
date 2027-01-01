package com.dessalines.thumbkey.backup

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
