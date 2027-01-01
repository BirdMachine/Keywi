package com.dessalines.thumbkey.ui.components.settings

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dessalines.thumbkey.db.AppDB
import com.dessalines.thumbkey.db.AppSettingsRepository
import com.dessalines.thumbkey.db.AppSettingsViewModel
import com.dessalines.thumbkey.ui.components.settings.lookandfeel.KeyboardTuningPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w320dp-h640dp")
class SettingsDirectoryTest {
    private val compose = createComposeRule()
    private lateinit var database: AppDB
    private lateinit var nav: NavHostController
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    // Dispose Compose's LiveData observers before closing their database.
    @get:Rule val rules: TestRule = RuleChain.outerRule(object : ExternalResource() {
        override fun after() {
            if (::database.isInitialized) database.close()
        }
    }).around(compose)

    private fun showDirectory(enabled: Boolean = true, selected: Boolean = true) {
        database = Room.inMemoryDatabaseBuilder(context, AppDB::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { command -> command.run() }
            .build()
        val model = AppSettingsViewModel(AppSettingsRepository(database.appSettingsDao()))
        compose.setContent {
            nav = rememberNavController()
            MaterialTheme {
                NavHost(nav, startDestination = "settings") {
                    composable("settings") { SettingsScreen(nav, model, enabled, selected) }
                    SettingsSection.entries.forEach { section ->
                        composable(section.route) { SettingsScreen(nav, model, enabled, selected, section) }
                    }
                    settingsDirectory.mapNotNull { it.route }.distinct().forEach { route ->
                        composable(route) { Text("Destination: $route") }
                    }
                }
            }
        }
    }

    @Test fun sixSectionsNavigateAndReturnWithoutChangingPreferences() {
        val feedback = com.dessalines.thumbkey.effects.FeedbackPreferences.get(context)
        val appearance = SettingsAppearancePreferences.followsKeyboard(context)
        showDirectory()
        assertEquals(6, SettingsSection.entries.size)
        SettingsSection.entries.forEach { section ->
            compose.onNodeWithTag("settings-directory").performScrollToNode(hasText(context.getString(section.title)))
            compose.onNodeWithText(context.getString(section.title)).performClick()
            compose.runOnIdle { assertEquals(section.route, nav.currentDestination?.route) }
            compose.runOnIdle { nav.popBackStack() }
        }
        assertEquals(feedback, com.dessalines.thumbkey.effects.FeedbackPreferences.get(context))
        assertEquals(appearance, SettingsAppearancePreferences.followsKeyboard(context))
    }

    @Test fun searchFindsOldNamesAndRetainsQueryAfterReturningFromAResult() {
        showDirectory()
        compose.onNodeWithText("Search settings").performTextReplacement("  MATRIX  ")
        compose.onNodeWithText("Keys & groups").performScrollTo().performClick()
        compose.onNodeWithText("Destination: advancedKeyWordSelection").assertIsDisplayed()
        compose.runOnIdle { nav.popBackStack() }
        compose.onNodeWithText("  MATRIX  ").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Appearance").assertIsDisplayed()
        compose.onNodeWithText("No matching settings. Try another word.").assertDoesNotExist()
    }

    @Test fun searchInsideSectionFindsOtherSectionsAndHandlesEmptyResults() {
        showDirectory()
        compose.onNodeWithText("Typing").performScrollTo().performClick()
        compose.onNodeWithText("Search settings").performTextReplacement("battery")
        compose.onNodeWithText("Power options").performScrollTo().performClick()
        compose.onNodeWithText("Destination: advancedPowerOptions").assertIsDisplayed()
        compose.runOnIdle { nav.popBackStack() }
        compose.onNodeWithText("Search settings").performTextReplacement("nothing-matches-this")
        compose.onNodeWithText("No matching settings. Try another word.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Gestures & typing behavior").performScrollTo().assertIsDisplayed()
    }

    @Test fun setupRemainsAvailableWhenEnabledButNotSelected() {
        showDirectory(enabled = true, selected = false)
        compose.onNodeWithText("Keyboard setup").assertIsDisplayed().performClick()
        compose.onNodeWithText("Destination: setup").assertIsDisplayed()
    }

    @Test fun focusedTuningDestinationsHaveSingleOwner() {
        val owners = mapOf(
            KeyboardTuningPage.DISPLAY to SettingsSection.APPEARANCE,
            KeyboardTuningPage.LABELS to SettingsSection.APPEARANCE,
            KeyboardTuningPage.SIZE to SettingsSection.LAYOUT,
            KeyboardTuningPage.MOTION to SettingsSection.TYPING,
            KeyboardTuningPage.VIBRATION to SettingsSection.SOUND,
        )
        assertEquals(KeyboardTuningPage.entries.toSet(), owners.keys)
        owners.forEach { (page, section) ->
            assertEquals(section, settingsSectionForRoute(page.route))
            assertEquals(1, settingsDirectory.count { it.route == page.route })
        }
        assertEquals(SettingsSection.LAYOUT, settingsSectionForRoute("lookAndFeel"))
    }

    @Test fun searchFindsVibrationWithoutSendingUserToSizeControls() {
        showDirectory()
        compose.onNodeWithText("Search settings").performTextReplacement("haptics")
        compose.onNodeWithText("Vibration").performScrollTo().performClick()
        compose.onNodeWithText("Destination: tuningVibration").assertIsDisplayed()
        compose.runOnIdle { nav.popBackStack() }
        compose.onNodeWithText("haptics").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Search settings").performTextReplacement("key width")
        compose.onNodeWithText("Size & position").performScrollTo().performClick()
        compose.onNodeWithText("Destination: tuningSize").assertIsDisplayed()
    }

    @Test fun integratedReleaseControlsAreDiscoverableByFeatureName() {
        showDirectory()
        compose.onNodeWithText("Search settings").performTextReplacement("cloud nest")
        compose.onNodeWithText("Backup and restore").performScrollTo().performClick()
        compose.onNodeWithText("Destination: backupAndRestore").assertIsDisplayed()
        compose.runOnIdle { nav.popBackStack() }
        compose.onNodeWithText("Search settings").performTextReplacement("formatter trigger")
        compose.onNodeWithText("Field adaptation").performScrollTo().performClick()
        compose.onNodeWithText("Destination: contextEngine").assertIsDisplayed()
    }

    @Test fun searchMatchesWordsAcrossLabelsAndAliasesWithoutDependingOnOrder() {
        assertTrue(matchesSettingsSearch(" GIF  background ", "Keyboard background", "Images and GIFs"))
        assertTrue(matchesSettingsSearch("battery POWER", "Power options", "battery"))
        assertFalse(matchesSettingsSearch("GIF battery", "Keyboard background", "Images and GIFs"))
        assertFalse(matchesSettingsSearch("matrix", "Clipboard history"))
    }
}
