package com.dessalines.thumbkey.ui.components.keyboard

import android.content.Context

/** The optional, once-only starter chooser belongs to fresh app setup, not theme upgrades. */
internal object StarterThemePreferences {
    private const val PREFS = "keywi_starter_theme"
    private const val PENDING = "pending"
    val ids = listOf("builtin-prism-tide", "builtin-obsidian-tide", "builtin-graphite-mist", "builtin-graphite-mist-light")

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun markPending(context: Context) {
        if (!prefs(context).contains(PENDING)) prefs(context).edit().putBoolean(PENDING, true).apply()
    }

    fun pending(context: Context): Boolean {
        PrismTideBackdrop.initializeIfFresh(context)
        return prefs(context).getBoolean(PENDING, false)
    }

    /** Null is the explicit Keep current look action; selecting is never a side effect of browsing. */
    @Synchronized
    fun finish(context: Context, themeId: String?) {
        if (!pending(context)) return
        if (themeId != null) {
            require(themeId in ids) { "Not a starter theme" }
            ThemeEngine.ensureMigrated(context)
            val theme = requireNotNull(ThemeEngine.loadTheme(context, themeId))
            ThemeEngine.apply(context, theme)
        }
        prefs(context).edit().putBoolean(PENDING, false).apply()
    }
}
