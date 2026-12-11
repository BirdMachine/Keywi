package com.dessalines.thumbkey.backup

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.util.AtomicFile
import androidx.room.InvalidationTracker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dessalines.thumbkey.db.AppDB
import com.dessalines.thumbkey.effects.ActionSoundPreferences
import com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerMode
import com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerPreferences
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit

internal const val SYNC_STORE = "keywi_sync_connection"

internal class SyncPreferences(
    context: Context,
) {
    val prefs = context.getSharedPreferences(SYNC_STORE, Context.MODE_PRIVATE)

    val account: DriveAccount? get() {
        val email = prefs.getString("account_email", null) ?: return null
        val id = prefs.getString("account_id", null) ?: return null
        return DriveAccount(email, id)
    }
    val automatic get() = account != null && prefs.getBoolean("automatic", false) && !needsAuthorization
    val needsAuthorization get() = prefs.getBoolean("authorization_required", false)
    val unmetered get() = prefs.getBoolean("unmetered", false)
    val lastSuccess get() = prefs.getLong("last_success", 0)
    val pending get() = prefs.getLong("local_generation", 0) != prefs.getLong("last_generation", -1)
    val categories get() =
        SyncCategory.entries.filterTo(mutableSetOf()) {
            prefs.getBoolean(it.name, it != SyncCategory.PRIVATE)
        }

    fun setAutomatic(on: Boolean) {
        prefs.edit().putBoolean("automatic", on).apply()
    }

    fun setUnmetered(on: Boolean) {
        prefs.edit().putBoolean("unmetered", on).apply()
    }

    fun setCategory(
        category: SyncCategory,
        on: Boolean,
    ) {
        prefs.edit().putBoolean(category.name, on).apply()
    }
}

internal sealed interface SyncStatus {
    data object Idle : SyncStatus

    data object Running : SyncStatus

    data object FirstSync : SyncStatus

    data class Conflicts(
        val items: List<SyncConflict>,
        val initial: InitialSync?,
    ) : SyncStatus

    data class Error(
        val message: String,
    ) : SyncStatus
}

