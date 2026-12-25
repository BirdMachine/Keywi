package com.dessalines.thumbkey.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomKeyCapsLegendTest {
    private val original = KeyC(
        action = KeyAction.CommitText("a"),
        display = KeyDisplay.TextDisplay("a"),
        capsModeDisplay = KeyDisplay.TextDisplay("A"),
    )

    @Test fun replacingTextClearsStaleCapsLegend() {
        val key = requireNotNull(modifyKeyC(original, KeyCSerializable(text = "x")))
        assertEquals("x", (key.action as KeyAction.CommitText).text)
        assertEquals("x", (key.display as KeyDisplay.TextDisplay).text)
        assertNull(key.capsModeDisplay)
    }

    @Test fun replacingDisplayOnlyClearsStaleCapsLegendAndKeepsAction() {
        val key = requireNotNull(modifyKeyC(original, KeyCSerializable(displayText = "custom")))
        assertEquals("a", (key.action as KeyAction.CommitText).text)
        assertEquals("custom", (key.display as KeyDisplay.TextDisplay).text)
        assertNull(key.capsModeDisplay)
    }

    @Test fun unrelatedChangesPreserveExistingCapsLegend() {
        val key = requireNotNull(modifyKeyC(original, KeyCSerializable(swipeReturnText = "!")))
        assertEquals("A", (key.capsModeDisplay as KeyDisplay.TextDisplay).text)
    }
}
