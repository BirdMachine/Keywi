package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.dessalines.thumbkey.unicode.UnicodeCategories
import com.dessalines.thumbkey.unicode.UnicodeLibraryRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UnicodeAnimalsToolTest {
    @get:Rule val compose = createComposeRule()

    @After fun clearSearchCapture() {
        PaletteSearchCapture.release(clear = true)
    }

    @Test fun animalsPickerFiltersSearchAndInsertsAParrot() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        runBlocking { UnicodeLibraryRepository.load(context) }
        var inserted: String? = null
        compose.setContent {
            MaterialTheme {
                ToolPageTheme {
                    UnicodeLibraryTool(
                        onInsert = { inserted = it },
                        onBack = {},
                        modifier = Modifier.width(320.dp).height(420.dp),
                    )
                }
            }
        }
        compose.onNodeWithTag("unicode-category-toggle").performClick()
        compose.onNodeWithTag("unicode-category-picker")
            .performScrollToIndex(UnicodeCategories.groups.indexOfFirst { it.id == "animals" })
        compose.onNodeWithText("Animals (curated)").performClick()
        compose.onNodeWithText("Animals (curated) ▾").assertIsDisplayed()
        compose.onNodeWithText("Search names, aliases, blocks, or U+ codes…").performClick()
        compose.runOnIdle {
            assertTrue(PaletteSearchCapture.active)
            PaletteSearchCapture.consumeCommitText("parrot")
        }
        compose.mainClock.advanceTimeBy(200)
        compose.waitUntil(timeoutMillis = 15000) {
            compose.onAllNodesWithContentDescription("PARROT, U+1F99C").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("PARROT, U+1F99C").performClick()
        compose.runOnIdle { assertEquals("🦜", inserted) }
    }
}
