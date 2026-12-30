package com.dessalines.thumbkey.ui.components.tutorial

/** Practice events are isolated from the real IME and its settings. */
internal enum class FlightStep {
    TAP,
    SWIPE,
    DECK,
    CYCLE,
    EMOJI,
    COMPLETE,
}

internal enum class FlightEvent {
    TAP,
    RIGHT,
    DOWN,
    OPEN_DECK,
    PICK_FISH,
}

internal fun FlightStep.advance(event: FlightEvent): FlightStep =
    when {
        this == FlightStep.TAP && event == FlightEvent.TAP -> FlightStep.SWIPE
        this == FlightStep.SWIPE && event == FlightEvent.RIGHT -> FlightStep.DECK
        this == FlightStep.DECK && event == FlightEvent.OPEN_DECK -> FlightStep.CYCLE
        this == FlightStep.CYCLE && event == FlightEvent.DOWN -> FlightStep.EMOJI
        this == FlightStep.EMOJI && event == FlightEvent.PICK_FISH -> FlightStep.COMPLETE
        else -> this
    }

/** Deliberately require a dominant axis. Short or diagonal movement isn't success. */
internal fun flightDirection(
    dx: Float,
    dy: Float,
    minimum: Float,
): FlightEvent? =
    when {
        dx >= minimum && dx > kotlin.math.abs(dy) * 1.3f -> FlightEvent.RIGHT
        dy >= minimum && dy > kotlin.math.abs(dx) * 1.3f -> FlightEvent.DOWN
        else -> null
    }
