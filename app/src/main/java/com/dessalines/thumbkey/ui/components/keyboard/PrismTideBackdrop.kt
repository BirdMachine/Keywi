package com.dessalines.thumbkey.ui.components.keyboard

import android.content.Context
import android.net.Uri
import com.dessalines.thumbkey.BuildConfig
import com.dessalines.thumbkey.R
import java.io.File
import java.io.InputStream

/** The original, locally rendered Keywi starter animation. No network or user files. */
internal object PrismTideBackdrop {
    private val uri = Uri.parse("android.resource://${BuildConfig.APPLICATION_ID}/raw/keywi_prism_tide")

    fun isPackagedUri(value: Uri): Boolean = value == uri

    fun open(context: Context): InputStream = context.resources.openRawResource(R.raw.keywi_prism_tide)

    fun state(): BackdropThemeState =
        BackdropThemePreferences.stateForPreset(BackdropPreset.BIRDIE_RAINBOW).copy(
            mode = BackdropMode.GIF,
            mediaUri = uri.toString(),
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
        if (File(context.filesDir, "themes").listFiles().orEmpty().isNotEmpty()) return
        if (!(firstInstall ?: isFirstInstall(context))) return

        ToolbarThemePreferences.save(context, BackdropThemePreferences.stateForPreset(BackdropPreset.BIRDIE_RAINBOW))
        BackdropThemePreferences.save(context, state())
    }
}
