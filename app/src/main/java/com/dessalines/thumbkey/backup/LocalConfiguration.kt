package com.dessalines.thumbkey.backup

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import com.dessalines.thumbkey.automation.TaskerThemeAutomation
import com.dessalines.thumbkey.db.AppDB
import com.dessalines.thumbkey.effects.TaskerBindingMode
import com.dessalines.thumbkey.effects.TaskerCommandDisplay
import com.dessalines.thumbkey.effects.TaskerCommandImages
import com.dessalines.thumbkey.effects.TaskerIntegration
import com.dessalines.thumbkey.effects.TaskerTask
import com.dessalines.thumbkey.ui.components.keyboard.ActionGifPreferences
import com.dessalines.thumbkey.ui.components.keyboard.CUSTOM_THEME_ID
import com.dessalines.thumbkey.ui.components.keyboard.CustomBoard
import com.dessalines.thumbkey.ui.components.keyboard.ThemeEngine
import com.dessalines.thumbkey.ui.components.keyboard.ToolPagePreferences
import com.dessalines.thumbkey.ui.components.keyboard.TypingOverlayPreferences
import com.dessalines.thumbkey.utils.CircularDragAction
import com.dessalines.thumbkey.utils.CursorAccelerationMode
import com.dessalines.thumbkey.utils.KeyboardLayout
import com.dessalines.thumbkey.utils.deserializeKeyModifications
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import org.json.JSONObject
import java.io.File
import java.util.UUID

private enum class ValueType { TEXT, BOOLEAN, INTEGER, FLOAT, LONG, STRINGS, JSON, OBJECTS, TASKER, SOUND, GIF, MEDIA }

private data class Preference(
    val category: SyncCategory,
    val store: String,
    val key: String,
    val type: ValueType,
) {
    val id get() = "${category.name}/prefs/$store/$key"
}

private val preferences =
    buildList {
        fun add(
            category: SyncCategory,
            store: String,
            type: ValueType,
            vararg keys: String,
        ) {
            keys.forEach { add(Preference(category, store, it, type)) }
        }
        add(SyncCategory.PRIVATE, "keywi_custom_boards", ValueType.OBJECTS, "boards")
        add(SyncCategory.PRIVATE, "kaomoji_search_sources", ValueType.JSON, "sources")
        add(SyncCategory.PRIVATE, "kaomoji_search_sources", ValueType.TEXT, "active")

        add(SyncCategory.TOOLS, "emoji_shortcode_preferences", ValueType.BOOLEAN, "enabled")
        add(SyncCategory.TOOLS, "emoji_shortcode_preferences", ValueType.TEXT, "trigger")
        add(SyncCategory.TOOLS, "inline_formatter_preferences", ValueType.BOOLEAN, "enabled", "one_word")
        add(SyncCategory.TOOLS, "inline_formatter_preferences", ValueType.TEXT, "trigger")
        add(SyncCategory.TOOLS, "toolbar_views", ValueType.BOOLEAN, "invert_tool_scroll", "legacy_single_tap")
        add(SyncCategory.TOOLS, "toolbar_views", ValueType.TEXT, "home", "icon_style", "DOUBLE_TAP", "TRIPLE_TAP", "HOLD", "picker_style")
        add(SyncCategory.THEMES, "keywi_gradient_library", ValueType.OBJECTS, "gradients_json")
        add(SyncCategory.EFFECTS, "keywi_feedback", ValueType.TEXT, "mode")
        add(SyncCategory.EFFECTS, "keywi_action_sounds", ValueType.SOUND, "config")
        add(SyncCategory.EFFECTS, "keywi_action_gifs", ValueType.GIF, "state")
        add(SyncCategory.EFFECTS, "keywi_typing_overlay", ValueType.MEDIA, "uri")
        add(SyncCategory.EFFECTS, "keywi_typing_overlay", ValueType.BOOLEAN, "enabled")
        add(SyncCategory.EFFECTS, "keywi_typing_overlay", ValueType.INTEGER, "duration", "cooldown")
        add(SyncCategory.EFFECTS, "keywi_typing_overlay", ValueType.FLOAT, "opacity", "size")
        add(SyncCategory.KAOMOJI, "keywi_kaomoji_preferences", ValueType.STRINGS, "favorites")
        add(SyncCategory.DEVICE, "keywi_power_preferences", ValueType.TEXT, "mode")
        add(SyncCategory.GENERAL, "context_engine_preferences", ValueType.BOOLEAN, "adapt_to_field", "smart_enter", "suppress_sensitive_suggestions", "preserve_email_and_url_tokens")
        add(SyncCategory.LAYOUTS, "keywi_gem_cut_preferences", ValueType.TEXT, "active_facet")
        add(SyncCategory.THEMES, "suggestion_motion_preferences", ValueType.TEXT, "motion_style")
        add(SyncCategory.GENERAL, "keywi_settings_appearance", ValueType.BOOLEAN, "follow_keyboard_theme", "section_accents")
        add(SyncCategory.GENERAL, "keywi_chroma_desk", ValueType.TEXT, "recent")
        add(SyncCategory.GENERAL, "keywi_control_legends", ValueType.BOOLEAN, "enabled")
        add(SyncCategory.GENERAL, "keywi_control_appearance", ValueType.TEXT, "glass_rail_pattern", "glass_rail_density", "glass_rail_intensity")
        add(SyncCategory.GENERAL, "keywi_appearance_preferences", ValueType.BOOLEAN, "custom_keyboard_backgrounds_enabled")
        add(SyncCategory.GENERAL, "suggestion_preferences", ValueType.BOOLEAN, "suggestions_enabled", "corrections_enabled")
        add(SyncCategory.GENERAL, "advanced_key_word_preferences", ValueType.BOOLEAN, "show_current_word", "long_press_add_word")
        add(SyncCategory.GENERAL, "advanced_key_word_preferences", ValueType.LONG, "new_word_highlight_color")
    }

