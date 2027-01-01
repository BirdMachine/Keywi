package com.dessalines.thumbkey.backup

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

internal fun portableCategories(includePrivate: Boolean, includeDevice: Boolean): Set<SyncCategory> =
    SyncCategory.entries.filterTo(mutableSetOf()) {
        (it != SyncCategory.PRIVATE || includePrivate) && (it != SyncCategory.DEVICE || includeDevice)
    }

internal sealed interface CloudNestResult {
    data object ChooseInitial : CloudNestResult
    data class Conflicts(val conflicts: List<SyncConflict>) : CloudNestResult
    data object Synced : CloudNestResult
}

internal class ManualCloudNest(private val context: Context) {
    private val local by lazy { LocalConfiguration(context.applicationContext) }

    private suspend fun <T> exclusive(block: () -> T): T =
        withContext(Dispatchers.IO) {
            diskLock.withLock {
                local.recover()
                block()
            }
        }

    suspend fun export(uri: Uri, includePrivate: Boolean, includeDevice: Boolean) = exclusive {
        val config = local.capture(portableCategories(includePrivate, includeDevice))
        local.validate(config)
        requireNotNull(context.contentResolver.openOutputStream(uri)).use { local.archive(it, config) }
    }

    suspend fun restore(uri: Uri, includePrivate: Boolean, includeDevice: Boolean) = exclusive {
        val uploaded = requireNotNull(context.contentResolver.openInputStream(uri)).use { BackupArchive.read(it, local::cache) }
        val incoming = uploaded.select(portableCategories(includePrivate, includeDevice))
        local.apply(incoming, local.capture(incoming.covered))
    }

    suspend fun restorePrevious() = exclusive {
        val snapshot = local.history().firstOrNull() ?: throw InvalidSync("No local pre-restore snapshot is available.")
        val incoming = snapshot.inputStream().use { BackupArchive.read(it, local::cache) }
        local.apply(incoming, local.capture(incoming.covered))
    }

    suspend fun sync(
        provider: WebDavProvider,
        includePrivate: Boolean,
        initial: InitialSync? = null,
        choices: Map<String, Side> = emptyMap(),
    ): CloudNestResult = exclusive {
        val categories = portableCategories(includePrivate, includeDevice = false)
        val path = AtomicFile(File(local.directory, "webdav-${provider.baselineKey}.json"))
        val baseline = if (path.baseFile.isFile || File(path.baseFile.path + ".bak").isFile) {
            path.openRead().use { Configuration.decode(it.readBounded(MANIFEST_LIMIT)) }.select(categories)
        } else null
        val before = local.capture(categories)
        val engine = SyncEngine(provider)
        when (val plan = engine.plan(before, baseline, initial, choices)) {
            SyncPlan.ChooseInitial -> CloudNestResult.ChooseInitial
            is SyncPlan.Resolve -> CloudNestResult.Conflicts(plan.conflicts)
            is SyncPlan.Ready -> {
                for (digest in plan.incoming.assets()) {
                    if (local.readAsset(digest) == null) local.cache(digest, engine.checkedBlob(digest, ASSET_LIMIT))
                }
                local.validate(plan.incoming)
                if (local.capture(categories) != before) throw RetrySync("Settings changed during sync. Run sync again.")
                engine.publish(plan) { requireNotNull(local.readAsset(it)) { "A local asset is missing" } }
                if (local.capture(categories) != before) throw RetrySync("Settings changed during sync. Run sync again.")
                local.apply(plan.incoming, before)
                path.writeBytes(plan.incoming.encode())
                CloudNestResult.Synced
            }
        }
    }

    companion object {
        private val diskLock = Mutex()
    }
}
