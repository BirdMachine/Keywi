package com.dessalines.thumbkey.ui.components.tutorial

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w320dp-h640dp")
class FirstFlightScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun samplesAllowCapitalizationButCheckSpacingAndDeletion() {
        assertTrue(FirstFlightTask.LETTERS.matches("Kiwi"))
        assertFalse(FirstFlightTask.LETTERS.matches("kiwix"))
        assertTrue(FirstFlightTask.SPACE.matches("kiwi fly"))
        assertFalse(FirstFlightTask.SPACE.matches("kiwifly"))
        assertFalse(FirstFlightTask.DELETE.matches(FirstFlightTask.DELETE.seed))
        assertTrue(FirstFlightTask.DELETE.matches("kiwi"))
    }

    @Test fun exerciseCanBeSkippedAndExitRemainsAvailable() {
        var exits = 0
        compose.setContent { MaterialTheme { FirstFlightScreen { exits++ } } }
        repeat(3) {
            compose.onNodeWithTag("first-flight-skip").performScrollTo().performClick()
        }
        compose.onNodeWithText("Ready to explore").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("first-flight-replay").performScrollTo().performClick()
        compose.onNodeWithText("Exercise 1 of 3").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("first-flight-exit").performClick()
        compose.runOnIdle { assertEquals(1, exits) }
    }

    @Test fun matchingSampleEnablesNextAndResetRestoresOriginal() {
        compose.setContent { MaterialTheme { FirstFlightScreen {} } }
        compose.onNodeWithTag("first-flight-next").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("first-flight-field").performScrollTo().performTextReplacement("kiwi")
        compose.onNodeWithTag("first-flight-next").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("first-flight-reset").performScrollTo().performClick()
        compose.onNodeWithTag("first-flight-next").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("first-flight-field").performScrollTo().performTextReplacement("kiwi")
        compose.onNodeWithTag("first-flight-next").performScrollTo().performClick()
        compose.onNodeWithText("Exercise 2 of 3").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("first-flight-next").performScrollTo().assertIsNotEnabled()
    }
}