private val taskerSlot = Regex("(key|hk)[0-9]+_[0-9]+:(CENTER|TOP_LEFT|TOP|TOP_RIGHT|LEFT|RIGHT|BOTTOM_LEFT|BOTTOM|BOTTOM_RIGHT|HOLD)")
private const val TOOL_PAGES = "keywi_tool_pages"
private val toolPageFields =
    mapOf(
        "TOOLS/tool-options" to null,
        "KAOMOJI/tool-collections" to "kaomoji",
        "PRIVATE/tool-snippets" to "snippets",
    )

private const val TASKER_STORE = "keywi_tasker_keys"
private const val ACTIVE_THEME = "THEMES/active"
private const val THEME_PREFIX = "THEMES/theme/"
private val themeId = Regex("[A-Za-z0-9_-]{1,100}")

internal val watchedPreferenceStores =
    preferences.map { it.store }.toSet() +
        setOf(
            TASKER_STORE,
            TOOL_PAGES,
            "keywi_theme_engine",
            "birdie_backdrop_theme",
            "key_theme_preferences",
            "keyboard_font_preferences",
            "birdie_toolbar_theme",
            "birdie_toolbar_border",
            "birdie_toolbar_layout",
            "suggestion_lozenge_theme",
            "keywi_accent_feedback",
        )

private val roomFields =
    buildMap {
        fun fields(
            category: SyncCategory,
            vararg names: String,
        ) = names.forEach { put("${category.name}/room/$it", it) }
        fields(SyncCategory.LAYOUTS, "keyboard_layout", "keyboard_layouts")
        fields(SyncCategory.PRIVATE, "key_modifications")
        fields(
            SyncCategory.TOOLS,
            "min_swipe_length",
            "drag_return_enabled",
            "circular_drag_enabled",
            "clockwise_drag_action",
            "counterclockwise_drag_action",
            "spacebar_multitaps",
            "slide_enabled",
            "slide_cursor_movement_mode",
            "slide_sensitivity",
            "slide_spacebar_deadzone_enabled",
            "slide_backspace_deadzone_enabled",
            "slide_hold_enabled",
        )
        fields(
            SyncCategory.GENERAL,
            "auto_capitalize",
            "switch_to_letters_after_space",
            "show_toast_on_layout_switch",
            "disable_fullscreen_editor",
        )
        fields(
            SyncCategory.DEVICE,
            "position",
            "position_padding",
            "pushup_size",
            "key_width_v18",
            "key_height_v18",
            "auto_size_keys",
            "non_square_keys",
            "key_padding",
            "ignore_bottom_padding",
        )
        fields(
            SyncCategory.THEMES,
            "theme",
            "theme_color",
            "key_borders",
            "key_border_width",
            "key_radius",
            "hide_letters",
            "hide_symbols",
            "ghost_keys_enabled",
            "backdrop_enabled",
        )
        fields(SyncCategory.DEVICE, "animation_speed", "animation_helper_speed", "vibrate_on_tap", "vibrate_on_slide")
        fields(SyncCategory.EFFECTS, "sound_on_tap")
    }

