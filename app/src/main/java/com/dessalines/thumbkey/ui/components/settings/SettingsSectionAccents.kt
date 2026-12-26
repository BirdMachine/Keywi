package com.dessalines.thumbkey.ui.components.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.dessalines.thumbkey.ui.components.keyboard.BackdropMode
import com.dessalines.thumbkey.ui.components.keyboard.KeyBorderStyle
import kotlin.math.abs

internal fun sectionAccentCandidates(style: SettingsDripStyle): List<Color> =
    buildList {
        if (style.keys.borderStyle == KeyBorderStyle.GRADIENT) {
            addAll(style.keys.borderGradient.stops.sortedBy { it.position }.map { it.color })
        }
        if (style.backdrop.mode == BackdropMode.COLORFUL) {
            addAll(style.backdrop.stops.map { it.color })
        }
    }.filter { it.alpha >= .65f }.distinct()

/** Distinct hues, not merely changes in value/saturation; monochrome remains monochrome. */
private fun hue(color: Color): Float? {
    val high = maxOf(color.red, color.green, color.blue)
    val low = minOf(color.red, color.green, color.blue)
    val range = high - low
    if (range < .10f) return null
    val sector = when (high) {
        color.red -> (color.green - color.blue) / range
        color.green -> (color.blue - color.red) / range + 2f
        else -> (color.red - color.green) / range + 4f
    }
    return (sector * 60f + 360f) % 360f
}

internal fun sectionSettingsColors(
    base: AdvancedSettingsColors,
    section: SettingsSection,
    palette: List<Color>,
): AdvancedSettingsColors {
    val uniqueHues = mutableListOf<Pair<Float, Color>>()
    palette.forEach { color ->
        val h = hue(color) ?: return@forEach
        if (uniqueHues.none { (previous, _) ->
                val difference = abs(h - previous)
                minOf(difference, 360f - difference) < 24f
            }
        ) uniqueHues.add(h to color)
    }
    if (uniqueHues.size < 2) return base
    val chosen = uniqueHues[(section.ordinal * uniqueHues.size / SettingsSection.entries.size).coerceAtMost(uniqueHues.lastIndex)].second.copy(alpha = 1f)
    val tinted = lerp(base.surfaceRaised, chosen, .08f)
    val raised = tinted.takeIf { candidate ->
        val composites = listOf(Color.Black, Color.White, Color.Magenta, Color.Yellow).flatMap { artwork ->
            val surface = candidate.copy(alpha = .84f).compositeOver(artwork)
            listOf(surface, Color.White.copy(alpha = .04f).compositeOver(surface), Color.Black.copy(alpha = .04f).compositeOver(surface))
        } + candidate
        listOf(base.text, base.textMuted, base.accent).all { foreground ->
            composites.all { settingsContrastRatio(foreground, it) >= 4.5f }
        }
    } ?: base.surfaceRaised
    val outline = lerp(base.outline, chosen, .10f)
    val surfaces = listOf(
        base.background, base.surface, raised,
        Color.White.copy(alpha = .04f).compositeOver(raised.copy(alpha = .84f).compositeOver(Color.White)),
        Color.Black.copy(alpha = .04f).compositeOver(raised.copy(alpha = .84f).compositeOver(Color.Black)),
    )
    val accent = chosen.takeIf { color -> surfaces.all { settingsContrastRatio(color, it) >= 4.5f } } ?: base.accent
    // Never tint the base wallpaper or change text colors; optional accent and raised rim only.
    return base.copy(surfaceRaised = raised, outline = outline, accent = accent, onAccent = readableSettingsForeground(accent))
}
