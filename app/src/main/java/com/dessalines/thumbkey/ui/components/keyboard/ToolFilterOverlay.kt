package com.dessalines.thumbkey.ui.components.keyboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * An opaque floating sheet in the caller's measured tool area. The clickable
 * scrim consumes editor-facing touches even in Clear mode. No Popup, Dialog,
 * extra Android window, background blur, or IME height changes.
 */
@Composable
internal fun ToolFilterOverlay(
    backdrop: ToolOverlayBackdrop,
    alignEnd: Boolean,
    title: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    fullPanel: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val keys = KeyThemePreferences.current
    val accent =
        if (!KeywiPowerPreferences.advancedThemingEnabled) scheme.primary else
            when (keys.borderStyle) {
                KeyBorderStyle.GRADIENT -> keys.borderGradient.stops.firstOrNull()?.color ?: scheme.primary
                KeyBorderStyle.SOLID -> keys.borderColor
                else -> scheme.primary
            }
    val scrim = when (backdrop) {
        ToolOverlayBackdrop.DIM -> Color.Black.copy(alpha = .55f)
        ToolOverlayBackdrop.THEME_TINT -> lerp(Color.Black, accent.copy(alpha = 1f), .55f).copy(alpha = .48f)
        ToolOverlayBackdrop.CLEAR -> Color.Transparent
    }
    BoxWithConstraints(modifier.clipToBounds()) {
        Box(
            Modifier.matchParentSize()
                .background(scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                    onClickLabel = dismissLabel,
                ).semantics { contentDescription = dismissLabel }
                .testTag("tool-filter-scrim"),
        )
        val margin = if (maxHeight < 80.dp || fullPanel) 2.dp else 5.dp
        val usable = (maxWidth - margin * 2).coerceAtLeast(0.dp)
        // Keep an exposed strip of grid on normal phones and room for longer
        // names in landscape. Very narrow/short hosts get a full-width sheet.
        val width = if (fullPanel || usable < 190.dp) usable else (usable * .82f).coerceAtMost(300.dp)
        val shape = RoundedCornerShape(12.dp)
        Surface(
            modifier =
                Modifier.align(if (alignEnd) Alignment.TopEnd else Alignment.TopStart)
                    .padding(margin)
                    .width(width)
                    .fillMaxHeight()
                    // Empty areas of the sheet never dispatch to the scrim or underlying grid.
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .semantics { paneTitle = title }
                    .testTag("tool-filter-sheet"),
            shape = shape,
            color = scheme.surfaceContainerHigh,
            border = BorderStroke(1.5.dp, lerp(scheme.outline, accent.copy(alpha = 1f), .55f)),
            shadowElevation = 5.dp,
            content = content,
        )
    }
}
