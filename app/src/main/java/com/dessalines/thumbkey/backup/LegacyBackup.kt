package com.dessalines.thumbkey.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Hand the existing importer a private, sanitized copy. It extracts into the database
 * directory and replaces the current database, so never pass it the picker URI directly.
 */
internal fun withValidatedLegacyBackup(
    context: Context,
    uri: Uri,
    restore: (Uri) -> Unit,
): Result<Unit> =
    runCatching {
        val parent = File(context.cacheDir, "configuration-legacy")
        val stage = File(parent, UUID.randomUUID().toString()).apply { check(mkdirs()) }
        val name = "keywi"
        val names = setOf(name, "$name-wal", "$name-shm")
        var remaining = 24 * 1024 * 1024
        val seen = mutableSetOf<String>()
        try {
            val picked = requireNotNull(context.contentResolver.openInputStream(uri))
            ZipInputStream(picked).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    require(!entry.isDirectory && entry.name in names && seen.add(entry.name)) { "Invalid legacy database archive" }
                    val data = zip.readBounded(remaining)
                    remaining -= data.size
                    File(stage, entry.name).writeBytes(data)
                }
            }
            require(name in seen) { "The backup does not contain a Keywi database" }
            val cleanZip = File(stage, "database.zip")
            ZipOutputStream(cleanZip.outputStream()).use { zip ->
                for (entry in seen.sorted()) {
                    zip.putNextEntry(ZipEntry(entry))
                    File(stage, entry).inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            SQLiteDatabase.openDatabase(File(stage, name).path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
                database.rawQuery("PRAGMA quick_check(1)", null).use {
                    require(it.moveToFirst() && it.getString(0) == "ok") { "The backup database is damaged" }
                }
                database.rawQuery("SELECT id FROM AppSettings LIMIT 1", null).use {
                    require(it.moveToFirst()) { "The backup database contains no settings" }
                }
            }
            val safe = FileProvider.getUriForFile(context, "${context.packageName}.configuration", cleanZip)
            restore(safe)
        } finally {
            stage.deleteRecursively()
        }
    }
