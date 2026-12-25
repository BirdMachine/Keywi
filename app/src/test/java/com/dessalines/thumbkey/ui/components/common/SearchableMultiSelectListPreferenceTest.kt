package com.dessalines.thumbkey.ui.components.common

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import me.zhanghai.compose.preference.ProvidePreferenceTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w320dp-h640dp")
class SearchableMultiSelectListPreferenceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun searchKeepsPinnedRowsUniqueAndAppliesOnlyOnConfirmation() {
        var saved = setOf("Keywi")
        compose.setContent {
            MaterialTheme {
                ProvidePreferenceTheme {
                    SearchableMultiSelectListPreference(
                        value = saved,
                        onValueChange = { saved = it },
                        values = listOf("English", "Keywi", "Spanish"),
                        title = { Text("Character layouts") },
                        searchPlaceholder = "Search layouts",
                        emptySearchText = "No matching layouts",
                    )
                }
            }
        }
        compose.onNodeWithText("Character layouts").performClick()
        compose.onAllNodesWithText("Keywi").assertCountEquals(1)
        compose.onNodeWithText("Search layouts").performTextReplacement("Spanish")
        compose.onNode(hasText("Spanish") and isToggleable()).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(setOf("Keywi"), saved) }
        compose.onNode(hasText("Spanish") and isToggleable()).assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onAllNodesWithText("Keywi").assertCountEquals(1)
        compose.onNodeWithText(android.R.string.ok.let { androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>().getString(it) }).performClick()
        compose.runOnIdle { assertEquals(setOf("Keywi", "Spanish"), saved) }
    }
}
