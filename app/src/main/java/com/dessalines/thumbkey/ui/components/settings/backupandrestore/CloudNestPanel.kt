package com.dessalines.thumbkey.ui.components.settings.backupandrestore

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.backup.AuthorizationRequired
import com.dessalines.thumbkey.backup.CloudNestResult
import com.dessalines.thumbkey.backup.InitialSync
import com.dessalines.thumbkey.backup.ManualCloudNest
import com.dessalines.thumbkey.backup.Side
import com.dessalines.thumbkey.backup.SyncConflict
import com.dessalines.thumbkey.backup.WebDavProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch


@Composable
internal fun CloudNestPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nest = remember(context) { ManualCloudNest(context) }
    var endpoint by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    // Deliberately session-only: not rememberSaveable, a preference, or part of any archive.
    var password by remember { mutableStateOf("") }
    var includePrivate by remember { mutableStateOf(false) }
    var includeDevice by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var restorePrevious by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf(false) }
    var initial by remember { mutableStateOf<InitialSync?>(null) }
    var conflicts by remember { mutableStateOf<List<SyncConflict>>(emptyList()) }
    var choices by remember { mutableStateOf<Map<String, Side>>(emptyMap()) }

    fun runOperation(operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = "Working…"
        scope.launch {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (error: AuthorizationRequired) {
                message = "WebDAV access denied. Check the account, app password and folder permissions."
            } catch (error: Exception) {
                // Avoid printing request URLs, credentials, server bodies or exception stack traces.
                message = when (error) {
                    is IllegalArgumentException, is com.dessalines.thumbkey.backup.RetrySync ->
                        error.message.orEmpty().take(180)
                    else -> "Couldn't finish the operation. Check the network, folder and storage and try again."
                }
            } finally {
                busy = false
            }
        }
    }

    fun sync() {
        runOperation {
            first = false
            conflicts = emptyList()
            when (val result = nest.sync(WebDavProvider(endpoint, username, password), includePrivate, initial, choices)) {
                CloudNestResult.ChooseInitial -> {
                    first = true
                    message = "Existing cloud configuration found. Choose how to start."
                }
                is CloudNestResult.Conflicts -> {
                    conflicts = result.conflicts
                    message = "Conflicting settings need your choice before continuing."
                }
                CloudNestResult.Synced -> {
                    message = "Sync completed. Device-only size, vibration and power settings stayed here."
                    initial = null
                    choices = emptyMap()
                }
            }
        }
    }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) runOperation {
            nest.export(uri, includePrivate, includeDevice)
            message = "Portable configuration saved."
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restoreUri = uri }

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Cloud Nest • portable configuration")
        Text("Transfers layouts, themes, effects, tools and supported preferences. Never includes clipboard history, learned typing, account credentials or Tasker authorization tokens.")
        Row {
            Checkbox(checked = includePrivate, onCheckedChange = { includePrivate = it }, enabled = !busy)
            Text("Include private custom boards, remaps, snippets, Tasker actions and URLs (shared with the chosen storage provider).")
        }
        Row {
            Checkbox(checked = includeDevice, onCheckedChange = { includeDevice = it }, enabled = !busy)
            Text("Include device sizing, vibration and performance in portable files (cloud sync never changes these).")
        }
        Button(onClick = { export.launch("${System.currentTimeMillis()}-keywi-configuration.zip") }, enabled = !busy) { Text("Export portable configuration") }
        Button(onClick = { import.launch(arrayOf("application/zip", "application/octet-stream")) }, enabled = !busy) { Text("Import portable configuration") }
        TextButton(onClick = { restorePrevious = true }, enabled = !busy) { Text("Undo last configuration restore") }
        Text("Direct WebDAV / Nextcloud sync")
        Text("Create a dedicated folder on your own WebDAV server first. Enter its HTTPS folder URL, account and app password. This is on-demand two-way sync, not background sync. Files can be read by your hosting provider; they are not end-to-end encrypted. Use a private folder. Passwords are never saved.")
        OutlinedTextField(value = endpoint, onValueChange = { endpoint = it; initial = null; choices = emptyMap() }, enabled = !busy, singleLine = true, label = { Text("HTTPS folder URL") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = username, onValueChange = { username = it; initial = null; choices = emptyMap() }, enabled = !busy, singleLine = true, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = password, onValueChange = { password = it }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), enabled = !busy, singleLine = true, label = { Text("App password") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { initial = null; choices = emptyMap(); sync() }, enabled = !busy && endpoint.isNotBlank() && username.isNotBlank() && password.isNotBlank()) { Text("Sync now") }
        if (message.isNotBlank()) Text(message)
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Restore this configuration?") },
            text = { Text("Selected settings and themes will be replaced by the file. A pre-restore snapshot is kept locally. Only import files from a source you trust.") },
            confirmButton = { TextButton(onClick = { restoreUri = null; runOperation { nest.restore(uri, includePrivate, includeDevice); message = "Configuration restored. Reopen settings and keyboard to refresh." } }) { Text("Restore") } },
            dismissButton = { TextButton(onClick = { restoreUri = null }) { Text("Cancel") } },
        )
    }
    if (restorePrevious) {
        AlertDialog(
            onDismissRequest = { restorePrevious = false },
            title = { Text("Restore previous local configuration?") },
            text = { Text("Revert to the last local pre-restore snapshot. This does not contact the cloud; a later sync may reconcile the changes.") },
            confirmButton = { TextButton(onClick = { restorePrevious = false; runOperation { nest.restorePrevious(); message = "Previous local configuration restored." } }) { Text("Restore previous") } },
            dismissButton = { TextButton(onClick = { restorePrevious = false }) { Text("Cancel") } },
        )
    }
    if (first) {
        AlertDialog(
            onDismissRequest = { first = false },
            title = { Text("Connect to an existing nest") },
            text = {
                Column {
                    Text("Choose how to handle differences. Previous cloud revisions are retained.")
                    TextButton(onClick = { initial = InitialSync.RESTORE; sync() }) { Text("Restore cloud settings to this device") }
                    TextButton(onClick = { initial = InitialSync.UPLOAD; sync() }) { Text("Use this device's settings in cloud") }
                    TextButton(onClick = { initial = InitialSync.RECONCILE; sync() }) { Text("Reconcile both") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { first = false }) { Text("Cancel") } },
        )
    }
    if (conflicts.isNotEmpty()) {
        val conflict = conflicts.first()
        AlertDialog(
            onDismissRequest = { conflicts = emptyList(); initial = null; choices = emptyMap() },
            title = { Text("Choose setting (${conflicts.size} remaining)") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(conflict.key.substringBefore('#').takeLast(180))
                    Text("This device: ${conflict.device?.value?.toString()?.take(200) ?: "Removed"}")
                    Text("Cloud: ${conflict.cloud?.value?.toString()?.take(200) ?: "Removed"}")
                }
            },
            confirmButton = { TextButton(onClick = { choices = choices + (conflict.key to Side.DEVICE); sync() }) { Text("Use device") } },
            dismissButton = { TextButton(onClick = { choices = choices + (conflict.key to Side.CLOUD); sync() }) { Text("Use cloud") } },
        )
    }
}
