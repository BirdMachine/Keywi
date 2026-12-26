package com.dessalines.thumbkey.ui.components.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import me.zhanghai.compose.preference.ProvidePreferenceTheme
import me.zhanghai.compose.preference.SwitchPreference

/** Settings chrome is independent of the active keyboard theme and power mode. */
object SettingsAppearancePreferences {
    private const val STORE = "keywi_settings_appearance"
    private const val FOLLOW_KEYBOARD = "follow_keyboard_theme"
    private const val SECTION_ACCENTS = "section_accents"

    internal fun store(context: Context): SharedPreferences = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)

    fun followsKeyboard(context: Context): Boolean = store(context).getBoolean(FOLLOW_KEYBOARD, true)

    fun sectionAccents(context: Context): Boolean = store(context).getBoolean(SECTION_ACCENTS, false)

    fun setSectionAccents(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(SECTION_ACCENTS, enabled).apply()
    }

    fun setFollowsKeyboard(
        context: Context,
        enabled: Boolean,
    ) {
        store(context).edit().putBoolean(FOLLOW_KEYBOARD, enabled).apply()
    }
}

@Composable
internal fun rememberSettingsFollowKeyboard(): Boolean {
    val context = LocalContext.current
    val preferences = remember(context) { SettingsAppearancePreferences.store(context) }
    var followsKeyboard by remember(preferences) {
        mutableStateOf(SettingsAppearancePreferences.followsKeyboard(context))
    }
    DisposableEffect(preferences) {
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
                followsKeyboard = SettingsAppearancePreferences.followsKeyboard(context)
            }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        // Also refresh after registration so a change during composition is not missed.
        followsKeyboard = SettingsAppearancePreferences.followsKeyboard(context)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return followsKeyboard
}

@Composable
internal fun rememberSettingsSectionAccents(): Boolean {
    val context = LocalContext.current
    val preferences = remember(context) { SettingsAppearancePreferences.store(context) }
    var enabled by remember(preferences) { mutableStateOf(SettingsAppearancePreferences.sectionAccents(context)) }
    DisposableEffect(preferences) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            enabled = SettingsAppearancePreferences.sectionAccents(context)
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        enabled = SettingsAppearancePreferences.sectionAccents(context)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return enabled
}

@Composable
fun SettingsAppearancePreference() {
    val context = LocalContext.current
    val followsKeyboard = rememberSettingsFollowKeyboard()
    val sectionAccents = rememberSettingsSectionAccents()
    ProvidePreferenceTheme {
        SwitchPreference(
            modifier = gemPreferenceModifier(),
            value = followsKeyboard,
            onValueChange = { SettingsAppearancePreferences.setFollowsKeyboard(context, it) },
            title = { Text("Follow keyboard theme in settings") },
            summary = {
                Text(
                    if (followsKeyboard) {
                        "Use your keyboard artwork and borders on settings pages. Settings animate only in Unbridled mode."
                    } else {
                        "Clean settings without theme artwork or effects. Your keyboard theme stays the same."
                    },
                )
            },
        )
        SwitchPreference(
            modifier = gemPreferenceModifier(),
            enabled = followsKeyboard,
            value = sectionAccents,
            onValueChange = { SettingsAppearancePreferences.setSectionAccents(context, it) },
            title = { Text("Section color accents") },
            summary = { Text("A subtle tint from your active multicolor keyboard palette. Off keeps the original settings look.") },
        )
    }
}
