package com.dessalines.thumbkey.ui.components.settings

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.MutableLiveData
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.dessalines.thumbkey.db.AppSettings
import com.dessalines.thumbkey.db.AppSettingsDao
import com.dessalines.thumbkey.db.AppSettingsRepository
import com.dessalines.thumbkey.db.AppSettingsViewModel
import com.dessalines.thumbkey.ui.components.keyboard.BackdropPreset
import com.dessalines.thumbkey.ui.components.keyboard.BackdropThemePreferences
import com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerMode
import com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerPreferences
import com.dessalines.thumbkey.ui.components.settings.modifykeys.AdvancedKeyWordSelectionScreen
import java.io.File
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w320dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GemStudioTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @After fun restore() {
        SettingsAppearancePreferences.setFollowsKeyboard(context, true)
        SettingsAppearancePreferences.setSectionAccents(context, false)
        KeywiPowerPreferences.save(context, KeywiPowerMode.CONSERVED)
    }

    @Test fun routeOwnershipPreservesAllNavigationAndOnlySetupIsExcluded() {
        SettingsSection.entries.forEach {
            assertEquals(it, settingsSectionForRoute(it.route))
            assertTrue(usesSettingsDrip(it.route))
        }
        settingsDirectory.mapNotNull { it.route }.filterNot { it == "setup" }.forEach {
            assertTrue("Missing settings artwork: $it", usesSettingsDrip(it))
        }
        assertEquals(SettingsSection.LAYOUT, settingsSectionForRoute("advancedKeyWordSelection"))
        assertEquals(SettingsSection.APPEARANCE, settingsSectionForRoute("typingOverlay"))
        assertFalse(usesSettingsDrip("setup"))
    }

    @Test fun optionalSectionColorChangesOnlyAccentSurfacesAndNeverInventsChroma() {
        val palette = listOf(Color.Cyan, Color.Magenta, Color.Green, Color.Yellow, Color.Blue, Color.Red)
        for (dark in listOf(true, false)) {
            val base = gemSettingsColors(dark)
            val monochrome = listOf(Color.Black, Color.Gray, Color.White)
            assertEquals(base, sectionSettingsColors(base, SettingsSection.LAYOUT, monochrome))
            assertEquals(base, sectionSettingsColors(base, SettingsSection.LAYOUT, listOf(Color.Red, Color(0xFF800000))))
            val derived = SettingsSection.entries.map { sectionSettingsColors(base, it, palette) }
            assertTrue(derived.distinct().size > 1)
            for (colors in derived) {
                assertEquals(base.background, colors.background)
                assertEquals(base.surface, colors.surface)
                assertEquals(base.text, colors.text)
                assertTrue(settingsContrastRatio(colors.text, colors.surfaceRaised) >= 4.5f)
                assertTrue(settingsContrastRatio(colors.accent, colors.surfaceRaised) >= 4.5f)
                assertTrue(settingsContrastRatio(colors.onAccent, colors.accent) >= 4.5f)
            }
        }
    }

    @Test fun actualMatrixRetainsFunctionAndTerminalInsetAtNarrowWidthInArtworkAndCleanModes() {
        SettingsAppearancePreferences.store(context).edit().clear().commit()
        assertFalse(SettingsAppearancePreferences.sectionAccents(context))
        BackdropThemePreferences.save(context, BackdropThemePreferences.stateForPreset(BackdropPreset.BIRDIE_RAINBOW))
        KeywiPowerPreferences.save(context, KeywiPowerMode.CONSERVED)
        val themeBefore = context.getSharedPreferences("birdie_backdrop_theme", 0).all.toMap()
        val keysBefore = context.getSharedPreferences("key_theme_preferences", 0).all.toMap()
        val settings = MutableLiveData<AppSettings>()
        val dao = Proxy.newProxyInstance(AppSettingsDao::class.java.classLoader, arrayOf(AppSettingsDao::class.java)) { _, method, _ ->
            check(method.name == "getSettings") { "Unexpected database mutation: ${method.name}" }
            settings
        } as AppSettingsDao
        val model = AppSettingsViewModel(AppSettingsRepository(dao))
        val dark = mutableStateOf(true)
        compose.setContent {
            MaterialTheme(colorScheme = if (dark.value) darkColorScheme() else lightColorScheme()) {
                GemSettingsTheme(true, dripEnabled = true, route = "advancedKeyWordSelection") {
                    AdvancedKeyWordSelectionScreen(rememberNavController(), model)
                }
            }
        }
        compose.onNodeWithText("KEYWI // MATRIX EDITOR").assertIsDisplayed()
        compose.onNodeWithText("Style keys & groups").performScrollTo().assertIsDisplayed()
        save("gem-studio-matrix-style-320dp.png")
        compose.onNodeWithText("Actions & values").performScrollTo().performClick()
        compose.onNodeWithTag("key-matrix:0:1").performScrollTo().performClick()
        save("gem-studio-matrix-actions-320dp.png")
        compose.onNodeWithText("Gesture Actions").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            SettingsAppearancePreferences.setSectionAccents(context, true)
            SettingsAppearancePreferences.setFollowsKeyboard(context, false)
            dark.value = false
        }
        compose.onNodeWithText("KEYWI // MATRIX EDITOR").performScrollTo().assertIsDisplayed()
        save("gem-studio-matrix-clean-light-320dp.png")
        compose.runOnIdle { KeywiPowerPreferences.save(context, KeywiPowerMode.DESPERATE) }
        compose.onNodeWithText("Actions & values").performScrollTo().assertIsDisplayed()
        save("gem-studio-matrix-desperate-320dp.png")
        assertEquals(themeBefore, context.getSharedPreferences("birdie_backdrop_theme", 0).all.toMap())
        assertEquals(keysBefore, context.getSharedPreferences("key_theme_preferences", 0).all.toMap())
    }

    private fun save(name: String) {
        val file = File("build/outputs/color-review", name)
        file.parentFile.mkdirs()
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
