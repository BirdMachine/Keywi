package com.dessalines.thumbkey.ui.components.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellingCandidatesTest {
    private val index = SpellingIndex(listOf("the", "then", "there", "hello", "help", "held", "shell", "world"))

    @Test
    fun oneEditSupportsAdjacentSwapsAndOtherTypos() {
        assertTrue(oneSpellingEdit("teh", "the"))
        assertTrue(oneSpellingEdit("helo", "hello"))
        assertTrue(oneSpellingEdit("helllo", "hello"))
        assertTrue(oneSpellingEdit("hallo", "hello"))
        assertFalse(oneSpellingEdit("hello", "hello"))
        assertFalse(oneSpellingEdit("helo", "world"))
        assertFalse(oneSpellingEdit("hte", "thee"))
    }

    @Test
    fun rankAndCaseArePreserved() {
        assertEquals(listOf("the"), index.corrections("teh", emptyList()))
        assertEquals("Hello", index.corrections("Helo", emptyList()).first())
        assertEquals("hello", index.corrections("helllo", emptyList()).first())
    }

    @Test
    fun knownPersonalAndStructuredTokensAreNotCorrected() {
        for (token in listOf("hello", "teh@example.com", "https://teh", "teh42", "API", "teH", "xy", "teh_")) {
            assertEquals(token, emptyList<String>(), index.corrections(token, emptyList()))
        }
        assertEquals(emptyList<String>(), index.corrections("teh", listOf("TEH")))
    }

    @Test
    fun truePrefixesAreNotClassifiedAsTyposAndShareTheRow() {
        assertFalse(index.corrections("hel", emptyList()).contains("help"))
        val candidates = combineCandidates(listOf("there", "their", "theirs"), listOf("three"), 3)
        assertEquals(listOf(CandidateKind.COMPLETION, CandidateKind.CORRECTION, CandidateKind.COMPLETION), candidates.map { it.kind })
        assertEquals(listOf("there", "three", "their"), candidates.map { it.text })
    }
}
