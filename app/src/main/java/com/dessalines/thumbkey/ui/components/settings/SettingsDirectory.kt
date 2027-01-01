package com.dessalines.thumbkey.ui.components.settings

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.KeyboardAlt
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.dessalines.thumbkey.R
import com.dessalines.thumbkey.ui.components.settings.lookandfeel.KeyboardTuningPage

/** Stable navigation only: no preference keys, values or data formats are changed. */
enum class SettingsSection(
    val route: String,
    @StringRes val title: Int,
    @StringRes val summary: Int,
    val icon: ImageVector,
) {
    APPEARANCE("settingsSection/appearance", R.string.settings_section_appearance, R.string.settings_section_appearance_summary, Icons.Outlined.Palette),
    LAYOUT("settingsSection/layout", R.string.settings_section_layout, R.string.settings_section_layout_summary, Icons.Outlined.KeyboardAlt),
    TYPING("settingsSection/typing", R.string.settings_section_typing, R.string.settings_section_typing_summary, Icons.Outlined.Tune),
    SOUND("settingsSection/sound", R.string.settings_section_sound, R.string.settings_section_sound_summary, Icons.Outlined.MusicNote),
    TOOLS("settingsSection/tools", R.string.settings_section_tools, R.string.settings_section_tools_summary, Icons.Outlined.Build),
    APP("settingsSection/app", R.string.settings_section_app, R.string.settings_section_app_summary, Icons.Outlined.Settings),
}

data class SettingsDirectoryEntry(
    val id: String,
    val section: SettingsSection,
    @StringRes val title: Int,
    @StringRes val summary: Int,
    @StringRes val keywords: Int,
    val route: String? = null,
)

