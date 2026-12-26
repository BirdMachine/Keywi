package com.dessalines.thumbkey.ui.components.keyboard

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.MainActivity
import com.dessalines.thumbkey.automation.TaskerThemeAutomation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Stable names keep saved homes valid when new tools join the rotation. */
enum class ToolbarPage(
    val title: String,
    val icon: String,
) {
    CHARACTERS("Character input", "◈"),
    FORMATTING("Formatting", "𝕱"),
    KAOMOJI("Kaomoji", "☺"),
    UNICODE("Unicode library", "U+"),
    QUICK_SETTINGS("Quick Settings", "⚙"),
    SNIPPETS("String palettes", "▤"),
    ;

    fun step(delta: Int): ToolbarPage {
        val defaults = entries.filter { it != SNIPPETS }
        return defaults[Math.floorMod(defaults.indexOf(this).coerceAtLeast(0) + delta, defaults.size)]
    }

    val palette: InputPalette?
        get() =
            when (this) {
                CHARACTERS -> null
                FORMATTING -> InputPalette.FANCY_TEXT
                KAOMOJI -> InputPalette.KAOMOJI
                UNICODE -> InputPalette.UNICODE
                QUICK_SETTINGS -> InputPalette.QUICK_SETTINGS
                SNIPPETS -> InputPalette.SNIPPETS
            }

    companion object {
        fun from(palette: InputPalette?) = entries.first { it.palette == palette }
    }
}

enum class ToolbarGestureAction(
    val title: String,
) {
    NONE("Do nothing"),
    TOOL_DECK("Open or close tool picker"),
    NEXT("Next view"),
    PREVIOUS("Previous view"),
    HOME("Home view"),
    QUICK_SETTINGS("Quick Settings"),
    OPEN_SETTINGS("Open Keywi settings"),
    CONFIGURE("Configure toolbar controls"),
}

enum class ToolbarGesture(
    val title: String,
    val default: ToolbarGestureAction,
) {
    DOUBLE_TAP("Double tap", ToolbarGestureAction.HOME),
    TRIPLE_TAP("Triple tap", ToolbarGestureAction.QUICK_SETTINGS),
    HOLD("Hold", ToolbarGestureAction.CONFIGURE),
}

enum class ToolDeckStyle(val title: String) {
    FULL_DECK("Full deck"),
    FLOATING_GRID("Floating grid"),
    ANCHORED_LIST("Anchored list"),
}

