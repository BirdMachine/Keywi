package com.dessalines.thumbkey.ui.components.keyboard

import org.json.JSONObject

/** Each group is atomic. Unchecked groups are absent, not values reset by serialization. */
enum class ThemePackageGroup(
    val title: String,
    val description: String,
    internal val fields: Set<String>,
) {
    KEYBOARD_BACKGROUND("Keyboard background", "Color, gradient, opacity and image/GIF", setOf("backdrop")),
    TOOLBAR("Toolbar", "Backdrop, image/GIF, border and keyboard gap", setOf("toolbar", "toolbarBorderWidth", "toolbarBorderColor", "toolbarKeyboardGap")),
    KEYS("Key design", "Surfaces, borders, shadows, individual overrides and groups", setOf("keys")),
    SUGGESTIONS("Suggestions", "Lozenge appearance and current-word colors", setOf("suggestionLozenges")),
    FONT("Keyboard font", "Custom font or explicit system default", setOf("font")),
    ACCENT_FEEDBACK("Key flash & trail", "Colors, duration and drag trails", setOf("accentFeedback")),
    SOUNDS("Sounds", "Pack, clip mappings, volume, generated scale and playback settings", setOf("soundPack")),
    GIF_EFFECTS("Keypress GIF effects", "Image/GIF assets, mappings, placement and animation settings", setOf("actionGifs")),
}

enum class ThemeImportMode { COMPLETE, OVER_CURRENT }

internal const val SELECTIVE_THEME_SCHEMA = 5

/** Explicit group presence is essential: default/false/empty/null remain real included values. */
internal fun selectedThemeGroups(json: JSONObject): Set<ThemePackageGroup>? {
    if (!json.has("includedGroups")) return null
    require(json.getInt("schemaVersion") == SELECTIVE_THEME_SCHEMA) { "Unsupported selective theme format" }
    val names = json.getJSONArray("includedGroups")
    require(names.length() in 1..ThemePackageGroup.entries.size) { "Select at least one theme group" }
    val groups = (0 until names.length()).map {
        val name = names.getString(it)
        ThemePackageGroup.entries.firstOrNull { group -> group.name == name }
            ?: error("Unknown theme group")
    }
    require(groups.distinct().size == groups.size) { "Duplicate theme groups" }
    val included = groups.flatMap { it.fields }.toSet()
    val allowed = included + setOf("schemaVersion", "id", "name", "includedGroups")
    require(json.keys().asSequence().all { it in allowed }) { "Theme contains fields outside its selected groups" }
    require(included.all { json.has(it) }) { "Selected theme group is incomplete" }
    included.forEach { field ->
        when (field) {
            "toolbarBorderWidth", "toolbarKeyboardGap" -> require(json.get(field) is Number) { "Invalid theme dimension" }
            "toolbarBorderColor" -> require(json.get(field) is String && json.getString(field).toULongOrNull() != null) { "Invalid toolbar color" }
            "font" -> require(json.isNull(field) || json.get(field) is JSONObject) { "Invalid theme font" }
            else -> require(json.get(field) is JSONObject) { "Invalid selected theme group" }
        }
    }
    return groups.toSet()
}

/** Overlay resolves groups as a new independent document, keeping the source unchanged. */
internal fun mergeThemeGroups(
    base: ThemeDocument,
    selected: ThemeDocument,
    groups: Set<ThemePackageGroup>,
): ThemeDocument =
    base.copy(
        schemaVersion = SELECTIVE_THEME_SCHEMA,
        name = selected.name,
        backdrop = if (ThemePackageGroup.KEYBOARD_BACKGROUND in groups) selected.backdrop else base.backdrop,
        toolbar = if (ThemePackageGroup.TOOLBAR in groups) selected.toolbar else base.toolbar,
        toolbarBorderWidth = if (ThemePackageGroup.TOOLBAR in groups) selected.toolbarBorderWidth else base.toolbarBorderWidth,
        toolbarBorderColor = if (ThemePackageGroup.TOOLBAR in groups) selected.toolbarBorderColor else base.toolbarBorderColor,
        toolbarKeyboardGap = if (ThemePackageGroup.TOOLBAR in groups) selected.toolbarKeyboardGap else base.toolbarKeyboardGap,
        keys = if (ThemePackageGroup.KEYS in groups) selected.keys else base.keys,
        suggestionLozenges = if (ThemePackageGroup.SUGGESTIONS in groups) selected.suggestionLozenges else base.suggestionLozenges,
        font = if (ThemePackageGroup.FONT in groups) selected.font else base.font,
        accentFeedback = if (ThemePackageGroup.ACCENT_FEEDBACK in groups) selected.accentFeedback else base.accentFeedback,
        soundPack = if (ThemePackageGroup.SOUNDS in groups) selected.soundPack else base.soundPack,
        actionGifs = if (ThemePackageGroup.GIF_EFFECTS in groups) selected.actionGifs else base.actionGifs,
    )
