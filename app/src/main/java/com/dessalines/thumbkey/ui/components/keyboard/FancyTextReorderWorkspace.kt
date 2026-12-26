package com.dessalines.thumbkey.ui.components.keyboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Move just the visible styles through their existing slots. Hidden styles and styles in
 * other categories retain their exact positions in the full saved ordering.
 */
internal fun moveVisibleFormattingStyle(
    fullOrder: List<String>,
    visibleIds: Set<String>,
    styleId: String,
    delta: Int,
): List<String> {
    val visible = fullOrder.filter { it in visibleIds }
    val from = visible.indexOf(styleId)
    if (from < 0 || delta == 0) return fullOrder
    val target = (from + delta).coerceIn(0, visible.lastIndex)
    if (target == from) return fullOrder
    val moved = visible.toMutableList().apply { add(target, removeAt(from)) }
    val iterator = moved.iterator()
    return fullOrder.map { if (it in visibleIds) iterator.next() else it }
}

private data class FormattingDrag(val id: String, val from: Int, val target: Int)

/**
 * Draft-only reorder UI deliberately does not receive the editor apply callback.
 * Drag handles move on release (and highlight the indicated destination while dragging).
 * The surrounding list remains scrollable via any non-handle area.
 */
@Composable
internal fun FancyTextReorderWorkspace(
    styles: List<FancyTextFormatter.Style>,
    onMove: (String, Int) -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var drag by remember { mutableStateOf<FormattingDrag?>(null) }
    val latestMove by rememberUpdatedState(onMove)
    val stride = with(LocalDensity.current) { 54.dp.toPx() }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("REORDER", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            TextButton(onClick = onCancel) { Text("Cancel") }
            TextButton(onClick = onDone) { Text("Done") }
        }
        Text(
            if (styles.isEmpty()) "No visible styles to arrange." else "Drag a handle or use arrows. Done saves the order.",
            style = MaterialTheme.typography.bodySmall,
        )
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            styles.forEachIndexed { index, style ->
                key(style.id) {
                    val selected = drag?.id == style.id
                    val dropTarget = drag?.target == index && drag?.from != index
                    val colors = MaterialTheme.colorScheme
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected || dropTarget) colors.primary.copy(alpha = .17f) else colors.surface.copy(alpha = .86f),
                        contentColor = colors.onSurface,
                        border = BorderStroke(1.dp, if (selected || dropTarget) colors.primary else colors.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .semantics { contentDescription = "Drag ${style.title} to reorder" }
                                    .pointerInput(style.id, index, styles.size, stride) {
                                        var distance = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                distance = 0f
                                                drag = FormattingDrag(style.id, index, index)
                                            },
                                            onDragCancel = { drag = null },
                                            onDragEnd = {
                                                val active = drag
                                                drag = null
                                                if (active != null && active.id == style.id) {
                                                    latestMove(active.id, active.target - active.from)
                                                }
                                            },
                                            onVerticalDrag = { change, amount ->
                                                change.consume()
                                                distance += amount
                                                val target = (index + (distance / stride).roundToInt()).coerceIn(0, styles.lastIndex)
                                                drag = FormattingDrag(style.id, index, target)
                                            },
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("⠿", style = MaterialTheme.typography.titleLarge)
                            }
                            Text(
                                text = if (dropTarget) "Drop here · ${style.title}" else style.title,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ReorderArrow("↑", "Move ${style.title} up", index > 0 && drag == null) { onMove(style.id, -1) }
                            ReorderArrow("↓", "Move ${style.title} down", index < styles.lastIndex && drag == null) { onMove(style.id, 1) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReorderArrow(glyph: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else .38f),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
