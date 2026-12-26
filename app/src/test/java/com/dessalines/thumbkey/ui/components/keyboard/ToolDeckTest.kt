package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ToolDeckTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = RuntimeEnvironment.getApplication()

    @Before fun reset() {
        context.getSharedPreferences(ToolbarViewPreferences.PREFS, 0).edit().clear().commit()
    }

    @Config(qualifiers = "w800dp-h400dp-land")
    @Test fun deckTitleSharesToolTitleCapsuleWithoutEncroachingOnSwitcher() {
        var width by mutableStateOf(320)
        var picker by mutableStateOf(false)
        var dark by mutableStateOf(true)
        val pages = listOf(ToolbarPage.CHARACTERS, ToolbarPage.UNICODE, ToolbarPage.QUICK_SETTINGS)
        compose.setContent {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                Row(
                    Modifier.width(width.dp).height(42.dp)
                        .background(Brush.horizontalGradient(listOf(Color(0xFF7049F2), Color(0xFF51B3BE), Color(0xFFC29540), Color(0xFF81395D))))
                        .padding(start = 6.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("deck-title-host"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SuggestionToolbarContent(
                        page = ToolbarPage.UNICODE,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        pickerOpen = picker,
                        onReturnToKeyboard = {},
                    ) { Text("Suggestion") }
                    ToolbarCycler(
                        page = ToolbarPage.UNICODE,
                        enabled = true,
                        onToggle = {},
                        onPage = {},
                        availablePages = pages,
                        pickerOpen = picker,
                        onTogglePicker = { picker = !picker },
                    )
                }
            }
        }
        fun capture(name: String) {
            val file = File("build/outputs/tool-page-review/deck-title-$name.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use {
                compose.onNodeWithTag("deck-title-host").captureToImage().asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        val capsule = compose.onNodeWithTag("toolbar-title-capsule", useUnmergedTree = true)
        val originalTitle = capsule.fetchSemanticsNode().boundsInRoot
        capture("tool")
        compose.onNodeWithContentDescription("Unicode library, page 2 of 3").performTouchInput { click() }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        val deckTitle = compose.onNodeWithText("◇  Tool Deck")
        val close = compose.onNodeWithContentDescription("Close tool picker")
        deckTitle.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        assertEquals(originalTitle, capsule.fetchSemanticsNode().boundsInRoot)
        assertTrue(capsule.fetchSemanticsNode().boundsInRoot.right <= close.fetchSemanticsNode().boundsInRoot.left)
        capture("320-dark")
        compose.runOnIdle { width = 200; dark = false }
        assertTrue(capsule.fetchSemanticsNode().boundsInRoot.right <= close.fetchSemanticsNode().boundsInRoot.left)
        capture("compact-light")
        close.performTouchInput { click() }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.onNodeWithText("◇  Tool Deck").assertDoesNotExist()
        compose.onNodeWithText("‹  Unicode library").assertExists()
    }

    @Test fun styleAndLegacyTapPersistWithoutRemappingGestures() {
        assertEquals(ToolDeckStyle.FULL_DECK, ToolbarViewPreferences.pickerStyle(context))
        assertFalse(ToolbarViewPreferences.legacySingleTap(context))
        ToolDeckStyle.entries.forEach {
            ToolbarViewPreferences.setPickerStyle(context, it)
            assertEquals(it, ToolbarViewPreferences.pickerStyle(context))
        }
        ToolbarViewPreferences.setLegacySingleTap(context, true)
        assertTrue(ToolbarViewPreferences.legacySingleTap(context))
        assertEquals(ToolbarGestureAction.HOME, ToolbarViewPreferences.action(context, ToolbarGesture.DOUBLE_TAP))
        context.getSharedPreferences(ToolbarViewPreferences.PREFS, 0).edit().putString("picker_style", "unknown").commit()
        assertEquals(ToolDeckStyle.FULL_DECK, ToolbarViewPreferences.pickerStyle(context))
    }

    @Test fun orderAndVisibilityAreSharedAndPrivateFieldsOnlyOfferSafePages() {
        val config = ToolPageConfig(
            pages = listOf("KAOMOJI", "CHARACTERS", "SNIPPETS", "QUICK_SETTINGS", "FORMATTING"),
            hiddenPages = setOf("FORMATTING"),
        )
        val all = availableToolbarPages(config.visiblePages(), true)
        assertEquals(listOf(ToolbarPage.KAOMOJI, ToolbarPage.CHARACTERS, ToolbarPage.SNIPPETS, ToolbarPage.QUICK_SETTINGS, ToolbarPage.UNICODE), all)
        assertEquals(ToolbarPage.SNIPPETS, nextToolbarPage(all, ToolbarPage.CHARACTERS, 1))
        assertEquals(ToolbarPage.UNICODE, nextToolbarPage(all, ToolbarPage.QUICK_SETTINGS, 1))
        assertEquals(ToolbarPage.KAOMOJI, nextToolbarPage(all, ToolbarPage.UNICODE, 1))
        assertFalse(ToolbarPage.UNICODE in availableToolbarPages(config.copy(hiddenPages = config.hiddenPages + "UNICODE").visiblePages(), true))
        val restricted = availableToolbarPages(config.visiblePages(), false)
        assertEquals(listOf(ToolbarPage.CHARACTERS, ToolbarPage.QUICK_SETTINGS), restricted)
        assertEquals(ToolbarPage.QUICK_SETTINGS, nextToolbarPage(restricted, ToolbarPage.CHARACTERS, -1))
    }

    @Test fun responsiveGridUsesAvailablePanelWidthNotOrientation() {
        assertEquals(1, toolDeckColumns(ToolDeckStyle.FULL_DECK, 200f))
        assertEquals(2, toolDeckColumns(ToolDeckStyle.FULL_DECK, 320f))
        assertEquals(3, toolDeckColumns(ToolDeckStyle.FULL_DECK, 600f))
        assertEquals(5, toolDeckColumns(ToolDeckStyle.FULL_DECK, 820f))
        assertEquals(1, toolDeckColumns(ToolDeckStyle.ANCHORED_LIST, 820f))
        assertEquals(2, toolDeckColumns(ToolDeckStyle.FLOATING_GRID, 320f))
    }

    @Test fun allStylesFitMeasuredPanelAndSelectSamePage() {
        var chosen = ToolbarPage.FORMATTING
        var style by mutableStateOf(ToolDeckStyle.FULL_DECK)
        var open by mutableStateOf(false)
        var suggestions by mutableStateOf(true)
        var underlyingClicks = 0
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.width(320.dp).height(265.dp).testTag("panel-host")) {
                    Box(Modifier.matchParentSize().then(if (open) Modifier.clearAndSetSemantics {} else Modifier).clickable { underlyingClicks++ }) {
                        Text("Underlying keyboard")
                    }
                    if (open) ToolDeckOverlay(
                        style = style,
                        pages = listOf(ToolbarPage.CHARACTERS, ToolbarPage.FORMATTING, ToolbarPage.UNICODE, ToolbarPage.QUICK_SETTINGS),
                        selected = chosen,
                        suggestionsEnabled = suggestions,
                        onSuggestionsChanged = { suggestions = it },
                        onSelect = { chosen = it; open = false },
                        onDismiss = { open = false },
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
        }
        val original = compose.onNodeWithTag("panel-host").fetchSemanticsNode().boundsInRoot
        ToolDeckStyle.entries.forEach {
            compose.runOnIdle { style = it; open = true }
            val host = compose.onNodeWithTag("panel-host").fetchSemanticsNode().boundsInRoot
            val overlay = compose.onNodeWithTag("tool-deck-overlay").fetchSemanticsNode().boundsInRoot
            val panel = compose.onNodeWithTag("tool-deck-panel").fetchSemanticsNode().boundsInRoot
            assertEquals(original, host)
            assertEquals(host, overlay)
            assertTrue(panel.left >= host.left && panel.right <= host.right)
            assertTrue(panel.top >= host.top && panel.bottom <= host.bottom)
            compose.onNodeWithText("Kaomoji").assertDoesNotExist()
            val file = File("build/outputs/tool-page-review/tool-deck-${it.name.lowercase()}.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use { output ->
                compose.onNodeWithTag("panel-host").captureToImage().asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, output)
            }
            compose.onNodeWithText("Quick Settings").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(ToolbarPage.QUICK_SETTINGS, chosen)
                assertFalse(open)
                assertEquals(0, underlyingClicks)
            }
            compose.runOnIdle { open = true }
            compose.onNodeWithText("Unicode library").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(ToolbarPage.UNICODE, chosen)
                assertFalse(open)
                assertEquals(0, underlyingClicks)
            }
        }
        compose.runOnIdle { open = true }
        compose.onNodeWithContentDescription("Suggestions").performScrollTo().performClick()
        compose.runOnIdle { assertFalse(suggestions) }
        compose.onNodeWithContentDescription("Dismiss tool picker").performClick()
        compose.runOnIdle { assertFalse(open); assertEquals(0, underlyingClicks) }
    }

    @Config(qualifiers = "w800dp-h400dp-land")
    @Test fun switcherShowsAnHonestAffordanceAndSuggestionStateAcrossThemesAndPages() {
        var suggestions by mutableStateOf(true)
        var picker by mutableStateOf(false)
        var page by mutableStateOf(ToolbarPage.CHARACTERS)
        var dark by mutableStateOf(true)
        var width by mutableStateOf(200)
        val pages = listOf(ToolbarPage.CHARACTERS, ToolbarPage.UNICODE, ToolbarPage.QUICK_SETTINGS)
        ToolbarViewPreferences.setIconStyle(context, ToolbarIconStyle.LIGHT)
        compose.setContent {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                Row(Modifier.width(width.dp).height(34.dp).background(MaterialTheme.colorScheme.surface).testTag("switcher-host")) {
                    Box(Modifier.weight(1f)) { Text(page.title) }
                    ToolbarCycler(
                        page = page,
                        enabled = suggestions,
                        onToggle = { suggestions = !suggestions },
                        onPage = { page = it },
                        availablePages = pages,
                        pickerOpen = picker,
                        onTogglePicker = { picker = !picker },
                    )
                }
            }
        }
        assertEquals(1f, toolbarSuggestionOpacity(true), 0f)
        assertTrue(toolbarSuggestionOpacity(false) in 0.5f..0.9f)
        fun capture(name: String) {
            val file = File("build/outputs/tool-page-review/toolbar-switcher-$name.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use {
                compose.onNodeWithTag("switcher-host").captureToImage().asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        val initialBounds = compose.onNodeWithContentDescription("Character input, page 1 of 3").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithContentDescription("Character input, page 1 of 3")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Suggestions on"))
        compose.onNodeWithTag("toolbar-picker-cue", useUnmergedTree = true).assertExists()
        capture("compact-on")
        compose.runOnIdle { suggestions = false }
        compose.onNodeWithContentDescription("Character input, page 1 of 3")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Suggestions off"))
        capture("compact-off")
        compose.runOnIdle { page = ToolbarPage.UNICODE }
        compose.mainClock.advanceTimeBy(220)
        compose.onNodeWithContentDescription("Unicode library, page 2 of 3")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Suggestions off"))
        assertEquals(initialBounds, compose.onNodeWithContentDescription("Unicode library, page 2 of 3").fetchSemanticsNode().boundsInRoot)
        capture("unicode-off")
        compose.runOnIdle {
            dark = false
            width = 600
            suggestions = true
            ToolbarViewPreferences.setIconStyle(context, ToolbarIconStyle.DARK)
        }
        compose.onNodeWithContentDescription("Unicode library, page 2 of 3")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Suggestions on"))
        compose.onNodeWithTag("toolbar-picker-cue", useUnmergedTree = true).assertExists()
        capture("wide-light-on")
        compose.runOnIdle { suggestions = false }
        capture("wide-light-off")
        compose.onNodeWithContentDescription("Unicode library, page 2 of 3").performTouchInput { click() }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Close tool picker")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Suggestions off"))
        compose.onNodeWithTag("toolbar-picker-cue", useUnmergedTree = true).assertDoesNotExist()
        capture("open")
        compose.onNodeWithContentDescription("Close tool picker").performTouchInput { click() }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.runOnIdle { ToolbarViewPreferences.setLegacySingleTap(context, true) }
        compose.onNodeWithTag("toolbar-picker-cue", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Unicode library, page 2 of 3").performTouchInput { click() }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.runOnIdle { assertTrue(suggestions); assertFalse(picker) }
    }

    @Test fun diamondTapOpensDeckWhileDoubleTapAndSwipeStillNavigate() {
        var picker by mutableStateOf(false)
        var page by mutableStateOf(ToolbarPage.CHARACTERS)
        var toggles = 0
        val pages = listOf(ToolbarPage.CHARACTERS, ToolbarPage.QUICK_SETTINGS)
        compose.setContent {
            MaterialTheme {
                Column {
                    Box(Modifier.height(80.dp)) {
                        ToolbarCycler(
                            page = page,
                            enabled = true,
                            onToggle = { toggles++ },
                            onPage = { page = it; picker = false },
                            availablePages = pages,
                            pickerOpen = picker,
                            onTogglePicker = { picker = !picker },
                            onDismissPicker = { picker = false },
                        )
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Character input, page 1 of 2").performTouchInput { click() }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.runOnIdle { assertTrue(picker); assertEquals(0, toggles) }
        compose.onNodeWithContentDescription("Close tool picker").performTouchInput { swipeDown() }
        compose.runOnIdle { assertFalse(picker); assertEquals(ToolbarPage.QUICK_SETTINGS, page) }
        compose.onNodeWithContentDescription("Quick Settings, page 2 of 2").performTouchInput { doubleClick() }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(ToolbarPage.CHARACTERS, page)
            ToolbarViewPreferences.setLegacySingleTap(context, true)
        }
        compose.onNodeWithContentDescription("Character input, page 1 of 2").performTouchInput { click() }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, toggles); assertFalse(picker) }
    }
}