object ToolbarViewPreferences {
    internal const val PREFS = "toolbar_views"
    private fun preferences(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun pickerStyle(context: Context): ToolDeckStyle =
        runCatching {
            ToolDeckStyle.valueOf(preferences(context).getString("picker_style", ToolDeckStyle.FULL_DECK.name)!!)
        }.getOrDefault(ToolDeckStyle.FULL_DECK)

    fun setPickerStyle(context: Context, style: ToolDeckStyle) {
        preferences(context).edit().putString("picker_style", style.name).apply()
    }

    fun legacySingleTap(context: Context) = preferences(context).getBoolean("legacy_single_tap", false)

    fun setLegacySingleTap(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean("legacy_single_tap", enabled).apply()
    }

    fun invertScroll(context: Context) = preferences(context).getBoolean("invert_tool_scroll", false)
    fun setInvertScroll(context: Context, inverted: Boolean) { preferences(context).edit().putBoolean("invert_tool_scroll", inverted).apply() }

    fun iconStyle(context: Context): ToolbarIconStyle =
        runCatching {
            ToolbarIconStyle.valueOf(preferences(context).getString("icon_style", ToolbarIconStyle.AUTOMATIC.name)!!)
        }.getOrDefault(ToolbarIconStyle.AUTOMATIC)

    fun setIconStyle(
        context: Context,
        style: ToolbarIconStyle,
    ) {
        preferences(context).edit().putString("icon_style", style.name).apply()
    }

    fun home(context: Context): ToolbarPage =
        runCatching {
            ToolbarPage.valueOf(preferences(context).getString("home", ToolbarPage.CHARACTERS.name)!!)
        }.getOrDefault(ToolbarPage.CHARACTERS)

    fun setHome(
        context: Context,
        page: ToolbarPage,
    ) {
        preferences(context).edit().putString("home", page.name).apply()
    }

    fun action(
        context: Context,
        gesture: ToolbarGesture,
    ): ToolbarGestureAction =
        runCatching {
            ToolbarGestureAction.valueOf(preferences(context).getString(gesture.name, gesture.default.name)!!)
        }.getOrDefault(gesture.default)

    fun setAction(
        context: Context,
        gesture: ToolbarGesture,
        action: ToolbarGestureAction,
    ) {
        preferences(context).edit().putString(gesture.name, action.name).apply()
    }
}

internal fun toolbarSwipeStep(distance: Float, inverted: Boolean): Int = (if (distance > 0f) 1 else -1) * if (inverted) -1 else 1

/** Wait for the chain to finish; double/triple taps never fire an earlier single tap. */
internal class ToolbarTapSequence(
    private val scope: CoroutineScope,
    private val timeoutMillis: Long,
    private val onTaps: (Int) -> Unit,
) {
    private var count = 0
    private var pending: Job? = null

    fun pause() {
        pending?.cancel()
    }

    fun tap() {
        pending?.cancel()
        count++
        if (count == 3) {
            dispatch()
        } else {
            pending =
                scope.launch {
                    delay(timeoutMillis)
                    dispatch()
                }
        }
    }

    private fun dispatch() {
        val completed = count
        count = 0
        pending = null
        if (completed > 0) onTaps(completed)
    }

    fun cancel() {
        pending?.cancel()
        pending = null
        count = 0
    }
}

/** Safe from an IME context; no editor text or connection is needed for navigation. */
fun openKeywiSettings(
    context: Context,
    route: String = "settings",
) {
    runCatching {
        context.startActivity(
            Intent(context, MainActivity::class.java).apply {
                putExtra("startRoute", route)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
        )
    }.onFailure { Toast.makeText(context, "Could not open Keywi settings", Toast.LENGTH_SHORT).show() }
}

/** Active suggestions have stronger contrast regardless of selected tool or icon color. */
internal fun toolbarSuggestionOpacity(enabled: Boolean): Float = if (enabled) 1f else .68f

@Composable
fun ToolbarCycler(
    page: ToolbarPage,
    enabled: Boolean,
    onToggle: () -> Unit,
    onPage: (ToolbarPage) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    availablePages: List<ToolbarPage>? = null,
    pickerOpen: Boolean = false,
    onTogglePicker: (() -> Unit)? = null,
    onDismissPicker: () -> Unit = {},
) {
    val context = LocalContext.current
    var interactionRevision by remember { mutableIntStateOf(0) }
    var interacting by remember { mutableStateOf(false) }
    LaunchedEffect(interactionRevision) {
        if (interactionRevision > 0) {
            interacting = true
            delay(180)
            interacting = false
        }
    }
    var previousPage by remember { mutableStateOf(page) }
    LaunchedEffect(page) {
        if (page != previousPage) {
            previousPage = page
            interactionRevision++
        }
    }
    var iconRevision by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences(ToolbarViewPreferences.PREFS, Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> iconRevision++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val iconStyle = remember(iconRevision) { ToolbarViewPreferences.iconStyle(context) }
    val toolbar = remember(TaskerThemeAutomation.revision) { ToolbarThemePreferences.load(context) }.let { if (KeywiPowerPreferences.advancedThemingEnabled) it else it.copy(mode = BackdropMode.NONE) }
    val iconBackground =
        if (toolbar.mode == BackdropMode.COLORFUL && toolbar.stops.isNotEmpty()) {
            val colors = toolbar.stops.map { it.color }
            Color(
                colors.map { it.red }.average().toFloat(),
                colors.map { it.green }.average().toFloat(),
                colors.map { it.blue }.average().toFloat(),
            )
        } else {
            MaterialTheme.colorScheme.surface
        }
    val toolConfig = rememberToolPageConfig()
    val visiblePages = availablePages ?: toolConfig.visiblePages()
    val legacySingleTap = remember(iconRevision) { ToolbarViewPreferences.legacySingleTap(context) }
    val currentPage by rememberUpdatedState(page)
    val toggle by rememberUpdatedState(onToggle)
    val togglePicker by rememberUpdatedState(onTogglePicker)
    val dismissPicker by rememberUpdatedState(onDismissPicker)
    val singleTap: () -> Unit = {
        if (pickerOpen && togglePicker != null) togglePicker?.invoke()
        else if (ToolbarViewPreferences.legacySingleTap(context) || togglePicker == null) toggle() else togglePicker?.invoke()
    }
    val performSingleTap by rememberUpdatedState(singleTap)
    val changePage by rememberUpdatedState(onPage)
    val openSettings by rememberUpdatedState(onOpenSettings)
    val performAction: (ToolbarGestureAction) -> Unit = { action ->
        when (action) {
            ToolbarGestureAction.NONE -> Unit
            ToolbarGestureAction.TOOL_DECK -> togglePicker?.invoke()
            ToolbarGestureAction.NEXT -> changePage(nextToolbarPage(visiblePages, currentPage, 1))
            ToolbarGestureAction.PREVIOUS -> changePage(nextToolbarPage(visiblePages, currentPage, -1))
            ToolbarGestureAction.HOME -> changePage(ToolbarViewPreferences.home(context).takeIf { it in visiblePages } ?: ToolbarPage.CHARACTERS)
            ToolbarGestureAction.QUICK_SETTINGS -> {
                if (ToolbarPage.QUICK_SETTINGS in visiblePages) changePage(ToolbarPage.QUICK_SETTINGS)
            }
            ToolbarGestureAction.OPEN_SETTINGS -> {
                dismissPicker()
                openSettings?.invoke() ?: openKeywiSettings(context)
            }
            ToolbarGestureAction.CONFIGURE -> {
                if (ToolbarPage.QUICK_SETTINGS in visiblePages) {
                    ToolbarControlsState.expanded = true
                    changePage(ToolbarPage.QUICK_SETTINGS)
                } else {
                    dismissPicker()
                    openSettings?.invoke() ?: openKeywiSettings(context)
                }
            }
        }
    }
    val action by rememberUpdatedState(performAction)
    val scope = rememberCoroutineScope()
    val timeout = LocalViewConfiguration.current.doubleTapTimeoutMillis
    val taps =
        remember(scope, timeout) {
            ToolbarTapSequence(scope, timeout) { count ->
                when (count) {
                    1 -> performSingleTap()
                    2 -> action(ToolbarViewPreferences.action(context, ToolbarGesture.DOUBLE_TAP))
                    3 -> action(ToolbarViewPreferences.action(context, ToolbarGesture.TRIPLE_TAP))
                }
            }
        }
    DisposableEffect(taps) { onDispose { taps.cancel() } }

    Surface(
        shape =
            androidx.compose.foundation.shape
                .RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier =
            Modifier
                .width(54.dp)
                .fillMaxHeight()
                .semantics {
                    role = Role.Button
                    stateDescription = if (enabled) "Suggestions on" else "Suggestions off"
                    contentDescription = if (pickerOpen) "Close tool picker" else "${page.title}, page ${(visiblePages.indexOf(page) + 1).coerceAtLeast(1)} of ${visiblePages.size}"
                    onClick(if (pickerOpen) "Close tool picker" else if (legacySingleTap || togglePicker == null) "Toggle suggestions" else "Open tool picker") {
                        interactionRevision++
                        performSingleTap()
                        true
                    }
                    onLongClick("Hold action") {
                        interactionRevision++
                        action(ToolbarViewPreferences.action(context, ToolbarGesture.HOLD))
                        true
                    }
                    customActions =
                        listOfNotNull(
                            togglePicker?.let { open -> CustomAccessibilityAction(if (pickerOpen) "Close tool picker" else "Open tool picker") { open(); true } },
                            CustomAccessibilityAction("Toggle suggestions") { toggle(); true },
                            CustomAccessibilityAction("Next view") {
                                changePage(nextToolbarPage(visiblePages, currentPage, 1))
                                true
                            },
                            CustomAccessibilityAction("Previous view") {
                                changePage(nextToolbarPage(visiblePages, currentPage, -1))
                                true
                            },
                            CustomAccessibilityAction("Home view") {
                                changePage(ToolbarViewPreferences.home(context).takeIf { it in visiblePages } ?: ToolbarPage.CHARACTERS)
                                true
                            },
                            CustomAccessibilityAction("Double tap action") {
                                action(ToolbarViewPreferences.action(context, ToolbarGesture.DOUBLE_TAP))
                                true
                            },
                            CustomAccessibilityAction("Triple tap action") {
                                action(ToolbarViewPreferences.action(context, ToolbarGesture.TRIPLE_TAP))
                                true
                            },
                            if (ToolbarPage.QUICK_SETTINGS in visiblePages) CustomAccessibilityAction("Quick Settings") {
                                action(ToolbarGestureAction.QUICK_SETTINGS)
                                true
                            } else null,
                            CustomAccessibilityAction("Configure toolbar controls") {
                                action(ToolbarGestureAction.CONFIGURE)
                                true
                            },
                        )
                }.pointerInput(taps, visiblePages) {
                    detectTapGestures(
                        onPress = {
                            interactionRevision++
                            taps.pause()
                            if (!tryAwaitRelease()) taps.cancel()
                        },
                        onTap = { taps.tap() },
                        onLongPress = {
                            taps.cancel()
                            action(ToolbarViewPreferences.action(context, ToolbarGesture.HOLD))
                        },
                    )
                }.pointerInput(taps, visiblePages) {
                    var distance = 0f
                    detectVerticalDragGestures(
                        onDragStart = {
                            interactionRevision++
                            taps.cancel()
                            distance = 0f
                        },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            distance += amount
                        },
                        onDragCancel = { distance = 0f },
                        onDragEnd = {
                            if (kotlin.math.abs(distance) > 12.dp.toPx()) changePage(nextToolbarPage(visiblePages, currentPage, toolbarSwipeStep(distance, ToolbarViewPreferences.invertScroll(context))))
                            distance = 0f
                        },
                    )
                },
    ) {
        Box(contentAlignment = Alignment.Center) {
            val light = toolbarIconIsLight(iconStyle, iconBackground)
            val contrast = if (light) Color.White else Color.Black
            val suggestionTint = contrast.copy(alpha = toolbarSuggestionOpacity(enabled))
            val showPickerCue = !pickerOpen && !legacySingleTap && togglePicker != null
            val keys = KeyThemePreferences.current
            val flashColor = if (!KeywiPowerPreferences.advancedThemingEnabled) MaterialTheme.colorScheme.primary else
                when (keys.borderStyle) {
                    KeyBorderStyle.GRADIENT -> keys.borderGradient.stops.firstOrNull()?.color ?: MaterialTheme.colorScheme.primary
                    KeyBorderStyle.SOLID -> keys.borderColor
                    else -> MaterialTheme.colorScheme.primary
                }
            // The chevron belongs to the same gesture target, not a separate tiny button.
            // Leave the existing page pips room at the far edge of the 54dp cycler.
            Row(
                modifier =
                    Modifier
                        .padding(end = if (showPickerCue) 6.dp else 0.dp)
                        .size(width = if (showPickerCue) 36.dp else 30.dp, height = 30.dp)
                        .clip(CircleShape)
                        .background(
                            if (interacting) flashColor.copy(alpha = .32f) else
                                (if (light) Color.Black else Color.White).copy(alpha = .35f),
                        ).border(
                            1.dp,
                            if (interacting) flashColor else contrast.copy(alpha = if (enabled) .85f else .48f),
                            CircleShape,
                        ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (pickerOpen) Icons.Outlined.Close else Icons.Outlined.Diamond,
                    null,
                    Modifier.size(if (showPickerCue) 19.dp else 21.dp).testTag("toolbar-diamond-glyph"),
                    tint = if (pickerOpen) contrast else suggestionTint,
                )
                if (showPickerCue) {
                    Icon(
                        Icons.Filled.ExpandMore,
                        null,
                        Modifier.size(12.dp).testTag("toolbar-picker-cue"),
                        tint = contrast,
                    )
                }
            }
            Column(
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                visiblePages.forEach { entry ->
                    Box(
                        Modifier.size(width = if (entry == page) 4.dp else 3.dp, height = 5.dp).background(
                            if (entry == page) Color(0xFFB6DC58) else MaterialTheme.colorScheme.onSurface.copy(alpha = .4f),
                            CircleShape,
                        ),
                    )
                }
            }
        }
    }
}

/** Transient navigation request; never creates a second window over the IME. */
internal object ToolbarControlsState {
    var expanded by mutableStateOf(false)
}

@Composable
internal fun ToolbarControlsPanel(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val visiblePages = rememberToolPageConfig().visiblePages()
    var home by remember { mutableStateOf(ToolbarViewPreferences.home(context)) }
    var iconStyle by remember { mutableStateOf(ToolbarViewPreferences.iconStyle(context)) }
    var inverted by remember { mutableStateOf(ToolbarViewPreferences.invertScroll(context)) }
    var actions by remember { mutableStateOf(ToolbarGesture.entries.associateWith { ToolbarViewPreferences.action(context, it) }) }
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Toolbar controls", style = MaterialTheme.typography.titleMedium)
                Text("Tap the diamond to reveal tools. Swipe up or down to change views. Scroll suggestions left or right.")
                ToolDeckPreferencesSection()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Invert tool scroll", Modifier.weight(1f))
                    Switch(checked = inverted, onCheckedChange = {
                        inverted = it
                        ToolbarViewPreferences.setInvertScroll(context, it)
                    }, modifier = Modifier.semantics { contentDescription = "Invert tool scroll" })
                }
                Text(if (inverted) "Swipe up: next view · down: previous view" else "Swipe down: next view · up: previous view", style = MaterialTheme.typography.bodySmall)
                ToolbarChoice(
                    title = "Home view",
                    selected = home.title,
                    choices = visiblePages.map { it.title },
                    onSelect = { index ->
                        home = visiblePages[index]
                        ToolbarViewPreferences.setHome(context, home)
                    },
                )
                ToolbarChoice(
                    title = "Cycler icon",
                    selected = iconStyle.title,
                    choices = ToolbarIconStyle.entries.map { it.title },
                    onSelect = { index ->
                        iconStyle = ToolbarIconStyle.entries[index]
                        ToolbarViewPreferences.setIconStyle(context, iconStyle)
                    },
                )
                ToolbarGesture.entries.forEach { gesture ->
                    ToolbarChoice(
                        title = gesture.title,
                        selected = actions.getValue(gesture).title,
                        choices = ToolbarGestureAction.entries.map { it.title },
                        onSelect = { index ->
                            val selected = ToolbarGestureAction.entries[index]
                            actions = actions + (gesture to selected)
                            ToolbarViewPreferences.setAction(context, gesture, selected)
                        },
                    )
                }
                Text(
                    "These controls are always available from Quick Settings, even if you change the hold action.",
                    style = MaterialTheme.typography.bodySmall,
                )
        TextButton(onClick = onDismiss) { Text("Done") }
    }
}

