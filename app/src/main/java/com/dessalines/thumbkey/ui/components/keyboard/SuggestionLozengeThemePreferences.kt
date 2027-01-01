package com.dessalines.thumbkey.ui.components.keyboard

import android.content.Context
import androidx.compose.ui.graphics.Color

enum class SuggestionLozengeSurfaceStyle {
    GRADIENT,
    SOLID,
    NONE,
}

enum class SuggestionLozengeBorderStyle {
    GRADIENT,
    SOLID,
    NONE,
}

data class SuggestionLozengeThemeState(
    val surfaceStyle: SuggestionLozengeSurfaceStyle = SuggestionLozengeSurfaceStyle.SOLID,
    val surfaceGradient: KeyboardBackdrop = BIRDIE_KEY_GRADIENT,
    val surfaceColor: Color = Color(0xB8343540),
    val borderStyle: SuggestionLozengeBorderStyle = SuggestionLozengeBorderStyle.SOLID,
    val borderGradient: KeyboardBackdrop = BIRDIE_GOLD_BORDER,
    val borderColor: Color = Color(0x70FFFFFF),
    val borderWidth: Float = 1f,
    val currentWordBackgroundColor: Color = Color(0xFF031005),
    // Null in older theme documents preserves the previous global highlight choice.
    val currentWordHighlightColor: Color? = null,
    val correctionTextColor: Color = Color(0xFFFFE7B2),
    val correctionBorderColor: Color = Color(0xFFE7B76D),
    val correctionFillColor: Color = Color(0xFF473427),
)

object SuggestionLozengeThemePreferences {
    private const val PREFS = "suggestion_lozenge_theme"

    fun load(context: Context): SuggestionLozengeThemeState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val defaults = SuggestionLozengeThemeState()
        return SuggestionLozengeThemeState(
            surfaceStyle =
                enumValue(
                    prefs.getString("surface_style", null),
                    SuggestionLozengeSurfaceStyle.SOLID,
                ),
            surfaceGradient = readGradient(prefs, "surface", BIRDIE_KEY_GRADIENT),
            surfaceColor = readColor(prefs, "surface_color", defaults.surfaceColor),
            borderStyle =
                enumValue(
                    prefs.getString("border_style", null),
                    SuggestionLozengeBorderStyle.SOLID,
                ),
            borderGradient = readGradient(prefs, "border", BIRDIE_GOLD_BORDER),
            borderColor = readColor(prefs, "border_color", defaults.borderColor),
            borderWidth = prefs.getFloat("border_width", 1f).coerceIn(0f, 6f),
            correctionTextColor = readColor(prefs, "correction_text", defaults.correctionTextColor),
            correctionBorderColor = readColor(prefs, "correction_border", defaults.correctionBorderColor),
            correctionFillColor = readColor(prefs, "correction_fill", defaults.correctionFillColor),
            currentWordBackgroundColor = readColor(prefs, "current_word_background", defaults.currentWordBackgroundColor),
            currentWordHighlightColor =
                readColor(
                    prefs,
                    "current_word_highlight",
                    AdvancedKeyWordPreferences.newWordHighlightColor(context),
                ),
        )
    }

    fun save(
        context: Context,
        state: SuggestionLozengeThemeState,
    ) {
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .apply {
                putString("surface_style", state.surfaceStyle.name)
                writeGradient(this, "surface", state.surfaceGradient)
                putLong("surface_color", state.surfaceColor.value.toLong())
                putString("border_style", state.borderStyle.name)
                writeGradient(this, "border", state.borderGradient)
                putLong("border_color", state.borderColor.value.toLong())
                putFloat("border_width", state.borderWidth.coerceIn(0f, 6f))
                putLong("correction_text", state.correctionTextColor.value.toLong())
                putLong("correction_border", state.correctionBorderColor.value.toLong())
                putLong("correction_fill", state.correctionFillColor.value.toLong())
                putLong("current_word_background", state.currentWordBackgroundColor.value.toLong())
                state.currentWordHighlightColor?.let { putLong("current_word_highlight", it.value.toLong()) }
            }.apply()
    }

    private fun readColor(
        prefs: android.content.SharedPreferences,
        key: String,
        fallback: Color,
    ): Color =
        runCatching {
            Color(prefs.getLong(key, fallback.value.toLong()).toULong())
        }.getOrDefault(fallback)

    private fun readGradient(
        prefs: android.content.SharedPreferences,
        prefix: String,
        fallback: KeyboardBackdrop,
    ): KeyboardBackdrop {
        val raw = prefs.getString("${prefix}_stops", null) ?: return fallback
        val stops =
            raw.split(";").mapNotNull { item ->
                val parts = item.split(":")
                if (parts.size != 2) {
                    null
                } else {
                    runCatching {
                        KeyboardGradientStop(parts[0].toFloat(), Color(parts[1].toULong()))
                    }.getOrNull()
                }
            }
        return if (stops.isEmpty()) {
            fallback
        } else {
            KeyboardBackdrop(stops, prefs.getFloat("${prefix}_angle", fallback.angleDegrees))
        }
    }

    private fun writeGradient(
        editor: android.content.SharedPreferences.Editor,
        prefix: String,
        gradient: KeyboardBackdrop,
    ) {
        editor.putFloat("${prefix}_angle", gradient.angleDegrees)
        editor.putString(
            "${prefix}_stops",
            gradient.stops.joinToString(";") { "${it.position}:${it.color.value}" },
        )
    }

    private inline fun <reified T : Enum<T>> enumValue(
        value: String?,
        fallback: T,
    ): T = runCatching { enumValueOf<T>(value ?: "") }.getOrDefault(fallback)
}
