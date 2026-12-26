package com.dessalines.thumbkey.ui.components.keyboard

import android.content.Context
import android.content.SharedPreferences
import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.dessalines.thumbkey.utils.KeyAction
import com.dessalines.thumbkey.utils.KeyC
import com.dessalines.thumbkey.utils.KeyDisplay
import com.dessalines.thumbkey.utils.SwipeDirection
import com.dessalines.thumbkey.utils.SwipeNWay

/** Display-only, independent of keyboard layout, theme, and legacy hide-letter/symbol options. */
object ControlLegendPreferences {
    private const val STORE = "keywi_control_legends"
    private const val ENABLED = "enabled"

    internal fun store(context: Context): SharedPreferences = context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
    fun enabled(context: Context): Boolean = store(context).getBoolean(ENABLED, false)
    fun setEnabled(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(ENABLED, enabled).apply()
    }
}

@Composable
internal fun rememberControlLegendsEnabled(): Boolean {
    val context = LocalContext.current
    val preferences = remember(context) { ControlLegendPreferences.store(context) }
    var enabled by remember(preferences) { mutableStateOf(ControlLegendPreferences.enabled(context)) }
    DisposableEffect(preferences) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            enabled = ControlLegendPreferences.enabled(context)
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        enabled = ControlLegendPreferences.enabled(context)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return enabled
}

internal data class ControlLegend(val label: String, val description: String = label)

private fun keyEventLegend(event: KeyEvent): ControlLegend? {
    val base = when (event.keyCode) {
        KeyEvent.KEYCODE_TAB -> ControlLegend("Tab")
        KeyEvent.KEYCODE_ESCAPE -> ControlLegend("Esc", "Escape")
        KeyEvent.KEYCODE_DPAD_LEFT -> ControlLegend("←", "Cursor left")
        KeyEvent.KEYCODE_DPAD_RIGHT -> ControlLegend("→", "Cursor right")
        KeyEvent.KEYCODE_DPAD_UP -> ControlLegend("↑", "Cursor up")
        KeyEvent.KEYCODE_DPAD_DOWN -> ControlLegend("↓", "Cursor down")
        KeyEvent.KEYCODE_DEL -> ControlLegend("⌫", "Backspace")
        KeyEvent.KEYCODE_FORWARD_DEL -> ControlLegend("Del", "Forward delete")
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> ControlLegend("↵", "Enter")
        KeyEvent.KEYCODE_MOVE_HOME -> ControlLegend("Home")
        KeyEvent.KEYCODE_MOVE_END -> ControlLegend("End")
        KeyEvent.KEYCODE_PAGE_UP -> ControlLegend("PgUp", "Page up")
        KeyEvent.KEYCODE_PAGE_DOWN -> ControlLegend("PgDn", "Page down")
        KeyEvent.KEYCODE_INSERT -> ControlLegend("Ins", "Insert")
        KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> ControlLegend("Ctrl", "Control")
        KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> ControlLegend("Alt")
        KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> ControlLegend("⇧", "Shift")
        KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT -> ControlLegend("Meta", "Meta")
        KeyEvent.KEYCODE_SPACE -> ControlLegend("Space")
        in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> ControlLegend("F" + (event.keyCode - KeyEvent.KEYCODE_F1 + 1))
        else -> return null
    }
    val modifiers = buildList {
        if (event.isCtrlPressed) add("Ctrl")
        if (event.isAltPressed) add("Alt")
        if (event.isShiftPressed) add("Shift")
        if (event.isMetaPressed) add("Meta")
    }
    return if (modifiers.isEmpty()) base else base.copy(description = (modifiers + base.description).joinToString("+"))
}

