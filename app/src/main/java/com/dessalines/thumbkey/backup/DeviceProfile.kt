package com.dessalines.thumbkey.backup

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.dessalines.thumbkey.db.AppSettings
import com.dessalines.thumbkey.db.DEFAULT_KEY_HEIGHT
import com.dessalines.thumbkey.db.DEFAULT_KEY_PADDING
import com.dessalines.thumbkey.db.DEFAULT_KEY_WIDTH
import com.dessalines.thumbkey.db.DEFAULT_VIBRATE_ON_TAP
import com.dessalines.thumbkey.effects.ActionSoundPreferences
import com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerMode
import com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerPreferences
import java.util.UUID
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalConfiguration as ComposeConfiguration

internal const val DEVICE_STORE = "keywi_sync_device"

internal enum class DeviceSetting(
    val label: String,
    val sharedColumn: String?,
    val range: IntRange,
) {
    HEIGHT("Key height", "key_height_v18", 10..200),
    WIDTH("Key width", "key_width_v18", 10..200),
    SPACING("Key spacing", "key_padding", 0..10),
    VIBRATE("Vibrate on tap (0 or 1)", "vibrate_on_tap", 0..1),
    LANDSCAPE_HEIGHT("Landscape key height", "key_height_v18", 10..200),
    LANDSCAPE_WIDTH("Landscape key width", "key_width_v18", 10..200),
    AUDIO("Key sound volume (%)", null, 0..100),
    POWER("Power mode", null, KeywiPowerMode.entries.indices),
    ;

    fun shared(
        settings: AppSettings?,
        context: Context,
    ): Int =
        when (this) {
            HEIGHT, LANDSCAPE_HEIGHT -> settings?.keyHeight ?: DEFAULT_KEY_HEIGHT
            WIDTH, LANDSCAPE_WIDTH -> settings?.keyWidth ?: DEFAULT_KEY_WIDTH
            SPACING -> settings?.keyPadding ?: DEFAULT_KEY_PADDING
            VIBRATE -> settings?.vibrateOnTap ?: DEFAULT_VIBRATE_ON_TAP
            AUDIO -> (ActionSoundPreferences.get(context).volume * 100).roundToInt()
            POWER -> KeywiPowerPreferences.shared(context).ordinal
        }
}

internal data class DeviceOverrides(
    val values: Map<DeviceSetting, Int> = emptyMap(),
) {
    fun value(
        setting: DeviceSetting,
        shared: Int,
    ): Int = values[setting] ?: shared

    fun effective(
        settings: AppSettings,
        landscape: Boolean,
    ): AppSettings {
        val height = values[DeviceSetting.LANDSCAPE_HEIGHT].takeIf { landscape } ?: values[DeviceSetting.HEIGHT]
        val width = values[DeviceSetting.LANDSCAPE_WIDTH].takeIf { landscape } ?: values[DeviceSetting.WIDTH]
        return settings.copy(
            keyHeight = height ?: settings.keyHeight,
            nonSquareKeys = if (height != null) 1 else settings.nonSquareKeys,
            keyWidth = width ?: settings.keyWidth,
            autoSizeKeys = if (width != null) 0 else settings.autoSizeKeys,
            keyPadding = value(DeviceSetting.SPACING, settings.keyPadding),
            vibrateOnTap = value(DeviceSetting.VIBRATE, settings.vibrateOnTap),
        )
    }
}

internal class DeviceProfile(
    context: Context,
) {
    val preferences: SharedPreferences = context.getSharedPreferences(DEVICE_STORE, Context.MODE_PRIVATE)

    val id: String get() =
        synchronized(DeviceProfile::class.java) {
            preferences.getString("installation_id", null) ?: UUID.randomUUID().toString().also {
                preferences.edit().putString("installation_id", it).apply()
            }
        }

    var name: String
        get() = preferences.getString("device_name", "This device") ?: "This device"
        set(value) {
            preferences.edit().putString("device_name", value.trim().take(80).ifBlank { "This device" }).apply()
        }

    fun override(setting: DeviceSetting): Int? =
        if (preferences.contains(setting.name)) preferences.getInt(setting.name, -1).takeIf { it in setting.range } else null

    fun overrides(): DeviceOverrides =
        DeviceOverrides(
            DeviceSetting.entries.filter { preferences.contains(it.name) }.associateWith { preferences.getInt(it.name, 0) },
        )

    fun set(
        setting: DeviceSetting,
        value: Int?,
    ) {
        val edit = preferences.edit()
        if (value == null) {
            edit.remove(setting.name)
        } else {
            require(value in setting.range)
            edit.putInt(setting.name, value)
        }
        edit.apply()
    }

    fun reset() {
        val edit = preferences.edit()
        DeviceSetting.entries.forEach { edit.remove(it.name) }
        edit.apply()
    }
}

@Composable
internal fun effectiveDeviceSettings(shared: AppSettings?): AppSettings? {
    val context = LocalContext.current
    val profile = remember(context) { DeviceProfile(context) }
    var overrides by remember(profile) { mutableStateOf(profile.overrides()) }
    DisposableEffect(profile) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> overrides = profile.overrides() }
        profile.preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { profile.preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val landscape = ComposeConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    return shared?.let { overrides.effective(it, landscape) }
}