internal class SyncCoordinator private constructor(
    private val context: Context,
) {
    val settings = SyncPreferences(context)
    val device = DeviceProfile(context)
    private val local by lazy { LocalConfiguration(context) }
    private val baseline by lazy { AtomicFile(File(local.directory, "sync-base.json")) }
    private val authentication by lazy { DriveAuthorization(context) }
    private val operations = Mutex()
    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val status = _status.asStateFlow()

    @Volatile var applying = false
        private set

    suspend fun connect(token: String) =
        onDisk {
            val connected = DriveProvider(token).account()
            if (settings.account?.permissionId != connected.permissionId) {
                baseline.delete()
                settings.prefs
                    .edit()
                    .remove("last_success")
                    .remove("last_generation")
                    .putBoolean("automatic", false)
                    .commit()
            }
            settings.prefs
                .edit()
                .putString("account_email", connected.email)
                .putString("account_id", connected.permissionId)
                .putBoolean("authorization_required", false)
                .commit()
            _status.value = SyncStatus.Idle
        }

    suspend fun disconnect() =
        onDisk {
            settings.prefs
                .edit()
                .remove("account_email")
                .remove("account_id")
                .remove("last_success")
                .remove("last_generation")
                .putBoolean("automatic", false)
                .putBoolean("authorization_required", false)
                .commit()
            baseline.delete()
            _status.value = SyncStatus.Idle
            SyncScheduling.refresh(context)
        }

    suspend fun category(
        category: SyncCategory,
        enabled: Boolean,
    ) = onDisk {
        // When a category is enabled again, changes made while disabled require reconciliation.
        readBaseline()?.let { baseline.writeBytes(it.select(it.covered - category).encode()) }
        settings.setCategory(category, enabled)
    }

    suspend fun promote(
        setting: DeviceSetting,
        value: Int,
    ) = onDisk {
        require(value in setting.range)
        when (setting) {
            DeviceSetting.POWER -> {
                KeywiPowerPreferences.save(context, KeywiPowerMode.entries[value])
            }

            DeviceSetting.AUDIO -> {
                ActionSoundPreferences.save(context, ActionSoundPreferences.get(context).copy(volume = value / 100f))
            }

            else -> {
                val database = AppDB.getDatabase(context)
                database.runInTransaction {
                    val sql = database.openHelper.writableDatabase
                    sql.execSQL("UPDATE AppSettings SET ${setting.sharedColumn} = ? WHERE id = 1", arrayOf<Any>(value))
                    when (setting) {
                        DeviceSetting.HEIGHT, DeviceSetting.LANDSCAPE_HEIGHT -> {
                            sql.execSQL(
                                "UPDATE AppSettings SET non_square_keys = 1 WHERE id = 1",
                            )
                        }

                        DeviceSetting.WIDTH, DeviceSetting.LANDSCAPE_WIDTH -> {
                            sql.execSQL(
                                "UPDATE AppSettings SET auto_size_keys = 0 WHERE id = 1",
                            )
                        }

                        else -> {
                            Unit
                        }
                    }
                }
            }
        }
        device.set(setting, null)
        SyncScheduling.changed(context)
    }

    suspend fun export(
        output: OutputStream,
        includeSensitive: Boolean,
    ) = onDisk {
        local.archive(output, local.capture(manualCategories(includeSensitive)))
    }

    suspend fun inspect(input: InputStream): Configuration = onDisk { BackupArchive.read(input, local::cache) }

    suspend fun restore(
        config: Configuration,
        includeSensitive: Boolean,
    ) = onDisk {
        val incoming = config.select(manualCategories(includeSensitive))
        apply(incoming, local.capture(incoming.covered))
        SyncScheduling.changed(context)
    }

    suspend fun history(): List<File> = onDisk { local.history() }

    suspend fun startup() =
        onDisk {
            device.id
            local.pruneAssetCache()
        }

    suspend fun sync(
        initial: InitialSync? = null,
        choices: Map<String, Side> = emptyMap(),
    ): Boolean =
        onDisk {
            val account = settings.account ?: return@onDisk false
            val categories = settings.categories
            if (categories.isEmpty()) {
                _status.value = SyncStatus.Error("Choose at least one category to sync.")
                return@onDisk false
            }
            _status.value = SyncStatus.Running
            try {
                val token = authentication.token(account.email)
                try {
                    val provider = DriveProvider(token)
                    if (provider.account().permissionId != account.permissionId) throw AuthorizationRequired()
                    val engine = SyncEngine(provider)
                    val before = local.capture(categories)
                    val generation = settings.prefs.getLong("local_generation", 0)
                    when (val plan = engine.plan(before, readBaseline(), initial, choices)) {
                        SyncPlan.ChooseInitial -> {
                            _status.value = SyncStatus.FirstSync
                        }

                        is SyncPlan.Resolve -> {
                            _status.value = SyncStatus.Conflicts(plan.conflicts, initial)
                        }

                        is SyncPlan.Ready -> {
                            val network = context.getSystemService(ConnectivityManager::class.java)
                            val missing = plan.incoming.assets().filter { local.readAsset(it) == null }
                            if (settings.unmetered && network.isActiveNetworkMetered && (
                                    missing.isNotEmpty() ||
                                        (plan.revision != null && plan.remote.assets().any { !provider.hasBlob(it) })
                                )
                            ) {
                                throw RetrySync("Waiting for Wi-Fi or another unmetered connection to transfer media.")
                            }
                            for (digest in missing) local.cache(digest, engine.checkedBlob(digest, ASSET_LIMIT))
                            local.validate(plan.incoming)
                            if (before != local.capture(categories)) throw RetrySync("Settings changed during sync. Keywi will try again.")
                            engine.publish(plan) { requireNotNull(local.readAsset(it)) { "A local asset is missing" } }
                            if (before != local.capture(categories)) throw RetrySync("Settings changed during sync. Keywi will try again.")
                            apply(plan.incoming, before)
                            baseline.writeBytes(plan.incoming.encode())
                            settings.prefs
                                .edit()
                                .putLong("last_success", System.currentTimeMillis())
                                .putLong("last_generation", generation)
                                .putBoolean("authorization_required", false)
                                .apply()
                            _status.value = SyncStatus.Idle
                        }
                    }
                } catch (error: AuthorizationRequired) {
                    runCatching { authentication.clear(token) }
                    throw error
                }
                false
            } catch (error: Exception) {
                when (error) {
                    is CancellationException -> {
                        throw error
                    }

                    is AuthorizationRequired -> {
                        settings.prefs
                            .edit()
                            .putBoolean("authorization_required", true)
                            .apply()
                        _status.value = SyncStatus.Error("Google authorization expired or was revoked. Reconnect your account.")
                        false
                    }

                    is ApiException -> {
                        _status.value =
                            SyncStatus.Error("Google authorization failed (code ${error.statusCode}). Check Play services and reconnect.")
                        false
                    }

                    is IOException -> {
                        _status.value =
                            SyncStatus.Error((error as? RetrySync)?.message ?: "Could not reach Drive. Check your connection and retry.")
                        true
                    }

                    else -> {
                        _status.value = SyncStatus.Error(error.userMessage("Keywi could not apply the cloud configuration."))
                        false
                    }
                }
            } finally {
                if (_status.value == SyncStatus.Running) _status.value = SyncStatus.Idle
            }
        }

    private fun readBaseline(): Configuration? =
        if (baseline.baseFile.exists() || File(baseline.baseFile.path + ".bak").exists()) {
            baseline.openRead().use { Configuration.decode(it.readBounded(MANIFEST_LIMIT)) }
        } else {
            null
        }

    private fun apply(
        config: Configuration,
        previous: Configuration,
    ) {
        applying = true
        try {
            local.apply(config, previous)
        } finally {
            applying = false
        }
    }

    private suspend fun <T> onDisk(operation: suspend () -> T): T =
        withContext(Dispatchers.IO) {
            operations.withLock {
                local.recover()
                operation()
            }
        }

    companion object {
        @Volatile private var instance: SyncCoordinator? = null

        fun get(context: Context): SyncCoordinator =
            instance ?: synchronized(this) {
                instance ?: SyncCoordinator(context.applicationContext).also { instance = it }
            }
    }
}