@Composable
internal fun ToolDeckPreferencesSection() {
    val context = LocalContext.current
    var style by remember { mutableStateOf(ToolbarViewPreferences.pickerStyle(context)) }
    var legacy by remember { mutableStateOf(ToolbarViewPreferences.legacySingleTap(context)) }
    ToolbarChoice(
        title = "Tool picker style",
        selected = style.title,
        choices = ToolDeckStyle.entries.map { it.title },
        onSelect = { index ->
            style = ToolDeckStyle.entries[index]
            ToolbarViewPreferences.setPickerStyle(context, style)
        },
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Legacy single tap: toggle suggestions", Modifier.weight(1f))
        Switch(
            checked = legacy,
            onCheckedChange = {
                legacy = it
                ToolbarViewPreferences.setLegacySingleTap(context, it)
            },
            modifier = Modifier.semantics { contentDescription = "Legacy single tap" },
        )
    }
    if (legacy) Text(
        "Assign Open or close tool picker to double tap, triple tap or hold to keep fast access.",
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun ToolbarChoice(
    title: String,
    selected: String,
    choices: List<String>,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        TextButton(onClick = { expanded = !expanded }) { Text("$title: $selected") }
        if (expanded) Column {
            choices.forEachIndexed { index, choice ->
                ToolPageSurface(selected = choice == selected, onClick = {
                    expanded = false
                    onSelect(index)
                }) { Text(choice, Modifier.padding(12.dp)) }
            }
        }
    }
}
