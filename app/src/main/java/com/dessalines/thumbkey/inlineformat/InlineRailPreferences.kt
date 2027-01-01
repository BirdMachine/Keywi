package com.dessalines.thumbkey.inlineformat

import android.content.Context
import com.dessalines.thumbkey.emoji.EmojiShortcodePreferences

/** Trigger delimiters are deliberately punctuation-only and separate from the word query. */
object InlineTriggerRules {
    const val DEFAULT_EMOJI = "::"
    const val DEFAULT_FORMATTER = ";;"
    private const val ALLOWED = ":;*~/!?@#\$%^&+=|."

    fun valid(trigger: String, other: String): Boolean =
        trigger.length in 2..4 &&
            trigger.all { it in ALLOWED } &&
            !trigger.startsWith(other) && !other.startsWith(trigger)

    fun boundarySuffix(text: CharSequence, trigger: String): Boolean =
        text.endsWith(trigger) && (
            text.length == trigger.length ||
                text[text.length - trigger.length - 1].let { it.isWhitespace() || it in "([{" }
            )
}

object InlineFormatterPreferences {
    private const val NAME = "inline_formatter_preferences"
    private fun prefs(context: Context) = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)
    fun setEnabled(context: Context, value: Boolean) { prefs(context).edit().putBoolean("enabled", value).apply() }
    fun oneWord(context: Context) = prefs(context).getBoolean("one_word", false)
    fun setOneWord(context: Context, value: Boolean) { prefs(context).edit().putBoolean("one_word", value).apply() }
    fun trigger(context: Context): String =
        prefs(context).getString("trigger", InlineTriggerRules.DEFAULT_FORMATTER) ?: InlineTriggerRules.DEFAULT_FORMATTER

    fun setTrigger(context: Context, value: String): Boolean {
        if (!InlineTriggerRules.valid(value, EmojiShortcodePreferences.trigger(context))) return false
        prefs(context).edit().putString("trigger", value).apply()
        return true
    }
}
