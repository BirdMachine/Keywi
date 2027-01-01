package com.dessalines.thumbkey.ui.components.settings.modifykeys

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.dessalines.thumbkey.db.AppSettingsViewModel
import com.dessalines.thumbkey.db.DEFAULT_KEYBOARD_LAYOUT
import com.dessalines.thumbkey.db.DEFAULT_KEY_MODIFICATIONS
import com.dessalines.thumbkey.db.KeyModificationsUpdate
import com.dessalines.thumbkey.effects.ActionSoundPreferences
import com.dessalines.thumbkey.effects.soundDirections
import com.dessalines.thumbkey.ui.components.keyboard.ActionGifPreferences
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionPreferences
import com.dessalines.thumbkey.ui.components.keyboard.AdvancedKeyWordPreferences
import com.dessalines.thumbkey.ui.components.keyboard.MachineCutLayouts
import com.dessalines.thumbkey.ui.components.keyboard.VisualRemapSlot
import com.dessalines.thumbkey.utils.KeyAction
import com.dessalines.thumbkey.utils.KeyC
import com.dessalines.thumbkey.utils.KeyDisplay
import com.dessalines.thumbkey.utils.KeyItemC
import com.dessalines.thumbkey.utils.KeyboardC
import com.dessalines.thumbkey.utils.KeyboardLayout
import com.dessalines.thumbkey.utils.KeyboardMode
import com.dessalines.thumbkey.ui.components.settings.GemSettingsTopAppBar
import com.dessalines.thumbkey.ui.components.settings.GemSettingsCard
import com.dessalines.thumbkey.ui.components.settings.GemButton as Button
import com.dessalines.thumbkey.ui.components.settings.GemChoiceChip as FilterChip
import com.dessalines.thumbkey.ui.components.settings.GemToggle
import com.dessalines.thumbkey.ui.components.settings.gemSettingsScaffoldColor
import com.dessalines.thumbkey.utils.getModifiedKeyboardDefinition
import com.dessalines.thumbkey.utils.getVisualTextOverride
import com.dessalines.thumbkey.utils.updateVisualTextOverride

