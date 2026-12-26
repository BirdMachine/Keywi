package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.dessalines.thumbkey.effects.ActionSoundConfig
import com.dessalines.thumbkey.effects.ActionSoundPreferences
import com.dessalines.thumbkey.effects.SoundClip
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SelectiveThemePackageTest {
    private val context: Application get() = ApplicationProvider.getApplicationContext()

    private fun export(theme: ThemeDocument, vararg groups: ThemePackageGroup): ByteArray =
        ByteArrayOutputStream().also { ThemeEngine.exportSelectedPackage(context, theme, it, groups.toSet()) }.toByteArray()

    private fun entries(bytes: ByteArray): Map<String, ByteArray> =
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            buildMap {
                while (true) {
                    val entry = zip.nextEntry ?: break
                    put(entry.name, zip.readBytes())
                }
            }
        }

    private fun import(bytes: ByteArray, mode: ThemeImportMode): ThemeDocument =
        ThemeEngine.importPackageIntoLibrary(context, ByteArrayInputStream(bytes), mode).getOrThrow()

    @Test
    fun keysOnlyDefaultsOrLayersWithoutChangingCurrent() {
        ThemeEngine.ensureMigrated(context)
        val live = ThemeEngine.captureCurrentWithEffects(context, "Live")
        BackdropThemePreferences.save(context, live.backdrop.copy(opacity = .31f))
        ActionSoundPreferences.save(context, ActionSoundConfig(volume = .21f))
        val before = ThemeEngine.captureCurrentWithEffects(context, "Live")
        val source = before.copy(
            name = "Keys only",
            keys = before.keys.copy(borderPhaseStepDegrees = 147f),
            backdrop = before.backdrop.copy(mediaUri = "file:///unavailable.png"),
        )
        val bytes = export(source, ThemePackageGroup.KEYS)
        val files = entries(bytes)
        assertEquals(setOf("theme.json"), files.keys)
        val manifest = JSONObject(requireNotNull(files["theme.json"]).toString(Charsets.UTF_8))
        assertFalse(manifest.has("backdrop"))
        assertFalse(manifest.has("soundPack"))
        val complete = import(bytes, ThemeImportMode.COMPLETE)
        val layered = import(bytes, ThemeImportMode.OVER_CURRENT)
        assertEquals(source.keys, complete.keys)
        assertEquals(source.keys, layered.keys)
        assertEquals(ActionSoundConfig(), complete.soundPack)
        assertEquals(before.soundPack, layered.soundPack)
        assertEquals(before.backdrop, layered.backdrop)
        assertEquals(before, ThemeEngine.captureCurrentWithEffects(context, "Live"))
        ThemeEngine.apply(context, layered)
        assertEquals(source.keys, KeyThemePreferences.load(context))
        assertEquals(before.soundPack, ActionSoundPreferences.get(context))
    }

    @Test
    fun mediaAndExplicitEmptyEffectsRoundTrip() {
        ThemeEngine.ensureMigrated(context)
        val gif = File(context.cacheDir, "test.gif").also {
            it.writeBytes(android.util.Base64.decode("R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7", 0))
        }
        val sound = File(context.filesDir, "action-sounds/test.wav").also {
            it.parentFile!!.mkdirs()
            it.writeBytes(byteArrayOf(82, 73, 70, 70, 1, 0, 0, 0))
        }
        val live = ThemeEngine.captureCurrentWithEffects(context, "Media")
        val source = live.copy(
            backdrop = live.backdrop.copy(mode = BackdropMode.GIF, mediaUri = Uri.fromFile(gif).toString()),
            soundPack = ActionSoundConfig(clips = listOf(SoundClip("sample", "Sample", Uri.fromFile(sound).toString())), selectedId = "sample"),
            actionGifs = ActionGifState(assets = listOf(ActionGifAsset("gif", "GIF", Uri.fromFile(gif).toString())), selectedId = "gif"),
        )
        val bytes = export(source, ThemePackageGroup.KEYBOARD_BACKGROUND, ThemePackageGroup.SOUNDS, ThemePackageGroup.GIF_EFFECTS)
        val files = entries(bytes)
        assertTrue(files.keys.count { it.startsWith("assets/") } >= 2)
        assertFalse(requireNotNull(files["theme.json"]).toString(Charsets.UTF_8).contains("file://"))
        val imported = import(bytes, ThemeImportMode.COMPLETE)
        assertEquals(live, ThemeEngine.captureCurrentWithEffects(context, "Media"))
        ThemeEngine.apply(context, imported)
        val soundUri = ActionSoundPreferences.get(context).clips.single().uri
        val gifUri = ActionGifPreferences.load(context).assets.single().uri
        ThemeEngine.apply(context, ThemeEngine.builtInThemes().first())
        ThemeEngine.deleteSavedTheme(context, imported.id)
        assertTrue(File(requireNotNull(Uri.parse(soundUri).path)).exists())
        assertTrue(File(requireNotNull(Uri.parse(gifUri).path)).exists())
        val cleared = source.copy(font = null, soundPack = ActionSoundConfig(clips = emptyList(), selectedId = ""), actionGifs = ActionGifState())
        val empty = import(export(cleared, ThemePackageGroup.FONT, ThemePackageGroup.SOUNDS, ThemePackageGroup.GIF_EFFECTS), ThemeImportMode.OVER_CURRENT)
        ThemeEngine.apply(context, empty)
        assertNull(empty.font)
        assertTrue(ActionSoundPreferences.get(context).clips.isEmpty())
        assertFalse(ActionSoundPreferences.get(context).enabled)
        assertTrue(ActionGifPreferences.load(context).assets.isEmpty())
    }

    @Test
    fun malformedSelectionCannotMutateLibraryOrActiveTheme() {
        ThemeEngine.ensureMigrated(context)
        val original = ThemeEngine.captureCurrentWithEffects(context, "Before")
        val ids = ThemeEngine.listThemes(context).map { it.id }
        val manifest = JSONObject(requireNotNull(entries(export(original, ThemePackageGroup.KEYS))["theme.json"]).toString(Charsets.UTF_8))
        val extra = JSONObject(manifest.toString()).put("soundPack", JSONObject())
        val absent = JSONObject(manifest.toString()).apply { remove("keys") }
        val incomplete = JSONObject(manifest.toString()).put("keys", JSONObject())
        listOf(extra, absent, incomplete).forEach { broken ->
            assertTrue(ThemeEngine.importIntoLibrary(context, broken.toString(), ThemeImportMode.OVER_CURRENT).isFailure)
            assertEquals(ids, ThemeEngine.listThemes(context).map { it.id })
            assertEquals(original, ThemeEngine.captureCurrentWithEffects(context, "Before"))
        }
    }
}
