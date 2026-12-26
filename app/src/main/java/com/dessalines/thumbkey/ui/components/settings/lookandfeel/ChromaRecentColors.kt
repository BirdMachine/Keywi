package com.dessalines.thumbkey.ui.components.settings.lookandfeel

import android.content.Context

/** Local Chroma Desk usage history, deliberately independent of theme export/import. */
internal object ChromaRecentColors {
    const val PREFS = "keywi_chroma_desk"
    const val KEY = "recent"
    const val LIMIT = 12

    fun load(context: Context): List<Int> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "").orEmpty().split(',')
            .mapNotNull { value ->
                value.trim().toLongOrNull()
                    ?.takeIf { it in Int.MIN_VALUE.toLong()..0xFFFFFFFFL }
                    ?.toInt()
            }
            .distinct()
            .take(LIMIT)

    /** Only Apply calls this: preview, wheel, slider, text edits and Cancel never write. */
    fun record(context: Context, argb: Int): List<Int> {
        // Read the latest list, rather than replacing it with the opening snapshot.
        val updated = (listOf(argb) + load(context)).distinct().take(LIMIT)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, updated.joinToString(",")).apply()
        return updated
    }
}

internal fun argbHex(argb: Int): String = String.format(java.util.Locale.US, "#%08X", argb)