/** Only known actual actions qualify. A literal arrow or word 'Tab' is still ordinary text. */
internal fun controlLegend(action: KeyAction): ControlLegend? = when (action) {
    is KeyAction.SendEvent -> keyEventLegend(action.event)
    is KeyAction.CommitText -> when (action.text) {
        " " -> ControlLegend("Space")
        "\t" -> ControlLegend("Tab", "Insert tab character")
        "\n" -> ControlLegend("↵", "Insert newline")
        else -> null
    }
    is KeyAction.ToggleCtrlMode -> ControlLegend("Ctrl", if (action.enable) "Control mode on" else "Control mode off")
    is KeyAction.ToggleAltMode -> ControlLegend("Alt", if (action.enable) "Alt mode on" else "Alt mode off")
    is KeyAction.ToggleShiftMode -> ControlLegend("⇧", if (action.enable) "Shift mode on" else "Shift mode off")
    is KeyAction.ShiftAndCapsLock -> ControlLegend("⇧", "Shift and caps lock")
    is KeyAction.ToggleNumericMode -> ControlLegend(if (action.enable) "123" else "ABC", if (action.enable) "Numeric mode" else "Letter mode")
    is KeyAction.ToggleEmojiMode -> ControlLegend(if (action.enable) "☺" else "ABC", if (action.enable) "Emoji mode" else "Letter mode")
    is KeyAction.ToggleClipboardMode -> ControlLegend("Clip", if (action.enable) "Clipboard mode" else "Exit clipboard mode")
    is KeyAction.ToggleCurrentWordCapitalization -> ControlLegend("Aa", "Change word capitalization")
    KeyAction.ToggleCapsLock -> ControlLegend("⇪", "Caps lock")
    KeyAction.DeleteKeyAction, KeyAction.DeleteViaTextManipulation -> ControlLegend("⌫", "Backspace")
    KeyAction.DeleteCharacterAfterCursor -> ControlLegend("Del", "Delete character after cursor")
    KeyAction.DeleteWordBeforeCursor -> ControlLegend("⌫W", "Delete previous word")
    KeyAction.DeleteWordAfterCursor -> ControlLegend("W⌦", "Delete next word")
    KeyAction.PreviousWordBeforeCursor -> ControlLegend("←W", "Previous word")
    KeyAction.NextWordAfterCursor -> ControlLegend("W→", "Next word")
    KeyAction.CursorToLineStart -> ControlLegend("Home", "Start of line")
    KeyAction.CursorToLineEnd -> ControlLegend("End", "End of line")
    KeyAction.CursorToTextStart -> ControlLegend("Top", "Start of text")
    KeyAction.CursorToTextEnd -> ControlLegend("Last", "End of text")
    KeyAction.SelectLineWithCursor -> ControlLegend("Line", "Select current line")
    KeyAction.SelectAll -> ControlLegend("All", "Select all")
    KeyAction.Cut -> ControlLegend("Cut")
    KeyAction.Copy -> ControlLegend("Copy")
    KeyAction.Paste -> ControlLegend("Paste")
    KeyAction.Undo -> ControlLegend("Undo")
    KeyAction.Redo -> ControlLegend("Redo")
    KeyAction.IMECompleteAction -> ControlLegend("↵", "Enter or editor action")
    KeyAction.SwitchLanguage -> ControlLegend("Lang", "Switch language")
    KeyAction.SwitchIME -> ControlLegend("IME", "Switch keyboard")
    KeyAction.SwitchIMEVoice -> ControlLegend("Voice", "Switch to voice input")
    KeyAction.HideKeyboard -> ControlLegend("Hide", "Hide keyboard")
    KeyAction.GotoSettings -> ControlLegend("⚙", "Keywi settings")
    KeyAction.ToggleHideLetters -> ControlLegend("Aa", "Toggle letter visibility")
    KeyAction.CycleFeedbackMode -> ControlLegend("Fx", "Cycle feedback mode")
    KeyAction.CycleBoard -> ControlLegend("Board", "Cycle custom board")
    KeyAction.BoardHome -> ControlLegend("Home", "Home board")
    is KeyAction.MoveKeyboard -> ControlLegend("Pos", "Move keyboard")
    else -> null
}

