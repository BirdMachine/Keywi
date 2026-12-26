package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.dessalines.thumbkey.keyboards.SPACEBAR_KEY_ITEM
import com.dessalines.thumbkey.utils.KeyAction
import com.dessalines.thumbkey.utils.KeyC
import com.dessalines.thumbkey.utils.KeyDisplay
import com.dessalines.thumbkey.utils.SwipeDirection
import com.dessalines.thumbkey.utils.SwipeNWay
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
class ControlLegendsTest {
    @get:Rule val compose = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    @After fun reset() {
        ControlLegendPreferences.setEnabled(context, false)
    }

    @Test fun optInPersistsAndDefaultsToLegacyRendering() {
        ControlLegendPreferences.store(context).edit().clear().commit()
        assertFalse(ControlLegendPreferences.enabled(context))
        ControlLegendPreferences.setEnabled(context, true)
        assertTrue(ControlLegendPreferences.enabled(context))
        ControlLegendPreferences.setEnabled(context, false)
        assertFalse(ControlLegendPreferences.enabled(context))
    }

    @Test fun derivesLabelsFromActualConfiguredActionsNotLiteralText() {
        assertEquals("Tab", controlLegend(KeyAction.SendEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_TAB)))?.label)
        assertEquals("Esc", controlLegend(KeyAction.SendEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE)))?.label)
        assertEquals("Ctrl", controlLegend(KeyAction.ToggleCtrlMode(true))?.label)
        assertEquals("Alt", controlLegend(KeyAction.ToggleAltMode(true))?.label)
        assertEquals("⇧", controlLegend(KeyAction.ToggleShiftMode(true))?.label)
        assertEquals("Insert tab character", controlLegend(KeyAction.CommitText("\t"))?.description)
        assertNull(controlLegend(KeyAction.CommitText("Tab")))
        assertNull(controlLegend(KeyAction.CommitText("←")))
        assertNull(controlLegend(KeyAction.Noop))
        val event = KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_TAB, 0, KeyEvent.META_CTRL_ON)
        assertEquals("Ctrl+Tab", controlLegend(KeyAction.SendEvent(event))?.description)
    }

    @Test fun realSpacebarSwipesBecomeVisibleWithoutChangingTheirActions() {
        val left = requireNotNull(SPACEBAR_KEY_ITEM.getSwipe(SwipeDirection.LEFT))
        val right = requireNotNull(SPACEBAR_KEY_ITEM.getSwipe(SwipeDirection.RIGHT))
        assertNull(controlLegendDisplay(left, false, false))
        assertEquals("←", (controlLegendDisplay(left, false, true) as KeyDisplay.TextDisplay).text)
        assertEquals("→", (controlLegendDisplay(right, false, true) as KeyDisplay.TextDisplay).text)
        assertEquals("Home", (controlLegendDisplay(requireNotNull(SPACEBAR_KEY_ITEM.top), false, true) as KeyDisplay.TextDisplay).text)
        assertEquals("End", (controlLegendDisplay(requireNotNull(SPACEBAR_KEY_ITEM.bottom), false, true) as KeyDisplay.TextDisplay).text)
        assertSame(left, SPACEBAR_KEY_ITEM.getSwipe(SwipeDirection.LEFT))
        assertEquals(KeyEvent.KEYCODE_DPAD_LEFT, (left.action as KeyAction.SendEvent).event.keyCode)
        assertNull(controlLegendDisplay(left, false, false))
    }

    @Test fun newControlHintsDoNotClaimUnreachableSwipeDirections() {
        assertFalse(controlLegendSwipeReachable(SwipeDirection.TOP_LEFT, SwipeNWay.FOUR_WAY_CROSS, false))
        assertTrue(controlLegendSwipeReachable(SwipeDirection.LEFT, SwipeNWay.TWO_WAY_HORIZONTAL, false))
        assertFalse(controlLegendSwipeReachable(SwipeDirection.TOP, SwipeNWay.TWO_WAY_HORIZONTAL, false))
        assertTrue(controlLegendSwipeReachable(SwipeDirection.TOP, SwipeNWay.TWO_WAY_HORIZONTAL, true))
    }

    @Test fun existingCustomDisplayAndExplicitBlankRemainUnchanged() {
        val custom = KeyDisplay.TextDisplay("⇥custom")
        val tab = KeyC(KeyAction.SendEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_TAB)), display = custom)
        assertSame(custom, controlLegendDisplay(tab, false, true))
        val blank = KeyDisplay.TextDisplay("")
        assertSame(blank, controlLegendDisplay(tab.copy(display = blank), false, true))
        val literal = KeyC("a")
        assertSame(literal.display, controlLegendDisplay(literal, false, true))
    }

    @Test fun realKeyTextShowsControlsWhenOrdinaryLettersAndSymbolsAreHiddenAndFitsSlot() {
        val enabled = mutableStateOf(false)
        val arrow = requireNotNull(SPACEBAR_KEY_ITEM.left)
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKeyGlyphColor provides Color.Green) {
                    Column {
                        Box(Modifier.size(60.dp).background(Color.Black).testTag("control-key")) {
                            GestureLabelSlot(Alignment.CenterStart) {
                                KeyText(arrow, 60.dp, true, true, false, enabled.value)
                            }
                            GestureLabelSlot(Alignment.CenterEnd) {
                                KeyText(KeyC("a"), 60.dp, true, true, false, enabled.value)
                            }
                        }
                        Box(Modifier.size(60.dp)) {
                            KeyText(KeyC(KeyAction.SendEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_TAB))), 60.dp, true, true, false, enabled.value)
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Cursor left").assertDoesNotExist()
        compose.onNodeWithText("Tab").assertDoesNotExist()
        compose.runOnIdle { enabled.value = true }
        compose.onNodeWithText("Cursor left").assertExists()
        compose.onNodeWithText("Tab").assertExists()
        compose.onNodeWithText("a").assertDoesNotExist()
        val image = compose.onNodeWithTag("control-key").captureToImage().asAndroidBitmap()
        var green = 0
        for (y in 0 until image.height) for (x in 0 until image.width) {
            if (android.graphics.Color.green(image.getPixel(x, y)) > 90) {
                green++
                assertTrue("Control legend must stay in its correct gesture column", x < image.width / 3)
            }
        }
        assertTrue("Arrow has visible themed pixels", green > 2)
    }

    @Test fun hkShowsOnlyControlsInTheActualCurrentLayer() {
        ControlLegendPreferences.setEnabled(context, true)
        compose.setContent {
            MaterialTheme { MachineCutSkeleton(modifier = Modifier.width(320.dp)) }
        }
        compose.onNodeWithText("Control").assertDoesNotExist()
        compose.onNodeWithText("Desktop controls").performClick()
        compose.onNodeWithText("Control").assertExists()
        compose.onNodeWithText("Tab").assertExists()
        compose.onNodeWithText("Cursor left").assertExists()
        compose.onNodeWithText("Escape").assertExists()
        compose.onNodeWithText("Letters").performClick()
        compose.onNodeWithText("Control").assertDoesNotExist()
    }
}
