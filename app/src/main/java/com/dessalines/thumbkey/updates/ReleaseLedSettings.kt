package com.dessalines.thumbkey.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.ui.components.settings.GemNavigationPreference
import com.dessalines.thumbkey.ui.components.settings.gemSectionModifier

@Composable
internal fun ReleaseLedSettings() {
    val context = LocalContext.current
    val settings = rememberLedSettings(context)
    val prefs = releaseLedPrefs(context)
    var customColor by remember(settings.color) {
        mutableStateOf(if (settings.color == "random") "" else settings.color)
    }
    Column(gemSectionModifier(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Release LED", style = MaterialTheme.typography.titleLarge)
        Text(
            "A tiny light in the app header and Tool Deck title for new releases. " +
                "Optional online checks contact only the selected release source, never sending what you type.",
        )
        GemNavigationPreference(
            title = { Text("Show release LED") },
            showChevron = false,
            widgetContainer = {
                Switch(checked = settings.enabled, onCheckedChange = { prefs.edit().putBoolean("enabled", it).apply() })
            },
        )
        Text("Track releases from", style = MaterialTheme.typography.titleMedium)
        ReleaseSource.entries.forEach { source ->
            GemNavigationPreference(
                title = { Text(if (source == ReleaseSource.GITHUB) "GitHub" else "Google Play") },
                summary = {
                    Text(
                        if (source == ReleaseSource.GITHUB) "Public stable APK releases"
                        else "Updates available to your Play Store installation",
                    )
                },
                selected = settings.source == source,
                showChevron = false,
                onClick = { prefs.edit().putString("source", source.name).apply() },
            )
        }
        Text("Light color", style = MaterialTheme.typography.titleMedium)
        GemNavigationPreference(
            title = { Text("Random color") },
            selected = settings.color == "random",
            showChevron = false,
            onClick = { prefs.edit().putString("color", "random").apply() },
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = customColor,
                onValueChange = { customColor = it.removePrefix("#").take(6) },
                modifier = Modifier.weight(1f),
                label = { Text("Custom RGB hex") },
                singleLine = true,
                prefix = { Text("#") },
            )
            Button(
                enabled = customColor.matches(Regex("[0-9a-fA-F]{6}")),
                onClick = { prefs.edit().putString("color", customColor.uppercase()).apply() },
            ) { Text("Set") }
        }
        Text("Tap the lit LED for release info; tap again to open your update source. Hold to dismiss that version only.", style = MaterialTheme.typography.bodySmall)
    }
}
