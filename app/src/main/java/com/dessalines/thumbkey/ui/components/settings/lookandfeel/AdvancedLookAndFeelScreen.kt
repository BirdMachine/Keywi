package com.dessalines.thumbkey.ui.components.settings.lookandfeel

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import com.dessalines.thumbkey.ui.components.settings.GlassRailDensity
import com.dessalines.thumbkey.ui.components.settings.GlassRailIntensity
import com.dessalines.thumbkey.ui.components.settings.GlassRailPattern
import com.dessalines.thumbkey.ui.components.settings.GlassRailPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.dessalines.thumbkey.ui.components.settings.GemGlassSlider as Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.dessalines.thumbkey.ui.components.keyboard.AdvancedKeyWordPreferences
import com.dessalines.thumbkey.ui.components.keyboard.BackdropMode
import com.dessalines.thumbkey.ui.components.keyboard.BackdropPreset
import com.dessalines.thumbkey.ui.components.keyboard.BackdropThemePreferences
import com.dessalines.thumbkey.ui.components.keyboard.BackdropThemeState
import com.dessalines.thumbkey.ui.components.keyboard.BackdropVisualLayer
import com.dessalines.thumbkey.ui.components.keyboard.CUSTOM_THEME_ID
import com.dessalines.thumbkey.ui.components.keyboard.FontPreferences
import com.dessalines.thumbkey.ui.components.keyboard.GradientLibrary
import com.dessalines.thumbkey.ui.components.keyboard.KeyBorderStyle
import com.dessalines.thumbkey.ui.components.keyboard.KeySurfaceStyle
import com.dessalines.thumbkey.ui.components.keyboard.KeyThemePreferences
import com.dessalines.thumbkey.ui.components.keyboard.KeyThemeState
import com.dessalines.thumbkey.ui.components.keyboard.KeyboardBackdrop
import com.dessalines.thumbkey.ui.components.keyboard.KeyboardGradientStop
import com.dessalines.thumbkey.ui.components.keyboard.KeywiAppearancePreferences
import com.dessalines.thumbkey.ui.components.keyboard.SavedGradient
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionLozengeBorderStyle
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionLozengeSurfaceStyle
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionLozengeThemePreferences
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionLozengeThemeState
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionMotionPreferences
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionMotionStyle
import com.dessalines.thumbkey.ui.components.keyboard.ThemeAssetStore
import com.dessalines.thumbkey.ui.components.keyboard.ThemeEngine
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarBorderPreferences
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarLayoutPreferences
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarThemePreferences
import com.dessalines.thumbkey.ui.components.keyboard.keyboardGradientBackground
import com.dessalines.thumbkey.ui.components.settings.gemSectionModifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.dessalines.thumbkey.ui.components.settings.GemButton as Button
import com.dessalines.thumbkey.ui.components.settings.GemSettingsTopAppBar as SimpleTopAppBar

/** Top-level editors are destinations; detailed color/gradient controls stay local to their page. */
enum class ThemeEditorPage(val route: String, val title: String, val summary: String) {
    BACKGROUND("themeBackground", "Keyboard background", "Images, GIFs, opacity and gradients"),
    SUGGESTIONS("themeSuggestions", "Suggestion bar", "Toolbar, lozenges and current-word highlight"),
    KEYS("themeKeys", "Keys", "Fill, borders, shadows and individual key designs"),
    TYPOGRAPHY("themeTypography", "Typography", "Fonts, key labels and suggestion motion"),
    TAP_EFFECTS("themeTapEffects", "Tap effects", "Tap colors, fade frames, drag trails and GIF / PNG overlays"),
}

