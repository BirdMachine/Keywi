package com.dessalines.thumbkey.ui.components.keyboard

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.dessalines.thumbkey.BuildConfig
import com.dessalines.thumbkey.R
import java.io.File
import java.io.InputStream

/** The original, locally rendered Keywi starter animation. No network or user files. */
internal object PrismTideBackdrop {
    private val uri = Uri.parse("android.resource://${BuildConfig.APPLICATION_ID}/raw/keywi_prism_tide")

    private val oilUri = Uri.parse("android.resource://${BuildConfig.APPLICATION_ID}/raw/keywi_obsidian_tide")

    private val graphiteUri = Uri.parse("android.resource://${BuildConfig.APPLICATION_ID}/raw/keywi_graphite_mist")

    private val lightGraphiteUri = Uri.parse("android.resource://${BuildConfig.APPLICATION_ID}/raw/keywi_graphite_mist_light")

    fun resourceId(value: Uri): Int? =
        when (value) {
            uri -> R.raw.keywi_prism_tide
            oilUri -> R.raw.keywi_obsidian_tide
            graphiteUri -> R.raw.keywi_graphite_mist
            lightGraphiteUri -> R.raw.keywi_graphite_mist_light
            else -> null
        }

    fun isPackagedUri(value: Uri): Boolean = resourceId(value) != null

    fun extension(value: Uri): String? = when (value) {
        uri, oilUri -> "gif"
        graphiteUri, lightGraphiteUri -> "png"
        else -> null
    }

    fun open(context: Context, value: Uri = uri): InputStream =
        context.resources.openRawResource(requireNotNull(resourceId(value)) { "Unsupported packaged theme asset" })

    fun graphite(light: Boolean = false): BackdropThemeState =
        BackdropThemeState(
            preset = BackdropPreset.CUSTOM,
            angleDegrees = 90f,
            stops = if (light) {
                listOf(KeyboardGradientStop(0f, Color(0xFFE1E5EB)), KeyboardGradientStop(1f, Color(0xFFDDE1E8)))
            } else {
                listOf(KeyboardGradientStop(0f, Color(0xFF30343D)), KeyboardGradientStop(1f, Color(0xFF343842)))
            },
            mode = BackdropMode.IMAGE,
            mediaUri = (if (light) lightGraphiteUri else graphiteUri).toString(),
        )

    fun oilGradient(): BackdropThemeState =
        BackdropThemeState(
            preset = BackdropPreset.CUSTOM,
            angleDegrees = 135f,
            stops = listOf(
                KeyboardGradientStop(0f, Color(0xFF16091D)),
                KeyboardGradientStop(1f / 3f, Color(0xFF2A2010)),
                KeyboardGradientStop(2f / 3f, Color(0xFF06242A)),
                KeyboardGradientStop(1f, Color(0xFF160E30)),
            ),
        )

    fun state(dark: Boolean = false): BackdropThemeState =
        (if (dark) oilGradient() else BackdropThemePreferences.stateForPreset(BackdropPreset.BIRDIE_RAINBOW)).copy(
            mode = BackdropMode.GIF,
            mediaUri = (if (dark) oilUri else uri).toString(),
        )

    @Suppress("DEPRECATION")
    private fun isFirstInstall(context: Context): Boolean =
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.firstInstallTime > 0 && info.firstInstallTime == info.lastUpdateTime
        }.getOrDefault(false)

    /**
     * Seed only untouched fresh installations, whichever backdrop is read first.
     * Initialize the toolbar independently before the legacy GIF-to-toolbar migration
     * can run. Existing installations, restored preferences and explicit selections
     * must not be overwritten by an app update.
     */
    @Synchronized
    fun initializeIfFresh(
        context: Context,
        firstInstall: Boolean? = null,
    ) {
        if (firstInstall == false) return
        if (context.getSharedPreferences("birdie_backdrop_theme", Context.MODE_PRIVATE).all.isNotEmpty()) return
        if (context.getSharedPreferences("birdie_toolbar_theme", Context.MODE_PRIVATE).all.isNotEmpty()) return
        if (context.getSharedPreferences("keywi_theme_engine", Context.MODE_PRIVATE).all.isNotEmpty()) return
        if (listOf("key_theme_preferences", "suggestion_lozenge_theme", "birdie_toolbar_border").any {
                context.getSharedPreferences(it, Context.MODE_PRIVATE).all.isNotEmpty()
            }) return
        if (File(context.filesDir, "themes").listFiles().orEmpty().isNotEmpty()) return
        if (!(firstInstall ?: isFirstInstall(context))) return

        ToolbarThemePreferences.save(context, BackdropThemePreferences.stateForPreset(BackdropPreset.BIRDIE_RAINBOW))
        BackdropThemePreferences.save(context, state())
        StarterThemePreferences.markPending(context)
    }
}
