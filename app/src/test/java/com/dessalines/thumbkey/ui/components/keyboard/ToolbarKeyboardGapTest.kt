package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ToolbarKeyboardGapTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = RuntimeEnvironment.getApplication()

    @Before fun reset() {
        context
            .getSharedPreferences("birdie_toolbar_layout", 0)
            .edit()
            .clear()
            .commit()
    }

    private fun assertRenderedGap(expectedDp: Float) {
        compose.setContent {
            Column {
                Box(Modifier.width(240.dp).height(42.dp).testTag("toolbar"))
                ToolbarKeyboardGap(context)
                Box(Modifier.width(240.dp).height(120.dp).testTag("keys"))
            }
        }
        val toolbar = compose.onNodeWithTag("toolbar").fetchSemanticsNode().boundsInRoot
        val keys = compose.onNodeWithTag("keys").fetchSemanticsNode().boundsInRoot
        val expectedPixels = with(compose.density) { expectedDp.dp.roundToPx().toFloat() }
        assertEquals(expectedPixels, keys.top - toolbar.bottom, .5f)
    }

    @Test fun defaultHasNoExtraToolbarGap() {
        assertEquals(0f, ToolbarLayoutPreferences.loadKeyboardGap(context), 0f)
        assertRenderedGap(0f)
    }

    @Test fun savedCustomGapIsUsedExactly() {
        ToolbarLayoutPreferences.saveKeyboardGap(context, 12f)
        assertEquals(12f, ToolbarLayoutPreferences.loadKeyboardGap(context), 0f)
        assertRenderedGap(12f)
    }
}