/** All editor entry points protect a named theme before changing its live appearance. */
fun openThemeEditorPage(context: android.content.Context, navController: NavController, page: ThemeEditorPage) {
    val active = ThemeEngine.loadActive(context)
    if (active.id != CUSTOM_THEME_ID) ThemeEngine.beginEditing(context, active)
    navController.navigate(page.route)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedLookAndFeelScreen(navController: NavController) {
    val context = LocalContext.current
    var keywiEnabled by remember { mutableStateOf(KeywiAppearancePreferences.load(context)) }
    // Navigation disposes the hub's composition. Keep the original snapshot across subpage visits.
    val openingTheme = rememberSaveable {
        ThemeEngine.export(ThemeEngine.captureCurrent(context, "Opening appearance", CUSTOM_THEME_ID))
    }
    var editNotice by rememberSaveable { mutableStateOf<String?>(null) }
    var editorRevision by rememberSaveable { mutableIntStateOf(0) }
    val editorBackground = if (com.dessalines.thumbkey.ui.components.settings.LocalSettingsDrip.current != null) Color.Transparent else MaterialTheme.colorScheme.surface
    Scaffold(containerColor = editorBackground, topBar = { SimpleTopAppBar(text = "Advanced themes", navController = navController) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).background(editorBackground).imePadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(gemSectionModifier(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Enable custom keyboard backgrounds", style = MaterialTheme.typography.titleSmall)
                    Text("Turn off to use Thumb-Key's original styling.", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = keywiEnabled, onCheckedChange = {
                    keywiEnabled = it
                    KeywiAppearancePreferences.save(context, it)
                })
            }
            if (keywiEnabled) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        ThemeEngine.saveCustom(context, ThemeEngine.captureCurrent(context, "Custom", CUSTOM_THEME_ID))
                        editNotice = "Saved to Custom. Use Save as… in Theme manager to add it to the library."
                    }, modifier = Modifier.weight(1f)) { Text("Save") }
                    OutlinedButton(onClick = {
                        ThemeEngine.apply(context, ThemeEngine.decode(openingTheme).getOrThrow())
                        editorRevision++
                        editNotice = "Appearance restored to when you opened Advanced themes."
                    }, modifier = Modifier.weight(1f)) { Text("Revert") }
                }
            }
            editNotice?.let { Text(it, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall) }
            GlassRailPatternPicker()
            Text("Choose a page to tune your theme.", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium)
            ThemeEditorPage.entries.forEach { page ->
                com.dessalines.thumbkey.ui.components.settings.GemNavigationPreference(
                    title = { Text(page.title) },
                    summary = { Text(page.summary) },
                    enabled = keywiEnabled || page == ThemeEditorPage.TAP_EFFECTS,
                    onClick = { openThemeEditorPage(context, navController, page) },
                )
            }
            if (!keywiEnabled) {
                Text("Enable custom keyboard backgrounds to edit appearance. Tap effects are available independently.", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
            }
            Text("Save captures appearance and key-flash settings into Custom. Action artwork and sounds remain separate.", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
            key(editorRevision) { KeywiThemeTestBench() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeEditorPageScreen(navController: NavController, page: ThemeEditorPage) {
    val context = LocalContext.current
    val editorBackground = if (com.dessalines.thumbkey.ui.components.settings.LocalSettingsDrip.current != null) Color.Transparent else MaterialTheme.colorScheme.surface
    Scaffold(containerColor = editorBackground, topBar = { SimpleTopAppBar(text = page.title, navController = navController) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(page.summary, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium)
            Text("Changes apply as you edit. Try them in the keyboard below.", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
            if (page != ThemeEditorPage.TAP_EFFECTS && !KeywiAppearancePreferences.load(context)) {
                Text("Enable custom keyboard backgrounds in Advanced themes to edit this page.", Modifier.padding(16.dp))
            } else {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (page) {
                        ThemeEditorPage.BACKGROUND -> SurfaceThemeSection("Main backdrop", "The large space behind and around the keys.", BackdropThemePreferences::load, BackdropThemePreferences::save)
                        ThemeEditorPage.SUGGESTIONS -> {
                            SurfaceThemeSection("Suggestion toolbar", "The strip behind suggestion lozenges and the ✨ toggle.", ToolbarThemePreferences::load, ToolbarThemePreferences::save, true)
                            SuggestionLozengeAppearanceSection()
                        }
                        ThemeEditorPage.KEYS -> KeyAppearanceSection { navController.navigate("advancedKeyWordSelection") }
                        ThemeEditorPage.TYPOGRAPHY -> FontAndSuggestionSection()
                        ThemeEditorPage.TAP_EFFECTS -> {
                            com.dessalines.thumbkey.effects.FeedbackModeControl()
                            Text("Key flash, fade and drag trails are included in schema 4 themes. Action artwork remains separate.", style = MaterialTheme.typography.bodySmall)
                            com.dessalines.thumbkey.ui.components.settings.AccentFeedbackEditor(modifier = Modifier)
                            com.dessalines.thumbkey.ui.components.settings.boards.ActionOverlaySettingsContent()
                        }
                    }
                }
            }
            KeywiThemeTestBench()
        }
    }
}

@Composable
private fun SurfaceThemeSection(
    title: String,
    subtitle: String,
    load: (android.content.Context) -> BackdropThemeState,
    save: (android.content.Context, BackdropThemeState) -> Unit,
    showToolbarBorder: Boolean = false,
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(load(context)) }
    var mediaPickMode by remember { mutableStateOf(BackdropMode.IMAGE) }
    val scope = rememberCoroutineScope()
    var mediaError by remember { mutableStateOf<String?>(null) }

    fun persist(next: BackdropThemeState) {
        state = next
        save(context, next)
    }
    val mediaPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val selectedMode = mediaPickMode
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching { ThemeAssetStore.copySelected(context, uri) } }
                    result.fold(
                        onSuccess = { owned ->
                            mediaError = null
                            persist(state.copy(mode = selectedMode, mediaUri = owned))
                        },
                        onFailure = { mediaError = "Could not copy media: ${it.message}" },
                    )
                }
            }
        }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(subtitle, style = MaterialTheme.typography.bodySmall)
        mediaError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (showToolbarBorder) {
            var borderWidth by remember { mutableStateOf(ToolbarBorderPreferences.loadWidth(context)) }
            var toolbarGap by remember { mutableStateOf(ToolbarLayoutPreferences.loadKeyboardGap(context)) }
            var borderColor by remember { mutableStateOf(ToolbarBorderPreferences.loadColor(context)) }
            Text("Toolbar border: ${String.format("%.1f", borderWidth)} px", style = MaterialTheme.typography.titleSmall)
            Slider(borderWidth, {
                borderWidth = it
                ToolbarBorderPreferences.saveWidth(context, it)
            }, valueRange = 0f..3f)
            ColorEditor("Toolbar border color", borderColor) {
                borderColor = it
                ToolbarBorderPreferences.saveColor(context, it)
            }
            Text("Toolbar → keys gap: ${String.format("%.1f", toolbarGap)} dp", style = MaterialTheme.typography.titleSmall)
            Slider(toolbarGap, {
                toolbarGap = it
                ToolbarLayoutPreferences.saveKeyboardGap(context, it)
            }, valueRange = 0f..24f)
        }
        ChipRow(
            BackdropMode.entries,
            state.mode,
            { it.name.lowercase().replaceFirstChar(Char::uppercase) },
        ) { persist(state.copy(mode = it)) }
        Text("Opacity: ${(state.opacity * 100).roundToInt()}%")
        Slider(state.opacity, { persist(state.copy(opacity = it)) }, valueRange = 0f..1f)
        if (state.mode == BackdropMode.IMAGE ||
            state.mode == BackdropMode.GIF
        ) {
            Button(onClick = {
                mediaPickMode = state.mode
                mediaPicker.launch(arrayOf("image/*"))
            }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (state.mediaUri ==
                        null
                    ) {
                        "Choose media"
                    } else {
                        "Change media"
                    },
                )
            }
        }
        if (state.mode != BackdropMode.NONE) Box(Modifier.fillMaxWidth().height(54.dp)) { BackdropVisualLayer(state) }
        if (state.mode ==
            BackdropMode.COLORFUL
        ) {
            ManagedGradientEditor(
                "Gradient",
                state.toBackdrop(),
            ) { gradient ->
                persist(
                    state.copy(preset = BackdropPreset.CUSTOM, angleDegrees = gradient.angleDegrees, stops = gradient.stops),
                )
            }
        }
    }
}

