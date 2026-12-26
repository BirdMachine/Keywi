package com.dessalines.thumbkey.ui.components.setup

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w720dp-h1000dp")
class StarterThemeGalleryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun browsingDoesNotApplyUntilConfirmationAndSkipKeepsLook() {
        val selections = mutableListOf<String?>()
        compose.setContent { MaterialTheme { StarterThemeGallery { selections.add(it) } } }
        compose.onNodeWithText("Pick a starting theme").assertIsDisplayed()
        compose.onNodeWithTag("starter-theme:builtin-graphite-mist-light").performClick()
        compose.runOnIdle { assertTrue(selections.isEmpty()) }
        compose.onNodeWithText("Use Graphite Mist Light").performClick()
        compose.runOnIdle { assertEquals(listOf("builtin-graphite-mist-light"), selections) }
        compose.onNodeWithText("Keep current look").performClick()
        compose.runOnIdle { assertEquals(listOf("builtin-graphite-mist-light", null), selections) }
    }
}
