package com.dessalines.thumbkey.emoji

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.dessalines.thumbkey.inputcontext.ContextEnginePolicy
import com.dessalines.thumbkey.inputcontext.InputContext
import com.dessalines.thumbkey.inlineformat.InlineTriggerRules

object EmojiShortcodeEditor {
    fun allowed(context: InputContext): Boolean =
        ContextEnginePolicy.evaluate(context).canOfferInputPalettes &&
            !context.hasSelection &&
            context.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0

    fun read(connection: InputConnection?, delimiter: String = InlineTriggerRules.DEFAULT_EMOJI): EmojiShortcodeSearch.Suggestions? {
        if (connection == null || !connection.getSelectedText(0).isNullOrEmpty()) return null
        val before = connection.getTextBeforeCursor(EmojiShortcodeSearch.MAX_READ, 0) ?: return null
        // Avoid replacing a partial query when the cursor is in an existing word.
        val next = connection.getTextAfterCursor(1, 0)?.firstOrNull()
        if (next != null && (next.isLetterOrDigit() || next in "_-" || next in delimiter)) return null
        return EmojiShortcodeSearch.suggest(before, delimiter = delimiter)
    }

    fun replace(
        connection: InputConnection?,
        expected: EmojiShortcodeSearch.Suggestions,
        selected: EmojiShortcodeSearch.Match,
        delimiter: String = InlineTriggerRules.DEFAULT_EMOJI,
    ): Boolean {
        if (connection == null || selected !in expected.matches) return false
        connection.beginBatchEdit()
        return try {
            if (read(connection, delimiter)?.trigger != expected.trigger) {
                false
            } else if (!connection.deleteSurroundingText(expected.trigger.length, 0)) {
                false
            } else {
                connection.commitText(selected.emoji, 1)
            }
        } finally {
            connection.endBatchEdit()
        }
    }
}
