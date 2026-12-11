package com.dessalines.thumbkey.ui.components.settings.backupandrestore

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.dessalines.thumbkey.backup.Configuration
import com.dessalines.thumbkey.backup.DeviceSetting
import com.dessalines.thumbkey.backup.DriveAuthorization
import com.dessalines.thumbkey.backup.InitialSync
import com.dessalines.thumbkey.backup.Side
import com.dessalines.thumbkey.backup.SyncCategory
import com.dessalines.thumbkey.backup.SyncConflict
import com.dessalines.thumbkey.backup.SyncCoordinator
import com.dessalines.thumbkey.backup.SyncScheduling
import com.dessalines.thumbkey.backup.SyncStatus
import com.dessalines.thumbkey.backup.userMessage
import com.dessalines.thumbkey.db.AppSettingsViewModel
import com.dessalines.thumbkey.ui.components.settings.GemButton
import com.dessalines.thumbkey.ui.components.settings.GemNavigationPreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
internal fun BackupSyncSettings(viewModel: AppSettingsViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sync = remember(context) { SyncCoordinator.get(context) }
    val settings = sync.settings
    val status by sync.status.collectAsState()
    val shared by viewModel.appSettings.observeAsState()
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var allowSensitiveBackup by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf<Configuration?>(null) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var editDeviceName by remember { mutableStateOf(false) }
    var editOverride by remember { mutableStateOf<DeviceSetting?>(null) }
    var showHistory by remember { mutableStateOf<List<File>?>(null) }
    var dismissedStatus by remember { mutableStateOf<SyncStatus?>(null) }
    var conflictChoices by remember(status) { mutableStateOf<Map<String, Side>>(emptyMap()) }
    val screen =
        remember(revision) {
            BackupScreenState(
                settings.account,
                settings.automatic,
                settings.needsAuthorization,
                settings.lastSuccess,
                settings.pending,
                settings.unmetered,
                settings.categories,
                sync.device.name,
                sync.device.overrides(),
            )
        }

    DisposableEffect(sync) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        settings.prefs.registerOnSharedPreferenceChangeListener(listener)
        sync.device.preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            settings.prefs.unregisterOnSharedPreferenceChangeListener(listener)
            sync.device.preferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    fun perform(
        failure: String,
        operation: suspend () -> Unit,
    ) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                operation()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                message = error.userMessage(failure)
            } finally {
                busy = false
            }
        }
    }

    val auth by remember(context) { lazy { DriveAuthorization(context) } }
    val googleResolution =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                perform("Google could not connect. Check Play services and OAuth registration.") {
                    val token = auth.resolve(requireNotNull(result.data)).accessToken ?: error("Missing authorization")
                    sync.connect(token)
                    dismissedStatus = null
                    sync.sync()
                }
            } else {
                message = "Google authorization was cancelled."
            }
        }
    val saveBackup =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                perform("Could not export the Keywi configuration.") {
                    withContext(Dispatchers.IO) {
                        requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { sync.export(it, allowSensitiveBackup) }
                    }
                    message = "Configuration exported."
                }
            }
        }
    val openBackup =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                perform("Could not read this backup. Use the legacy section for database ZIPs.") {
                    confirmRestore =
                        withContext(Dispatchers.IO) {
                            requireNotNull(context.contentResolver.openInputStream(uri)).use { sync.inspect(it) }
                        }
                }
            }
        }

    Section("Account")
    Text(
        screen.account?.email ?: "Local backups · Google Drive available for automatic sync",
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GemButton(
            enabled = !busy && (screen.account == null || screen.authorizationRequired),
            onClick = {
                perform("Google could not connect. Check Play services and the build’s OAuth registration.") {
                    val result = auth.request(screen.account?.email)
                    if (result.hasResolution()) {
                        googleResolution.launch(IntentSenderRequest.Builder(requireNotNull(result.pendingIntent)).build())
                    } else {
                        sync.connect(requireNotNull(result.accessToken))
                        dismissedStatus = null
                        sync.sync()
                    }
                }
            },
        ) { Text(if (screen.account == null) "Connect Google Drive" else "Reconnect") }
        if (screen.account != null) GemButton(onClick = { confirmDisconnect = true }, enabled = !busy) { Text("Disconnect") }
    }

    Section("Synchronization")
    val syncEnabled = screen.account != null && !screen.authorizationRequired
    SettingSwitch("Automatic sync", screen.automatic, syncEnabled && !busy) {
        settings.setAutomatic(it)
        SyncScheduling.refresh(context)
        if (it) SyncScheduling.changed(context)
    }
    SettingSwitch("Transfer media on unmetered connections", screen.unmetered, syncEnabled && !busy) {
        settings.setUnmetered(it)
        SyncScheduling.refresh(context)
    }
    val syncMessage =
        when (val current = status) {
            SyncStatus.Idle -> {
                if (screen.authorizationRequired) {
                    "Reconnect Google Drive to resume."
                } else if (screen.account !=
                    null
                ) {
                    "Drive connected."
                } else {
                    "Local backups available."
                }
            }

            SyncStatus.Running -> {
                "Synchronizing…"
            }

            SyncStatus.FirstSync -> {
                "Choose how to use the existing cloud configuration."
            }

            is SyncStatus.Conflicts -> {
                "${current.items.size} configuration conflicts need your input."
            }

            is SyncStatus.Error -> {
                current.message
            }
        }
    Text(syncMessage, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    if (screen.account != null) {
        val last = if (screen.lastSuccess == 0L) "Never" else formattedDate(screen.lastSuccess)
        Text("Last successful sync · $last", Modifier.padding(horizontal = 16.dp))
        if (screen.pending) Text("Local changes pending", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        GemButton(
            modifier = Modifier.padding(horizontal = 16.dp),
            enabled = syncEnabled && !busy && status != SyncStatus.Running,
            onClick = {
                dismissedStatus = null
                perform("Could not synchronize the configuration.") { sync.sync() }
            },
        ) { Text("Sync now") }
    }

    Section("Sync categories")
    SyncCategory.entries.forEach { category ->
        SettingSwitch(category.title, category in screen.categories, !busy && status != SyncStatus.Running) { enabled ->
            perform("Could not change the sync categories.") {
                sync.category(category, enabled)
                SyncScheduling.changed(context)
            }
        }
    }
    Text(
        "Custom actions may contain private text, URLs or Tasker task names. " +
            "Enable their category to send those definitions to Drive.",
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
    )

    Section("Device profile")
    GemNavigationPreference(title = { Text(screen.deviceName) }, summary = { Text("Edit this device’s name") }, onClick = {
        editDeviceName =
            true
    })
    DeviceSetting.entries.forEach { setting ->
        val localValue = screen.overrides.values[setting]
        val sharedValue = setting.shared(shared, context)
        GemNavigationPreference(
            title = { Text(setting.label) },
            summary = { Text(if (localValue == null) "Inherits $sharedValue" else "This device · $localValue · Shared · $sharedValue") },
            onClick = { editOverride = setting },
        )
    }
    GemButton(
        modifier = Modifier.padding(horizontal = 16.dp),
        onClick = { confirmReset = true },
        enabled = screen.overrides.values.isNotEmpty() && !busy,
    ) { Text("Reset all local overrides") }

    Section("Backup & restoration")
    SettingSwitch("Include sensitive definitions in manual backups and restores", allowSensitiveBackup, !busy) { allowSensitiveBackup = it }
    GemNavigationPreference(
        title = { Text("Export configuration") },
        summary = { Text("Choose where to save a Keywi ZIP") },
        onClick = { if (!busy) saveBackup.launch("Keywi-configuration.keywi.zip") },
    )
    GemNavigationPreference(title = { Text("Share exported configuration") }, onClick = {
        perform("Could not prepare the configuration for sharing.") {
            val uri =
                withContext(Dispatchers.IO) {
                    val directory = File(context.cacheDir, "configuration-share").apply { check(mkdirs() || isDirectory) }
                    directory
                        .listFiles()
                        .orEmpty()
                        .filter { System.currentTimeMillis() - it.lastModified() > 86_400_000 }
                        .forEach(File::delete)
                    val file = File(directory, "Keywi-${System.currentTimeMillis()}.keywi.zip")
                    file.outputStream().use { sync.export(it, allowSensitiveBackup) }
                    FileProvider.getUriForFile(context, "${context.packageName}.configuration", file)
                }
            context.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newUri(context.contentResolver, "Keywi configuration", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },
                    "Share Keywi backup",
                ),
            )
        }
    })
    GemNavigationPreference(
        title = { Text("Import configuration") },
        onClick = { if (!busy) openBackup.launch(arrayOf("application/zip", "application/octet-stream")) },
    )
    GemNavigationPreference(
        title = { Text("Backup history") },
        summary = { Text("Restore a previous local configuration") },
        onClick = { perform("Could not open backup history.") { showHistory = sync.history() } },
    )
    message?.let { Text(it, Modifier.padding(16.dp)) }

    if (confirmDisconnect) {
        Confirmation(
            "Disconnect Google Drive?",
            "Automatic sync will stop. Your Keywi configuration and local backup history stay on this device.",
            "Disconnect",
            { confirmDisconnect = false },
        ) {
            confirmDisconnect = false
            perform("Could not disconnect Google Drive.") { sync.disconnect() }
        }
    }
    if (confirmReset) {
        Confirmation("Reset all local overrides?", "This device will inherit the shared values again.", "Reset", { confirmReset = false }) {
            sync.device.reset()
            confirmReset = false
        }
    }
    if (editDeviceName) {
        var name by remember { mutableStateOf(screen.deviceName) }
        AlertDialog(
            onDismissRequest = { editDeviceName = false },
            title = { Text("Device name") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Device name") }) },
            confirmButton = {
                GemButton(onClick = {
                    sync.device.name = name
                    editDeviceName = false
                }) { Text("Save") }
            },
            dismissButton = { GemButton(onClick = { editDeviceName = false }) { Text("Cancel") } },
        )
    }
    editOverride?.let { setting ->
        val localValue = screen.overrides.values[setting]
        var value by remember(setting) { mutableStateOf((localValue ?: setting.shared(shared, context)).toString()) }
        val valid = value.toIntOrNull()?.takeIf { it in setting.range }
        AlertDialog(
            onDismissRequest = { editOverride = null },
            title = { Text(setting.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value,
                        { value = it },
                        singleLine = true,
                        label = { Text("Local value (${setting.range.first}–${setting.range.last})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    if (setting == DeviceSetting.POWER) {
                        Text("0 Unbridled · 1 Conserved · 2 Restricted · 3 Desperate", style = MaterialTheme.typography.bodySmall)
                    }
                    if (localValue != null) {
                        GemButton(onClick = {
                            sync.device.set(setting, null)
                            editOverride = null
                        }) { Text("Reset and inherit") }
                        GemButton(enabled = !busy, onClick = {
                            editOverride = null
                            perform("Could not promote the override.") { sync.promote(setting, localValue) }
                        }) { Text("Promote saved override to shared") }
                    }
                }
            },
            confirmButton = {
                GemButton(enabled = valid != null, onClick = {
                    sync.device.set(setting, valid)
                    editOverride = null
                }) { Text("Override this device") }
            },
            dismissButton = { GemButton(onClick = { editOverride = null }) { Text("Cancel") } },
        )
    }

    confirmRestore?.let { config ->
        Confirmation(
            "Restore this configuration?",
            "Keywi will replace the categories included in the backup and save a recovery copy first.",
            "Restore",
            { confirmRestore = null },
        ) {
            confirmRestore = null
            perform("Could not restore this configuration.") {
                sync.restore(config, allowSensitiveBackup)
                message = "Configuration restored."
            }
        }
    }
    showHistory?.let { history ->
        AlertDialog(
            onDismissRequest = { showHistory = null },
            title = { Text("Backup history") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (history.isEmpty()) Text("No recovery snapshots yet.")
                    for (file in history) {
                        GemNavigationPreference(
                            title = { Text(formattedDate(file.lastModified())) },
                            onClick = {
                                showHistory = null
                                perform("Could not read the recovery snapshot.") {
                                    confirmRestore = withContext(Dispatchers.IO) { file.inputStream().use { sync.inspect(it) } }
                                }
                            },
                        )
                    }
                }
            },
            confirmButton = { GemButton(onClick = { showHistory = null }) { Text("Close") } },
        )
    }

    if (dismissedStatus != status && !busy) {
        when (val current = status) {
            SyncStatus.FirstSync -> {
                AlertDialog(
                    onDismissRequest = { dismissedStatus = current },
                    title = { Text("Keywi configuration already exists in Drive") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Choose what to do with the selected categories. " +
                                    "Keywi saves a recovery copy before changing local settings.",
                            )
                            listOf(
                                InitialSync.RECONCILE to "Reconcile both configurations",
                                InitialSync.RESTORE to "Restore from Drive",
                                InitialSync.UPLOAD to "Replace cloud configuration with this device",
                            ).forEach { (choice, label) ->
                                GemButton(onClick = { perform("Could not complete first sync.") { sync.sync(choice) } }) { Text(label) }
                            }
                        }
                    },
                    confirmButton = { GemButton(onClick = { dismissedStatus = current }) { Text("Later") } },
                )
            }

            is SyncStatus.Conflicts -> {
                AlertDialog(
                    onDismissRequest = { dismissedStatus = current },
                    title = { Text("Resolve configuration conflicts") },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (conflict in current.items) {
                                ConflictItem(
                                    conflict,
                                    conflictChoices[conflict.key],
                                ) { conflictChoices = conflictChoices + (conflict.key to it) }
                            }
                        }
                    },
                    confirmButton = {
                        GemButton(enabled = conflictChoices.size == current.items.size, onClick = {
                            val choices = conflictChoices
                            perform("Could not apply these choices.") { sync.sync(current.initial, choices) }
                        }) { Text("Apply choices") }
                    },
                    dismissButton = { GemButton(onClick = { dismissedStatus = current }) { Text("Later") } },
                )
            }

            else -> {
                Unit
            }
        }
    }
}