@Composable
internal fun ManagedGradientEditor(
    title: String,
    gradient: KeyboardBackdrop,
    onGradientChange: (KeyboardBackdrop) -> Unit,
) {
    val context = LocalContext.current
    var gradients by remember { mutableStateOf(GradientLibrary.load(context)) }
    var menuOpen by remember { mutableStateOf(false) }
    var selectedName by rememberSaveable { mutableStateOf("Current gradient") }
    var saveName by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf(false) }
    ThemeEditorExpandableSection(
        title = title,
        expanded = expanded,
        onExpandedChange = { expanded = it },
        trailingLabel = if (expanded) "Hide details  ▲" else "Edit gradient  ▼",
        summary = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(
                                RoundedCornerShape(10.dp),
                            ).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                            .clickable {
                                menuOpen =
                                    true
                            }.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                "GRADIENT PRESET",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(selectedName, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("⌄", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    ; DropdownMenu(menuOpen, {
                        menuOpen =
                            false
                    }) {
                        gradients.forEach { saved ->
                            DropdownMenuItem({ Text(saved.name) }, {
                                selectedName = saved.name
                                menuOpen = false
                                onGradientChange(saved.toBackdrop())
                            })
                        }
                        DropdownMenuItem({ Text("＋ New gradient") }, {
                            selectedName = "New gradient"
                            menuOpen = false
                            expanded = true
                            onGradientChange(
                                KeyboardBackdrop(
                                    listOf(KeyboardGradientStop(0f, Color(0xFF151A2C)), KeyboardGradientStop(1f, Color(0xFFB5D8FF))),
                                    0f,
                                ),
                            )
                        })
                    }
                }
                gradients.firstOrNull { it.name == selectedName }?.description?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .keyboardGradientBackground(gradient),
                )
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GradientEditor(title, gradient) {
                selectedName = "Modified — save as new"
                onGradientChange(it)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(saveName, {
                    saveName =
                        it
                }, label = {
                    Text(
                        "Save as",
                    )
                }, singleLine = true, textStyle = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                ; Button(enabled = saveName.isNotBlank(), onClick = {
                    val saved =
                        GradientLibrary.saveCustom(
                            context,
                            SavedGradient("", saveName.trim(), gradient.angleDegrees, gradient.stops),
                        )
                    selectedName =
                        saved.name
                    saveName = ""
                    gradients = GradientLibrary.load(context)
                }) { Text("Save", fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun SuggestionLozengeAppearanceSection() {
    val context = LocalContext.current
    var state by remember { mutableStateOf(SuggestionLozengeThemePreferences.load(context)) }

    fun persist(next: SuggestionLozengeThemeState) {
        state = next
        SuggestionLozengeThemePreferences.save(context, next)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Toolbar lozenges", style = MaterialTheme.typography.titleSmall)
        Text("Suggestion pills and the ✨ toggle get their own surface and border theme.", style = MaterialTheme.typography.bodySmall)
        Text("Lozenge background", style = MaterialTheme.typography.titleSmall)
        ChipRow(SuggestionLozengeSurfaceStyle.entries, state.surfaceStyle, {
            it.name.lowercase().replaceFirstChar(Char::uppercase)
        }) { persist(state.copy(surfaceStyle = it)) }
        when (state.surfaceStyle) {
            SuggestionLozengeSurfaceStyle.GRADIENT -> {
                ManagedGradientEditor("Lozenge background gradient", state.surfaceGradient) {
                    persist(state.copy(surfaceGradient = it))
                }
            }

            SuggestionLozengeSurfaceStyle.SOLID -> {
                ColorEditor(
                    "Lozenge color",
                    state.surfaceColor,
                ) { persist(state.copy(surfaceColor = it)) }
            }

            SuggestionLozengeSurfaceStyle.NONE -> {
                Text("Transparent lozenge faces.")
            }
        }
        Text("Lozenge border", style = MaterialTheme.typography.titleSmall)
        ChipRow(SuggestionLozengeBorderStyle.entries, state.borderStyle, {
            it.name.lowercase().replaceFirstChar(Char::uppercase)
        }) { persist(state.copy(borderStyle = it)) }
        Text("Border width: ${String.format("%.1f", state.borderWidth)} dp")
        Slider(
            state.borderWidth,
            { persist(state.copy(borderWidth = it)) },
            valueRange =
                0f..4f,
        )
        when (state.borderStyle) {
            SuggestionLozengeBorderStyle.GRADIENT -> {
                ManagedGradientEditor("Lozenge border gradient", state.borderGradient) {
                    persist(state.copy(borderGradient = it))
                }
            }

            SuggestionLozengeBorderStyle.SOLID -> {
                ColorEditor(
                    "Lozenge border color",
                    state.borderColor,
                ) { persist(state.copy(borderColor = it)) }
            }

            SuggestionLozengeBorderStyle.NONE -> {
                Text("No lozenge border.")
            }
        }
        Text("Spelling correction chips", style = MaterialTheme.typography.titleSmall)
        Text("Correction chips keep a visible ↺ marker even when their colors match completions.", style = MaterialTheme.typography.bodySmall)
        ColorEditor("Correction text", state.correctionTextColor) { persist(state.copy(correctionTextColor = it)) }
        ColorEditor("Correction border", state.correctionBorderColor) { persist(state.copy(correctionBorderColor = it)) }
        ColorEditor("Correction fill", state.correctionFillColor) { persist(state.copy(correctionFillColor = it)) }
        Text("Current / unfinished word chip", style = MaterialTheme.typography.titleSmall)
        Text(
            "The word you are still typing. Background alpha controls transparency; highlight colors its text and outline.",
            style = MaterialTheme.typography.bodySmall,
        )
        ColorEditor("Current-word background", state.currentWordBackgroundColor) { persist(state.copy(currentWordBackgroundColor = it)) }
        ColorEditor(
            "Current-word highlight",
            state.currentWordHighlightColor ?: AdvancedKeyWordPreferences.newWordHighlightColor(context),
        ) {
            persist(state.copy(currentWordHighlightColor = it))
        }
    }
}

@Composable
private fun KeyAppearanceSection(onOpenKeyDesign: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(KeyThemePreferences.load(context)) }
    var recipeUndo by remember { mutableStateOf<KeyThemeState?>(null) }
    var activeRecipe by remember { mutableStateOf<KeyMaterialRecipe?>(null) }

    fun persist(next: KeyThemeState) {
        recipeUndo = null
        activeRecipe = null
        state = next
        KeyThemePreferences.save(context, next)
    }

    fun applyRecipe(recipe: KeyMaterialRecipe) {
        recipeUndo = state
        activeRecipe = recipe
        state = recipe.applyTo(state)
        KeyThemePreferences.save(context, state)
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Keys", style = MaterialTheme.typography.titleSmall)
        Text("Material recipes", style = MaterialTheme.typography.titleSmall)
        Text(
            "One-tap global key finishes. Your individual key and group designs stay intact.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KeyMaterialRecipe.entries.forEach { recipe ->
                OutlinedButton(
                    onClick = { applyRecipe(recipe) },
                    modifier = Modifier.testTag("material-recipe:${recipe.name}"),
                ) {
                    val preview = recipe.applyTo(KeyThemeState())
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Brush.linearGradient(preview.surfaceGradient.stops.map { it.color }))
                                .border(1.dp, preview.borderGradient.stops.first().color, RoundedCornerShape(5.dp)),
                        )
                        Text(recipe.label)
                    }
                }
            }
        }
        activeRecipe?.let { recipe ->
            Text(recipe.description, style = MaterialTheme.typography.bodySmall)
        }
        recipeUndo?.let { previous ->
            OutlinedButton(onClick = { persist(previous) }, modifier = Modifier.testTag("material-recipe:undo")) {
                Text("Undo last recipe")
            }
        }
        OutlinedButton(onClick = onOpenKeyDesign, modifier = Modifier.fillMaxWidth()) { Text("Design individual keys & groups") }
        Text("Key surface", style = MaterialTheme.typography.titleSmall)
        ChipRow(KeySurfaceStyle.entries, state.surfaceStyle, {
            it.name.lowercase().replaceFirstChar(Char::uppercase)
        }) { persist(state.copy(surfaceStyle = it)) }
        when (state.surfaceStyle) {
            KeySurfaceStyle.GRADIENT -> {
                ManagedGradientEditor("Key surface gradient", state.surfaceGradient) {
                    persist(state.copy(surfaceGradient = it))
                }
            }

            KeySurfaceStyle.SOLID -> {
                ColorEditor("Key color", state.surfaceColor) { persist(state.copy(surfaceColor = it)) }
            }

            KeySurfaceStyle.NONE -> {
                Text("Transparent key faces.")
            }
        }
        BorderDistributionEditor(state, ::persist)
        Text("Key border", style = MaterialTheme.typography.titleSmall)
        ChipRow(KeyBorderStyle.entries, state.borderStyle, {
            it.name.lowercase().replaceFirstChar(Char::uppercase)
        }) { persist(state.copy(borderStyle = it)) }
        when (state.borderStyle) {
            KeyBorderStyle.GRADIENT -> {
                ManagedGradientEditor("Border gradient", state.borderGradient) { persist(state.copy(borderGradient = it)) }
            }

            KeyBorderStyle.SOLID -> {
                ColorEditor("Border color", state.borderColor) { persist(state.copy(borderColor = it)) }
            }

            KeyBorderStyle.SHADOW -> {
                ColorEditor("Shadow color", state.shadowColor) { persist(state.copy(shadowColor = it)) }
                Text("Shadow opacity: ${(state.shadowAlpha * 100).roundToInt()}%")
                Slider(
                    state.shadowAlpha,
                    { persist(state.copy(shadowAlpha = it)) },
                    valueRange =
                        0f..1f,
                )
                Text("Shadow elevation: ${state.shadowElevation.roundToInt()} dp")
                Slider(
                    state.shadowElevation,
                    { persist(state.copy(shadowElevation = it)) },
                    valueRange =
                        0f..16f,
                )
            }

            KeyBorderStyle.NONE -> {
                Text("No key border.")
            }
        }
    }
}

