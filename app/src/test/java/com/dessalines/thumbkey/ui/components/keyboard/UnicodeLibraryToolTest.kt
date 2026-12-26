package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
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
import androidx.compose.ui.test.performTouchInput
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
import java.io.File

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

    @Config(qualifiers = "w800dp-h400dp-land")
    @Test fun filterSheetsLayerOverTheGridAndRemainUsableInShortHosts() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val catalog = runBlocking { UnicodeLibraryRepository.load(context) }
        val previous = ToolPagePreferences.load(context)
        ToolPagePreferences.save(context, previous.copy(unicodeFilterBackdrop = ToolOverlayBackdrop.DIM))
        var width by mutableStateOf(320)
        var height by mutableStateOf(270)
        var inserted: String? = null
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                ToolPageTheme {
                    UnicodeLibraryTool(
                        onInsert = { inserted = it },
                        onBack = {},
                        modifier = Modifier.width(width.dp).height(height.dp).testTag("unicode-test-root"),
                    )
                }
            }
        }
        fun capture(name: String): Bitmap {
            val image = compose.onNodeWithTag("unicode-test-root").captureToImage().asAndroidBitmap()
            val file = File("build/outputs/tool-page-review/unicode-overlay-$name.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return image
        }
        try {
            compose.waitUntil(timeoutMillis = 15000) {
                compose.onAllNodesWithContentDescription("DOLLAR SIGN, U+0024").fetchSemanticsNodes().isNotEmpty()
            }
            val host = compose.onNodeWithTag("unicode-filter-host").fetchSemanticsNode().boundsInRoot
            val root = compose.onNodeWithTag("unicode-test-root").fetchSemanticsNode().boundsInRoot
            compose.onNodeWithTag("unicode-category-toggle").performClick()
            assertNoSecondaryWindow()
            assertEquals(host, compose.onNodeWithTag("unicode-filter-overlay").fetchSemanticsNode().boundsInRoot)
            val sheet = compose.onNodeWithTag("tool-filter-sheet").fetchSemanticsNode().boundsInRoot
            assertTrue(sheet.left >= host.left && sheet.right < host.right)
            assertTrue(sheet.top >= host.top && sheet.bottom <= host.bottom)
            compose.onNodeWithContentDescription("DOLLAR SIGN, U+0024").assertDoesNotExist()
            val samples = mutableMapOf<ToolOverlayBackdrop, Int>()
            ToolOverlayBackdrop.entries.forEach { mode ->
                compose.runOnIdle { ToolPagePreferences.save(context, previous.copy(unicodeFilterBackdrop = mode)) }
                val image = capture("compact-${mode.name.lowercase()}")
                samples[mode] = image.getPixel(
                    (host.right - root.left - 8).toInt().coerceIn(0, image.width - 1),
                    (host.center.y - root.top).toInt().coerceIn(0, image.height - 1),
                )
                compose.onNodeWithTag("unicode-category-picker").assertIsDisplayed()
                assertNoSecondaryWindow()
            }
            assertTrue("Clear and Dim must visibly differ", samples[ToolOverlayBackdrop.CLEAR] != samples[ToolOverlayBackdrop.DIM])
            // A physical tap on the exposed grid strip must dismiss the sheet,
            // never insert the covered character, even with no visible scrim.
            compose.onNodeWithTag("unicode-filter-overlay").performTouchInput {
                click(Offset(this.width - 5f, this.height / 2f))
            }
            compose.onNodeWithTag("unicode-category-picker").assertDoesNotExist()
            compose.runOnIdle { assertEquals(null, inserted) }

            compose.runOnIdle {
                width = 600
                height = 270
                ToolPagePreferences.save(context, previous.copy(unicodeFilterBackdrop = ToolOverlayBackdrop.DIM))
            }
            compose.onNodeWithTag("unicode-block-toggle").performClick()
            val wideHost = compose.onNodeWithTag("unicode-filter-host").fetchSemanticsNode().boundsInRoot
            val wideSheet = compose.onNodeWithTag("tool-filter-sheet").fetchSemanticsNode().boundsInRoot
            assertTrue(wideSheet.left > wideHost.left && wideSheet.right <= wideHost.right)
            capture("wide-block")
            compose.onNodeWithTag("unicode-block-picker").performScrollToIndex(catalog.blocks.indexOf("Basic Latin") + 1)
            compose.onNodeWithText("Basic Latin").performClick()
            compose.onNodeWithText("Basic Latin ▾").assertIsDisplayed()

            // A very short landscape page should use the entire measured page
            // rather than leave less than a single accessible option visible.
            compose.runOnIdle { height = 195 }
            compose.onNodeWithTag("unicode-category-toggle").performClick()
            compose.onNodeWithText("Close").assertIsDisplayed()
            compose.onNodeWithTag("unicode-category-picker").assertIsDisplayed()
            val shortSheet = compose.onNodeWithTag("tool-filter-sheet").fetchSemanticsNode().boundsInRoot
            assertTrue(shortSheet.height > 100f)
            capture("short-full-panel")
            assertNoSecondaryWindow()
            compose.onNodeWithText("Close").performClick()
            compose.onNodeWithText("Basic Latin ▾").assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(null, inserted)
                assertFalse(PaletteSearchCapture.active)
            }
        } finally {
            compose.runOnIdle { ToolPagePreferences.save(context, previous) }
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
