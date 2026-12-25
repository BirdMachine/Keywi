package com.dessalines.thumbkey.utils

import com.dessalines.thumbkey.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BuildProvenanceTest {
    @Test fun captionDisplaysBuildDateAndShortSourceCommit() {
        assertEquals(
            "Build 300817 · 2026-12-25 UTC · commit 176fc4ff",
            buildInfoCaption(300817, "2026-12-25", "176fc4ff8d503905a0e78af7a502eb15ff5f9186"),
        )
        assertEquals(
            "Build 186 · 2026-12-25 UTC · commit unavailable",
            buildInfoCaption(186, "2026-12-25", "unknown"),
        )
    }

    @Test fun embeddedBuildMetadataIsWellFormedAndMatchesCiCheckout() {
        assertEquals(BuildConfig.KEYWI_BUILD_DATE, LocalDate.parse(BuildConfig.KEYWI_BUILD_DATE).toString())
        val source = BuildConfig.KEYWI_SOURCE_COMMIT
        assertTrue(source == "unknown" || source.matches(Regex("[0-9a-f]{40}")))
        // actions/checkout uses the actual push SHA or PR merge SHA. Reject stale or
        // missing provenance in CI while permitting a local source archive without Git.
        System.getenv("GITHUB_SHA")?.takeIf { it.matches(Regex("[0-9a-f]{40}")) }?.let { assertEquals(it, source) }
    }
}
