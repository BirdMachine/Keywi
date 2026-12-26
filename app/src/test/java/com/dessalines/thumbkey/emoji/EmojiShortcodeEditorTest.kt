package com.dessalines.thumbkey.emoji

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnectionWrapper
import com.dessalines.thumbkey.inputcontext.InputContext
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
class EmojiShortcodeEditorTest {
    private class Editor(var before: String, var after: String = "") : InputConnectionWrapper(null, true) {
        var selected = ""
        var rejectDelete = false
        override fun getSelectedText(flags: Int): CharSequence = selected
        override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence = before.takeLast(n)
        override fun getTextAfterCursor(n: Int, flags: Int): CharSequence = after.take(n)
        override fun beginBatchEdit(): Boolean = true
        override fun endBatchEdit(): Boolean = true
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
    }

    @Test fun selectionReplacesOnlyTriggerAndPreservesRest() {
        val editor = Editor("Hello ::fish", ", friend")
        val suggestions = EmojiShortcodeEditor.read(editor)!!
        assertEquals("Hello ::fish", editor.before)
        val match = suggestions.matches.first { it.emoji == "🐟" }
        assertTrue(EmojiShortcodeEditor.replace(editor, suggestions, match))
        assertEquals("Hello 🐟", editor.before)
        assertEquals(", friend", editor.after)
    }

    @Test fun noReplacementForStaleResultsOrSelectionOrRejectedDelete() {
        val editor = Editor("::fish")
        val suggestions = EmojiShortcodeEditor.read(editor)!!
        val match = suggestions.matches.first()
        editor.before = "::fox"
        assertFalse(EmojiShortcodeEditor.replace(editor, suggestions, match))
        editor.before = "::fish"
        editor.selected = "other"
        assertFalse(EmojiShortcodeEditor.replace(editor, suggestions, match))
        editor.selected = ""
        editor.rejectDelete = true
        assertFalse(EmojiShortcodeEditor.replace(editor, suggestions, match))
        assertEquals("::fish", editor.before)
        assertNull(EmojiShortcodeEditor.read(null))
        assertNull(EmojiShortcodeEditor.read(Editor("::fi", "sh")))
    }

    @Test fun passwordNumberAndIncognitoEditorsAreExcluded() {
        fun info(type: Int, options: Int = 0): InputContext =
            InputContext.fromEditorInfo(EditorInfo().apply { inputType = type; imeOptions = options })
        assertTrue(EmojiShortcodeEditor.allowed(info(InputType.TYPE_CLASS_TEXT)))
        assertFalse(EmojiShortcodeEditor.allowed(info(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)))
        assertFalse(EmojiShortcodeEditor.allowed(info(InputType.TYPE_CLASS_NUMBER)))
        assertFalse(EmojiShortcodeEditor.allowed(info(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)))
    }
}
