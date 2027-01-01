package com.dessalines.thumbkey.backup

import android.app.Application
import android.content.Context
import com.dessalines.thumbkey.db.AppDB
import com.dessalines.thumbkey.ui.components.keyboard.ToolDeckStyle
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarViewPreferences
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LocalConfigurationTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val settings get() =
        AppDB.getDatabase(context).also {
            it.openHelper.writableDatabase.execSQL("INSERT OR IGNORE INTO AppSettings(id) VALUES (1)")
        }

    @Test
    fun archiveRestoresToolsButNotDeviceFieldsOrPrivateText() {
        val db = settings
        val local = LocalConfiguration(context)
        val categories = setOf(SyncCategory.TOOLS, SyncCategory.GENERAL)
        ToolbarViewPreferences.setPickerStyle(context, ToolDeckStyle.ANCHORED_LIST)
        ToolbarViewPreferences.setLegacySingleTap(context, true)
        context.getSharedPreferences("keywi_tool_pages", Context.MODE_PRIVATE).edit()
            .putString("config", """{"version":1,"pages":["INPUT"],"snippets":[{"id":"one","entries":[{"text":"private-sample"}]}]}""").commit()
        val before = local.capture(categories)
        val output = ByteArrayOutputStream()
        local.archive(output, before)
        val restored = BackupArchive.read(output.toByteArray().inputStream(), local::cache)
        assertFalse(restored.encode().decodeToString().contains("private-sample"))
        assertFalse(restored.records.keys.any { "key_height_v18" in it })
        ToolbarViewPreferences.setPickerStyle(context, ToolDeckStyle.FULL_DECK)
        ToolbarViewPreferences.setLegacySingleTap(context, false)
        db.openHelper.writableDatabase.execSQL("UPDATE AppSettings SET key_height_v18 = 88 WHERE id = 1")
        local.apply(restored, local.capture(categories))
        assertEquals(ToolDeckStyle.ANCHORED_LIST, ToolbarViewPreferences.pickerStyle(context))
        assertTrue(ToolbarViewPreferences.legacySingleTap(context))
        assertEquals(JsonPrimitive(88), local.capture(setOf(SyncCategory.DEVICE)).records.getValue("DEVICE/room/key_height_v18").value)
        assertTrue(local.capture(setOf(SyncCategory.PRIVATE)).encode().decodeToString().contains("private-sample"))
    }

    @Test
    fun inlineRailsCaptureOnlySafePreferencesAndRejectCollidingTriggers() {
        settings
        context.getSharedPreferences("emoji_shortcode_preferences", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", true).putString("trigger", "::").putString("typed", "not-a-setting").commit()
        context.getSharedPreferences("inline_formatter_preferences", Context.MODE_PRIVATE).edit()
            .putBoolean("one_word", true).putString("trigger", ";;").commit()
        val local = LocalConfiguration(context)
        val before = local.capture(setOf(SyncCategory.TOOLS))
        assertTrue(before.records.containsKey("TOOLS/prefs/emoji_shortcode_preferences/trigger"))
        assertFalse(before.encode().decodeToString().contains("not-a-setting"))
        local.validate(before)
        val invalid = before.copy(records = before.records + ("TOOLS/prefs/inline_formatter_preferences/trigger" to ConfigRecord(JsonPrimitive(":::"))))
        assertThrows(IllegalArgumentException::class.java) { local.validate(invalid) }
    }

    @Test
    fun fullSharedCaptureIsRepeatableAndRoundTripsThemePackage() {
        settings
        val local = LocalConfiguration(context)
        val categories = portableCategories(false, false)
        val first = local.capture(categories)
        assertEquals(first, local.capture(categories))
        local.validate(first)
        assertTrue(first.records.containsKey("THEMES/theme/custom"))
        val archive = ByteArrayOutputStream().also { local.archive(it, first) }.toByteArray()
        val restored = BackupArchive.read(archive.inputStream(), local::cache)
        assertEquals(first, restored)
    }

    @Test
    fun archiveCanOptInDeviceSettingsButCloudNeverDoes() {
        assertTrue(SyncCategory.DEVICE in portableCategories(false, true))
        assertFalse(SyncCategory.DEVICE in portableCategories(true, false))
        assertFalse(SyncCategory.PRIVATE in portableCategories(false, true))
    }
}
