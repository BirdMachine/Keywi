package com.dessalines.thumbkey.emoji

import android.content.Context
import com.dessalines.thumbkey.inlineformat.InlineFormatterPreferences
import com.dessalines.thumbkey.inlineformat.InlineTriggerRules

object EmojiShortcodePreferences {
    private const val PREFS = "emoji_shortcode_preferences"
    private const val ENABLED = "enabled"

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, false)

    fun trigger(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("trigger", InlineTriggerRules.DEFAULT_EMOJI) ?: InlineTriggerRules.DEFAULT_EMOJI

    fun setTrigger(context: Context, value: String): Boolean {
        if (!InlineTriggerRules.valid(value, InlineFormatterPreferences.trigger(context))) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("trigger", value).apply()
        return true
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ENABLED, enabled).apply()
    }
}
