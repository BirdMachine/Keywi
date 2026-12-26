package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ToolPagePreferencesTest {
    @Test fun defaultRotationIncludesUnicodeBeforeQuickSettings() {
        assertEquals(listOf(ToolbarPage.CHARACTERS, ToolbarPage.FORMATTING, ToolbarPage.KAOMOJI, ToolbarPage.UNICODE, ToolbarPage.QUICK_SETTINGS), ToolPageConfig().visiblePages())
    }

    @Test fun olderSavedPageOrderKeepsExistingOrderAndAppendsUnicode() {
        val old = ToolPagePreferences.decode("""{"pages":["KAOMOJI","CHARACTERS","FORMATTING","QUICK_SETTINGS","SNIPPETS"],"hiddenPages":["SNIPPETS"]}""")
        assertEquals(
            listOf(ToolbarPage.KAOMOJI, ToolbarPage.CHARACTERS, ToolbarPage.FORMATTING, ToolbarPage.QUICK_SETTINGS, ToolbarPage.UNICODE),
            old.visiblePages(),
        )
    }

    @Test fun editedCollectionsAndOptionsPersistAndRestoreIndependently() {
        val c = ToolPageConfig(
            pages = listOf("SNIPPETS", "KAOMOJI", "CHARACTERS"), hiddenPages = setOf("FORMATTING"),
            formats = listOf("italic", "bold"), hiddenFormats = setOf("uppercase"),
            formatCategories = listOf("TYPE", "CASE", "SCRIPTS"), hiddenFormatCategories = setOf("CASE"),
            quickTools = listOf("FEEDBACK", "SUGGESTIONS"), hiddenQuickTools = setOf("POWER"),
            kaomoji = listOf(ManagedCollection("custom", "My birds", "🐦", listOf(ManagedEntry("(•ө•)♡", "bird", listOf("(•ө•)", "♡"), setOf("love"), false)), false)),
            snippets = listOf(ManagedCollection("art", "ASCII art", "▤", listOf(ManagedEntry("a\n b", "two lines", listOf("c"))))),
        )
        val context = RuntimeEnvironment.getApplication()
        ToolPagePreferences.save(context, c)
        assertEquals(c, ToolPagePreferences.load(context))
        val restored = c.copy(kaomoji = defaultKaomoji())
        ToolPagePreferences.save(context, restored)
        assertEquals(c.snippets, ToolPagePreferences.load(context).snippets)
        assertEquals(c.hiddenQuickTools, ToolPagePreferences.load(context).hiddenQuickTools)
        assertEquals(KaomojiLibrary.categories.size, restored.kaomoji.size)
    }

    @Test fun expandedKaomojiDefaultsAreDistinctSearchableAndRetainOriginalCategories() {
        val items = KaomojiLibrary.allItems
        assertEquals(121, items.size)
        assertEquals(items.size, items.map { it.text }.toSet().size)
        assertTrue(KaomojiLibrary.search("bird").any { it.text == "(•ө•)ﾉ" })
        assertTrue(KaomojiLibrary.search("SLEEPY").any { it.text == "(－_－) zzZ" })
        assertEquals(listOf("happy", "affection", "smug", "chaos", "sad", "angry", "animals", "shrug"), defaultKaomoji().map { it.id })
    }

    @Test fun oldKaomojiCollectionsReceiveOnlyNewEntriesAndNewDeletesPersist() {
        val old = """
            {"kaomoji":[
                {"id":"smug","title":"Edited","enabled":false,
                 "entries":[{"text":":3","label":"mine","enabled":false}]},
                {"id":"custom","title":"Custom","entries":[{"text":"custom"}]}
            ]}
        """.trimIndent()
        val migrated = ToolPagePreferences.decode(old)
        val group = migrated.kaomoji.first()
        assertEquals("Edited", group.title)
        assertFalse(group.enabled)
        assertEquals(ManagedEntry(":3", "mine", enabled = false), group.entries.first())
        assertEquals(1, group.entries.count { it.text == ":3" })
        assertTrue(group.entries.any { it.text == ">:3" })
        assertFalse(group.entries.any { it.text == "(¬‿¬)" }) // Previously removed old default.
        assertEquals(listOf("smug", "custom"), migrated.kaomoji.map { it.id }) // Deleted collections remain deleted.
        assertEquals(listOf("custom"), migrated.kaomoji.last().entries.map { it.text })
        val updatedGroup = group.copy(entries = group.entries.filterNot { it.text == ">:3" })
        val edited = migrated.copy(kaomoji = listOf(updatedGroup, migrated.kaomoji.last()))
        assertEquals(edited, ToolPagePreferences.decode(ToolPagePreferences.encode(edited)))
    }

    @Test fun unicodeFilterBackdropPersistsAndOldOrUnknownValuesDefaultToDim() {
        val original = ToolPageConfig(pages = listOf("UNICODE", "CHARACTERS"), hiddenPages = setOf("SNIPPETS"))
        assertEquals(ToolOverlayBackdrop.DIM, ToolPagePreferences.decode("""{"pages":["UNICODE","CHARACTERS"]}""").unicodeFilterBackdrop)
        assertEquals(ToolOverlayBackdrop.DIM, ToolPagePreferences.decode("""{"unicodeFilterBackdrop":"FUTURE"}""").unicodeFilterBackdrop)
        ToolOverlayBackdrop.entries.forEach { mode ->
            val updated = original.copy(unicodeFilterBackdrop = mode)
            assertEquals(updated, ToolPagePreferences.decode(ToolPagePreferences.encode(updated)))
        }
    }

    @Test fun hiddenAndUnknownPagesCannotBreakCyclingOrRemoveCharacterInput() {
        val c = ToolPageConfig(pages = listOf("FUTURE", "KAOMOJI", "KAOMOJI", "CHARACTERS"), hiddenPages = ToolbarPage.entries.map { it.name }.toSet() - "KAOMOJI")
        assertEquals(listOf(ToolbarPage.KAOMOJI, ToolbarPage.CHARACTERS), c.visiblePages())
        assertEquals(ToolbarPage.CHARACTERS, c.next(ToolbarPage.KAOMOJI, 1))
        assertEquals(ToolbarPage.KAOMOJI, c.next(ToolbarPage.CHARACTERS, 1))
        assertEquals(ToolbarPage.KAOMOJI, c.next(ToolbarPage.SNIPPETS, 1))
        assertEquals(listOf(ToolbarPage.CHARACTERS), c.copy(hiddenPages = ToolbarPage.entries.map { it.name }.toSet()).visiblePages())
        assertEquals(ToolPageConfig(), ToolPagePreferences.decode("bad json"))
        assertEquals(ToolPageConfig(), ToolPagePreferences.decode(null))
    }

    @Test fun formattingAndQuickControlsFollowVisibilityAndOrder() {
        val c = ToolPageConfig(formats = listOf("italic", "bold"), hiddenFormats = setOf("bold"), hiddenFormatCategories = setOf("CASE"), quickTools = listOf("FEEDBACK", "POWER"), hiddenQuickTools = setOf("POWER"))
        assertEquals("italic", c.visibleFormats().first().id)
        assertFalse(c.visibleFormats().any { it.id == "bold" || it.category == FancyTextFormatter.Category.CASE })
        assertEquals(QuickTool.FEEDBACK, c.visibleQuickTools().first())
        assertFalse(QuickTool.POWER in c.visibleQuickTools())
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").moved(0, 1))
        assertTrue(emptyList<String>().moved(0, 1).isEmpty())
    }
}
