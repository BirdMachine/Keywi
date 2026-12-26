package com.dessalines.thumbkey.ui.components.keyboard

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The saved order is shared by the diamond's swipe cycle and all picker styles. */
internal fun availableToolbarPages(
    configured: List<ToolbarPage>,
    canOfferInputPalettes: Boolean,
): List<ToolbarPage> = configured.filter {
    canOfferInputPalettes || it == ToolbarPage.CHARACTERS || it == ToolbarPage.QUICK_SETTINGS
}.ifEmpty { listOf(ToolbarPage.CHARACTERS) }

internal fun nextToolbarPage(pages: List<ToolbarPage>, current: ToolbarPage, delta: Int): ToolbarPage {
    if (pages.isEmpty()) return ToolbarPage.CHARACTERS
    val index = pages.indexOf(current)
    return if (index < 0) pages.first() else pages[Math.floorMod(index + delta, pages.size)]
}

internal fun toolDeckColumns(style: ToolDeckStyle, widthDp: Float): Int = when {
    style == ToolDeckStyle.ANCHORED_LIST -> 1
    widthDp >= 800f -> 5
    widthDp >= 580f -> 3
    widthDp >= 280f -> 2
    else -> 1
}

@Composable
internal fun rememberToolDeckStyle(): ToolDeckStyle {
    val context = LocalContext.current
    var style by remember(context) { mutableStateOf(ToolbarViewPreferences.pickerStyle(context)) }
    DisposableEffect(context) {
        val preferences = context.getSharedPreferences(ToolbarViewPreferences.PREFS, Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            style = ToolbarViewPreferences.pickerStyle(context)
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return style
}

/**
 * Render above the existing measured body; callers must use matchParentSize.
 * No Popup, secondary IME window, animation-driven size or focus change.
 */
@Composable
internal fun ToolDeckOverlay(
    style: ToolDeckStyle,
    pages: List<ToolbarPage>,
    selected: ToolbarPage,
    suggestionsEnabled: Boolean,
    onSuggestionsChanged: (Boolean) -> Unit,
    onSelect: (ToolbarPage) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ToolPageTheme {
        BoxWithConstraints(modifier.clipToBounds().testTag("tool-deck-overlay")) {
            Box(
                Modifier.matchParentSize()
                    .background(Color.Black.copy(alpha = .55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                        onClickLabel = "Dismiss tool picker",
                    ).semantics { contentDescription = "Dismiss tool picker" },
            )
            val panel = when (style) {
                ToolDeckStyle.FULL_DECK -> Modifier.fillMaxSize()
                ToolDeckStyle.FLOATING_GRID -> Modifier.align(Alignment.TopCenter).padding(8.dp)
                    .widthIn(max = 520.dp).fillMaxWidth().heightIn(max = (maxHeight - 16.dp).coerceAtLeast(0.dp))
                ToolDeckStyle.ANCHORED_LIST -> Modifier.align(Alignment.TopEnd).padding(6.dp)
                    .widthIn(max = 300.dp).fillMaxWidth().heightIn(max = (maxHeight - 12.dp).coerceAtLeast(0.dp))
            }
            // A tap on the panel's background must not dispatch to the underlying editor or scrim.
            BoxWithConstraints(
                panel.clip(RoundedCornerShape(if (style == ToolDeckStyle.FULL_DECK) 0.dp else 14.dp))
                    .toolPageBackground()
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .testTag("tool-deck-panel"),
            ) {
                val columnCount = toolDeckColumns(style, (maxWidth.value - 20f).coerceAtLeast(0f))
                Column(
                    Modifier.fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "CHOOSE A TOOL",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    pages.chunked(columnCount).forEachIndexed { rowIndex, row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEachIndexed { columnIndex, page ->
                                ToolPageSurface(
                                    onClick = { onSelect(page) },
                                    modifier = Modifier.weight(1f),
                                    selected = page == selected,
                                    designId = "tool-deck",
                                    sequenceIndex = rowIndex * columnCount + columnIndex,
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(page.icon, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            page.title,
                                            modifier = Modifier.weight(1f),
                                            fontWeight = if (page == selected) FontWeight.Bold else FontWeight.Normal,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        if (page == selected) Text("✓", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            repeat(columnCount - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Suggestions", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = suggestionsEnabled,
                            onCheckedChange = onSuggestionsChanged,
                            modifier = Modifier.semantics { contentDescription = "Suggestions" },
                        )
                    }
                    Text(
                        "Choose a tool or tap the diamond again to close.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
