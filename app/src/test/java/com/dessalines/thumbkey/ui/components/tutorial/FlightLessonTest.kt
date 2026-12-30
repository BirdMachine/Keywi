package com.dessalines.thumbkey.ui.components.tutorial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlightLessonTest {
    @Test
    fun stationSequenceNeedsCorrectActionsAndStopsAtCompletion() {
        var step = FlightStep.TAP
        assertEquals(step, step.advance(FlightEvent.DOWN))
        step = step.advance(FlightEvent.TAP)
        assertEquals(FlightStep.SWIPE, step)
        assertEquals(step, step.advance(FlightEvent.TAP))
        step = step.advance(FlightEvent.RIGHT)
        assertEquals(FlightStep.DECK, step)
        step = step.advance(FlightEvent.OPEN_DECK)
        assertEquals(FlightStep.CYCLE, step)
        assertEquals(step, step.advance(FlightEvent.RIGHT))
        step = step.advance(FlightEvent.DOWN)
        assertEquals(FlightStep.EMOJI, step)
        assertEquals(step, step.advance(FlightEvent.RIGHT))
        step = step.advance(FlightEvent.PICK_FISH)
        assertEquals(FlightStep.COMPLETE, step)
        assertEquals(step, step.advance(FlightEvent.TAP))
    }

    @Test
    fun directionThresholdAndDominantAxisRejectAccidents() {
        assertEquals(FlightEvent.RIGHT, flightDirection(40f, 10f, 22f))
        assertEquals(FlightEvent.DOWN, flightDirection(-10f, 40f, 22f))
        assertNull(flightDirection(10f, 8f, 22f))
        assertNull(flightDirection(35f, 31f, 22f))
        assertNull(flightDirection(-50f, 0f, 22f))
        assertNull(flightDirection(0f, -50f, 22f))
    }
}
