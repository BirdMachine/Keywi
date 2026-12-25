package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.dessalines.thumbkey.unicode.UnicodeLibraryRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class UnicodeLibraryToolTest {
    @get:Rule val compose = createComposeRule()

    @After fun clearSearchCapture() {
        PaletteSearchCapture.release(clear = true)
    }

    @Test fun invisibleCharacterRequiresConfirmationAndInsertionBypassesSearchCapture() {
        // Load the real asset before composing: this test exercises the UI/input boundary,
        // while catalog parsing/search has its own regression coverage.
        val context = ApplicationProvider.getApplicationContext<Application>()
        runBlocking { UnicodeLibraryRepository.load(context) }
        PaletteSearchCapture.release(clear = true)
        var inserted: String? = null
        var capturedDuringInsertion = true
        val visible = mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                if (visible.value) {
                    ToolPageTheme {
                        UnicodeLibraryTool(
                            onInsert = {
                                inserted = it
                                capturedDuringInsertion = PaletteSearchCapture.shouldCapture()
                            },
                            onBack = { visible.value = false },
                            modifier = Modifier.width(320.dp).height(420.dp),
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Search names, aliases, blocks, or U+ codes…").performClick()
        compose.runOnIdle {
            assertTrue(PaletteSearchCapture.active)
            PaletteSearchCapture.consumeCommitText("U+200D")
        }
        compose.mainClock.advanceTimeBy(200)
        compose.waitUntil(timeoutMillis = 15000) {
            compose.onAllNodesWithContentDescription("ZERO WIDTH JOINER, U+200D").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("ZERO WIDTH JOINER, U+200D").performClick()
        assertNoSecondaryWindow()
        compose.onNodeWithText("Insert character").assertIsDisplayed()
        compose.runOnIdle { assertEquals(null, inserted) }
        compose.onNodeWithText("Insert character").performClick()
        compose.runOnIdle {
            assertEquals("\u200D", inserted)
            assertFalse("Insertion must reach the host instead of changing search", capturedDuringInsertion)
            assertEquals("U+200D", PaletteSearchCapture.query)
        }
        compose.onNodeWithText("Keyboard").performClick()
        compose.runOnIdle {
            assertFalse(PaletteSearchCapture.active)
            assertEquals("", PaletteSearchCapture.query)
        }
    }

    private fun assertNoSecondaryWindow() {
        // Focusable popup/dialog roots may take the editor window's focus in an
        // IME. Even though this is a Robolectric Activity, assert no such roots
        // exist when exercising the same UnicodeLibraryTool composable.
        compose.onAllNodes(isPopup()).assertCountEquals(0)
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test fun categoryAndBlockFiltersStayInTheImeAndNeverInsertText() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val catalog = runBlocking { UnicodeLibraryRepository.load(context) }
        var inserted: String? = null
        var closed = false
        compose.setContent {
            MaterialTheme {
                ToolPageTheme {
                    UnicodeLibraryTool(
                        onInsert = { inserted = it },
                        onBack = { closed = true },
                        modifier = Modifier.width(320.dp).height(270.dp),
                    )
                }
            }
        }
        compose.waitUntil(timeoutMillis = 15000) {
            compose.onAllNodesWithContentDescription("DOLLAR SIGN, U+0024").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithTag("unicode-category-toggle").performClick()
        compose.onNodeWithTag("unicode-category-picker").assertIsDisplayed()
        assertNoSecondaryWindow()
        compose.onNodeWithTag("unicode-category-picker").performScrollToIndex(3)
        compose.onNodeWithText("Letters & scripts").performClick()
        compose.onNodeWithTag("unicode-category-picker").assertDoesNotExist()
        compose.onNodeWithText("Letters & scripts ▾").assertIsDisplayed()

        compose.onNodeWithTag("unicode-block-toggle").performClick()
        compose.onNodeWithTag("unicode-block-picker").assertIsDisplayed()
        assertNoSecondaryWindow()
        compose.onNodeWithTag("unicode-block-picker").performScrollToIndex(catalog.blocks.indexOf("Basic Latin") + 1)
        compose.onNodeWithText("Basic Latin").performClick()
        compose.onNodeWithTag("unicode-block-picker").assertDoesNotExist()
        compose.onNodeWithText("Basic Latin ▾").assertIsDisplayed()
        compose.waitUntil(timeoutMillis = 15000) {
            compose.onAllNodesWithContentDescription("LATIN CAPITAL LETTER A, U+0041").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("LATIN CAPITAL LETTER A, U+0041").assertIsDisplayed()

        // Reopening then toggling dismisses; neither dismiss nor switching
        // between category and block changes the saved filter or host editor.
        compose.onNodeWithTag("unicode-category-toggle").performClick()
        compose.onNodeWithTag("unicode-block-toggle").performClick()
        compose.onNodeWithTag("unicode-category-picker").assertDoesNotExist()
        compose.onNodeWithTag("unicode-block-picker").assertIsDisplayed()
        compose.onNodeWithTag("unicode-block-toggle").performClick()
        compose.onNodeWithTag("unicode-block-picker").assertDoesNotExist()
        compose.onNodeWithText("Basic Latin ▾").assertIsDisplayed()

        compose.onNodeWithText("Why boxes?").performClick()
        compose.onNodeWithTag("unicode-glyph-help").assertIsDisplayed()
        assertNoSecondaryWindow()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithTag("unicode-glyph-help").assertDoesNotExist()
        compose.runOnIdle {
            assertFalse(closed)
            assertEquals(null, inserted)
            assertFalse(PaletteSearchCapture.active)
            assertEquals("", PaletteSearchCapture.query)
        }
    }
}
