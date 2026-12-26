package com.dessalines.thumbkey.updates

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionToolbarContent
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarPage
import com.dessalines.thumbkey.ui.components.settings.SettingsHomeHeader
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ReleaseLedHeaderTest {
    @get:Rule val compose = createComposeRule()

    @Test fun homeHeaderHonorsOptInAndUnknownPlayInstall() {
        val prefs = releaseLedPrefs(RuntimeEnvironment.getApplication())
        prefs.edit().clear().putString("source", "PLAY").commit()
        assertFalse(loadLedSettings(RuntimeEnvironment.getApplication()).enabled)
        compose.setContent {
            MaterialTheme { SettingsHomeHeader() }
        }
        compose.onNodeWithTag("release_led").assertDoesNotExist()
        compose.runOnIdle { prefs.edit().putBoolean("enabled", true).apply() }
        compose.onNodeWithTag("release_led").assertIsDisplayed().performClick()
        compose.runOnIdle { prefs.edit().putBoolean("enabled", false).apply() }
        compose.onNodeWithTag("release_led").assertDoesNotExist()
    }

    @Test fun keyboardReleaseLedAppearsOnlyInToolDeckTitle() {
        val prefs = releaseLedPrefs(RuntimeEnvironment.getApplication())
        prefs.edit().clear().putString("source", "PLAY").putBoolean("enabled", true).commit()
        val picker = mutableStateOf(false)
        val page = mutableStateOf(ToolbarPage.CHARACTERS)
        val allowed = mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(200.dp).height(34.dp)) {
                    SuggestionToolbarContent(
                        page = page.value,
                        pickerOpen = picker.value,
                        showReleaseLed = allowed.value,
                    ) { Text("Suggestions") }
                }
            }
        }
        compose.onNodeWithText("Suggestions").assertExists()
        compose.onNodeWithTag("release_led").assertDoesNotExist()
        compose.runOnIdle { page.value = ToolbarPage.UNICODE }
        compose.onNodeWithText("‹  Unicode library").assertExists()
        compose.onNodeWithTag("release_led").assertDoesNotExist()
        compose.runOnIdle { picker.value = true }
        val led = compose.onNodeWithTag("release_led").assertIsDisplayed()
        val capsule = compose.onNodeWithTag("toolbar-title-capsule", useUnmergedTree = true)
        val ledBounds = led.fetchSemanticsNode().boundsInRoot
        val capsuleBounds = capsule.fetchSemanticsNode().boundsInRoot
        assertTrue(ledBounds.left >= capsuleBounds.left && ledBounds.right <= capsuleBounds.right)
        led.performClick()
        compose.runOnIdle { allowed.value = false }
        compose.onNodeWithTag("release_led").assertDoesNotExist()
        compose.runOnIdle {
            allowed.value = true
            prefs.edit().putBoolean("enabled", false).apply()
        }
        compose.onNodeWithTag("release_led").assertDoesNotExist()
    }
}