private data class BackupScreenState(
    val account: com.dessalines.thumbkey.backup.DriveAccount?,
    val automatic: Boolean,
    val authorizationRequired: Boolean,
    val lastSuccess: Long,
    val pending: Boolean,
    val unmetered: Boolean,
    val categories: Set<SyncCategory>,
    val deviceName: String,
    val overrides: com.dessalines.thumbkey.backup.DeviceOverrides,
)

@Composable
private fun ConflictItem(
    conflict: SyncConflict,
    selected: Side?,
    choose: (Side) -> Unit,
) {
    val record = conflict.key.substringBefore('#')
    val cloudBranch = record.startsWith("branches/")
    val label = record.substringAfterLast('/').replace('_', ' ')
    val theme = record.contains("/theme/")
    val private = record.contains("PRIVATE/")

    fun describe(value: com.dessalines.thumbkey.backup.ConfigRecord?): String =
        when {
            value == null -> "Deleted"
            private -> "Private definition"
            theme || value.value is kotlinx.serialization.json.JsonPrimitive -> value.value.toString().take(60)
            else -> "Edited"
        }
    Text(label, style = MaterialTheme.typography.titleSmall)
    val first = if (cloudBranch) "Other cloud version" else "This device"
    for ((side, title) in listOf(
        Side.DEVICE to "$first · ${describe(conflict.device)}",
        Side.CLOUD to "Drive · ${describe(conflict.cloud)}",
    )) {
        GemButton(onClick = { choose(side) }) { Text(if (side == selected) "✓ $title" else title) }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun SettingSwitch(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    change: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked, change, enabled = enabled, modifier = Modifier.semantics { contentDescription = title })
    }
}

@Composable
private fun Confirmation(
    title: String,
    details: String,
    action: String,
    dismiss: () -> Unit,
    confirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = { Text(details) },
        confirmButton = { GemButton(onClick = confirm) { Text(action) } },
        dismissButton = { GemButton(onClick = dismiss) { Text("Cancel") } },
    )
}

private fun formattedDate(time: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))