private val MATRIX_GREEN = Color(0xFF52FF52)
private val MATRIX_DIM = Color(0xFF1FAE3B)
private val MATRIX_BLACK = Color(0xFF001006)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedKeyWordSelectionScreen(
    navController: NavController,
    appSettingsViewModel: AppSettingsViewModel,
) {
    val settings by appSettingsViewModel.appSettings.observeAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val softwareKeyboard = LocalSoftwareKeyboardController.current
    var styleMode by remember { mutableStateOf(true) }
    val layout =
        KeyboardLayout.entries.getOrElse(settings?.keyboardLayout ?: DEFAULT_KEYBOARD_LAYOUT) {
            KeyboardLayout.entries.first()
        }
    val yaml = settings?.keyModifications ?: DEFAULT_KEY_MODIFICATIONS
    var selectedMode by remember { mutableStateOf(KeyboardMode.MAIN) }
    var selectedRow by remember { mutableIntStateOf(0) }
    var selectedCol by remember { mutableIntStateOf(0) }
    var designGroupMode by remember { mutableStateOf(false) }
    var designKeys by remember { mutableStateOf(setOf("0:0")) }
    var correctionsEnabled by remember { mutableStateOf(SuggestionPreferences.correctionsEnabled(context)) }
    var showCurrentWord by remember { mutableStateOf(AdvancedKeyWordPreferences.showCurrentWord(context)) }
    var longPressAdd by remember { mutableStateOf(AdvancedKeyWordPreferences.longPressAddWord(context)) }
    var effectsHk by remember { mutableStateOf(false) }
    var editorMessage by remember { mutableStateOf<String?>(null) }

    val effectiveDefinition =
        if (yaml.isNotBlank()) {
            getModifiedKeyboardDefinition(layout, yaml) ?: layout.keyboardDefinition
        } else {
            layout.keyboardDefinition
        }
    val keyboard = effectiveDefinition.keyboardForMode(selectedMode)
    val selectedKey = keyboard?.arr?.getOrNull(selectedRow)?.getOrNull(selectedCol)
    val overrides = remember { mutableStateMapOf<VisualRemapSlot, String>() }

    fun dismissKeyboard() {
        focusManager.clearFocus()
        softwareKeyboard?.hide()
    }

    fun selectKey(
        row: Int,
        col: Int,
        longPress: Boolean = false,
    ) {
        dismissKeyboard()
        selectedRow = row
        selectedCol = col
        val id = "$row:$col"
        if (longPress) {
            styleMode = true
            designKeys = if (designGroupMode) designKeys + id else setOf(id)
            designGroupMode = true
        } else {
            designKeys =
                if (styleMode && designGroupMode) {
                    if (id in designKeys) designKeys - id else designKeys + id
                } else {
                    setOf(id)
                }
        }
        editorMessage = null
    }
    LaunchedEffect(Unit) { dismissKeyboard() }

    LaunchedEffect(layout.name, selectedMode, selectedRow, selectedCol, yaml) {
        overrides.clear()
        VisualRemapSlot.entries.forEach { slot ->
            overrides[slot] =
                runCatching {
                    getVisualTextOverride(yaml, layout.name, selectedMode, selectedRow, selectedCol, slot)
                }.getOrNull().orEmpty()
        }
    }

    Scaffold(
        containerColor = gemSettingsScaffoldColor(),
        topBar = { GemSettingsTopAppBar(text = "Keys & groups", navController = navController) },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .verticalScroll(scrollState)
                    .imePadding()
                    .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GemSettingsCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "KEYWI // MATRIX EDITOR",
                        color = MaterialTheme.colorScheme.primary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                    )
                    Text(
                        "Choose a key, then edit its appearance or switch to actions and character values.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Layout: ${layout.keyboardDefinition.title}",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(KeyboardMode.MAIN, KeyboardMode.SHIFTED, KeyboardMode.NUMERIC).forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = {
                                    dismissKeyboard()
                                    selectedMode = mode
                                    selectedRow = 0
                                    selectedCol = 0
                                    designKeys = setOf("0:0")
                                },
                                modifier = Modifier.weight(1f),
                                label = { Text(mode.name.lowercase(), fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                            )
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = styleMode,
                    onClick = {
                        dismissKeyboard()
                        styleMode = true
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text("Style keys & groups") },
                )
                FilterChip(
                    selected = !styleMode,
                    onClick = {
                        dismissKeyboard()
                        styleMode = false
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text("Actions & values") },
                )
            }
            if (styleMode) {
                SettingSwitchRow("Select multiple keys", designGroupMode, onCheckedChange = {
                    dismissKeyboard()
                    designGroupMode = it
                    designKeys = setOf("$selectedRow:$selectedCol")
                })
                Text(
                    "Long press a key, or enable Select multiple keys, then tap keys to style as a group.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    if (designGroupMode) {
                        "${designKeys.size} keys selected · tap a highlighted key to deselect"
                    } else {
                        "Single-key selection · tap any key below"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (designGroupMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            dismissKeyboard()
                            designKeys = emptySet()
                        }) { Text("Clear selection") }
                        TextButton(onClick = {
                            dismissKeyboard()
                            designKeys =
                                if (effectsHk) {
                                    MachineCutLayouts.touchMain.rows
                                        .flatMapIndexed { row, cells ->
                                            cells.indices.map { col -> "$row:$col" }
                                        }.toSet()
                                } else {
                                    keyboard
                                        ?.arr
                                        ?.flatMapIndexed { row, keys ->
                                            keys.indices.map { col -> "$row:$col" }
                                        }?.toSet()
                                        .orEmpty()
                                }
                        }) { Text("Select all") }
                    }
                }
            } else {
                Text(
                    "Actions edit one key at a time: choose its gesture, sound, GIF or Tasker task. Character fields change the text that key types.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !effectsHk, onClick = {
                    dismissKeyboard()
                    effectsHk = false
                    selectedRow = 0
                    selectedCol = 0
                    designKeys = setOf("0:0")
                }, modifier = Modifier.weight(1f), label = { Text("ME-Like matrix") })
                FilterChip(selected = effectsHk, onClick = {
                    dismissKeyboard()
                    effectsHk = true
                    selectedRow = 0
                    selectedCol = 0
                    designKeys = setOf("0:0")
                }, modifier = Modifier.weight(1f), label = { Text("HK-Like matrix") })
            }
            if (effectsHk) {
                HkEffectsMatrix(
                    selectedIds = if (styleMode && designGroupMode) designKeys else setOf("$selectedRow:$selectedCol"),
                    onSelect = { row, col -> selectKey(row, col) },
                    onLongSelect = { row, col -> selectKey(row, col, longPress = true) },
                )
            } else {
                keyboard?.let {
                    MatrixKeyboardPreview(
                        keyboard = it,
                        selectedRow = selectedRow,
                        selectedCol = selectedCol,
                        selectedIds = if (styleMode && designGroupMode) designKeys else setOf("$selectedRow:$selectedCol"),
                        onSelect = { row, col -> selectKey(row, col) },
                        onLongSelect = { row, col -> selectKey(row, col, longPress = true) },
                    )
                }
            }

            if (styleMode) {
                Text("Style selected keys", style = MaterialTheme.typography.titleMedium)
                com.dessalines.thumbkey.ui.components.settings.lookandfeel.KeyDesignOverrideEditor(
                    selectedIds = if (designGroupMode) designKeys else setOf("$selectedRow:$selectedCol"),
                    groupMode = designGroupMode,
                    selectedMode = selectedMode,
                    onSelectGroup = { ids ->
                        dismissKeyboard()
                        designGroupMode = true
                        designKeys = ids
                    },
                )
            } else {
                Text("Key actions & character values", style = MaterialTheme.typography.titleMedium)
                KeyEffectsAssignments(
                    keyId = if (effectsHk) "hk${selectedRow}_$selectedCol" else "key${selectedRow}_$selectedCol",
                    navController = navController,
                    hk = effectsHk,
                )

                if (!effectsHk) {
                    selectedKey?.let { key ->
                        KeyEditorSection(
                            title = "Character Values",
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "key${selectedRow}_$selectedCol",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Blank fields inherit the original character. Save values to apply text changes.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                RemapEditorGrid(key, overrides)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            runCatching {
                                                var nextYaml = yaml
                                                VisualRemapSlot.entries.forEach { slot ->
                                                    nextYaml =
                                                        updateVisualTextOverride(
                                                            yaml = nextYaml,
                                                            layoutName = layout.name,
                                                            mode = selectedMode,
                                                            row = selectedRow,
                                                            col = selectedCol,
                                                            slot = slot,
                                                            text = overrides[slot].orEmpty(),
                                                        )
                                                }
                                                appSettingsViewModel.updateKeyModifications(
                                                    KeyModificationsUpdate(id = 1, keyModifications = nextYaml),
                                                )
                                            }.onSuccess {
                                                editorMessage = "Overrides saved ✓"
                                            }.onFailure {
                                                editorMessage = "Could not save: ${it.message}"
                                            }
                                        },
                                    ) {
                                        Text("SAVE KEY")
                                    }
                                    Button(
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            VisualRemapSlot.entries.forEach { overrides[it] = "" }
                                            editorMessage = "Cleared in editor — tap SAVE KEY to restore originals."
                                        },
                                    ) {
                                        Text("CLEAR")
                                    }
                                }
                                editorMessage?.let {
                                    Text(it, color = MaterialTheme.colorScheme.primary, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }

                GemSettingsCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Current word + personal dictionary", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "This adds the unfinished word (like “scr”) to the left side of the suggestion strip, MessageEase-style.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        SettingSwitchRow(
                            title = "Offer spelling corrections",
                            checked = correctionsEnabled,
                            onCheckedChange = {
                                correctionsEnabled = it
                                SuggestionPreferences.setCorrectionsEnabled(context, it)
                            },
                        )
                        Text("Offline English dictionary. Corrections appear beside completions, and only replace text when tapped.", style = MaterialTheme.typography.bodySmall)
                        SettingSwitchRow(
                            title = "Show unfinished word in suggestions",
                            checked = showCurrentWord,
                            onCheckedChange = {
                                showCurrentWord = it
                                AdvancedKeyWordPreferences.setShowCurrentWord(context, it)
                            },
                        )
                        SettingSwitchRow(
                            title = "Long-press unfinished word → add to personal dictionary",
                            checked = longPressAdd,
                            enabled = showCurrentWord,
                            onCheckedChange = {
                                longPressAdd = it
                                AdvancedKeyWordPreferences.setLongPressAddWord(context, it)
                            },
                        )
                        Text(
                            "Long-press uses Android's user dictionary provider from the keyboard itself.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { navController.navigate("modifyKeys") },
                ) {
                    Text("OPEN RAW YAML KEY EDITOR")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        GemToggle(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange, description = title)
    }
}

