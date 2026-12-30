package com.dessalines.thumbkey.ui.components.tutorial

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeRight
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TutorialScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun bothLearningRoutesAndWorkshopCanBeChosenAndSkipped() {
        var exited = 0
        compose.setContent { MaterialTheme { TutorialScreen({ exited++ }, {}) } }
        compose.onNodeWithTag("tutorial-guide").performClick()
        compose.onNodeWithText("Field guide").assertExists()
        compose.onNodeWithTag("tutorial-choose").performClick()
        compose.onNodeWithTag("tutorial-game").performClick()
        compose.onNodeWithText("Flight School").assertExists()
        compose.onNodeWithTag("tutorial-choose").performClick()
        compose.onNodeWithTag("tutorial-wizard").performScrollTo().performClick()
        compose.onNodeWithText("Glider workshop").assertExists()
        compose.onNodeWithTag("tutorial-skip").performClick()
        compose.runOnIdle { assertEquals(1, exited) }
    }

    @Test
    fun flightSchoolAcceptsGestureThenEmojiAndCanReplay() {
        compose.setContent { MaterialTheme { TutorialScreen({}, {}, "flight") } }
        compose.onNodeWithTag("flight-tap-key").performScrollTo().performClick()
        compose.onNodeWithTag("flight-right-pad").performScrollTo().performTouchInput { swipeRight() }
        compose.onNodeWithTag("flight-open-deck").performScrollTo().performClick()
        compose.onNodeWithTag("flight-down-pad").performScrollTo().performTouchInput { swipeDown() }
        compose.onNodeWithTag("flight-demo-query").performScrollTo().performClick()
        compose.onNodeWithTag("flight-emoji-🐟").performScrollTo().performClick()
        compose.onNodeWithText("Flight cleared!  ✦").assertExists()
        compose.onNodeWithTag("flight-replay").performScrollTo().performClick()
        compose.onNodeWithTag("flight-tap-key").assertExists()
        compose.onNodeWithTag("flight-finish").assertDoesNotExist()
    }

    @Test
    fun wizardRoutesToRealSettingsWithoutChangingChoicesAutomatically() {
        var route = ""
        compose.setContent { MaterialTheme { TutorialScreen({}, { route = it }, "wizard") } }
        compose.onNodeWithTag("glider-setting-gemCuts").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("gemCuts", route) }
        compose.onNodeWithTag("glider-next").performScrollTo().performClick()
        compose.onNodeWithTag("glider-setting-advancedLookAndFeel").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("advancedLookAndFeel", route) }
        compose.onNodeWithTag("glider-previous").performScrollTo().performClick()
        compose.onNodeWithTag("glider-setting-gemCuts").assertExists()
    }
}