@Composable
private fun FontAndSuggestionSection() {
    val context = LocalContext.current
    var fontName by remember { mutableStateOf(FontPreferences.displayName(context)) }
    var motion by remember { mutableStateOf(SuggestionMotionPreferences.load(context)) }
    val scope = rememberCoroutineScope()
    var fontError by remember { mutableStateOf<String?>(null) }
    val fontPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val imported = withContext(Dispatchers.IO) { FontPreferences.importFont(context, uri) }
                    if (imported) {
                        fontName = FontPreferences.displayName(context)
                        fontError = null
                    } else {
                        fontError = "Could not copy or load this font."
                    }
                }
            }
        }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        fontError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("Typography", style = MaterialTheme.typography.titleSmall)
        Text(fontName)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                fontPicker.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-opentype", "application/octet-stream"))
            }) { Text("Import font") }
            Button(onClick = {
                FontPreferences.clear(context)
                fontName =
                    FontPreferences.displayName(context)
            }) { Text("System default") }
        }
        Text("Suggestions", style = MaterialTheme.typography.titleSmall)
        Text("Motion style", style = MaterialTheme.typography.titleSmall)
        ChipRow(SuggestionMotionStyle.entries, motion, { it.name.lowercase().replaceFirstChar(Char::uppercase) }) {
            motion =
                it
            ; SuggestionMotionPreferences.save(context, it)
        }
    }
}

