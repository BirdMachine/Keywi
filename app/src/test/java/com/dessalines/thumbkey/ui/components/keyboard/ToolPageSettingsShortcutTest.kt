package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ToolPageSettingsShortcutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun allActualToolPagesHaveDistinctRoutesWithOnlyFixedRouteInIntent() {
        val context = RuntimeEnvironment.getApplication()
        assertNull(ToolPageSettingsDestination.forPage(ToolbarPage.CHARACTERS))
        assertEquals(5, ToolPageSettingsDestination.entries.map { it.route }.distinct().size)
        assertEquals(
            mapOf(
                ToolbarPage.FORMATTING to "formatting",
                ToolbarPage.KAOMOJI to "kaomoji",
                ToolbarPage.UNICODE to "pages",
                ToolbarPage.QUICK_SETTINGS to "quick",
                ToolbarPage.SNIPPETS to "snippets",
            ),
            ToolPageSettingsDestination.entries.associate { it.page to it.section },
        )
        ToolPageSettingsDestination.entries.forEach { destination ->
            openKeywiSettings(context, destination.route)
            val intent = shadowOf(context).nextStartedActivity
            assertEquals(MainActivity::class.java.name, intent.component?.className)
            assertEquals(destination.route, intent.getStringExtra("startRoute"))
            assertEquals(setOf("startRoute"), intent.extras?.keySet())
        }
    }

    @Test fun compactSiblingTargetsAreIndependentAndRestrictedPagesCannotOpenSettings() {
        val page = mutableStateOf(ToolbarPage.FORMATTING)
        val picker = mutableStateOf(false)
        val allowed = mutableStateOf(true)
        val opened = mutableListOf<String>()
        var returns = 0
        compose.setContent {
            MaterialTheme {
                Row(Modifier.width(200.dp).height(42.dp)) {
                    SuggestionToolbarContent(
                        page.value,
                        modifier = Modifier.weight(1f),
                        onReturnToKeyboard = { returns++ },
                    ) { Text("Characters") }
                    ToolPageSettingsShortcut(page.value, picker.value, allowed.value, onOpen = { opened.add(it) })
                    Box(Modifier.width(54.dp)) { Text("Gem") }
                }
            }
        }
        compose.onNodeWithContentDescription("Formatting settings").assertIsDisplayed()
        val file = File("build/outputs/tool-page-review/formatting-toolbar-settings-shortcut.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        compose.onNodeWithContentDescription("Formatting settings").performClick()
        compose.runOnIdle { assertEquals(listOf(ToolPageSettingsDestination.FORMATTING.route), opened); assertEquals(0, returns) }
        compose.onNodeWithText("‹  Formatting").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, returns); picker.value = true }
        compose.onNodeWithContentDescription("Formatting settings").assertDoesNotExist()
        compose.runOnIdle { picker.value = false; allowed.value = false }
        compose.onNodeWithContentDescription("Formatting settings").assertDoesNotExist()
        compose.runOnIdle { page.value = ToolbarPage.QUICK_SETTINGS; allowed.value = true }
        compose.onNodeWithContentDescription("Customize Quick Settings").assertIsDisplayed().performClick()
        compose.runOnIdle { page.value = ToolbarPage.CHARACTERS }
        compose.onNodeWithContentDescription("Customize Quick Settings").assertDoesNotExist()
        compose.runOnIdle { assertEquals(ToolPageSettingsDestination.QUICK_SETTINGS.route, opened.last()) }
    }
}