internal val settingsDirectory = listOf(
    SettingsDirectoryEntry("themes", SettingsSection.APPEARANCE, R.string.settings_entry_themes, R.string.settings_entry_themes_summary, R.string.settings_entry_themes_keywords, "advancedLookAndFeel"),
    SettingsDirectoryEntry("display", SettingsSection.APPEARANCE, R.string.settings_entry_display, R.string.settings_entry_display_summary, R.string.settings_entry_display_keywords, KeyboardTuningPage.DISPLAY.route),
    SettingsDirectoryEntry("background", SettingsSection.APPEARANCE, R.string.settings_entry_background, R.string.settings_entry_background_summary, R.string.settings_entry_background_keywords, "themeBackground"),
    SettingsDirectoryEntry("suggestion_style", SettingsSection.APPEARANCE, R.string.settings_entry_suggestion_style, R.string.settings_entry_suggestion_style_summary, R.string.settings_entry_suggestion_style_keywords, "themeSuggestions"),
    SettingsDirectoryEntry("key_style", SettingsSection.APPEARANCE, R.string.settings_entry_key_style, R.string.settings_entry_key_style_summary, R.string.settings_entry_key_style_keywords, "themeKeys"),
    SettingsDirectoryEntry("labels", SettingsSection.APPEARANCE, R.string.settings_entry_labels, R.string.settings_entry_labels_summary, R.string.settings_entry_labels_keywords, KeyboardTuningPage.LABELS.route),
    SettingsDirectoryEntry("fonts", SettingsSection.APPEARANCE, R.string.settings_entry_fonts, R.string.settings_entry_fonts_summary, R.string.settings_entry_fonts_keywords, "themeTypography"),
    SettingsDirectoryEntry("tap_effects", SettingsSection.APPEARANCE, R.string.settings_entry_tap_effects, R.string.settings_entry_tap_effects_summary, R.string.settings_entry_tap_effects_keywords, "themeTapEffects"),
    SettingsDirectoryEntry("geometry", SettingsSection.LAYOUT, R.string.settings_entry_geometry, R.string.settings_entry_geometry_summary, R.string.settings_entry_geometry_keywords, "gemCuts"),
    SettingsDirectoryEntry("layouts", SettingsSection.LAYOUT, R.string.settings_entry_layouts, R.string.settings_entry_layouts_summary, R.string.settings_entry_layouts_keywords),
    SettingsDirectoryEntry("tuning", SettingsSection.LAYOUT, R.string.settings_entry_tuning, R.string.settings_entry_tuning_summary, R.string.settings_entry_tuning_keywords, KeyboardTuningPage.SIZE.route),
    SettingsDirectoryEntry("keys", SettingsSection.LAYOUT, R.string.settings_entry_keys, R.string.settings_entry_keys_summary, R.string.settings_entry_keys_keywords, "advancedKeyWordSelection"),
    SettingsDirectoryEntry("boards", SettingsSection.LAYOUT, R.string.settings_entry_boards, R.string.settings_entry_boards_summary, R.string.settings_entry_boards_keywords, "advancedBoards"),
    SettingsDirectoryEntry("yaml", SettingsSection.LAYOUT, R.string.settings_entry_yaml, R.string.settings_entry_yaml_summary, R.string.settings_entry_yaml_keywords, "modifyKeys"),
    SettingsDirectoryEntry("gestures", SettingsSection.TYPING, R.string.settings_entry_gestures, R.string.settings_entry_gestures_summary, R.string.settings_entry_gestures_keywords, "behavior"),
    SettingsDirectoryEntry("motion", SettingsSection.TYPING, R.string.settings_entry_motion, R.string.settings_entry_motion_summary, R.string.settings_entry_motion_keywords, KeyboardTuningPage.MOTION.route),
    SettingsDirectoryEntry("context", SettingsSection.TYPING, R.string.settings_entry_context, R.string.settings_entry_context_summary, R.string.settings_entry_context_keywords, "contextEngine"),
    SettingsDirectoryEntry("dictionary", SettingsSection.TYPING, R.string.settings_entry_dictionary, R.string.settings_entry_dictionary_summary, R.string.settings_entry_dictionary_keywords, "advancedKeyWordSelection"),
    SettingsDirectoryEntry("clipboard", SettingsSection.TYPING, R.string.settings_entry_clipboard, R.string.settings_entry_clipboard_summary, R.string.settings_entry_clipboard_keywords, "clipboardSettings"),
    SettingsDirectoryEntry("hardware", SettingsSection.TYPING, R.string.settings_entry_hardware, R.string.settings_entry_hardware_summary, R.string.settings_entry_hardware_keywords, "otherSettings"),
    SettingsDirectoryEntry("feedback", SettingsSection.SOUND, R.string.settings_entry_feedback, R.string.settings_entry_feedback_summary, R.string.settings_entry_feedback_keywords),
    SettingsDirectoryEntry("sounds", SettingsSection.SOUND, R.string.settings_entry_sounds, R.string.settings_entry_sounds_summary, R.string.settings_entry_sounds_keywords, "keypressSounds"),
    SettingsDirectoryEntry("vibration", SettingsSection.SOUND, R.string.settings_entry_vibration, R.string.settings_entry_vibration_summary, R.string.settings_entry_vibration_keywords, KeyboardTuningPage.VIBRATION.route),
    SettingsDirectoryEntry("tools", SettingsSection.TOOLS, R.string.settings_entry_tools, R.string.settings_entry_tools_summary, R.string.settings_entry_tools_keywords, "advancedCharacters"),
    SettingsDirectoryEntry("tasker", SettingsSection.TOOLS, R.string.settings_entry_tasker, R.string.settings_entry_tasker_summary, R.string.settings_entry_tasker_keywords, "taskerThemeUpdates"),
    SettingsDirectoryEntry("key_tasks", SettingsSection.TOOLS, R.string.settings_entry_key_tasks, R.string.settings_entry_key_tasks_summary, R.string.settings_entry_key_tasks_keywords, "advancedKeyWordSelection"),
    SettingsDirectoryEntry("settings_appearance", SettingsSection.APP, R.string.settings_entry_settings_appearance, R.string.settings_entry_settings_appearance_summary, R.string.settings_entry_settings_appearance_keywords),
    SettingsDirectoryEntry("power", SettingsSection.APP, R.string.settings_entry_power, R.string.settings_entry_power_summary, R.string.settings_entry_power_keywords, "advancedPowerOptions"),
    SettingsDirectoryEntry("backup", SettingsSection.APP, R.string.settings_entry_backup, R.string.settings_entry_backup_summary, R.string.settings_entry_backup_keywords, "backupAndRestore"),
    SettingsDirectoryEntry("diagnostics", SettingsSection.APP, R.string.settings_entry_diagnostics, R.string.settings_entry_diagnostics_summary, R.string.settings_entry_diagnostics_keywords, "advancedDebug"),
    SettingsDirectoryEntry("first_flight", SettingsSection.APP, R.string.first_flight_title, R.string.first_flight_summary, R.string.first_flight_keywords, "firstFlight"),
    SettingsDirectoryEntry("guide", SettingsSection.APP, R.string.settings_entry_guide, R.string.settings_entry_guide_summary, R.string.settings_entry_guide_keywords),
    SettingsDirectoryEntry("about", SettingsSection.APP, R.string.settings_entry_about, R.string.settings_entry_about_summary, R.string.settings_entry_about_keywords, "about"),
    SettingsDirectoryEntry("setup", SettingsSection.APP, R.string.settings_entry_setup, R.string.settings_entry_setup_summary, R.string.settings_entry_setup_keywords, "setup"),
)

/** Match all words, independent of order/case; aliases retain familiar older names. */
internal fun matchesSettingsSearch(query: String, vararg fields: String): Boolean {
    val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return words.all { word -> fields.any { it.contains(word, ignoreCase = true) } }
}

/** Visual ownership only. Legacy/deep-link routes keep their existing destinations. */
internal fun settingsSectionForRoute(route: String?): SettingsSection? {
    if (route == null || route == "setup") return null
    return SettingsSection.entries.firstOrNull { it.route == route } ?: when (route) {
        "advancedLookAndFeelEditor" -> SettingsSection.APPEARANCE
        "typingOverlay", "keypressEffects" -> SettingsSection.APPEARANCE
        "advancedInput" -> SettingsSection.TYPING
        "lookAndFeel" -> SettingsSection.LAYOUT
        else -> settingsDirectory.firstOrNull { it.route == route }?.section
    }
}