@Composable
private fun <T> ChipRow(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEach { value ->
            FilterChip(
                selected =
                    selected == value,
                onClick = { onSelect(value) },
                label = { Text(label(value)) },
            )
        }
    }
}

@Composable
private fun GradientEditor(
    label: String,
    gradient: KeyboardBackdrop,
    onChange: (KeyboardBackdrop) -> Unit,
) {
    var stopsExpanded by rememberSaveable { mutableStateOf(false) }
    Text("$label angle • ${gradient.angleDegrees.roundToInt()}°", style = MaterialTheme.typography.labelMedium)
    Slider(
        gradient.angleDegrees,
        { onChange(gradient.copy(angleDegrees = it)) },
        valueRange =
            0f..360f,
    )
    val opacity = gradient.meanStopOpacity
    val mixed = gradient.hasMixedStopOpacity
    Text(
        if (mixed) "All stops opacity · Mixed" else "All stops opacity · ${(opacity * 100).roundToInt()}%",
        style = MaterialTheme.typography.labelMedium,
    )
    Slider(
        value = opacity,
        onValueChange = { onChange(gradient.withStopOpacity(it)) },
        modifier = Modifier.testTag("gradient-all-stops-opacity"),
        valueRange = 0f..1f,
        enabled = gradient.stops.isNotEmpty(),
    )
    if (mixed) {
        Text("Moving this slider sets every stop to the same opacity; individual stop colors remain editable.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { onChange(gradient.withStopOpacity(opacity)) }) {
            Text("Sync all to ${(opacity * 100).roundToInt()}%")
        }
    }
    ThemeEditorExpandableSection(
        title = "${gradient.stops.size} color stops",
        expanded = stopsExpanded,
        onExpandedChange = { stopsExpanded = it },
    ) {
        gradient.stops.forEachIndexed { index, stop ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                        RoundedCornerShape(10.dp),
                    ).padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Stop ${index + 1} • ${(stop.position * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                    Button(
                        enabled =
                            gradient.stops.size > 2,
                        onClick = {
                            val next = gradient.stops.toMutableList().also { it.removeAt(index) }
                            onChange(gradient.copy(stops = next))
                        },
                    ) { Text("Delete", fontSize = 11.sp) }
                }
                ; Slider(stop.position, { position ->
                    val next =
                        gradient.stops
                            .toMutableList()
                            .also {
                                it[index] =
                                    stop.copy(position = position)
                            }.sortedBy { it.position }
                    ; onChange(gradient.copy(stops = next))
                }, valueRange = 0f..1f)
                ColorEditor("Color", stop.color) { color ->
                    val next =
                        gradient.stops.toMutableList().also {
                            it[index] =
                                stop.copy(color = color)
                        }
                    ; onChange(gradient.copy(stops = next))
                }
            }
        }
        Button(onClick = {
            val color =
                gradient.stops.firstOrNull()?.color ?: Color.White
            onChange(
                gradient.copy(
                    stops =
                        (
                            gradient.stops +
                                KeyboardGradientStop(0.5f, color)
                        ).sortedBy { it.position },
                ),
            )
        }, modifier = Modifier.fillMaxWidth()) { Text("＋ Add stop", fontSize = 12.sp) }
    }
}

