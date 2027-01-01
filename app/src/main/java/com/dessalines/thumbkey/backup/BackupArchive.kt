package com.dessalines.thumbkey.backup

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal object BackupArchive {
    fun write(
        output: OutputStream,
        configuration: Configuration,
        readAsset: (String) -> ByteArray,
    ) {
        require(configuration.assets().size <= 256) { "Backup contains too many media files" }
        var total = 0
        ZipOutputStream(output).use { zip ->
            fun write(
                name: String,
                data: ByteArray,
            ) {
                total += data.size
                require(total <= PACKAGE_LIMIT) { "Backup exceeds the unpacked size limit" }
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
            write("configuration.json", configuration.encode())
            for (digest in configuration.assets()) {
                val data = readAsset(digest)
                require(data.size <= ASSET_LIMIT && sha256(data) == digest) { "Invalid backup asset" }
                write("assets/$digest", data)
            }
        }
    }

    fun read(
        input: InputStream,
        storeAsset: (String, ByteArray) -> Unit,
    ): Configuration {
        val seen = mutableSetOf<String>()
        var remaining = PACKAGE_LIMIT
        var manifest: Configuration? = null
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val manifestEntry = entry.name == "configuration.json"
                val digest = entry.name.removePrefix("assets/")
                require(
                    !entry.isDirectory && seen.size < 257 && seen.add(entry.name) &&
                        (manifestEntry || (entry.name == "assets/$digest" && isDigest(digest))),
                ) { "Invalid backup entry" }
                val bytes = zip.readBounded(minOf(remaining, if (manifestEntry) MANIFEST_LIMIT else ASSET_LIMIT))
                remaining -= bytes.size
                if (manifestEntry) {
                    manifest = Configuration.decode(bytes)
                } else {
                    require(sha256(bytes) == digest) { "A backup asset failed its integrity check" }
                    storeAsset(digest, bytes)
                }
                zip.closeEntry()
            }
        }
        val config = requireNotNull(manifest) { "This file is missing the Keywi configuration manifest" }
        require(config.assets().map { "assets/$it" }.toSet() == seen - "configuration.json") { "Backup asset list is incomplete" }
        return config
    }
}

internal fun InputStream.readBounded(limit: Int): ByteArray {
    val data = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val length = read(buffer)
        if (length < 0) return data.toByteArray()
        require(length <= limit - data.size()) { "Backup or cloud file exceeds its size limit" }
        data.write(buffer, 0, length)
    }
}
