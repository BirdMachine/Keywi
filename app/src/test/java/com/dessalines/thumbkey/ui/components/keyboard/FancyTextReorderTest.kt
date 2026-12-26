package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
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
@Config(sdk = [34], application = Application::class, qualifiers = "w320dp-h480dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FancyTextReorderTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = RuntimeEnvironment.getApplication()

    @Before fun reset() {
        context.getSharedPreferences(ToolPagePreferences.PREFS, 0).edit().clear().commit()
    }

    @Test fun onlyVisibleSlotsMoveAndOutOfBoundsMovesAreClamped() {
        val order = listOf("bold", "uppercase", "italic", "hidden", "fullwidth")
        val shown = setOf("bold", "italic", "fullwidth")
        assertEquals(
            listOf("italic", "uppercase", "fullwidth", "hidden", "bold"),
            moveVisibleFormattingStyle(order, shown, "bold", 5),
        )
        assertEquals(order, moveVisibleFormattingStyle(order, shown, "uppercase", 1))
        assertEquals(order, moveVisibleFormattingStyle(order, shown, "bold", -1))
    }

    @Test fun heldHeaderOpensDraftDragAndCancelNeverApplyEditorText() {
        val initial = ToolPageConfig(
            formats = listOf("bold", "uppercase", "italic", "monospace", "fullwidth"),
            hiddenFormats = setOf("monospace"),
        )
        ToolPagePreferences.save(context, initial)
        val base = ordered(initial.formats, FancyTextFormatter.styles.map { it.id })
        val applied = mutableListOf<String>()
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                ToolPageTheme {
                    Box(Modifier.width(320.dp).height(360.dp)) {
                        FancyTextWorkspace(onApply = { applied.add(it) })
                    }
                }
            }
        }

        compose.onNodeWithText("Typography").performClick()
        compose.onNodeWithText("↕ Reorder").performTouchInput { longClick() }
        compose.onNodeWithText("Done").assertIsDisplayed()
        compose.onNodeWithContentDescription("Drag 𝗕𝗼𝗹𝗱 to reorder").assertIsDisplayed()
        val file = File("build/outputs/tool-page-review/fancy-reorder-compact.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }

        // Physical drag: one row stride plus the drag slop.
        compose.onNodeWithContentDescription("Drag 𝗕𝗼𝗹𝗱 to reorder").performTouchInput {
            swipe(start = center, end = center + Offset(0f, height * 1.6f), durationMillis = 350)
        }
        compose.runOnIdle {
            assertTrue(applied.isEmpty())
            assertEquals(initial.formats, ToolPagePreferences.load(context).formats)
        }
        compose.onNodeWithText("Done").performClick()
        compose.runOnIdle {
            val saved = ToolPagePreferences.load(context)
            assertEquals(
                moveVisibleFormattingStyle(base, initial.visibleFormats().filter { it.category == FancyTextFormatter.Category.TYPE }.map { it.id }.toSet(), "bold", 1),
                saved.formats,
            )
            assertEquals(initial.hiddenFormats, saved.hiddenFormats)
            assertEquals(initial.formatCategories, saved.formatCategories)
            assertTrue(applied.isEmpty())
        }
        val committed = ToolPagePreferences.load(context).formats

        compose.onNodeWithText("↕ Reorder").performClick()
        compose.onNodeWithContentDescription("Move 𝘐𝘵𝘢𝘭𝘪𝘤 down").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {
            assertEquals(committed, ToolPagePreferences.load(context).formats)
            assertTrue(applied.isEmpty())
        }
        compose.onNodeWithText("𝘐𝘵𝘢𝘭𝘪𝘤").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("italic"), applied) }
    }
}
