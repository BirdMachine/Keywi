package com.dessalines.thumbkey.ui.components.keyboard

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GradientMasterOpacityTest {
    @Test
    fun stockGreyIsExactImmutableLibraryPreset() {
        val grey = GradientLibrary.builtIns.single { it.id == "builtin_birdie_key_gradient" }
        assertTrue(grey.builtIn)
        assertEquals(BIRDIE_KEY_GRADIENT, grey.toBackdrop())
    }

    @Test
    fun opacitySyncLeavesPositionsAngleAndRgbUntouched() {
        val original = KeyboardBackdrop(
            listOf(
                KeyboardGradientStop(0f, Color(0xFFAA2244)),
                KeyboardGradientStop(.37f, Color(0x806611BB)),
                KeyboardGradientStop(1f, Color(0x20223344)),
            ),
            137f,
        )
        assertTrue(original.hasMixedStopOpacity)
        val changed = original.withStopOpacity(.44f)
        assertFalse(changed.hasMixedStopOpacity)
        assertEquals(.44f, changed.meanStopOpacity, .005f)
        assertEquals(original.angleDegrees, changed.angleDegrees)
        assertEquals(original.stops.map { it.position }, changed.stops.map { it.position })
        assertEquals(original.stops.map { it.color.copy(alpha = 1f) }, changed.stops.map { it.color.copy(alpha = 1f) })
        assertTrue(original.hasMixedStopOpacity)
        assertEquals(0f, original.withStopOpacity(-1f).meanStopOpacity, .005f)
        assertEquals(1f, original.withStopOpacity(2f).meanStopOpacity, .005f)
    }
}
