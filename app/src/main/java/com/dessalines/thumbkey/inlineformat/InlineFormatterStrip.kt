package com.dessalines.thumbkey.inlineformat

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
import com.dessalines.thumbkey.emoji.EmojiShortcodeEditor
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun InlineFormatterStrip(ime: IMEService, visible: Boolean) {
    val session = ime.inlineFormatter
    var opening by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(ime, visible) {
        opening = false
        dismissed = false
        if (!visible) {
            session.reset()
            return@LaunchedEffect
        }
        while (isActive) {
            if (!ime.isInputViewShown || !InlineFormatterPreferences.enabled(ime) ||
                !EmojiShortcodeEditor.allowed(ime.inputContext)) {
                session.reset()
                opening = false
                dismissed = false
            } else {
                val matches = !session.active && session.opening(
                    ime.activeInputConnectionOrNull(), InlineFormatterPreferences.trigger(ime),
                )
                if (!matches) dismissed = false
                opening = matches && !dismissed
            }
            delay(100)
        }
    }

    if (!visible || (!opening && !session.active)) return
    Surface(
        modifier = Modifier.fillMaxWidth().height(42.dp).testTag("inline-formatter-strip"),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InlineFormatStyle.entries.forEach { style ->
                    Text(
                        text = style.preview,
                        color = if (session.style == style) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .semantics { contentDescription = style.label }
                            .clickable {
                                if (ime.isInputViewShown && InlineFormatterPreferences.enabled(ime) &&
                                    EmojiShortcodeEditor.allowed(ime.inputContext)) {
                                    session.choose(ime.activeInputConnectionOrNull(), InlineFormatterPreferences.trigger(ime),
                                        style, InlineFormatterPreferences.oneWord(ime))
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            Text(
                text = "×",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .semantics { contentDescription = "Close formatter" }
                    .clickable {
                        session.reset()
                        dismissed = true
                        opening = false
                    }
                    .padding(horizontal = 15.dp, vertical = 6.dp),
            )
        }
    }
}
