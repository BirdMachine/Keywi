package com.dessalines.thumbkey.emoji

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiShortcodeSearchTest {
    @Test fun emptyDoubleColonOpensAndTypingFilters() {
        val initial = EmojiShortcodeSearch.suggest("hello ::")!!
        assertEquals("::", initial.trigger)
        assertTrue(initial.matches.size > 1)
        val narrowed = EmojiShortcodeSearch.suggest("hello ::FI")!!
        assertEquals("::FI", narrowed.trigger)
        assertTrue(narrowed.matches.any { it.emoji == "🐟" })
        assertTrue(narrowed.matches.size < initial.matches.size)
        assertTrue(EmojiShortcodeSearch.suggest("::pink-h")!!.matches.any { it.emoji == "🩷" })
    }

    @Test fun onlyExactDoubleColonOnTokenBoundaryTriggers() {
        listOf(":", ":fish", "word::fish", ":::fish", "https://example.com", "word ::fish!", "::" + "a".repeat(33)).forEach {
            assertNull(it, EmojiShortcodeSearch.suggest(it))
        }
        assertNotNull(EmojiShortcodeSearch.suggest("(::fish"))
        assertNotNull(EmojiShortcodeSearch.suggest("word\n::fish"))
    }

    @Test fun unmatchedQueryRetainsTriggerAndCanBeDismissed() {
        val result = EmojiShortcodeSearch.suggest("hello ::zzzz")!!
        assertEquals("::zzzz", result.trigger)
        assertTrue(result.matches.isEmpty())
    }
}
