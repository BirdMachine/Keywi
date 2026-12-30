package com.dessalines.thumbkey.ui.components.tutorial

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dessalines.thumbkey.emoji.EmojiShortcodeSearch

internal object TutorialPreferences {
    private const val STORE = "keywi_tutorial"
    private const val SEEN = "intro_seen"

    fun seen(context: Context): Boolean =
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getBoolean(SEEN, false)

    fun finish(context: Context) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putBoolean(SEEN, true).apply()
    }
}

private val Ink = Color(0xFF100F20)
private val Panel = Color(0xFF201B32)
private val Paper = Color(0xFFF9F3FF)
private val Muted = Color(0xFFC9BADD)
private val Cyan = Color(0xFF77F4EF)
private val Pink = Color(0xFFFF80CC)
private val Amber = Color(0xFFFFDA82)
private val Cut = CutCornerShape(10.dp)

@Composable
fun TutorialScreen(
    onExit: () -> Unit,
    onOpenSettings: (String) -> Unit,
    initialMode: String = "choose",
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    fun changeMode(next: String) {
        focus.clearFocus()
        keyboard?.hide()
        mode = next
    }
    fun finish() {
        TutorialPreferences.finish(context)
        focus.clearFocus()
        keyboard?.hide()
        onExit()
    }

    BackHandler {
        if (mode == "choose") finish() else changeMode("choose")
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("◇ KEYWI / FIRST FLIGHT", Modifier.weight(1f), color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            FlightButton("Skip", "tutorial-skip", ::finish, accent = Muted)
        }
        // A distinct scroll position per learning mode. No practice text is stored in preferences.
        androidx.compose.runtime.key(mode) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (mode) {
                    "wizard" -> GliderWizard(onOpenSettings = onOpenSettings, onExit = ::finish)
                    "guide" -> ReferenceGuide(onPlay = { changeMode("flight") }, onExit = ::finish)
                    "flight" -> FlightSchool(onGuide = { changeMode("guide") }, onExit = ::finish)
                    else -> {
                        FlightHeading("Choose your launch")
                        Body("New here? Get comfortable with taps, directional swipes, and the Tool Deck. Choose a learning route or customize your glider. All three are available in Settings.")
                        FlightButton("01 / Read the field guide", "tutorial-guide", { changeMode("guide") }, accent = Cyan, modifier = Modifier.fillMaxWidth())
                        Body("A scroll-through reference with diagrams and the real keyboard's controls.")
                        FlightButton("02 / Play Flight School", "tutorial-game", { changeMode("flight") }, accent = Pink, modifier = Modifier.fillMaxWidth())
                        Body("Five tiny practice stations. No time limit, lives, or changes to your keyboard settings.")
                        FlightButton("03 / Build your glider", "tutorial-wizard", { changeMode("wizard") }, accent = Amber, modifier = Modifier.fillMaxWidth())
                        Body("Optional guided settings tour, around 10–20 minutes if you explore. Keep your starter look or customize every part.")
                        FlightButton("I know my way around", "tutorial-skip-choice", ::finish, accent = Muted, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        if (mode != "choose") {
            FlightButton("‹  Choose a learning route", "tutorial-choose", { changeMode("choose") }, modifier = Modifier.fillMaxWidth(), accent = Muted)
        }
    }
}

@Composable
private fun FlightHeading(title: String) {
    Text(
        title,
        color = Paper,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun Body(body: String) {
    Text(body, color = Muted, fontSize = 16.sp, lineHeight = 23.sp)
}

@Composable
private fun FlightButton(
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Cyan,
) {
    Box(
        modifier
            .testTag(tag)
            .background(Panel, Cut)
            .border(1.dp, accent, Cut)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = accent, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
private fun ReferenceBlock(number: String, title: String, text: String, diagram: String? = null) {
    Column(
        Modifier.fillMaxWidth().background(Panel, Cut).border(1.dp, Muted.copy(alpha = .4f), Cut).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("$number   $title", color = Cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        if (diagram != null) Text(diagram, color = Amber, fontSize = 24.sp, lineHeight = 30.sp)
        Body(text)
    }
}

@Composable
private fun ReferenceGuide(onPlay: () -> Unit, onExit: () -> Unit) {
    FlightHeading("Field guide")
    Body("The controls below describe the default swipe layout and Tool Deck behavior. Your own key assignments, cuts, and toolbar preferences may differ.")
    ReferenceBlock(
        "01",
        "Tap & swipe",
        "In ME-Like, nine central keys expose a center action and directional swipe actions. Tap a key for its center; press and drag toward a surrounding character to select that direction. Read your actual key legends, since layouts and remaps change the assignments.",
        "↖  ↑  ↗\n←  ●  →\n↙  ↓  ↘",
    )
    ReferenceBlock(
        "02",
        "Cut ≠ layout ≠ theme",
        "Gem cut chooses the geometry. Character layout chooses the text and actions. Theme changes appearance. HK-Like is an experimental row-based layout with its own symbol and advanced layers; the ME swipe lesson is not meant to describe HK.",
        "▦  +  Aa  +  ◇",
    )
    ReferenceBlock(
        "03",
        "Meet the Tool Deck",
        "Tap the toolbar diamond to open or close the deck; tap a tool to change views. Swipe the diamond down for the next view, up for the previous view. Scroll suggestions sideways. Invert direction or restore legacy single-tap behavior in Toolbar Controls.",
        "◇  Formatting  ☺  U+  ⚙",
    )
    ReferenceBlock(
        "04",
        "Shortcuts & formatting",
        "By default, double-tap the diamond to return to your home view; triple-tap for Quick Settings; hold to configure the controls. The Formatting, Kaomoji and Unicode views add characters and styles. Some text transforms require selecting text in the editor. Toolbar gestures are configurable.",
        "◇◇  /  ◇◇◇  /  HOLD",
    )
    ReferenceBlock(
        "05",
        "Find emoji",
        "Optional: Settings → Typing → Field adaptation (Context Engine) → Type :: to find emoji. In a normal text field type ::fish and choose a result to replace that query. Dismiss to keep the literal text. The strip is disabled by default and isn't offered in sensitive fields.",
        "::fish   →   🐟",
    )
    ReferenceBlock(
        "06",
        "Make it yours",
        "Use Settings search to find gestures, key remapping, custom boards, effects and theme controls. A/B board sides can each have nine custom keys. If something feels different, check your cut and settings before assuming it's broken.",
    )
    FreePractice()
    FlightButton("Try Flight School instead", "tutorial-guide-to-flight", onPlay, modifier = Modifier.fillMaxWidth(), accent = Pink)
    FlightButton("Finish", "tutorial-guide-finish", onExit, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun practiceFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = Paper,
        unfocusedTextColor = Paper,
        focusedContainerColor = Panel,
        unfocusedContainerColor = Panel,
        focusedLabelColor = Cyan,
        unfocusedLabelColor = Muted,
        focusedBorderColor = Cyan,
        unfocusedBorderColor = Muted,
        cursorColor = Pink,
    )

@Composable
private fun FreePractice() {
    var draft by remember { mutableStateOf("") }
    Body("Live typing area: use your currently selected keyboard. Practice text is not saved by the tutorial.")
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        modifier = Modifier.fillMaxWidth().testTag("tutorial-live-practice"),
        label = { Text("Type something here") },
        colors = practiceFieldColors(),
    )
    FlightButton("Clear practice text", "tutorial-clear-practice", { draft = "" }, accent = Muted)
}

@Composable
private fun FlightSchool(onGuide: () -> Unit, onExit: () -> Unit) {
    var stepIndex by rememberSaveable { mutableStateOf(FlightStep.TAP.ordinal) }
    val step = FlightStep.entries[stepIndex]
    var feedback by rememberSaveable { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    fun event(event: FlightEvent) {
        val next = step.advance(event)
        if (next == step) {
            feedback = "Not quite. No penalty — try the indicated action again."
        } else {
            stepIndex = next.ordinal
            feedback = "✓ Station cleared!"
        }
    }
    FlightHeading("Flight School")
    Text(
        "STATIONS  ${stepIndex.coerceAtMost(5)} / 5    " + "◆".repeat(stepIndex.coerceAtMost(5)) + "◇".repeat(5 - stepIndex.coerceAtMost(5)),
        color = Amber,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
    )
    Body("A simulated practice board using the default controls. It won't modify your actual keyboard.")
    Text(feedback, color = Cyan, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontSize = 15.sp)
    when (step) {
        FlightStep.TAP -> {
            ReferenceBlock("01", "Take off", "Tap the center of the sample key. This rehearses a center action on ME-Like.")
            FlightButton("●  A", "flight-tap-key", { event(FlightEvent.TAP) }, modifier = Modifier.fillMaxWidth().height(110.dp), accent = Pink)
        }
        FlightStep.SWIPE -> {
            ReferenceBlock("02", "Catch the wind", "Begin on the sample key and swipe to the right. A wrong direction simply lets you retry.")
            SwipePad("●   →", "flight-right-pad", Pink) { direction ->
                if (direction != null) event(direction) else feedback = "Try a longer, straight right swipe."
            }
            FlightButton("Accessible alternative: right →", "flight-right-alternative", { event(FlightEvent.RIGHT) }, accent = Muted)
        }
        FlightStep.DECK -> {
            ReferenceBlock("03", "Discover the deck", "Tap the sample diamond to reveal the toolbox, just as in the default toolbar.")
            FlightButton("◇  Open Tool Deck", "flight-open-deck", { event(FlightEvent.OPEN_DECK) }, modifier = Modifier.fillMaxWidth(), accent = Pink)
        }
        FlightStep.CYCLE -> {
            ReferenceBlock("04", "Change your view", "Default down swipe selects the next toolbar view; up selects the previous. Inversion is available in Toolbar Controls.")
            Text("Tool Deck   𝕱  ☺  U+  ⚙", color = Paper, fontSize = 23.sp)
            SwipePad("◇\n↓", "flight-down-pad", Cyan) { direction ->
                if (direction != null) event(direction) else feedback = "Try a longer, straight downward swipe."
            }
            FlightButton("Accessible alternative: down ↓", "flight-down-alternative", { event(FlightEvent.DOWN) }, accent = Muted)
        }
        FlightStep.EMOJI -> {
            ReferenceBlock("05", "Catch a fish", "Type ::fish in this simulator or insert the demo query, then tap the fish result. The live emoji search is opt-in; enable it in Context Engine if you want it outside Flight School.")
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (it.trim() == "🐟") event(FlightEvent.PICK_FISH)
                },
                label = { Text("Emoji search") },
                colors = practiceFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("flight-emoji-query"),
                singleLine = true,
            )
            FlightButton("Insert demo: ::fish", "flight-demo-query", { query = "::fish" })
            val matches = EmojiShortcodeSearch.suggest(query)?.matches.orEmpty()
            if (query.startsWith("::")) {
                if (matches.isEmpty()) Body("No matches yet. Try fish.")
                // At most three rows; keep the practice target easy to find.
                matches.take(9).chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { match ->
                            FlightButton(
                                match.emoji,
                                "flight-emoji-${match.emoji}",
                                {
                                    if (match.emoji == "🐟") {
                                        query = match.emoji
                                        event(FlightEvent.PICK_FISH)
                                    } else {
                                        feedback = "That's another emoji. Select the little fish 🐟."
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        FlightStep.COMPLETE -> {
            FlightHeading("Flight cleared!  ✦")
            Body("You've practiced a center tap, directional swipe, Tool Deck, view cycling, and emoji selection. Five out of five; no score is stored.")
            FreePractice()
            FlightButton("Finish", "flight-finish", onExit, modifier = Modifier.fillMaxWidth(), accent = Pink)
            FlightButton("Replay Flight School", "flight-replay", {
                stepIndex = 0
                feedback = ""
                query = ""
            }, modifier = Modifier.fillMaxWidth())
        }
    }
    FlightButton("Switch to the field guide", "flight-to-guide", onGuide, modifier = Modifier.fillMaxWidth(), accent = Muted)
}

@Composable
private fun SwipePad(label: String, tag: String, accent: Color, onGesture: (FlightEvent?) -> Unit) {
    val currentGesture by rememberUpdatedState(onGesture)
    Box(
        Modifier
            .fillMaxWidth()
            .height(128.dp)
            .background(Panel, Cut)
            .border(2.dp, accent, Cut)
            .testTag(tag)
            .pointerInput(tag) {
                var dx = 0f
                var dy = 0f
                val minimum = 22.dp.toPx()
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f },
                    onDragCancel = { dx = 0f; dy = 0f },
                    onDragEnd = { currentGesture(flightDirection(dx, dy, minimum)) },
                ) { change, dragAmount ->
                    change.consume()
                    dx += dragAmount.x
                    dy += dragAmount.y
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = accent, fontWeight = FontWeight.Bold, fontSize = 38.sp, lineHeight = 39.sp)
    }
}

private data class GliderPart(
    val title: String,
    val summary: String,
    val destinations: List<Pair<String, String>>,
)

private val gliderParts = listOf(
    GliderPart(
        "Airframe / fit",
        "Choose a gem cut and tune the size, placement and controls. Your currently selected cut is fine if you like it.",
        listOf("Gem cuts" to "gemCuts", "Keyboard tuning" to "lookAndFeel", "Character layouts & key choices" to "settingsSection/layout"),
    ),
    GliderPart(
        "Wings / paint",
        "Keep the starter/default look, choose a different theme, or sculpt the backgrounds, borders, gradients and fonts in the existing editors.",
        listOf("Theme manager" to "advancedLookAndFeel", "Appearance controls" to "settingsSection/appearance"),
    ),
    GliderPart(
        "Control surfaces",
        "Tune swipe behavior and decide what the individual keys or custom boards do. Key assignments are optional; the supplied layout already works.",
        listOf("Gestures & typing behavior" to "behavior", "Key & word selection" to "advancedKeyWordSelection", "Board management" to "advancedBoards"),
    ),
    GliderPart(
        "Instrument panel",
        "Explore character tools, field-aware behavior, optional emoji shortcuts and clipboard controls. Keep private features disabled unless you actually want them.",
        listOf("Character tools" to "advancedCharacters", "Context Engine" to "contextEngine", "Clipboard" to "clipboardSettings"),
    ),
    GliderPart(
        "Flight effects",
        "Choose sound, vibration and visible key effects, or fly quietly. The preview in existing settings reflects your actual theme.",
        listOf("Keypress effects" to "keypressEffects", "Keypress sounds" to "keypressSounds", "Feedback and sound" to "settingsSection/sound"),
    ),
    GliderPart(
        "Flight log",
        "Export a backup of your keyboard settings when ready. Power options can tune how much visual processing the keyboard uses. No need to alter them if the current flight is smooth.",
        listOf("Backup and restore" to "backupAndRestore", "Power options" to "advancedPowerOptions"),
    ),
)

@Composable
private fun GliderWizard(onOpenSettings: (String) -> Unit, onExit: () -> Unit) {
    var part by rememberSaveable { mutableStateOf(0) }
    FlightHeading("Glider workshop")
    Body("Optional, around 10–20 minutes if you explore all the parts. You're free to keep the default or any current choices. Open real settings, then use Back to return to this checkpoint.")
    GliderArt(part)
    if (part == gliderParts.size) {
        FlightHeading("Ready for flight")
        Body("Your kiwi has assembled its glider! Only settings you chose to change in the actual editors have changed. The workshop itself never overwrites your choices.")
        FreePractice()
        FlightButton("Finish", "glider-finish", onExit, modifier = Modifier.fillMaxWidth())
        FlightButton("Review all parts again", "glider-replay", { part = 0 }, accent = Muted, modifier = Modifier.fillMaxWidth())
    } else {
        val current = gliderParts[part]
        ReferenceBlock("PART ${part + 1} / ${gliderParts.size}", current.title, current.summary)
        current.destinations.forEach { (title, route) ->
            FlightButton("Open $title", "glider-setting-$route", { onOpenSettings(route) }, modifier = Modifier.fillMaxWidth())
        }
        FlightButton("Next part ›", "glider-next", { part++ }, accent = Pink, modifier = Modifier.fillMaxWidth())
        FlightButton("Keep current choices / skip part", "glider-skip-part", { part++ }, accent = Muted, modifier = Modifier.fillMaxWidth())
        if (part > 0) FlightButton("‹ Previous part", "glider-previous", { part-- }, accent = Muted)
    }
    FlightButton("Exit workshop", "glider-exit", onExit, accent = Muted, modifier = Modifier.fillMaxWidth())
}

/** Original, scalable little kiwi and its accumulating glider components. */
@Composable
private fun GliderArt(part: Int) {
    Canvas(
        Modifier.fillMaxWidth().height(160.dp).background(Panel, Cut).border(1.dp, Muted.copy(alpha = .4f), Cut)
            .semantics { contentDescription = "Little kiwi building a glider, part ${(part + 1).coerceAtMost(gliderParts.size)}" },
    ) {
        val w = size.width
        val h = size.height
        fun point(x: Float, y: Float) = Offset(w * x, h * y)
        // Ground and frame.
        drawLine(Muted.copy(alpha = .4f), point(.08f, .86f), point(.92f, .86f), strokeWidth = 2.dp.toPx())
        drawLine(Amber, point(.22f, .63f), point(.54f, .39f), strokeWidth = 3.dp.toPx())
        drawLine(Amber, point(.54f, .39f), point(.84f, .65f), strokeWidth = 3.dp.toPx())
        drawLine(Amber, point(.54f, .39f), point(.54f, .79f), strokeWidth = 3.dp.toPx())
        val wings = Path().apply {
            moveTo(w * .22f, h * .63f)
            lineTo(w * .54f, h * .39f)
            lineTo(w * .84f, h * .65f)
            lineTo(w * .54f, h * .54f)
            close()
        }
        if (part >= 1) {
            drawPath(wings, if (part >= 2) Cyan.copy(alpha = .75f) else Muted.copy(alpha = .55f))
            drawPath(wings, Amber, style = Stroke(2.dp.toPx()))
        }
        if (part >= 3) {
            drawCircle(Pink, radius = h * .055f, center = point(.54f, .57f))
            drawLine(Pink, point(.51f, .60f), point(.57f, .60f), strokeWidth = 2.dp.toPx())
        }
        if (part >= 4) {
            drawCircle(Cyan, radius = h * .015f, center = point(.28f, .66f))
            drawCircle(Pink, radius = h * .015f, center = point(.78f, .68f))
        }
        // Round, flightless workshop kiwi: belly, head, beak, eye, feet.
        val brown = Color(0xFFB98355)
        drawOval(brown, topLeft = point(.08f, .42f), size = Size(w * .21f, h * .40f))
        drawCircle(brown, radius = h * .12f, center = point(.26f, .44f))
        drawLine(Amber, point(.30f, .44f), point(.41f, .49f), strokeWidth = 4.dp.toPx())
        drawCircle(Ink, radius = h * .025f, center = point(.27f, .42f))
        drawLine(Amber, point(.15f, .78f), point(.13f, .86f), strokeWidth = 3.dp.toPx())
        drawLine(Amber, point(.22f, .78f), point(.24f, .86f), strokeWidth = 3.dp.toPx())
        if (part == gliderParts.size) {
            drawCircle(Pink, radius = h * .027f, center = point(.9f, .32f))
            drawCircle(Amber, radius = h * .018f, center = point(.82f, .29f))
        }
    }
}