internal class LocalConfiguration(
    private val context: Context,
) {
    val directory = File(context.noBackupFilesDir, "configuration-sync").apply { check(mkdirs() || isDirectory) }
    private val assets = File(context.cacheDir, "configuration-assets").apply { check(mkdirs() || isDirectory) }
    private val media = File(context.filesDir, "configuration-media").apply { check(mkdirs() || isDirectory) }
    private val history = File(directory, "history").apply { check(mkdirs() || isDirectory) }
    private val journal = AtomicFile(File(directory, "restore-in-progress"))
    private val db get() = AppDB.getDatabase(context)

    private fun store(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    private fun preferenceSpecs(extra: Set<String>): List<Preference> {
        val keys = store(TASKER_STORE).all.keys + extra.map { it.substringAfterLast('/') }
        return preferences + keys.filter(taskerSlot::matches).map { Preference(SyncCategory.PRIVATE, TASKER_STORE, it, ValueType.TASKER) }
    }

    fun cache(
        digest: String,
        data: ByteArray,
    ) {
        require(isDigest(digest) && data.size <= ASSET_LIMIT && sha256(data) == digest) { "Invalid configuration asset" }
        val file = File(assets, digest)
        if (!file.isFile || readAsset(digest) == null) AtomicFile(file).writeBytes(data)
        file.setLastModified(System.currentTimeMillis())
    }

    fun readAsset(digest: String): ByteArray? {
        require(isDigest(digest))
        return File(assets, digest)
            .takeIf(File::isFile)
            ?.inputStream()
            ?.use { it.readBounded(ASSET_LIMIT) }
            ?.takeIf { sha256(it) == digest }
    }

    fun capture(categories: Set<SyncCategory>): Configuration {
        // Finish the theme engine's one-time migration before collecting any preference records.
        // Otherwise migration may update effects during the first capture and invalidate its hash.
        if (SyncCategory.THEMES in categories) ThemeEngine.ensureMigrated(context)
        val records = mutableMapOf<String, ConfigRecord>()
        val fields = roomFields.filterKeys { categoryOf(it) in categories }
        if (fields.isNotEmpty()) {
            val columns = fields.values.joinToString()
            db.openHelper.writableDatabase.query("SELECT $columns FROM AppSettings LIMIT 1").use { cursor ->
                if (!cursor.moveToFirst()) throw RetrySync("Keywi is still initializing. Try again.")
                fields.forEach { (id, column) ->
                    val index = cursor.getColumnIndexOrThrow(column)
                    val value =
                        when (column) {
                            "keyboard_layout" -> {
                                JsonPrimitive(KeyboardLayout.entries[cursor.getInt(index)].name)
                            }

                            "keyboard_layouts" -> {
                                JsonArray(
                                    cursor.getString(index).split(',').map {
                                        JsonPrimitive(KeyboardLayout.entries[it.trim().toInt()].name)
                                    },
                                )
                            }

                            "key_modifications" -> {
                                JsonPrimitive(cursor.getString(index))
                            }

                            else -> {
                                JsonPrimitive(cursor.getInt(index))
                            }
                        }
                    records[id] = ConfigRecord(value)
                }
            }
        }
        for (spec in preferenceSpecs(emptySet()).filter { it.category in categories }) {
            val raw = store(spec.store).all[spec.key] ?: continue
            if (spec.type == ValueType.OBJECTS) {
                val list = json.parseToJsonElement(raw as String) as JsonArray
                for ((index, value) in list.withIndex()) {
                    val item = value as JsonObject
                    val id = text(ConfigRecord(item.getValue("id")))
                    require(themeId.matches(id) && "${spec.id}/$id" !in records) { "Configuration object has an invalid or duplicate ID" }
                    val ordered = JsonObject(mapOf("order" to JsonPrimitive(index), "value" to item))
                    records["${spec.id}/$id"] = ConfigRecord(ordered)
                }
            } else {
                records[spec.id] = encodePreference(spec, raw)
            }
        }
        val toolConfig = store(TOOL_PAGES).getString("config", null)?.let { json.parseToJsonElement(it) as JsonObject }
        if (toolConfig != null) {
            for ((id, field) in toolPageFields.filterKeys { categoryOf(it) in categories }) {
                val value =
                    if (field == null) {
                        toolConfig.filterKeys { it != "kaomoji" && it != "snippets" }.let(::JsonObject)
                    } else {
                        toolConfig[field]
                    }
                if (value != null) records[id] = ConfigRecord(value)
            }
        }
        if (SyncCategory.THEMES in categories) {
            val permanent = TaskerThemeAutomation.permanentAppearanceForBackup(context)
            val active = permanent?.id ?: ThemeEngine.activeThemeId(context)
            records[ACTIVE_THEME] = ConfigRecord(JsonPrimitive(active))
            val builtIns = ThemeEngine.builtInThemes().map { it.id }.toSet()
            val saved = ThemeEngine.listThemes(context).filter { it.id !in builtIns }
            val custom =
                when {
                    permanent == null -> ThemeEngine.customPreview(context).let { preview ->
                        // Live effects are separate configuration records; preserve the stored
                        // theme's effect pack independently, so choosing one conflict cannot
                        // silently change the value of another theme or effect record.
                        val stored = ThemeEngine.loadCustom(context)
                        preview.copy(soundPack = stored.soundPack, actionGifs = stored.actionGifs)
                    }
                    permanent.id == CUSTOM_THEME_ID -> permanent
                    else -> ThemeEngine.loadCustom(context)
                }
            val themes = saved + custom
            for (theme in themes) {
                val temporary = File.createTempFile("theme-", ".zip", context.cacheDir)
                try {
                    temporary.outputStream().use { ThemeEngine.exportPackage(context, theme, it) }
                    val bytes = temporary.inputStream().use { it.readBounded(ASSET_LIMIT) }
                    val hash = sha256(bytes)
                    cache(hash, bytes)
                    records["$THEME_PREFIX${theme.id}"] = ConfigRecord(JsonPrimitive(theme.name), listOf(hash))
                } finally {
                    temporary.delete()
                }
            }
        }
        return Configuration(covered = categories, records = records).validate()
    }

    fun archive(
        output: java.io.OutputStream,
        config: Configuration,
    ) = BackupArchive.write(output, config) { requireNotNull(readAsset(it)) { "A local asset is missing" } }

    fun pruneAssetCache() {
        val expiry =
            System.currentTimeMillis() -
                java.util.concurrent.TimeUnit.DAYS
                    .toMillis(2)
        assets
            .listFiles()
            .orEmpty()
            .filter { it.isFile && it.lastModified() < expiry }
            .forEach(File::delete)
    }

    fun history(): List<File> =
        history
            .listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(".keywi.zip") }
            .sortedWith(compareByDescending<File> { it.lastModified() }.thenByDescending { it.name })

    fun recover() {
        if (!journal.baseFile.exists() && !File(journal.baseFile.path + ".bak").exists()) return
        val saved = journal.openRead().use { BackupArchive.read(it, ::cache) }
        write(saved)
        journal.delete()
    }

    fun apply(
        incoming: Configuration,
        previous: Configuration,
    ) {
        val changed =
            incoming.covered.filterTo(mutableSetOf()) {
                val category = setOf(it)
                incoming.select(category) != previous.select(category)
            }
        if (changed.isEmpty()) return
        val replacement = incoming.select(changed)
        validate(replacement)
        if (SyncCategory.THEMES in changed && TaskerThemeAutomation.permanentAppearanceForBackup(context) != null) {
            throw InvalidSync("Clear the temporary Tasker appearance before restoring themes.")
        }
        val snapshot = File(history, "${System.currentTimeMillis()}-${UUID.randomUUID()}.keywi.zip")
        val out = journal.startWrite()
        try {
            archive(KeepOpen(out), previous.select(changed))
            journal.finishWrite(out)
        } catch (error: Exception) {
            journal.failWrite(out)
            throw error
        }
        try {
            val backup = AtomicFile(snapshot)
            val output = backup.startWrite()
            try {
                journal.openRead().use { input -> input.copyTo(output) }
                backup.finishWrite(output)
            } catch (error: Exception) {
                backup.failWrite(output)
                throw error
            }
            write(replacement)
            journal.delete()
        } catch (error: Exception) {
            runCatching { recover() }.exceptionOrNull()?.let(error::addSuppressed)
            throw error
        } finally {
            history().drop(5).forEach(File::delete)
        }
    }

    internal fun validate(config: Configuration) {
        if (SyncCategory.TOOLS in config.covered) {
            val emoji = config.records["TOOLS/prefs/emoji_shortcode_preferences/trigger"]?.let(::text) ?: "::"
            val format = config.records["TOOLS/prefs/inline_formatter_preferences/trigger"]?.let(::text) ?: ";;"
            val punctuation = ":;*~/!?@#$%^&+=|."
            require(listOf(emoji, format).all { it.length in 2..4 && it.all { c -> c in punctuation } } &&
                !emoji.startsWith(format) && !format.startsWith(emoji)) { "Invalid or conflicting inline rail triggers" }
        }
        val specs = preferenceSpecs(config.records.keys).associateBy { it.id }
        val objects = specs.values.filter { it.type == ValueType.OBJECTS }.associateBy { it.id }
        var total = config.encode().size
        for (digest in config.assets()) {
            total += asset(digest).size
            require(total <= PACKAGE_LIMIT) { "The configuration assets exceed the portable size limit" }
        }
        for ((key, record) in config.validate().records) {
            when {
                key in roomFields -> {
                    roomValue(roomFields.getValue(key), record)
                }

                key in specs -> {
                    decodePreference(specs.getValue(key), record)
                }

                key.substringBeforeLast('/') in objects -> {
                    collectionItem(objects.getValue(key.substringBeforeLast('/')), key, record)
                }

                key in toolPageFields -> {
                    validateToolPageField(key, record)
                }

                key == ACTIVE_THEME -> {
                    val id = text(record)
                    require(
                        record.assets.isEmpty() && themeId.matches(id) && (
                            id == CUSTOM_THEME_ID || ThemeEngine.builtInThemes().any { it.id == id } ||
                                config.records.containsKey("$THEME_PREFIX$id")
                        ),
                    ) { "The selected theme is missing" }
                }

                key.startsWith(THEME_PREFIX) -> {
                    val id = key.removePrefix(THEME_PREFIX)
                    require(themeId.matches(id) && record.assets.size == 1)
                    asset(record.assets.single()).inputStream().use { ThemeEngine.restoreBackupTheme(context, it, id, true) }
                }

                else -> {
                    throw InvalidSync("This backup contains a setting Keywi cannot apply")
                }
            }
        }
    }

    private fun write(config: Configuration) {
        val settings = ContentValues()
        for ((id, column) in roomFields) {
            val record = config.records[id] ?: continue
            when (val value = roomValue(column, record)) {
                is Int -> settings.put(column, value)
                is String -> settings.put(column, value)
            }
        }
        val specs = preferenceSpecs(config.records.keys)
        for ((name, group) in specs.filter { it.category in config.covered }.groupBy { it.store }) {
            val edit = store(name).edit()
            for (spec in group) {
                val record = config.records[spec.id]
                if (spec.type == ValueType.OBJECTS && record == null) {
                    val ordered =
                        config.records
                            .filterKeys { it.startsWith("${spec.id}/") }
                            .map { (key, item) ->
                                collectionItem(spec, key, item)
                            }.sortedBy { it.first }
                            .map { it.second }
                    if (ordered.isEmpty()) edit.remove(spec.key) else edit.putString(spec.key, JsonArray(ordered).toString())
                } else if (record == null) {
                    edit.remove(spec.key)
                } else {
                    edit.put(spec.key, decodePreference(spec, record, install = true))
                }
            }
            check(edit.commit()) { "Could not write Keywi preferences" }
        }
        val toolFields = toolPageFields.filterKeys { categoryOf(it) in config.covered }
        if (toolFields.isNotEmpty()) {
            val prefs = store(TOOL_PAGES)
            val data =
                prefs.getString("config", null)?.let { (json.parseToJsonElement(it) as JsonObject).toMutableMap() }
                    ?: mutableMapOf()
            for ((id, field) in toolFields) {
                val value = config.records[id]?.value
                if (field == null) {
                    data.keys.retainAll(setOf("kaomoji", "snippets"))
                    if (value != null) data.putAll(value as JsonObject)
                } else if (value == null) {
                    data.remove(field)
                } else {
                    data[field] = value
                }
            }
            val edit = prefs.edit()
            if (data.isEmpty()) edit.remove("config") else edit.putString("config", JsonObject(data).toString())
            check(edit.commit()) { "Could not write tool preferences" }
        }
        if (SyncCategory.THEMES in config.covered) {
            val selected = config.records[ACTIVE_THEME]?.let(::text) ?: ThemeEngine.activeThemeId(context)
            val incoming = config.records.filterKeys { it.startsWith(THEME_PREFIX) }
            for ((key, record) in incoming) {
                asset(record.assets.single()).inputStream().use {
                    ThemeEngine.restoreBackupTheme(context, it, key.removePrefix(THEME_PREFIX), false)
                }
            }
            val target = ThemeEngine.loadTheme(context, selected) ?: ThemeEngine.loadCustom(context)
            if (selected != ThemeEngine.activeThemeId(context) || incoming.containsKey("$THEME_PREFIX$selected")) {
                ThemeEngine.apply(context, target.copy(soundPack = null, actionGifs = null))
            }
            val old = ThemeEngine.listThemes(context).filter { ThemeEngine.isSavedTheme(context, it.id) }
            for (theme in old) {
                if ("$THEME_PREFIX${theme.id}" !in incoming) ThemeEngine.deleteSavedTheme(context, theme.id)
            }
        }
        if (settings.size() > 0) {
            db.runInTransaction {
                check(db.openHelper.writableDatabase.update("AppSettings", 0, settings, "id = 1", null) == 1)
            }
        }
        if (SyncCategory.EFFECTS in config.covered) {
            TypingOverlayPreferences.load(context)
            ActionGifPreferences.load(context)
        }
    }

    private fun encodePreference(
        spec: Preference,
        raw: Any,
    ): ConfigRecord {
        val hashes = sortedSetOf<String>()

        fun pack(reference: String): String {
            if (reference.startsWith("builtin:") && spec.type == ValueType.SOUND) return reference
            val uri = Uri.parse(reference)
            val bytes =
                when (uri.scheme) {
                    "file" -> {
                        val file = File(requireNotNull(uri.path)).canonicalFile
                        val allowed = listOf("action-sounds", "action-gifs", "configuration-media", "theme-effects")
                        require(
                            allowed.any { file.parentFile == File(context.filesDir, it).canonicalFile } ||
                                file.parentFile == context.cacheDir.canonicalFile,
                        ) { "An effect needs its media selected again" }
                        file.inputStream().use { it.readBounded(ASSET_LIMIT) }
                    }

                    "content" -> {
                        requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBounded(ASSET_LIMIT) }
                    }

                    else -> {
                        throw InvalidSync("An effect needs its media selected again")
                    }
                }
            val digest = sha256(bytes)
            cache(digest, bytes)
            hashes.add(digest)
            return "asset:$digest"
        }

        val value =
            when (spec.type) {
                ValueType.TEXT -> {
                    JsonPrimitive(raw as String)
                }

                ValueType.BOOLEAN -> {
                    JsonPrimitive(raw as Boolean)
                }

                ValueType.INTEGER, ValueType.FLOAT, ValueType.LONG -> {
                    JsonPrimitive(raw as Number)
                }

                ValueType.STRINGS -> {
                    JsonArray((raw as Set<*>).filterIsInstance<String>().sorted().map(::JsonPrimitive))
                }

                ValueType.JSON, ValueType.OBJECTS -> {
                    json.parseToJsonElement(raw as String)
                }

                ValueType.TASKER -> {
                    taskerImage(json.parseToJsonElement(raw as String) as JsonObject) { filename ->
                        val file = requireNotNull(TaskerCommandImages.file(context, filename)) { "Invalid Tasker image filename" }
                        val data = file.inputStream().use { it.readBounded(1024 * 1024) }
                        val digest = sha256(data)
                        cache(digest, data)
                        hashes.add(digest)
                        "asset:$digest"
                    }
                }

                ValueType.MEDIA -> {
                    JsonPrimitive(pack(raw as String))
                }

                ValueType.SOUND, ValueType.GIF -> {
                    effectMedia(spec, json.parseToJsonElement(raw as String) as JsonObject, ::pack)
                }
            }
        return ConfigRecord(value, hashes.toList())
    }

    private fun decodePreference(
        spec: Preference,
        record: ConfigRecord,
        install: Boolean = false,
    ): Any {
        val value = record.value
        val referenced = mutableSetOf<String>()

        fun unpack(reference: String): String {
            if (spec.type == ValueType.SOUND && reference.matches(Regex("builtin:[A-Za-z0-9_-]{1,40}"))) return reference
            val digest = reference.removePrefix("asset:")
            require(reference == "asset:$digest" && isDigest(digest)) { "An effect contains an invalid media reference" }
            referenced.add(digest)
            val data = asset(digest)
            if (spec.type == ValueType.GIF || spec.type == ValueType.MEDIA) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                require(
                    bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192 &&
                        bounds.outWidth.toLong() * bounds.outHeight <= 16_777_216,
                ) { "Invalid effect image" }
            }
            if (!install) return reference
            val file = File(media, digest)
            if (!file.isFile) AtomicFile(file).writeBytes(data)
            return Uri.fromFile(file).toString()
        }
        val decoded =
            when (spec.type) {
                ValueType.TEXT -> {
                    text(record)
                }

                ValueType.BOOLEAN -> {
                    requireNotNull((value as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull)
                }

                ValueType.INTEGER -> {
                    requireNotNull((value as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull)
                }

                ValueType.FLOAT -> {
                    requireNotNull((value as? JsonPrimitive)?.takeUnless { it.isString }?.floatOrNull).also { require(it.isFinite()) }
                }

                ValueType.LONG -> {
                    requireNotNull((value as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull)
                }

                ValueType.STRINGS -> {
                    (value as JsonArray).map { text(ConfigRecord(it)) }.toSet()
                }

                ValueType.JSON, ValueType.OBJECTS -> {
                    require(value is JsonObject || value is JsonArray) { "Invalid saved preference" }
                    value.toString()
                }

                ValueType.TASKER -> {
                    val item = value as JsonObject
                    val task = TaskerTask(text(ConfigRecord(item.getValue("name"))), text(ConfigRecord(item.getValue("package"))))
                    require(TaskerIntegration.valid(task)) { "Invalid Tasker action" }
                    TaskerBindingMode.valueOf(text(ConfigRecord(item.getValue("mode"))))
                    val restored =
                        taskerImage(item) { reference ->
                            val digest = reference.removePrefix("asset:")
                            require(reference == "asset:$digest" && isDigest(digest)) { "Invalid Tasker image reference" }
                            referenced.add(digest)
                            val data = asset(digest)
                            require(data.size <= 1024 * 1024)
                            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(data, 0, data.size, options)
                            require(options.outWidth in 1..256 && options.outHeight in 1..256) { "Invalid Tasker image" }
                            val filename = "${UUID.nameUUIDFromBytes(data)}.png"
                            if (install) {
                                val target = requireNotNull(TaskerCommandImages.file(context, filename))
                                check(target.parentFile!!.mkdirs() || target.parentFile!!.isDirectory)
                                if (!target.exists()) AtomicFile(target).writeBytes(data)
                            }
                            filename
                        }
                    val display = restored["display"]
                    if (display != null) require(TaskerCommandDisplay.fromJson(JSONObject(display.toString())) != null)
                    restored.toString()
                }

                ValueType.MEDIA -> {
                    unpack(text(record))
                }

                ValueType.SOUND, ValueType.GIF -> {
                    effectMedia(spec, value as JsonObject, ::unpack).toString()
                }
            }
        require(referenced == record.assets.toSet()) { "Unexpected effect assets" }
        return decoded
    }

    private fun asset(digest: String): ByteArray = requireNotNull(readAsset(digest)) { "Configuration asset is missing or damaged" }
}

private fun validateToolPageField(
    key: String,
    record: ConfigRecord,
) {
    require(record.assets.isEmpty())
    if (key == "TOOLS/tool-options") {
        val fields = record.value as JsonObject
        require(
            fields.keys.all {
                it in
                    setOf(
                        "version",
                        "pages",
                        "hiddenPages",
                        "formats",
                        "hiddenFormats",
                        "formatCategories",
                        "hiddenFormatCategories",
                        "quickTools",
                        "hiddenQuickTools",
                        "kaomojiCatalogVersion",
                        "unicodeFilterBackdrop",
                    )
            },
        )
        ToolPagePreferences.decode(fields.toString())
    } else {
        val entries = record.value as JsonArray
        require(entries.size <= 128 && entries.all { it is JsonObject && it["id"] is JsonPrimitive })
    }
}

private fun taskerImage(
    value: JsonObject,
    resolve: (String) -> String,
): JsonObject {
    val display = value["display"] as? JsonObject ?: return value
    if (display["kind"] != JsonPrimitive("IMAGE")) return value
    val image = JsonPrimitive(resolve(text(ConfigRecord(display.getValue("value")))))
    return JsonObject(value + ("display" to JsonObject(display + ("value" to image))))
}

private fun collectionItem(
    spec: Preference,
    key: String,
    record: ConfigRecord,
): Pair<Int, JsonObject> {
    require(record.assets.isEmpty())
    val wrapper = record.value as JsonObject
    val order = requireNotNull((wrapper["order"] as? JsonPrimitive)?.intOrNull)
    val item = wrapper["value"] as JsonObject
    val id = key.substringAfterLast('/')
    require(order in 0..4096 && themeId.matches(id) && item["id"] == JsonPrimitive(id))
    if (spec.store == "keywi_custom_boards") {
        val board = json.decodeFromString<CustomBoard>(item.toString())
        require(board.sideA.size == 9 && board.sideB.size == 9)
    } else {
        val stops = item["stops"] as JsonArray
        require(stops.size in 2..128)
        stops.forEach { stop ->
            val fields = stop as JsonObject
            require((fields["position"] as? JsonPrimitive)?.floatOrNull?.let { it in 0f..1f } == true)
            require((fields["argb"] as? JsonPrimitive)?.intOrNull != null)
        }
        require((item["angle"] as? JsonPrimitive)?.floatOrNull?.isFinite() == true)
    }
    return order to item
}

private fun effectMedia(
    spec: Preference,
    value: JsonObject,
    resolve: (String) -> String,
): JsonObject {
    val field = if (spec.type == ValueType.SOUND) "clips" else "assets"
    val entries = value[field] ?: return value
    require(entries is JsonArray && entries.size <= 32) { "Invalid effect media list" }
    return JsonObject(
        value + (
            field to
                JsonArray(
                    entries.map { entry ->
                        val item = entry as JsonObject
                        val uri = text(ConfigRecord(item.getValue("uri")))
                        JsonObject(item + ("uri" to JsonPrimitive(resolve(uri))))
                    },
                )
        ),
    )
}

private fun text(record: ConfigRecord): String =
    requireNotNull((record.value as? JsonPrimitive)?.takeIf { it.isString }) { "Expected a text value" }.content

private fun roomValue(
    column: String,
    record: ConfigRecord,
): Any {
    require(record.assets.isEmpty())

    fun layout(value: String): Int =
        KeyboardLayout.entries.firstOrNull { it.name == value }?.ordinal
            ?: throw InvalidSync("The backup refers to an unavailable keyboard layout")
    return when (column) {
        "keyboard_layout" -> {
            layout(text(record))
        }

        "keyboard_layouts" -> {
            (record.value as JsonArray)
                .map { layout(text(ConfigRecord(it))) }
                .also {
                    require(it.isNotEmpty())
                }.joinToString()
        }

        "key_modifications" -> {
            text(record).also {
                require(it.length <= 128 * 1024)
                if (it.isNotBlank()) deserializeKeyModifications(it)
            }
        }

        else -> {
            requireNotNull((record.value as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull).also {
                val range =
                    when (column) {
                        "key_height_v18", "key_width_v18" -> 1..500

                        "position_padding" -> -200..200

                        "position" -> 0..3

                        "theme" -> 0..2

                        "theme_color" -> Int.MIN_VALUE..Int.MAX_VALUE

                        "slide_cursor_movement_mode" -> CursorAccelerationMode.entries.indices

                        "clockwise_drag_action", "counterclockwise_drag_action" -> CircularDragAction.entries.indices

                        "animation_speed", "animation_helper_speed" -> 0..5000

                        "slide_sensitivity", "key_padding", "key_border_width", "key_radius",
                        "min_swipe_length", "pushup_size",
                        -> 0..500

                        else -> 0..1
                    }
                require(it in range) { "Invalid value for $column" }
            }
        }
    }
}

private fun SharedPreferences.Editor.put(
    key: String,
    value: Any,
) {
    when (value) {
        is String -> putString(key, value)
        is Boolean -> putBoolean(key, value)
        is Int -> putInt(key, value)
        is Float -> putFloat(key, value)
        is Long -> putLong(key, value)
        is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
        else -> error("Unsupported preference type")
    }
}

internal fun AtomicFile.writeBytes(data: ByteArray) {
    val out = startWrite()
    try {
        out.write(data)
        finishWrite(out)
    } catch (error: Exception) {
        failWrite(out)
        throw error
    }
}

private class KeepOpen(
    out: java.io.OutputStream,
) : java.io.FilterOutputStream(out) {
    override fun close() = flush()
}