internal fun Throwable.userMessage(default: String): String =
    when (this) {
        is InvalidSync, is RetrySync -> message ?: default
        else -> default
    }

private fun manualCategories(includeSensitive: Boolean): Set<SyncCategory> =
    SyncCategory.entries.filterTo(mutableSetOf()) { includeSensitive || it != SyncCategory.PRIVATE }

internal object SyncScheduling {
    private const val ONE_TIME = "keywi-sync"
    private const val PERIODIC = "keywi-periodic-sync"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var debounced: Job? = null
    private var prefListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun start(context: Context) {
        val app = context.applicationContext
        scope.launch {
            val coordinator = SyncCoordinator.get(app)
            runCatching { coordinator.startup() }
            if (prefListener == null) {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> changed(app) }
                watchedPreferenceStores.forEach {
                    app
                        .getSharedPreferences(
                            it,
                            Context.MODE_PRIVATE,
                        ).registerOnSharedPreferenceChangeListener(listener)
                }
                prefListener = listener
                AppDB.getDatabase(app).invalidationTracker.addObserver(
                    object : InvalidationTracker.Observer("AppSettings") {
                        override fun onInvalidated(tables: Set<String>) = changed(app)
                    },
                )
            }
            refresh(app)
        }
    }

    @Synchronized
    fun changed(context: Context) {
        val app = context.applicationContext
        if (SyncCoordinator.get(app).applying) return
        val settings = SyncPreferences(app)
        val changed = settings.prefs.getLong("local_generation", 0) + 1
        settings.prefs
            .edit()
            .putLong("local_generation", changed)
            .apply()
        if (!settings.automatic) return
        debounced?.cancel()
        debounced =
            scope.launch {
                delay(1_500)
                WorkManager.getInstance(app).enqueueUniqueWork(
                    ONE_TIME,
                    ExistingWorkPolicy.KEEP,
                    OneTimeWorkRequestBuilder<KeywiSyncWorker>()
                        .setConstraints(constraints(settings))
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                        .build(),
                )
            }
    }

    fun refresh(context: Context) {
        val settings = SyncPreferences(context)
        val work = WorkManager.getInstance(context)
        if (settings.automatic) {
            work.enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<KeywiSyncWorker>(30, TimeUnit.MINUTES)
                    .setConstraints(constraints(settings))
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build(),
            )
        } else {
            work.cancelUniqueWork(ONE_TIME)
            work.cancelUniqueWork(PERIODIC)
        }
    }

    private fun constraints(settings: SyncPreferences) =
        Constraints
            .Builder()
            .setRequiredNetworkType(if (settings.unmetered) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
}

class KeywiSyncWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val sync = SyncCoordinator.get(applicationContext)
        if (!sync.settings.automatic) return Result.success()
        return if (sync.sync()) Result.retry() else Result.success()
    }
}
