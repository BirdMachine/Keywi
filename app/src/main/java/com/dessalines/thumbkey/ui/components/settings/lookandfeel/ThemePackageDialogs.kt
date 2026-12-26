package com.dessalines.thumbkey.ui.components.settings.lookandfeel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.ui.components.keyboard.ThemeImportMode
import com.dessalines.thumbkey.ui.components.keyboard.ThemePackageGroup

@Composable
internal fun ThemeExportSelectionDialog(
    onDismiss: () -> Unit,
    onConfirm: (Set<ThemePackageGroup>) -> Unit,
) {
    var groups by remember { mutableStateOf(ThemePackageGroup.entries.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose theme settings to export") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                Text("All groups are included by default. Uncheck anything you want to leave out, including its media files.")
                ThemePackageGroup.entries.forEach { group ->
                    Row(
                        modifier = Modifier.fillMaxWidth().toggleable(
                            value = group in groups,
                            role = Role.Checkbox,
                            onValueChange = { checked -> groups = if (checked) groups + group else groups - group },
                        ).padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = group in groups, onCheckedChange = null)
                        Column {
                            Text(group.title)
                            Text(group.description, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = groups.isNotEmpty(), onClick = { onConfirm(groups) }) { Text("Choose export file") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun ThemeImportModeDialog(
    onDismiss: () -> Unit,
    onChoose: (ThemeImportMode) -> Unit,
) {
    var mode by remember { mutableStateOf(ThemeImportMode.COMPLETE) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How should missing settings be handled?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Both options create a new saved theme. Your active theme is unchanged until you select Apply. Older full-theme files import as before.")
                ThemeImportMode.entries.forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth().selectable(
                            selected = option == mode,
                            role = Role.RadioButton,
                            onClick = { mode = option },
                        ).padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == mode, onClick = null)
                        Column {
                            Text(if (option == ThemeImportMode.COMPLETE) "Complete theme" else "Apply over current")
                            Text(
                                if (option == ThemeImportMode.COMPLETE) "Use Keywi defaults for omitted settings."
                                else "Copy current values, then replace only the included settings in the new theme.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onChoose(mode) }) { Text("Choose import file") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