/** Lightweight section shortcuts keep deep customization discoverable without a new editor hierarchy. */
@Composable
internal fun ThemeEditorJumpBar(
    selectedTitle: String?,
    onJump: (String) -> Unit,
) {
    // Short aliases avoid duplicating the fold headings in accessibility/text searches.
    val sections = listOf(
        "Keyboard background" to "Backdrop",
        "Suggestion bar" to "Suggestions",
        "Keys" to "Key faces",
        "Typography" to "Fonts",
    )
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            "Jump to a section · swipe for more",
            Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sections.forEach { (title, label) ->
                FilterChip(
                    selected = selectedTitle == title,
                    onClick = { onJump(title) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("theme-jump:$title"),
                )
            }
        }
    }
}

/** Independent editor sections retain their manual expansion state; shortcuts reopen and scroll to a target. */
@Composable
internal fun ThemeEditorFold(
    title: String,
    subtitle: String,
    initiallyExpanded: Boolean = false,
    jumpTarget: String? = null,
    jumpRevision: Int = 0,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(jumpRevision) {
        if (jumpRevision > 0 && jumpTarget == title) {
            expanded = true
            // Let the expansion reach the layout pass before asking the scroll container to reveal it.
            withFrameNanos { }
            bringIntoView.bringIntoView()
        }
    }
    ThemeEditorExpandableSection(
        title = title,
        subtitle = subtitle,
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        headerModifier = Modifier.bringIntoViewRequester(bringIntoView),
        content = content,
    )
}

