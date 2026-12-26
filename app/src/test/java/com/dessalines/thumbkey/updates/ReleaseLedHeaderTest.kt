package com.dessalines.thumbkey.updates

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.dessalines.thumbkey.ui.components.settings.SettingsHomeHeader
import org.junit.Assert.assertFalse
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
}
