package com.dessalines.thumbkey.backup

import android.app.Application
import android.content.Context
import com.dessalines.thumbkey.db.AppDB
import com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerMode
import com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerPreferences
import com.dessalines.thumbkey.ui.components.keyboard.ToolDeckStyle
import com.dessalines.thumbkey.ui.components.keyboard.ToolPageConfig
import com.dessalines.thumbkey.ui.components.keyboard.ToolPagePreferences
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarPage
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarViewPreferences
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    private val height = "GENERAL/room/key_height_v18"

    @Test
    fun sharedConfigurationAndTwoDeviceHeightsUseSeparateLayers() {
        val first = DeviceOverrides(mapOf(DeviceSetting.HEIGHT to 46))
        val second = DeviceOverrides(mapOf(DeviceSetting.HEIGHT to 78, DeviceSetting.LANDSCAPE_HEIGHT to 42))
        val before = requireNotNull(settings.appSettingsDao().getSettingsSync())
        val shared = before.copy(keyHeight = 64)
        assertEquals(46, first.effective(shared, landscape = false).keyHeight)
        assertEquals(78, second.effective(shared, landscape = false).keyHeight)
        assertEquals(42, second.effective(shared, landscape = true).keyHeight)
        assertEquals(64, shared.keyHeight)
        assertEquals(64, DeviceOverrides().effective(shared, landscape = false).keyHeight)
    }

    @Test
    fun manualBackupAndHistoricalRestorePreserveOverrides() {
        settings
        val local = LocalConfiguration(context)
        val categories = setOf(SyncCategory.GENERAL)
        val profile = DeviceProfile(context)
        profile.set(DeviceSetting.HEIGHT, 91)
        val original = local.capture(categories)
        val new = original.copy(records = original.records + (height to ConfigRecord(JsonPrimitive(98))))
        val buffer = ByteArrayOutputStream()
        local.archive(buffer, new)
        val imported = BackupArchive.read(buffer.toByteArray().inputStream(), local::cache)
        local.apply(imported, original)
        assertEquals(imported, local.capture(categories))
        assertEquals(91, profile.overrides().values[DeviceSetting.HEIGHT])
        val file = local.history().single()
        val historical = file.inputStream().use { BackupArchive.read(it, local::cache) }
        local.apply(historical, imported)
        assertEquals(original, local.capture(categories))
        assertEquals(91, profile.overrides().values[DeviceSetting.HEIGHT])
    }

    @Test
    fun promotingAnOverrideUpdatesSharedGeometryAndResetsOnlyThatOverride() =
        runBlocking {
            settings
            val coordinator = SyncCoordinator.get(context)
            coordinator.device.set(DeviceSetting.HEIGHT, 85)
            coordinator.device.set(DeviceSetting.WIDTH, 55)
            coordinator.promote(DeviceSetting.HEIGHT, 85)
            assertEquals(85, settings.appSettingsDao().getSettingsSync()?.keyHeight)
            assertEquals(1, settings.appSettingsDao().getSettingsSync()?.nonSquareKeys)
            assertNull(coordinator.device.overrides().values[DeviceSetting.HEIGHT])
            assertEquals(55, coordinator.device.overrides().values[DeviceSetting.WIDTH])
            coordinator.device.set(DeviceSetting.WIDTH, null)
            assertNull(coordinator.device.overrides().values[DeviceSetting.WIDTH])
        }

    @Test
    fun powerOverrideDoesNotChangeTheSharedSetting() {
        val profile = DeviceProfile(context)
        profile.set(DeviceSetting.POWER, KeywiPowerMode.DESPERATE.ordinal)
        KeywiPowerPreferences.save(context, KeywiPowerMode.UNBRIDLED)
        assertEquals(KeywiPowerMode.UNBRIDLED, KeywiPowerPreferences.shared(context))
        assertEquals(KeywiPowerMode.DESPERATE, KeywiPowerPreferences.load(context))
        profile.reset()
        assertEquals(KeywiPowerMode.UNBRIDLED, KeywiPowerPreferences.load(context))
    }

    @Test
    fun portableToolSettingsPreserveDeckContainerAndLegacyTap() {
        settings
        val local = LocalConfiguration(context)
        val categories = setOf(SyncCategory.TOOLS)
        ToolbarViewPreferences.setPickerStyle(context, ToolDeckStyle.ANCHORED_LIST)
        ToolbarViewPreferences.setLegacySingleTap(context, true)
        ToolPagePreferences.save(
            context,
            ToolPageConfig(
                pages = listOf("UNICODE", "CHARACTERS", "FORMATTING", "QUICK_SETTINGS", "KAOMOJI", "SNIPPETS"),
                hiddenPages = setOf("SNIPPETS", "KAOMOJI"),
            ),
        )
        val saved = local.capture(categories)
        assertEquals(JsonPrimitive("ANCHORED_LIST"), saved.records["TOOLS/prefs/toolbar_views/picker_style"]?.value)
        assertEquals(JsonPrimitive(true), saved.records["TOOLS/prefs/toolbar_views/legacy_single_tap"]?.value)
        val buffer = ByteArrayOutputStream()
        local.archive(buffer, saved)
        val restored = BackupArchive.read(buffer.toByteArray().inputStream(), local::cache)
        ToolbarViewPreferences.setPickerStyle(context, ToolDeckStyle.FULL_DECK)
        ToolbarViewPreferences.setLegacySingleTap(context, false)
        ToolPagePreferences.save(context, ToolPageConfig())
        local.apply(restored, local.capture(categories))
        assertEquals(ToolDeckStyle.ANCHORED_LIST, ToolbarViewPreferences.pickerStyle(context))
        assertTrue(ToolbarViewPreferences.legacySingleTap(context))
        assertEquals(
            listOf(ToolbarPage.UNICODE, ToolbarPage.CHARACTERS, ToolbarPage.FORMATTING, ToolbarPage.QUICK_SETTINGS),
            ToolPagePreferences.load(context).visiblePages(),
        )
    }

    @Test
    fun ordinaryToolBackupsExcludeSnippetsAndKaomojiRecents() {
        settings
        context
            .getSharedPreferences("keywi_tool_pages", Context.MODE_PRIVATE)
            .edit()
            .putString(
                "config",
                """{"version":1,"pages":["INPUT"],"snippets":[{"id":"one","entries":[{"text":"private-sample"}]}]}""",
            ).commit()
        context
            .getSharedPreferences("keywi_kaomoji_preferences", Context.MODE_PRIVATE)
            .edit()
            .putString("recents", """["typed-sample"]""")
            .putStringSet("favorites", setOf("^_^"))
            .commit()
        val local = LocalConfiguration(context)
        val normal = local.capture(setOf(SyncCategory.TOOLS, SyncCategory.KAOMOJI)).encode().decodeToString()
        assertFalse(normal.contains("private-sample"))
        assertFalse(normal.contains("typed-sample"))
        assertTrue(normal.contains("^_^"))
        assertTrue(
            local
                .capture(setOf(SyncCategory.PRIVATE))
                .encode()
                .decodeToString()
                .contains("private-sample"),
        )
    }
}