@Composable
private fun MatrixKeyboardPreview(
    keyboard: KeyboardC,
    selectedRow: Int,
    selectedCol: Int,
    onSelect: (Int, Int) -> Unit,
    onLongSelect: (Int, Int) -> Unit,
    selectedIds: Set<String> = setOf("$selectedRow:$selectedCol"),
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MATRIX_BLACK),
        border = BorderStroke(1.dp, MATRIX_DIM),
        shape = CutCornerShape(8.dp),
    ) {
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            keyboard.arr.forEachIndexed { row, keys ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    keys.forEachIndexed { col, key ->
                        MatrixKey(
                            key = key,
                            selected = "$row:$col" in selectedIds,
                            modifier = Modifier.weight(key.widthMultiplier.toFloat().coerceAtLeast(1f)).testTag("key-matrix:$row:$col"),
                            onClick = { onSelect(row, col) },
                            onLongClick = { onLongSelect(row, col) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatrixKey(
    key: KeyItemC,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val borderColor = if (selected) MATRIX_GREEN else MATRIX_DIM.copy(alpha = 0.55f)
    Card(
        modifier =
            modifier
                .heightIn(min = 82.dp)
                .semantics { stateDescription = if (selected) "Selected" else "Not selected" }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF05240C) else Color(0xFF010804)),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        shape = CutCornerShape(5.dp),
    ) {
        Column(Modifier.padding(3.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            MatrixLabelRow(key.topLeft, key.top, key.topRight)
            MatrixLabelRow(key.left, key.center, key.right, centerBold = true)
            MatrixLabelRow(key.bottomLeft, key.bottom, key.bottomRight)
        }
    }
}

@Composable
private fun MatrixLabelRow(
    left: KeyC?,
    center: KeyC?,
    right: KeyC?,
    centerBold: Boolean = false,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        MatrixLabel(left, Modifier.weight(1f))
        MatrixLabel(center, Modifier.weight(1f), centerBold)
        MatrixLabel(right, Modifier.weight(1f))
    }
}

@Composable
private fun MatrixLabel(
    key: KeyC?,
    modifier: Modifier,
    bold: Boolean = false,
) {
    Text(
        text = keyLabel(key),
        modifier = modifier,
        color = if (bold) MATRIX_GREEN else MATRIX_GREEN.copy(alpha = 0.72f),
        fontFamily = FontFamily.Monospace,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontSize = if (bold) 16.sp else 10.sp,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

@Composable
private fun RemapEditorGrid(
    key: KeyItemC,
    overrides: MutableMap<VisualRemapSlot, String>,
) {
    val originals =
        mapOf(
            VisualRemapSlot.TOP_LEFT to keyLabel(key.topLeft),
            VisualRemapSlot.TOP to keyLabel(key.top),
            VisualRemapSlot.TOP_RIGHT to keyLabel(key.topRight),
            VisualRemapSlot.LEFT to keyLabel(key.left),
            VisualRemapSlot.CENTER to keyLabel(key.center),
            VisualRemapSlot.RIGHT to keyLabel(key.right),
            VisualRemapSlot.BOTTOM_LEFT to keyLabel(key.bottomLeft),
            VisualRemapSlot.BOTTOM to keyLabel(key.bottom),
            VisualRemapSlot.BOTTOM_RIGHT to keyLabel(key.bottomRight),
        )
    val rows =
        listOf(
            listOf(VisualRemapSlot.TOP_LEFT, VisualRemapSlot.TOP, VisualRemapSlot.TOP_RIGHT),
            listOf(VisualRemapSlot.LEFT, VisualRemapSlot.CENTER, VisualRemapSlot.RIGHT),
            listOf(VisualRemapSlot.BOTTOM_LEFT, VisualRemapSlot.BOTTOM, VisualRemapSlot.BOTTOM_RIGHT),
        )
    rows.forEach { slots ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            slots.forEach { slot ->
                OutlinedTextField(
                    value = overrides[slot].orEmpty(),
                    onValueChange = { overrides[slot] = it },
                    label = { Text(slot.name.lowercase().replace('_', ' '), fontSize = 9.sp) },
                    placeholder = { Text(originals[slot].orEmpty(), fontFamily = FontFamily.Monospace) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun keyLabel(key: KeyC?): String {
    if (key == null) return ""
    return when (val display = key.display) {
        is KeyDisplay.TextDisplay -> {
            display.text
        }

        is KeyDisplay.IconDisplay -> {
            "◈"
        }

        null -> {
            when (val action = key.action) {
                is KeyAction.CommitText -> action.text
                else -> action::class.simpleName?.take(3).orEmpty()
            }
        }
    }
}

private fun com.dessalines.thumbkey.utils.KeyboardDefinition.keyboardForMode(mode: KeyboardMode): KeyboardC? =
    when (mode) {
        KeyboardMode.MAIN -> {
            modes.main
        }

        KeyboardMode.SHIFTED -> {
            modes.shifted
        }

        KeyboardMode.NUMERIC -> {
            modes.numeric
        }

        KeyboardMode.CTRLED -> {
            modes.ctrled
        }

        KeyboardMode.ALTED -> {
            modes.alted
        }

        KeyboardMode.EMOJI -> {
            modes.emoji
        }

        KeyboardMode.KAOMOJI,
        KeyboardMode.CLIPBOARD,
        -> {
            null
        }
    }

/** Uses the live HK topology so the displayed cell IDs match runtime events. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HkEffectsMatrix(
    selectedIds: Set<String>,
    onSelect: (Int, Int) -> Unit,
    onLongSelect: (Int, Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("HK-Like key cells", style = MaterialTheme.typography.titleMedium)
        MachineCutLayouts.touchMain.rows.forEachIndexed { row, cells ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                cells.forEachIndexed { col, cell ->
                    Card(
                        modifier =
                            Modifier
                                .weight(cell.width)
                                .heightIn(min = 42.dp)
                                .semantics { stateDescription = if ("$row:$col" in selectedIds) "Selected" else "Not selected" }
                                .combinedClickable(
                                    onClick = { onSelect(row, col) },
                                    onLongClick = { onLongSelect(row, col) },
                                ),
                        border =
                            BorderStroke(
                                if ("$row:$col" in selectedIds) 2.dp else 1.dp,
                                if ("$row:$col" in selectedIds) MATRIX_GREEN else MATRIX_DIM,
                            ),
                    ) {
                        Text(
                            cell.label,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            textAlign = TextAlign.Center,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Text(
            "Effects use HK-Like cell positions across symbol / control layers. Appearance uses the same row:column positions as other cuts.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun KeyEffectsAssignments(
    keyId: String,
    navController: NavController,
    hk: Boolean,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var sounds by remember { mutableStateOf(ActionSoundPreferences.get(context)) }
    remember(context) { ActionGifPreferences.load(context) }
    val gifs = ActionGifPreferences.current
    var direction by remember(hk) { mutableStateOf("CENTER") }
    val assignmentKey = "$keyId:$direction"
    KeyEditorSection(title = "Gesture Actions") {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(keyId, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            Text(
                "Choose a gesture, then assign a clip from either pack. Changes save immediately. Inherit follows your global direction / playback rules.",
                style = MaterialTheme.typography.bodySmall,
            )
            val rows = if (hk) listOf(listOf("CENTER", "HOLD")) else soundDirections.take(9).chunked(3) + listOf(listOf("HOLD"))
            rows.forEach { gestures ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    gestures.forEach { gesture ->
                        FilterChip(
                            selected = direction == gesture,
                            onClick = { direction = gesture },
                            modifier = Modifier.weight(1f),
                            label = { Text(gestureLabel(gesture), fontSize = 11.sp) },
                        )
                    }
                }
            }
            TaskerKeyAssignments(keyId = keyId, direction = direction)
            EffectAssignmentMenu(
                title = "Sound",
                selectedId = sounds.keys[assignmentKey],
                options = sounds.clips.mapIndexed { i, clip -> clip.id to "${i + 1}. ${clip.name}" },
                onSelect = { id ->
                    ActionSoundPreferences.assignKey(context, keyId, direction, id)
                    sounds = ActionSoundPreferences.get(context)
                },
            )
            EffectAssignmentMenu(
                title = "GIF / PNG",
                selectedId = gifs.keyAssignments[assignmentKey],
                options = gifs.assets.mapIndexed { i, asset -> asset.id to "${i + 1}. ${asset.name}" },
                onSelect = { id ->
                    val current = ActionGifPreferences.current
                    val assignments =
                        current.keyAssignments.toMutableMap().apply {
                            if (id == null) remove(assignmentKey) else put(assignmentKey, id)
                        }
                    ActionGifPreferences.save(context, current.copy(keyAssignments = assignments))
                },
            )
            Text(
                "Sound: ${if (sounds.enabled) "enabled" else "off"} · GIF overlays: ${if (gifs.enabled) "enabled" else "off"}",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { navController.navigate("keypressSounds") }) { Text("Sound pack") }
                TextButton(onClick = { navController.navigate("typingOverlay") }) { Text("GIF pack") }
            }
        }
    }
}

@Composable
private fun EffectAssignmentMenu(
    title: String,
    selectedId: String?,
    options: List<Pair<String, String>>,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = options.firstOrNull { it.first == selectedId }
    Box {
        Button(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$title: ${if (selectedId == null) "Inherit" else selected?.second ?: "Missing clip"}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Inherit / clear assignment") }, onClick = {
                onSelect(null)
                expanded = false
            })
            options.forEach { (id, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    onSelect(id)
                    expanded = false
                })
            }
        }
    }
    selectedId?.let { Text("Clip ID: $it", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall) }
    if (options.isEmpty()) Text("Import clips in the $title pack to assign them here.", style = MaterialTheme.typography.bodySmall)
}

private fun gestureLabel(direction: String): String =
    when (direction) {
        "TOP_LEFT" -> "↖ up left"
        "TOP" -> "↑ up"
        "TOP_RIGHT" -> "↗ up right"
        "LEFT" -> "← left"
        "CENTER" -> "● tap"
        "RIGHT" -> "→ right"
        "BOTTOM_LEFT" -> "↙ down left"
        "BOTTOM" -> "↓ down"
        "BOTTOM_RIGHT" -> "↘ down right"
        else -> "◷ hold"
    }
