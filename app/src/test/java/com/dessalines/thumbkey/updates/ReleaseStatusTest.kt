package com.dessalines.thumbkey.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseStatusTest {
    private fun release(draft: Boolean = false, prerelease: Boolean = false, run: Int = 789, code: Int = 300799, asset: String = "Keywi-latest.apk") =
        """{"tag_name":"keywi-build-$run","draft":$draft,"prerelease":$prerelease,"body":"Android version code for this build: $code.","assets":[{"name":"$asset"}]}"""

    @Test
    fun stablePublishedVersionComparedWithInstalled() {
        assertEquals(ReleaseStatus.Available(300799), githubReleaseStatus(release(), 300798))
        assertEquals(ReleaseStatus.Current, githubReleaseStatus(release(), 300799))
        assertEquals(ReleaseStatus.Current, githubReleaseStatus(release(), 300864))
    }

    @Test
    fun unverifiableReleasesNeverClaimLatestOrAvailable() {
        assertEquals(ReleaseStatus.Unknown, githubReleaseStatus(release(draft = true), 1))
        assertEquals(ReleaseStatus.Unknown, githubReleaseStatus(release(prerelease = true), 1))
        assertEquals(ReleaseStatus.Unknown, githubReleaseStatus(release(code = 300800), 1))
        assertEquals(ReleaseStatus.Unknown, githubReleaseStatus(release(asset = "unrelated.apk"), 1))
        assertEquals(ReleaseStatus.Unknown, githubReleaseStatus("{}", 1))
        assertFalse(ReleaseStatus.Unknown.caption(-1).contains("Latest"))
    }

    @Test
    fun dismissOnlyThatVersion() {
        assertFalse(ReleaseStatus.Available(300799).visible(300799))
        assertTrue(ReleaseStatus.Available(300800).visible(300799))
        assertFalse(ReleaseStatus.Current.visible(-1))
        assertFalse(ReleaseStatus.Unknown.visible(-1))
    }
}
