package com.dessalines.thumbkey.ui.components.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.R

private data class StarterCard(val id: String, val name: String, val detail: String, val preview: Int)

private val starterCards = listOf(
    StarterCard("builtin-prism-tide", "Prism Tide", "Rainbow · animated", R.drawable.starter_prism_preview),
    StarterCard("builtin-obsidian-tide", "Obsidian Tide", "Black oil · animated", R.drawable.starter_obsidian_preview),
    StarterCard("builtin-graphite-mist", "Graphite Mist", "Slate grey · still", R.drawable.starter_graphite_preview),
    StarterCard("builtin-graphite-mist-light", "Graphite Mist Light", "Pale grey · still", R.drawable.starter_graphite_light_preview),
)

/** Example imagery is static so onboarding never launches multiple GIF decoders. */
@Composable
internal fun StarterThemeGallery(onChoose: (String?) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(starterCards.first().id) }
    val chosen = starterCards.firstOrNull { it.id == selected } ?: starterCards.first()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Pick a starting theme", style = MaterialTheme.typography.headlineSmall)
        Text("A little keyboard atmosphere. Choose a look to start with; you can change it anytime.", style = MaterialTheme.typography.bodyMedium)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            starterCards.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { card ->
                        val picked = chosen.id == card.id
                        val shape = RoundedCornerShape(12.dp)
                        Surface(
                            modifier = Modifier.weight(1f).clip(shape).selectable(
                                selected = picked,
                                role = Role.RadioButton,
                                onClick = { selected = card.id },
                            ).testTag("starter-theme:${card.id}"),
                            shape = shape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(if (picked) 2.dp else 1.dp, if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(Modifier.padding(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Image(
                                    painter = painterResource(card.preview),
                                    contentDescription = "${card.name} keyboard example",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(360f / 265f).clip(RoundedCornerShape(6.dp)),
                                )
                                Text(card.name, style = MaterialTheme.typography.titleSmall)
                                Text(card.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (picked) {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                        Text("✓ Selected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Button(modifier = Modifier.fillMaxWidth(), onClick = { onChoose(chosen.id) }) {
            Text("Use ${chosen.name}")
        }
        TextButton(modifier = Modifier.fillMaxWidth(), onClick = { onChoose(null) }) {
            Text("Keep current look")
        }
    }
}
