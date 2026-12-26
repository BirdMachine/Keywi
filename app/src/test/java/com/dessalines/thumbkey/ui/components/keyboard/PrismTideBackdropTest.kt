package com.dessalines.thumbkey.ui.components.keyboard

import android.app.Application
import android.content.Context
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PrismTideBackdropTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Before
    fun clearAppearance() {
        listOf("birdie_backdrop_theme", "birdie_toolbar_theme", "keywi_theme_engine", "keywi_starter_theme", "key_theme_preferences").forEach {
            context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
        }
        File(context.filesDir, "themes").deleteRecursively()
    }

    @Test
    fun freshDefaultsAnimateOnlyKeyboardAndDoNotMigrateGifToToolbar() {
        PrismTideBackdrop.initializeIfFresh(context, firstInstall = true)
        assertEquals(BackdropMode.COLORFUL, ToolbarThemePreferences.load(context).mode)
        assertEquals(BackdropMode.GIF, BackdropThemePreferences.load(context).mode)
        assertEquals(BIRDIE_RAINBOW_BACKDROP.stops, BackdropThemePreferences.load(context).stops)
        assertTrue(PrismTideBackdrop.isPackagedUri(Uri.parse(BackdropThemePreferences.load(context).mediaUri)))
        BackdropThemePreferences.save(context, BackdropThemePreferences.stateForPreset(BackdropPreset.SINEBOW))
        PrismTideBackdrop.initializeIfFresh(context, firstInstall = true)
        assertEquals(BackdropPreset.SINEBOW, BackdropThemePreferences.load(context).preset)
    }

    @Test
    fun updateAndExistingPreferencesAreNotOverwritten() {
        PrismTideBackdrop.initializeIfFresh(context, firstInstall = false)
        assertTrue(context.getSharedPreferences("birdie_backdrop_theme", 0).all.isEmpty())
        val existing = BackdropThemePreferences.stateForPreset(BackdropPreset.SINEBOW)
        BackdropThemePreferences.save(context, existing)
        PrismTideBackdrop.initializeIfFresh(context, firstInstall = true)
        assertEquals(existing, BackdropThemePreferences.load(context))
        assertTrue(context.getSharedPreferences("birdie_toolbar_theme", 0).all.isEmpty())
    }

    @Test
    fun oilAlternativeHasIndependentPackagedGifAndDarkStaticToolbar() {
        val oil = ThemeEngine.builtInThemes().single { it.name == "Obsidian Tide" }
        val bright = ThemeEngine.builtInThemes().single { it.name == "Prism Tide" }
        assertEquals(BackdropMode.GIF, oil.backdrop.mode)
        assertEquals(BackdropMode.COLORFUL, oil.toolbar.mode)
        assertEquals(BackdropPreset.CUSTOM, oil.toolbar.preset)
        assertFalse(oil.backdrop.mediaUri == bright.backdrop.mediaUri)
        val oilBytes = PrismTideBackdrop.open(context, Uri.parse(oil.backdrop.mediaUri)).use { it.readBytes() }
        assertEquals("GIF89a", oilBytes.take(6).toByteArray().toString(Charsets.US_ASCII))
        assertTrue(oilBytes.size < 1_600_000)
        assertFalse(oilBytes.contentEquals(PrismTideBackdrop.open(context).use { it.readBytes() }))
        assertTrue(ThemeEngine.missingAssets(context, oil).isEmpty())
        val archive = ByteArrayOutputStream()
        ThemeEngine.exportPackage(context, oil, archive)
        val imported = ThemeEngine.importPackageIntoLibrary(context, ByteArrayInputStream(archive.toByteArray())).getOrThrow()
        assertTrue(imported.backdrop.mediaUri!!.startsWith("assets/"))
        assertTrue(ThemeEngine.missingAssets(context, imported).isEmpty())
        val actual = ThemeAssetStore.assetFile(ThemeAssetStore.directory(context, imported.id), imported.backdrop.mediaUri!!).readBytes()
        assertTrue(oilBytes.contentEquals(actual))
    }

    @Test
    fun graphiteUsesStaticNoiseAndPortablePngOnBothSurfaces() {
        val graphite = ThemeEngine.builtInThemes().single { it.name == "Graphite Mist" }
        assertEquals(BackdropMode.IMAGE, graphite.backdrop.mode)
        assertEquals(BackdropMode.IMAGE, graphite.toolbar.mode)
        assertEquals(graphite.backdrop.mediaUri, graphite.toolbar.mediaUri)
        assertEquals(KeyBorderStyle.SOLID, graphite.keys.borderStyle)
        assertTrue(ThemeEngine.missingAssets(context, graphite).isEmpty())
        val uri = Uri.parse(graphite.backdrop.mediaUri)
        val original = PrismTideBackdrop.open(context, uri).use { it.readBytes() }
        assertEquals(listOf(137, 80, 78, 71), original.take(4).map { it.toInt() and 255 })
        assertTrue(original.size < 150_000)
        val archive = ByteArrayOutputStream()
        ThemeEngine.exportPackage(context, graphite, archive)
        val imported = ThemeEngine.importPackageIntoLibrary(context, ByteArrayInputStream(archive.toByteArray())).getOrThrow()
        assertEquals(imported.backdrop.mediaUri, imported.toolbar.mediaUri)
        assertTrue(imported.backdrop.mediaUri!!.endsWith(".png"))
        assertTrue(ThemeEngine.missingAssets(context, imported).isEmpty())
        val actual = ThemeAssetStore.assetFile(ThemeAssetStore.directory(context, imported.id), imported.backdrop.mediaUri!!).readBytes()
        assertTrue(actual.contentEquals(original))
    }

    @Test
    fun starterSelectionIsOneTimeAndLightGlyphIsPersistentAndPortable() {
        PrismTideBackdrop.initializeIfFresh(context, firstInstall = true)
        assertTrue(StarterThemePreferences.pending(context))
        val light = ThemeEngine.builtInThemes().single { it.name == "Graphite Mist Light" }
        assertEquals(BackdropMode.IMAGE, light.backdrop.mode)
        assertEquals(listOf("builtin-prism-tide", "builtin-obsidian-tide", "builtin-graphite-mist", "builtin-graphite-mist-light"), StarterThemePreferences.ids)
        StarterThemePreferences.finish(context, light.id)
        assertFalse(StarterThemePreferences.pending(context))
        assertEquals(light.id, ThemeEngine.activeThemeId(context))
        assertEquals(light.keys.glyphColor, KeyThemePreferences.load(context).glyphColor)
        assertEquals(light.keys.glyphColor, ThemeEngine.decode(ThemeEngine.export(light)).getOrThrow().keys.glyphColor)
        StarterThemePreferences.finish(context, "builtin-prism-tide")
        assertEquals(light.id, ThemeEngine.activeThemeId(context))
    }

    @Test
    fun builtInPackExportsRealGifAndRoundTripsWithoutPlatformUri() {
        val theme = ThemeEngine.builtInThemes().single { it.name == "Prism Tide" }
        assertEquals(BackdropMode.GIF, theme.backdrop.mode)
        assertEquals(BackdropMode.COLORFUL, theme.toolbar.mode)
        assertTrue(ThemeEngine.missingAssets(context, theme).isEmpty())
        val original = PrismTideBackdrop.open(context).use { it.readBytes() }
        assertEquals("GIF89a", original.take(6).toByteArray().toString(Charsets.US_ASCII))
        assertTrue(original.size < 1_300_000)
        val zip = ByteArrayOutputStream()
        ThemeEngine.exportPackage(context, theme, zip)
        var found = false
        ZipInputStream(ByteArrayInputStream(zip.toByteArray())).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                if (entry.name.endsWith(".gif")) found = original.contentEquals(input.readBytes())
            }
        }
        assertTrue(found)
        val imported = ThemeEngine.importPackageIntoLibrary(context, ByteArrayInputStream(zip.toByteArray())).getOrThrow()
        assertTrue(imported.backdrop.mediaUri!!.startsWith("assets/"))
        assertTrue(ThemeEngine.missingAssets(context, imported).isEmpty())
        assertFalse(ThemeAssetStore.readable(context, CUSTOM_THEME_ID, "android.resource://other.app/raw/private"))
        assertThrows(IllegalArgumentException::class.java) {
            ThemeAssetStore.copy(context, CUSTOM_THEME_ID, "android.resource://other.app/raw/private", CUSTOM_THEME_ID)
        }
    }
}
