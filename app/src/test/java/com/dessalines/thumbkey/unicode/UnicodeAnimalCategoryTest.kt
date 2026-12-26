package com.dessalines.thumbkey.unicode

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnicodeAnimalCategoryTest {
    companion object {
        private val catalog by lazy {
            val file = listOf(
                File("src/main/assets/unicode/catalog.tsv.gzip"),
                File("app/src/main/assets/unicode/catalog.tsv.gzip"),
            ).first { it.exists() }
            file.inputStream().use { UnicodeCatalog.readGzip(it) }
        }
    }

    @Test fun officialAndCuratedAnimalDepictionsBrowseTogether() {
        val expected = listOf(
            0x1F426, // bird
            0x1F99C, // parrot
            0x1F41F, // fish
            0x1F408, // cat
            0x1F43E, // paw prints
            0x1F41B, // bug
            0x13153, // Egyptian owl
            0x130E0, // Egyptian cat
            0x131A3, // Egyptian scarab
            0x13A9C, // Extended-A cat
            0x1CC96, // legacy computing flapping bird
            0x101EF, // Phaistos disc dove
            0x10082, // Linear B deer
            0x2658, // horse-shaped chess knight
            0x1FACC, // monarch butterfly
        )
        for (cp in expected) {
            val original = catalog.search("U+" + cp.toString(16)).single()
            assertEquals(original, catalog.search(original.codePointLabel, "animals").single())
            // Animals is an overlapping filter, never replaces official categories.
            assertEquals(original, catalog.search(original.codePointLabel, original.groupId).single())
        }
        assertTrue(UnicodeCategories.groups.any { it.id == "animals" && it.label.contains("curated") })
    }

    @Test fun unrelatedNamesAndOtherHieroglyphsNeverLeakIntoAnimals() {
        val excluded = listOf(
            0x1F32D, // hot dog
            0x1F5AF, // computer mouse
            0x1F3CF, // cricket bat and ball
            0x1F365, // fish cake
            0x1F9A0, // microbe
            0x1F600, // smiley
            0x13000, // Egyptian man
            0x14000, // Egyptian granary
            0x2654, // chess king
            0xE000,  // private use
            0x0041, // A
        )
        for (cp in excluded) {
            assertTrue(catalog.search("U+" + cp.toString(16), "animals").isEmpty())
        }
        assertFalse(UnicodeAnimalCategory.contains(0x110000))
    }

    @Test fun animalFilterWorksWithNameLiteralBlockAndPagination() {
        val parrot = catalog.search("parrot", "animals").single()
        assertEquals(0x1F99C, parrot.codePoint)
        assertEquals(parrot, catalog.search("🦜", "animals").single())
        assertTrue(catalog.search("parrot", "animals", "Basic Latin").isEmpty())
        val egyptian = catalog.search("", "animals", "Egyptian Hieroglyphs Extended-A", limit = 1000)
        assertTrue(egyptian.isNotEmpty())
        assertTrue(egyptian.all { it.block == "Egyptian Hieroglyphs Extended-A" && it.groupId == "letters" })
        val all = catalog.search("", "animals", limit = 1000) + catalog.search("", "animals", limit = 1000, offset = 1000)
        assertEquals(1425, all.size)
        assertEquals(1425, all.map { it.codePoint }.distinct().size)
        assertEquals(all.sortedBy { it.codePoint }, all)
        val page = catalog.search("", "animals", limit = 40, offset = 40)
        assertEquals(all.subList(40, 80), page)
    }
}