/** Explicit blank custom displays remain blank; a missing display can receive an honest hint. */
internal fun controlLegendDisplay(key: KeyC, capsLock: Boolean, enabled: Boolean): KeyDisplay? {
    val display = if (capsLock) key.capsModeDisplay ?: key.display else key.display
    val legend = if (enabled) controlLegend(key.action) else null
    if (legend == null) return display
    if (display == null) return KeyDisplay.TextDisplay(legend.label)
    if (display is KeyDisplay.TextDisplay && key.action is KeyAction.CommitText &&
        display.text == key.action.text && key.action.text in listOf(" ", "\t", "\n")
    ) return KeyDisplay.TextDisplay(legend.label, display.fontFamily)
    // The legacy control-mode icons are ambiguous chevrons on a tiny key. They
    // are built-in icons, not custom text/Tasker overlays. Use readable labels.
    if (display is KeyDisplay.IconDisplay && (key.action is KeyAction.ToggleCtrlMode || key.action is KeyAction.ToggleAltMode)) {
        return KeyDisplay.TextDisplay(legend.label)
    }
    return display
}

/** HK already shows explicit control labels. Describe actual special cells without inventing a layer. */
internal fun hkControlLegend(label: String): ControlLegend? = when (label) {
    "⇧" -> ControlLegend(label, "Shift")
    "⌫" -> ControlLegend(label, "Backspace")
    "↵" -> ControlLegend(label, "Enter")
    "⌘" -> ControlLegend(label, "Desktop controls")
    "⚙" -> ControlLegend(label, "Keywi settings")
    "☺" -> ControlLegend(label, "Insert smiley")
    "?123" -> ControlLegend(label, "Symbols")
    "ABC" -> ControlLegend(label, "Letters")
    "↑" -> ControlLegend(label, "Cursor up")
    "↓" -> ControlLegend(label, "Cursor down")
    "←" -> ControlLegend(label, "Cursor left")
    "→" -> ControlLegend(label, "Cursor right")
    "Ctrl" -> ControlLegend(label, "Control")
    "Esc" -> ControlLegend(label, "Escape")
    "Del" -> ControlLegend(label, "Forward delete")
    "PgUp" -> ControlLegend(label, "Page up")
    "PgDn" -> ControlLegend(label, "Page down")
    "Ins" -> ControlLegend(label, "Insert")
    "Alt", "Tab", "Win", "Home", "End", "Space" -> ControlLegend(label)
    else -> if (label.startsWith("F") && label.drop(1).toIntOrNull() in 1..12) ControlLegend(label) else null
}

/** Mirror swipeDirection's allowed direction set when adding a new legend. */
internal fun controlLegendSwipeReachable(direction: SwipeDirection, swipeType: SwipeNWay, hasGhostKey: Boolean): Boolean {
    if (hasGhostKey) return true // Runtime resolves in eight-way mode with a ghost key.
    return when (swipeType) {
        SwipeNWay.EIGHT_WAY -> true
        SwipeNWay.FOUR_WAY_CROSS -> direction in listOf(SwipeDirection.LEFT, SwipeDirection.RIGHT, SwipeDirection.TOP, SwipeDirection.BOTTOM)
        SwipeNWay.FOUR_WAY_DIAGONAL -> direction in listOf(SwipeDirection.TOP_LEFT, SwipeDirection.TOP_RIGHT, SwipeDirection.BOTTOM_LEFT, SwipeDirection.BOTTOM_RIGHT)
        SwipeNWay.TWO_WAY_HORIZONTAL -> direction == SwipeDirection.LEFT || direction == SwipeDirection.RIGHT
        SwipeNWay.TWO_WAY_VERTICAL -> direction == SwipeDirection.TOP || direction == SwipeDirection.BOTTOM
    }
}
