package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.utils.KeyAction
import com.dessalines.thumbkey.utils.KeyDisplay
import com.dessalines.thumbkey.utils.KeyboardLayout
import com.dessalines.thumbkey.utils.KeyboardPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MeLikeBoardPlacementTest {
    @get:Rule val compose = createComposeRule()

    private val messagease = KeyboardLayout.ENMessagEase.keyboardDefinition.modes.main
    private val rows = messagease.arr.map { row -> row.map { it.widthMultiplier.toFloat() } }

    @Test fun oversizedManualDualMatchesReportedOverlapAndFitsActualHalf() {
        // The reported screenshot is a 783px-wide IME; a 4-unit board requested
        // around 480px, so two previously overlapped by roughly 180px.
        val slotWidth = 391
        assertTrue(meLikeRowWidthPx(rows, 60, 2f) > slotWidth)
        val fitted = fitMeLikeDualBoard(slotWidth, 2f, rows, 60, false, 0, 1)
        assertEquals(48, fitted.keyWidthDp)
        assertEquals(0, fitted.positionPaddingDp)
        assertTrue(meLikeRowWidthPx(rows, fitted.keyWidthDp, 2f) <= slotWidth)

        // Small intentionally configured dual widths remain unchanged.
        assertEquals(30, fitMeLikeDualBoard(slotWidth, 2f, rows, 30, false, 0, 1).keyWidthDp)
    }

    @Test fun autoAndManualFitActualWeightedRowsAndSignedPadding() {
        val wide = listOf(listOf(1f, 1f, 1f, 1f), listOf(3f, 2f))
        for (padding in listOf(-20, 20)) {
            val fitted = fitMeLikeDualBoard(320, 2f, wide, 100, false, padding, 2)
            assertEquals(28, fitted.keyWidthDp)
            assertEquals(padding, fitted.positionPaddingDp)
            assertTrue(meLikeRowWidthPx(wide, fitted.keyWidthDp, 2f) + abs(padding) * 2 <= 320)
        }

        // Auto width uses available slot rather than a stale full-screen width.
        assertEquals(32, fitMeLikeDualBoard(320, 2f, wide, 10, true, 0, 1).keyWidthDp)

        val excessive = fitMeLikeDualBoard(160, 1f, wide, 60, false, -200, 2)
        assertTrue(excessive.keyWidthDp >= 5)
        assertTrue(meLikeRowWidthPx(wide, excessive.keyWidthDp, 1f) + abs(excessive.positionPaddingDp) <= 160)
    }

    @Test fun fitNeverOverlapsAcrossShippedLayoutsAndModeChanges() {
        for (layout in KeyboardLayout.entries) {
            val modes = layout.keyboardDefinition.modes
            for (board in listOfNotNull(modes.main, modes.shifted, modes.numeric, modes.ctrled, modes.alted)) {
                val widths = board.arr.map { row -> row.map { it.widthMultiplier.toFloat() } }
                for (density in listOf(1f, 2.625f, 3f)) {
                    val slotWidth = (190 * density).roundToInt()
                    for (auto in listOf(true, false)) {
                        val fit = fitMeLikeDualBoard(slotWidth, density, widths, 70, auto, 9, 2)
                        val occupied = meLikeRowWidthPx(widths, fit.keyWidthDp, density) +
                            (abs(fit.positionPaddingDp) * density).roundToInt()
                        assertTrue("${layout.name}: $occupied > $slotWidth", occupied <= slotWidth)
                    }
                }
            }
        }
    }

    @Test fun renderedDualSlotsHaveIndependentTouchBoundsThenSinglePositionRestoresWidth() {
        val position = mutableStateOf(KeyboardPosition.Dual)
        val hits = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(320.dp).testTag("me-geometry-fixture")) {
                    // Exercise the production placement composable with the actual
                    // English MessagEase row widths and simple test touch surfaces.
                    MeLikeBoardPlacement(
                        position = position.value,
                        requestedKeyWidthDp = 60,
                        autoSize = false,
                        positionPaddingDp = 0,
                        keyPaddingDp = 1,
                        rowWidthMultipliers = rows,
                    ) { board, width, padding ->
                        Column(
                            Modifier.padding(start = padding.coerceAtLeast(0).dp, end = (-padding).coerceAtLeast(0).dp)
                                .testTag("board-$board"),
                        ) {
                            messagease.arr.forEachIndexed { r, row ->
                                Row {
                                    row.forEachIndexed { c, key ->
                                        val tag = "key-$board-$r-$c"
                                        Box(
                                            Modifier.width(width.dp * key.widthMultiplier).height(44.dp)
                                                .padding(1.dp).background(Color(0xFF27303C))
                                                .border(1.dp, if (board == 0) Color.Cyan else Color.Yellow)
                                                .clickable { hits += tag }.testTag(tag),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            val label = when (val action = key.center.action) {
                                                is KeyAction.CommitText -> action.text.ifBlank { "Space" }
                                                else -> (key.center.display as? KeyDisplay.TextDisplay)?.text ?: "◇"
                                            }
                                            Text(label, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        val left = compose.onNodeWithTag("board-0").getUnclippedBoundsInRoot()
        val right = compose.onNodeWithTag("board-1").getUnclippedBoundsInRoot()
        assertTrue("Dual boards must not overlap", left.right <= right.left)
        assertEquals(left.right - left.left, right.right - right.left)
        val lastLeft = compose.onNodeWithTag("key-0-0-${messagease.arr.first().lastIndex}")
        val firstRight = compose.onNodeWithTag("key-1-0-0")
        lastLeft.assertIsDisplayed().performTouchInput { click() }
        firstRight.assertIsDisplayed().performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(listOf("key-0-0-${messagease.arr.first().lastIndex}", "key-1-0-0"), hits)
        }
        val leftSpace = compose.onNodeWithTag("key-0-${messagease.arr.lastIndex}-0").getUnclippedBoundsInRoot()
        val rightSpace = compose.onNodeWithTag("key-1-${messagease.arr.lastIndex}-0").getUnclippedBoundsInRoot()
        assertTrue("Dual spacebar bounds must stay separate", leftSpace.right <= rightSpace.left)

        val screenshot = File("build/outputs/tool-page-review/me-dual-geometry.png")
        screenshot.parentFile?.mkdirs()
        compose.onNodeWithTag("me-geometry-fixture").captureToImage().asAndroidBitmap().let { bitmap ->
            screenshot.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        compose.runOnIdle { position.value = KeyboardPosition.Center }
        compose.onNodeWithTag("board-1").assertDoesNotExist()
        val centered = compose.onNodeWithTag("board-0").getUnclippedBoundsInRoot()
        assertTrue("Saved manual width should return in single mode", centered.right - centered.left > left.right - left.left)
        compose.runOnIdle { position.value = KeyboardPosition.Right }
        val alignedRight = compose.onNodeWithTag("board-0").getUnclippedBoundsInRoot()
        val fixture = compose.onNodeWithTag("me-geometry-fixture").getUnclippedBoundsInRoot()
        assertEquals(centered.right - centered.left, alignedRight.right - alignedRight.left)
        assertEquals(fixture.right, alignedRight.right)
    }
}