/** A reversible studio control for settings sliders, independent of keyboard theme exports. */
@Composable
internal fun GlassRailPatternPicker() {
    val context = LocalContext.current
    var pattern by remember(context) { mutableStateOf(GlassRailPreferences.load(context)) }
    var density by remember(context) { mutableStateOf(GlassRailPreferences.loadDensity(context)) }
    var intensity by remember(context) { mutableStateOf(GlassRailPreferences.loadIntensity(context)) }
    var preview by rememberSaveable { mutableStateOf(.58f) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Studio slider textures", style = MaterialTheme.typography.titleSmall)
        Text(
            "Decorates the unfilled rails of settings sliders. Saved locally; does not alter the keyboard theme.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GlassRailPattern.entries.forEach { option ->
                FilterChip(
                    selected = pattern == option,
                    onClick = {
                        pattern = option
                        GlassRailPreferences.save(context, option)
                    },
                    label = { Text(option.label) },
                    modifier = Modifier.testTag("glass-rail:${option.name}"),
                )
            }
        }
        Text("Pattern spacing", style = MaterialTheme.typography.labelMedium)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GlassRailDensity.entries.forEach { option ->
                FilterChip(
                    selected = density == option,
                    onClick = {
                        density = option
                        GlassRailPreferences.saveDensity(context, option)
                    },
                    enabled = pattern != GlassRailPattern.PLAIN,
                    label = { Text(option.label) },
                    modifier = Modifier.testTag("glass-rail-density:${option.name}"),
                )
            }
        }
        Text("Pattern contrast", style = MaterialTheme.typography.labelMedium)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GlassRailIntensity.entries.forEach { option ->
                FilterChip(
                    selected = intensity == option,
                    onClick = {
                        intensity = option
                        GlassRailPreferences.saveIntensity(context, option)
                    },
                    enabled = pattern != GlassRailPattern.PLAIN,
                    label = { Text(option.label) },
                    modifier = Modifier.testTag("glass-rail-intensity:${option.name}"),
                )
            }
        }
        Slider(preview, { preview = it }, valueRange = 0f..1f, railPattern = pattern, railDensity = density, railIntensity = intensity)
    }
}
