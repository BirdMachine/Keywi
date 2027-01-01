package com.dessalines.thumbkey.emoji

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.IMEService
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Keep the regular keyboard usable while filtering. No editor text is captured or rewritten while searching. */
@Composable
fun EmojiShortcodeStrip(ime: IMEService, active: Boolean) {
    var suggestions by remember { mutableStateOf<EmojiShortcodeSearch.Suggestions?>(null) }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(ime, active) {
        suggestions = null
        dismissed = false
        if (!active || !EmojiShortcodePreferences.enabled(ime)) return@LaunchedEffect
        while (isActive) {
            if (!ime.isInputViewShown || !EmojiShortcodeEditor.allowed(ime.inputContext)) {
                suggestions = null
                dismissed = false
            } else {
                val result = EmojiShortcodeEditor.read(ime.activeInputConnectionOrNull(), EmojiShortcodePreferences.trigger(ime))
                if (result == null) dismissed = false
                suggestions = if (dismissed) null else result
            }
            delay(100)
        }
    }

    if (!active) return
    val current = suggestions ?: return
    Surface(
        modifier = Modifier.fillMaxWidth().height(42.dp).testTag("emoji-shortcode-strip"),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (current.matches.isEmpty()) {
                    Text("No emoji matches", modifier = Modifier.padding(horizontal = 12.dp))
                }
                current.matches.forEach { match ->
                    Text(
                        text = match.emoji,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .semantics { contentDescription = match.alias.replace('_', ' ') }
                            .clickable {
                                if (ime.isInputViewShown && EmojiShortcodePreferences.enabled(ime) && EmojiShortcodeEditor.allowed(ime.inputContext)) {
                                    EmojiShortcodeEditor.replace(ime.activeInputConnectionOrNull(), current, match, EmojiShortcodePreferences.trigger(ime))
                                }
                                dismissed = true
                                suggestions = null
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            Text(
                text = "×",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .semantics { contentDescription = "Dismiss emoji search" }
                    .clickable {
                        dismissed = true
                        suggestions = null
                    }
                    .padding(horizontal = 15.dp, vertical = 6.dp),
            )
        }
    }
}
