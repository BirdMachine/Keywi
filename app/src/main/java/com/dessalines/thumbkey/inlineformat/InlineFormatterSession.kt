package com.dessalines.thumbkey.inlineformat

import android.view.KeyEvent
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Per-editor state. No note or credential is persisted. Never formats before a style is selected. */
class InlineFormatterSession {
    var style by mutableStateOf<InlineFormatStyle?>(null)
        private set
    val active: Boolean get() = style != null
    private var delimiter = InlineTriggerRules.DEFAULT_FORMATTER
    private var oneWord = false
    private var anchor: String? = null
    private var pending = ""

    fun reset() {
        style = null
        anchor = null
        pending = ""
        oneWord = false
    }

    private fun before(connection: InputConnection) =
        connection.getTextBeforeCursor(32, 0)?.toString()

    fun opening(connection: InputConnection?, trigger: String): Boolean {
        if (connection == null || !connection.getSelectedText(0).isNullOrEmpty()) return false
        val preceding = before(connection) ?: return false
        val next = connection.getTextAfterCursor(1, 0)?.firstOrNull()
        return (next == null || (!next.isLetterOrDigit() && next !in trigger)) &&
            InlineTriggerRules.boundarySuffix(preceding, trigger)
    }

    fun choose(connection: InputConnection?, trigger: String, selected: InlineFormatStyle, wordOnly: Boolean): Boolean {
        if (active) {
            style = selected
            return true
        }
        if (connection == null || !opening(connection, trigger)) return false
        if (!connection.deleteSurroundingText(trigger.length, 0)) return false
        val currentAnchor = before(connection) ?: return false
        delimiter = trigger
        oneWord = wordOnly
        anchor = currentAnchor
        pending = ""
        style = selected
        return true
    }

    private fun valid(connection: InputConnection): Boolean =
        active && anchor != null && before(connection) == anchor &&
            connection.getSelectedText(0).isNullOrEmpty()

    internal fun commit(connection: InputConnection, text: CharSequence?, newCursorPosition: Int): Boolean {
        val selected = style
        if (selected == null || text == null || newCursorPosition != 1 || !valid(connection)) {
            reset()
            return connection.commitText(text, newCursorPosition)
        }
        val value = text.toString()
        val combined = pending + value
        // A closing delimiter must come from new typing, not merely exist in the current field.
        if (combined == delimiter && (pending.isEmpty() || before(connection)?.endsWith(pending) == true)) {
            val removed = pending.isEmpty() || connection.deleteSurroundingText(pending.length, 0)
            reset()
            return if (removed) true else connection.commitText(value, newCursorPosition)
        }
        pending = if (combined.length < delimiter.length && delimiter.startsWith(combined)) combined
            else if (value.length < delimiter.length && delimiter.startsWith(value)) value
            else ""
        val boundary = if (oneWord) value.indexOfFirst { it.isWhitespace() } else -1
        val formatted = if (boundary < 0) selected.format(value)
            else selected.format(value.substring(0, boundary)) + value.substring(boundary)
        val result = connection.commitText(formatted, newCursorPosition)
        if (!result || boundary >= 0) reset() else {
            anchor = before(connection)
            if (anchor == null) reset()
        }
        return result
    }

    /** Wrap only active formatting. Navigation/composing/selection changes end the session. */
    fun wrap(target: InputConnection, allowed: () -> Boolean): InputConnection =
        object : InputConnectionWrapper(target, false) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                if (!allowed()) {
                    reset()
                    return target.commitText(text, newCursorPosition)
                }
                return commit(target, text, newCursorPosition)
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                if (!allowed() || !valid(target)) {
                    reset()
                    return target.deleteSurroundingText(beforeLength, afterLength)
                }
                // The mathematical Unicode alphabets use surrogate pairs.
                val pair = target.getTextBeforeCursor(2, 0)?.toString()
                val count = if (beforeLength == 1 && afterLength == 0 &&
                    pair != null && pair.length == 2 && Character.isSurrogatePair(pair[0], pair[1])) 2 else beforeLength
                val result = target.deleteSurroundingText(count, afterLength)
                pending = ""
                anchor = before(target)
                if (!result || anchor == null) reset()
                return result
            }

            override fun setSelection(start: Int, end: Int): Boolean {
                reset()
                return target.setSelection(start, end)
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                reset()
                return target.setComposingText(text, newCursorPosition)
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                // Keywi's usual backspace is ACTION_DOWN / KEYCODE_DEL rather than a text edit.
                // Delete one grapheme in the same way as its text-manipulation backspace.
                if (event.keyCode == KeyEvent.KEYCODE_DEL && event.hasNoModifiers() && allowed() && valid(target)) {
                    if (event.action == KeyEvent.ACTION_UP) return true
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        val preceding = target.getTextBeforeCursor(50, 0)?.toString()
                        if (preceding != null) {
                            if (preceding.isEmpty()) return true
                            val iterator = java.text.BreakIterator.getCharacterInstance()
                            iterator.setText(preceding)
                            val end = iterator.last()
                            val start = iterator.previous()
                            val count = if (start == java.text.BreakIterator.DONE) preceding.length else end - start
                            if (deleteSurroundingText(count, 0)) return true
                        }
                    }
                }
                reset()
                return target.sendKeyEvent(event)
            }

            override fun performEditorAction(editorAction: Int): Boolean {
                reset()
                return target.performEditorAction(editorAction)
            }
        }
}
