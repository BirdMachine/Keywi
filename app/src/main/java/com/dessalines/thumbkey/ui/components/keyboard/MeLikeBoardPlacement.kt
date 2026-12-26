package com.dessalines.thumbkey.ui.components.keyboard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.dessalines.thumbkey.utils.KeyboardPosition
import com.dessalines.thumbkey.utils.keyboardPositionToAlignment
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

internal data class MeLikeDualSizing(
    val keyWidthDp: Int,
    val positionPaddingDp: Int,
)

/** Measure the actual widest row (including wide keys), with Compose's per-key pixel rounding. */
internal fun meLikeRowWidthPx(rows: List<List<Float>>, keyWidthDp: Int, density: Float): Int =
    rows.maxOfOrNull { row -> row.sumOf { (keyWidthDp * it * density).roundToInt() } } ?: 0

/**
 * Dual is two complete, independently interactive boards. A saved manual width or position
 * offset can exceed half the IME window (especially after changing layout/orientation).
 * Fit each board to its *measured* half without modifying the user's stored settings.
 */
internal fun fitMeLikeDualBoard(
    slotWidthPx: Int,
    density: Float,
    rows: List<List<Float>>,
    requestedKeyWidthDp: Int,
    autoSize: Boolean,
    requestedPositionPaddingDp: Int,
    keyPaddingDp: Int,
): MeLikeDualSizing {
    val widthLimit = if (autoSize) Int.MAX_VALUE else requestedKeyWidthDp.coerceAtLeast(1)
    val widestRow = rows.maxOfOrNull { row -> row.sumOf { it.toDouble() } }?.coerceAtLeast(1.0) ?: 1.0
    val minimumUsefulWidth = (keyPaddingDp.coerceAtLeast(0) * 2 + 1).coerceAtMost(widthLimit)
    val minimumUsefulPixels = meLikeRowWidthPx(rows, minimumUsefulWidth, density)
    val maxPaddingDp = floor((slotWidthPx - minimumUsefulPixels).coerceAtLeast(0) / density).toInt()
    val padding = requestedPositionPaddingDp.coerceIn(-maxPaddingDp, maxPaddingDp)
    val availablePx = (slotWidthPx - (abs(padding) * density).roundToInt()).coerceAtLeast(0)
    // Width multipliers can be fractional; rounding each individual key may use a few
    // more pixels than rounding a whole row, so validate the actual measured sum.
    var width = floor(availablePx / density / widestRow).toInt().coerceIn(1, widthLimit)
    while (width > 1 && meLikeRowWidthPx(rows, width, density) > availablePx) width--
    return MeLikeDualSizing(width, padding)
}

/**
 * The actual ME-Like board placement. Single positions preserve existing sizing;
 * dual owns two separate measured slots so neither board can draw or accept hits
 * in the other's half. The caller provides the one common IME background/toolbar.
 */
@Composable
internal fun MeLikeBoardPlacement(
    position: KeyboardPosition,
    requestedKeyWidthDp: Int,
    autoSize: Boolean,
    positionPaddingDp: Int,
    keyPaddingDp: Int,
    rowWidthMultipliers: List<List<Float>>,
    modifier: Modifier = Modifier,
    boardContent: @Composable (boardIndex: Int, keyWidthDp: Int, effectivePaddingDp: Int) -> Unit,
) {
    if (position != KeyboardPosition.Dual) {
        Box(
            modifier.fillMaxWidth().testTag("me-single-board"),
            contentAlignment = keyboardPositionToAlignment(position),
        ) {
            boardContent(0, requestedKeyWidthDp, positionPaddingDp)
        }
        return
    }

    val density = LocalDensity.current.density
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Use the narrower of the two equal slots, including an odd leftover pixel.
        val slotWidthPx = constraints.maxWidth / 2
        val sizing = remember(slotWidthPx, density, rowWidthMultipliers, requestedKeyWidthDp, autoSize, positionPaddingDp, keyPaddingDp) {
            fitMeLikeDualBoard(slotWidthPx, density, rowWidthMultipliers, requestedKeyWidthDp, autoSize, positionPaddingDp, keyPaddingDp)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Box(
                Modifier.weight(1f).clipToBounds().testTag("me-dual-left-board"),
                contentAlignment = Alignment.BottomStart,
            ) {
                boardContent(0, sizing.keyWidthDp, sizing.positionPaddingDp)
            }
            Box(
                Modifier.weight(1f).clipToBounds().testTag("me-dual-right-board"),
                contentAlignment = Alignment.BottomEnd,
            ) {
                boardContent(1, sizing.keyWidthDp, sizing.positionPaddingDp)
            }
        }
    }
}
