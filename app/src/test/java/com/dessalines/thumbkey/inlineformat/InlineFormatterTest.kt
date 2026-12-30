package com.dessalines.thumbkey.inlineformat

import android.view.inputmethod.InputConnectionWrapper
import com.dessalines.thumbkey.emoji.EmojiShortcodeSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InlineFormatterTest {
    private class Editor(var before: String, var after: String = "") : InputConnectionWrapper(null, true) {
        var selected = ""
        var rejectDelete = false
        override fun getSelectedText(flags: Int): CharSequence = selected
        override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence = before.takeLast(n)
        override fun getTextAfterCursor(n: Int, flags: Int): CharSequence = after.take(n)
        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            if (rejectDelete) return false
            before = before.dropLast(beforeLength)
            after = after.drop(afterLength)
            return true
        }
        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            before += text?.toString().orEmpty()
            return true
        }
        override fun setSelection(start: Int, end: Int): Boolean = true
    }

    @Test fun configurableDelimitersAreLiteralAndNonoverlapping() {
        assertTrue(InlineTriggerRules.valid("**:", "::"))
        assertFalse(InlineTriggerRules.valid(":::", "::"))
        assertFalse(InlineTriggerRules.valid("a:", "::"))
        assertFalse(InlineTriggerRules.valid(":", "::"))
        assertTrue(EmojiShortcodeSearch.suggest("hi !!fish", delimiter = "!!")!!.matches.any { it.emoji == "🐟" })
        assertNull(EmojiShortcodeSearch.suggest("hi ::fish", delimiter = "!!"))
        assertNull(EmojiShortcodeSearch.suggest("word!!fish", delimiter = "!!"))
        assertTrue(EmojiShortcodeSearch.suggest(" **:fish", delimiter = "**:")!!.matches.any { it.emoji == "🐟" })
    }

    @Test fun validStyleSelectionThenCloseWithSameTrigger() {
        val editor = Editor("Hello ;;")
        val session = InlineFormatterSession()
        assertTrue(session.opening(editor, ";;"))
        assertEquals("Hello ;;", editor.before)
        assertTrue(session.choose(editor, ";;", InlineFormatStyle.BOLD, false))
        val wrapper = session.wrap(editor) { true }
        assertTrue(wrapper.commitText("Hi", 1))
        assertTrue(wrapper.commitText(";", 1))
        assertTrue(wrapper.commitText(";", 1))
        assertEquals("Hello 𝗛𝗶", editor.before)
        assertFalse(session.active)
        assertTrue(wrapper.commitText("plain", 1))
        assertEquals("Hello 𝗛𝗶plain", editor.before)
    }

    @Test fun wordOnlyAndMixedUnicode() {
        val editor = Editor(";;")
        val session = InlineFormatterSession()
        assertTrue(session.choose(editor, ";;", InlineFormatStyle.ITALIC, true))
        assertTrue(session.commit(editor, "Ab🐟é 12", 1))
        assertEquals("𝘈𝘣🐟é 12", editor.before)
        assertFalse(session.active)
    }

    @Test fun rejectStaleAnchorSelectionAndPrivateEditor() {
        val editor = Editor("word ;;")
        val session = InlineFormatterSession()
        assertTrue(session.choose(editor, ";;", InlineFormatStyle.BOLD, false))
        editor.before = "different"
        assertTrue(session.commit(editor, "plain", 1))
        assertEquals("differentplain", editor.before)
        assertFalse(session.active)
        editor.before = ";;"
        editor.selected = "selected"
        assertFalse(session.choose(editor, ";;", InlineFormatStyle.BOLD, false))
        editor.selected = ""
        editor.rejectDelete = true
        assertFalse(session.choose(editor, ";;", InlineFormatStyle.BOLD, false))
        assertEquals(";;", editor.before)
        editor.rejectDelete = false
        assertTrue(session.choose(editor, ";;", InlineFormatStyle.BOLD, false))
        assertTrue(session.wrap(editor) { false }.commitText("private", 1))
        assertEquals("private", editor.before)
        assertFalse(session.active)
    }

    @Test fun backspaceDeletesWholeSupplementaryCharacter() {
        val editor = Editor(";;")
        val session = InlineFormatterSession()
        assertTrue(session.choose(editor, ";;", InlineFormatStyle.BOLD, false))
        val wrapper = session.wrap(editor) { true }
        assertTrue(wrapper.commitText("a", 1))
        assertTrue(wrapper.deleteSurroundingText(1, 0))
        assertEquals("", editor.before)
    }
}
