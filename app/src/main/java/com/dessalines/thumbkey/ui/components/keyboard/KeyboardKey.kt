package com.dessalines.thumbkey.ui.components.keyboard
import android.content.Context
import android.os.Build
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.lerp
import com.dessalines.thumbkey.IMEService
import com.dessalines.thumbkey.effects.ActionSoundEngine
import com.dessalines.thumbkey.effects.ActionSoundPreferences
import com.dessalines.thumbkey.effects.SoundSelection
import com.dessalines.thumbkey.effects.SoundTrigger
import com.dessalines.thumbkey.effects.TaskerKeyBindings
import com.dessalines.thumbkey.utils.CircularDirection
import com.dessalines.thumbkey.utils.CircularDragAction
import com.dessalines.thumbkey.utils.FontSizeVariant
import com.dessalines.thumbkey.utils.KeyAction
import com.dessalines.thumbkey.utils.KeyC
import com.dessalines.thumbkey.utils.KeyDisplay
import com.dessalines.thumbkey.utils.KeyItemC
import com.dessalines.thumbkey.utils.KeyboardDefinitionSettings
import com.dessalines.thumbkey.utils.KeyboardPosition
import com.dessalines.thumbkey.utils.Selection
import com.dessalines.thumbkey.utils.SlideType
import com.dessalines.thumbkey.utils.SwipeDirection
import com.dessalines.thumbkey.utils.SwipeNWay
import com.dessalines.thumbkey.utils.TAG
import com.dessalines.thumbkey.utils.buildTapActions
import com.dessalines.thumbkey.utils.circularDirection
import com.dessalines.thumbkey.utils.colorVariantToColor
import com.dessalines.thumbkey.utils.deleteWordBeforeCursor
import com.dessalines.thumbkey.utils.doneKeyAction
import com.dessalines.thumbkey.utils.fontSizeVariantToFontSize
import com.dessalines.thumbkey.utils.isPasswordField
import com.dessalines.thumbkey.utils.nextWordAfterCursor
import com.dessalines.thumbkey.utils.performKeyAction
import com.dessalines.thumbkey.utils.previousWordBeforeCursor
import com.dessalines.thumbkey.utils.pxToSp
import com.dessalines.thumbkey.utils.slideCursorDistance
import com.dessalines.thumbkey.utils.startSelection
import com.dessalines.thumbkey.utils.swipeDirection
import com.dessalines.thumbkey.utils.toPx
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// magic number found from trial and error
private const val DRAG_RETURN_THRESHOLD_FACTOR = 0.71f

private const val SLIDE_HOLD_SLOW_TICK_THRESHOLD = 4 // number of ticks at the slow rate
private const val SLIDE_HOLD_SLOW_TICK_DELAY_MS = 300L // ms between ticks during slow phase
private const val SLIDE_HOLD_FAST_TICK_DELAY_MS = 100L // ms between ticks during fast phase

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeyboardKey(
    key: KeyItemC,
    effectKeyId: String = "key",
    // Hidden background key to detect swipes for. When a swipe isn't captured by the key, the ghost
    // key will attempt to capture it instead. This is derived automatically from the keyboard
    // layout, and should not be set directly in the keyboard definition.
    ghostKey: KeyItemC? = null,
    lastAction: MutableState<Pair<KeyAction, TimeMark>?>,
    animationHelperSpeed: Int,
    animationSpeed: Int,
    autoCapitalize: Boolean,
    keyboardSettings: KeyboardDefinitionSettings,
    spacebarMultiTaps: Boolean,
    vibrateOnTap: Boolean,
    vibrateOnSlide: Boolean,
    soundOnTap: Boolean,
    hideLetters: Boolean,
    hideSymbols: Boolean,
    hideSwipeHints: Boolean = false,
    showControlLegends: Boolean = false,
    capsLock: Boolean,
    legendHeight: Int,
    legendWidth: Int,
    keyPadding: Int,
    keyHeight: Float,
    keyWidth: Float,
    keyBorderWidth: Float,
    keyRadius: Float,
    minSwipeLength: Int,
    slideSensitivity: Int,
    slideEnabled: Boolean,
    slideCursorMovementMode: Int,
    slideSpacebarDeadzoneEnabled: Boolean,
    slideBackspaceDeadzoneEnabled: Boolean,
    onToggleShiftMode: (enable: Boolean) -> Unit,
    onToggleCtrlMode: (enable: Boolean) -> Unit,
    onToggleAltMode: (enable: Boolean) -> Unit,
    onToggleNumericMode: (enable: Boolean) -> Unit,
    onToggleEmojiMode: (enable: Boolean) -> Unit,
    onToggleClipboardMode: (enable: Boolean) -> Unit,
    onToggleCapsLock: () -> Unit,
    onToggleHideLetters: () -> Unit,
    onAutoCapitalize: (enable: Boolean) -> Unit,
    onSwitchLanguage: () -> Unit,
    onChangePosition: ((old: KeyboardPosition) -> KeyboardPosition) -> Unit,
    onKeyEvent: (action: KeyAction) -> Unit,
    oppositeCaseKey: KeyItemC? = null,
    numericKey: KeyItemC? = null,
    dragReturnEnabled: Boolean,
    circularDragEnabled: Boolean,
    clockwiseDragAction: CircularDragAction,
    counterclockwiseDragAction: CircularDragAction,
    slideHoldEnabled: Boolean,
    keyGradient: KeyboardBackdrop? = null,
    keyBorderGradient: KeyboardBackdrop? =
        if (KeywiAppearancePreferences.currentEnabled) BIRDIE_GOLD_BORDER else null,
    keyGradientCanvasWidth: Float = 0f,
    keyGradientCanvasHeight: Float = 0f,
    keyGradientOffsetX: Float = 0f,
    keyGradientOffsetY: Float = 0f,
    keyDesignId: String = "",
    keyDesignMode: com.dessalines.thumbkey.utils.KeyboardMode = com.dessalines.thumbkey.utils.KeyboardMode.MAIN,
    keySequenceIndex: Int = 0,
    keyRectangles: Map<String, KeyCanvasRect> = emptyMap(),
) {
    // Necessary for swipe settings to get updated correctly
    val id =
        key.toString() + ghostKey.toString() + animationHelperSpeed + animationSpeed + autoCapitalize +
            vibrateOnTap + vibrateOnSlide + soundOnTap + legendHeight + legendWidth + minSwipeLength +
            slideSensitivity + slideEnabled + slideCursorMovementMode + slideSpacebarDeadzoneEnabled +
            slideBackspaceDeadzoneEnabled + dragReturnEnabled + circularDragEnabled +
            clockwiseDragAction.ordinal + counterclockwiseDragAction.ordinal +
            slideHoldEnabled

    val ctx = LocalContext.current
    val ime = ctx as IMEService
    val scope = rememberCoroutineScope()

    // Do not expose typed-key effects in password editors.
    val isPasswordField = isPasswordField(ime)
    var soundPressDispatched by remember { mutableStateOf(false) }
    var gifPressDispatched by remember { mutableStateOf(false) }
    var heldEffectPendingRelease by remember { mutableStateOf(false) }
    var taskerReservesSwipe by remember { mutableStateOf(false) }

    // Directional assignments wait for a resolved gesture; general packs can play on touch-down.
    fun actionEffects(
        direction: String,
        phase: SoundTrigger,
    ) {
        if (phase != SoundTrigger.PRESS || !soundPressDispatched) {
            ActionSoundEngine.fire(ctx, direction = direction, keyId = effectKeyId, phase = phase)
            if (phase == SoundTrigger.PRESS) soundPressDispatched = true
        }
        if (!isPasswordField && (phase != SoundTrigger.PRESS || !gifPressDispatched)) {
            val x =
                if (keyGradientCanvasWidth >
                    0f
                ) {
                    (keyGradientOffsetX + key.widthMultiplier * keyWidth / 2f) / keyGradientCanvasWidth
                } else {
                    0.5f
                }
            val y = if (keyGradientCanvasHeight > 0f) (keyGradientOffsetY + keyHeight / 2f) / keyGradientCanvasHeight else 0.5f
            ActionGifRuntime.trigger(ctx, effectKeyId, direction, phase.name.lowercase(), x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
            if (phase == SoundTrigger.PRESS) gifPressDispatched = true
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isDragged = remember { mutableStateOf(false) }
    val releasedKey = remember { mutableStateOf<String?>(null) }

    var tapCount by remember { mutableIntStateOf(0) }
    val tapActions =
        if (spacebarMultiTaps) {
            buildTapActions(key)
        } else {
            listOf(key.center.action)
        }

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var hasSlideMoveCursorTriggered by remember { mutableStateOf(false) }
    var timeOfLastAccelerationInput by remember { mutableLongStateOf(0L) }
    var accentTrail by remember { mutableStateOf(emptyList<AccentTrailPoint>()) }
    var positions by remember { mutableStateOf(listOf<Offset>()) }
    var maxOffset by remember { mutableStateOf(Offset(0f, 0f)) }

    var selection by remember { mutableStateOf(Selection()) }

    // Slide-hold states
    var slideHoldDirection by remember { mutableStateOf<SwipeDirection?>(null) }
    var slideHoldReturnDetected by remember { mutableStateOf(false) }
    var slideHoldTickCount by remember { mutableIntStateOf(0) }
    var slideHoldRepeatJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val appearanceEnabled = KeywiAppearancePreferences.currentEnabled
    val baseKeyTheme = KeyThemePreferences.current
    val keyTheme = baseKeyTheme.forKey(keyDesignId, keyDesignMode)
    val density = LocalDensity.current
    val gradientWidthPx = with(density) { keyGradientCanvasWidth.dp.toPx() }
    val gradientHeightPx = with(density) { keyGradientCanvasHeight.dp.toPx() }
    val gradientOffsetXPx = with(density) { (keyGradientOffsetX + keyPadding).dp.toPx() }
    val gradientOffsetYPx = with(density) { (keyGradientOffsetY + keyPadding).dp.toPx() }
    val groupSurface =
        if (appearanceEnabled) {
            baseKeyTheme
                .groupCanvasForKey(
                    keyDesignId,
                    KeyGradientLayer.SURFACE,
                    keyRectangles,
                    keyDesignMode,
                )?.scaled(density.density)
        } else {
            null
        }
    val groupBorder =
        if (appearanceEnabled) {
            baseKeyTheme
                .groupCanvasForKey(
                    keyDesignId,
                    KeyGradientLayer.BORDER,
                    keyRectangles,
                    keyDesignMode,
                )?.scaled(density.density)
        } else {
            null
        }
    val sharedBorder = appearanceEnabled && keyTheme.borderDistribution == GradientDistribution.SHARED
    val borderPhase =
        if (appearanceEnabled && groupBorder == null) {
            gradientPhaseDegrees(
                keyTheme.borderDistribution,
                keyDesignId,
                keySequenceIndex,
                keyTheme.borderPhaseStepDegrees,
                keyTheme.borderRandomSeed,
            )
        } else {
            0f
        }
    val idleGradient =
        if (appearanceEnabled) {
            if (keyTheme.surfaceStyle == KeySurfaceStyle.GRADIENT) keyTheme.surfaceGradient else null
        } else {
            keyGradient
        }
    val activeBorderGradient =
        if (appearanceEnabled) {
            if (keyTheme.borderStyle == KeyBorderStyle.GRADIENT) keyTheme.borderGradient else null
        } else {
            keyBorderGradient
        }
    val drawBorder = !appearanceEnabled || keyTheme.borderStyle == KeyBorderStyle.GRADIENT || keyTheme.borderStyle == KeyBorderStyle.SOLID
    val backgroundColor =
        if (!(isDragged.value || isPressed)) {
            if (appearanceEnabled) {
                when (keyTheme.surfaceStyle) {
                    KeySurfaceStyle.SOLID -> keyTheme.surfaceColor
                    KeySurfaceStyle.GRADIENT, KeySurfaceStyle.NONE -> Color.Transparent
                }
            } else {
                colorVariantToColor(colorVariant = key.backgroundColor)
            }
        } else {
            MaterialTheme.colorScheme.inversePrimary
        }

    val keyBorderColour = if (appearanceEnabled) keyTheme.borderColor else MaterialTheme.colorScheme.outline
    val keySize = (keyHeight + keyWidth) / 2.0
    val view = LocalView.current


    /**
     * The type of haptic feedback to use when moving the cursor with slide
     * gestures, based on the device's supported API.
     */
    val slideHapticConstant =
        if (Build.VERSION.SDK_INT >= 27) {
            HapticFeedbackConstants.TEXT_HANDLE_MOVE
        } else {
            // Compatible with API 24, but vibration will not distinguish between tap and slide
            HapticFeedbackConstants.KEYBOARD_TAP
        }

    LaunchedEffect(key1 = isPressed) {
        if (isPressed) {
            soundPressDispatched = false
            gifPressDispatched = false
            heldEffectPendingRelease = false
            val sounds = ActionSoundPreferences.get(ctx)
            if (sounds.selection != SoundSelection.DIRECTION && sounds.keys.isEmpty() && sounds.directions.isEmpty()) {
                ActionSoundEngine.fire(ctx, keyId = effectKeyId, phase = SoundTrigger.PRESS)
                soundPressDispatched = true
            }
            val gifs = ActionGifPreferences.current
            if (!isPasswordField && gifs.mode != "direction" && gifs.keyAssignments.isEmpty() && gifs.directionAssignments.isEmpty()) {
                val x =
                    if (keyGradientCanvasWidth >
                        0f
                    ) {
                        (keyGradientOffsetX + key.widthMultiplier * keyWidth / 2f) / keyGradientCanvasWidth
                    } else {
                        0.5f
                    }
                val y = if (keyGradientCanvasHeight > 0f) (keyGradientOffsetY + keyHeight / 2f) / keyGradientCanvasHeight else 0.5f
                ActionGifRuntime.trigger(ctx, effectKeyId, "CENTER", "press", x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
                gifPressDispatched = true
            }
            if (vibrateOnTap && com.dessalines.thumbkey.effects.FeedbackPreferences.hapticsAllowed(ctx)) {
                // This is a workaround for only having LongPress
                // https://stackoverflow.com/questions/68333741/how-to-perform-a-haptic-feedback-in-jetpack-compose
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        } else if (heldEffectPendingRelease) {
            heldEffectPendingRelease = false
            actionEffects("HOLD", SoundTrigger.RELEASE)
        }
    }

    suspend fun repeatCursorMovement(dir: SwipeDirection) {
        var tickCount = 0
        while (currentCoroutineContext().isActive) {
            val delayMs =
                if (tickCount < SLIDE_HOLD_SLOW_TICK_THRESHOLD) {
                    SLIDE_HOLD_SLOW_TICK_DELAY_MS
                } else {
                    SLIDE_HOLD_FAST_TICK_DELAY_MS
                }
            delay(delayMs)
            val keyCode =
                when (dir) {
                    SwipeDirection.LEFT -> {
                        KeyEvent.KEYCODE_DPAD_LEFT
                    }

                    SwipeDirection.RIGHT -> {
                        KeyEvent.KEYCODE_DPAD_RIGHT
                    }

                    else -> {
                        // This should never happen)
                        Log.d(TAG, "ERROR: Invalid swipe direction: $dir")
                    }
                }
            if (slideHoldReturnDetected) {
                if (dir == SwipeDirection.RIGHT) nextWordAfterCursor(ime) else previousWordBeforeCursor(ime)
            } else {
                ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            }
            tickCount++
            slideHoldTickCount = tickCount
            if (vibrateOnSlide && com.dessalines.thumbkey.effects.FeedbackPreferences.hapticsAllowed(ctx)) view.performHapticFeedback(slideHapticConstant)
        }
    }

    suspend fun repeatDeleteAction() {
        var tickCount = 0
        while (currentCoroutineContext().isActive) {
            val delayMs =
                if (tickCount < SLIDE_HOLD_SLOW_TICK_THRESHOLD) {
                    SLIDE_HOLD_SLOW_TICK_DELAY_MS
                } else {
                    SLIDE_HOLD_FAST_TICK_DELAY_MS
                }
            delay(delayMs)
            if (slideHoldReturnDetected) {
                deleteWordBeforeCursor(ime)
            } else {
                ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
                ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            }
            tickCount++
            slideHoldTickCount = tickCount
            if (vibrateOnSlide && com.dessalines.thumbkey.effects.FeedbackPreferences.hapticsAllowed(ctx)) view.performHapticFeedback(slideHapticConstant)
        }
    }

    /**
     * Resets all state variables associated with the slide-hold gesture.
     *
     * @return The number of ticks that occurred during the slide-hold before it was reset.
     */
    fun resetSlideHoldVariables(): Int {
        // Always clean up slide-hold at drag end. Capture ticks before clearing
        // so the branch below can decide whether the hold actually fired.
        val slideHoldTicks = slideHoldTickCount
        slideHoldRepeatJob?.cancel()
        slideHoldRepeatJob = null
        slideHoldDirection = null
        slideHoldReturnDetected = false
        slideHoldTickCount = 0
        return slideHoldTicks
    }

    fun handleSlideHold() {
        // Slide-hold: detect swipe direction, then
        // repeat cursor movement (spacebar) or deletion (backspace) while held
        val returnThreshold = minSwipeLength * DRAG_RETURN_THRESHOLD_FACTOR

        if (slideHoldDirection != null) {
            // Direction already detected; check for return gesture.
            if (!slideHoldReturnDetected && maxOffset.getDistance() >= minSwipeLength) {
                // Mirrors the drag-return detection in onDragEnd: the gesture qualifies as "slide-and-return" if either
                // (a) it's close enough to the origin, or
                // (b) it moved into a different cardinal direction from the max-offset direction.
                val currentOffset = positions.lastOrNull() ?: Offset(offsetX, offsetY)
                val closeEnough = currentOffset.getDistance() <= returnThreshold
                val currentSwipeDirection =
                    swipeDirection(
                        currentOffset.x,
                        currentOffset.y,
                        minSwipeLength,
                        SwipeNWay.FOUR_WAY_CROSS,
                    )
                val maxSwipeDirection =
                    swipeDirection(
                        maxOffset.x,
                        maxOffset.y,
                        minSwipeLength,
                        SwipeNWay.FOUR_WAY_CROSS,
                    )
                val oppositeDirection = currentSwipeDirection != maxSwipeDirection
                if (closeEnough || oppositeDirection) {
                    slideHoldReturnDetected = true
                }
            }
        } else {
            // Try to detect cardinal swipe direction
            val dir =
                swipeDirection(
                    offsetX,
                    offsetY,
                    minSwipeLength,
                    SwipeNWay.FOUR_WAY_CROSS,
                )
            if (dir == null) {
                return
            }

            slideHoldDirection = dir
            when (key.slideType) {
                SlideType.MOVE_CURSOR -> {
                    if (dir == SwipeDirection.LEFT || dir == SwipeDirection.RIGHT) {
                        // Launch repeating cursor movement coroutine
                        slideHoldRepeatJob = scope.launch { repeatCursorMovement(dir) }
                    }
                }

                SlideType.DELETE -> {
                    // Backspace: only left-swipe is supported
                    if (dir == SwipeDirection.LEFT) {
                        slideHoldRepeatJob = scope.launch { repeatDeleteAction() }
                    }
                }

                SlideType.NONE -> {}
            }
        }
    }

    val keyboardKeyModifier =
        Modifier
            .height(keyHeight.dp)
            .width(keyWidth.dp * key.widthMultiplier)
            .padding(keyPadding.dp)
            .then(
                if (appearanceEnabled && keyTheme.borderStyle == KeyBorderStyle.SHADOW) {
                    Modifier.shadow(
                        keyTheme.shadowElevation.dp,
                        RoundedCornerShape(keyRadius.dp),
                        clip = false,
                        ambientColor = keyTheme.shadowColor.copy(alpha = keyTheme.shadowAlpha),
                        spotColor = keyTheme.shadowColor.copy(alpha = keyTheme.shadowAlpha),
                    )
                } else {
                    Modifier
                },
            ).clip(RoundedCornerShape(keyRadius.dp))
            .then(
                if (!(isDragged.value || isPressed) && idleGradient != null) {
                    Modifier.keyboardGradientSlice(
                        backdrop = idleGradient,
                        canvasWidth = groupSurface?.width ?: gradientWidthPx,
                        canvasHeight = groupSurface?.height ?: gradientHeightPx,
                        offsetX = gradientOffsetXPx - (groupSurface?.left ?: 0f),
                        offsetY = gradientOffsetYPx - (groupSurface?.top ?: 0f),
                    )
                } else {
                    Modifier.background(color = backgroundColor)
                },
            ).then(
                if (drawBorder && keyBorderWidth > 0.0) {
                    if (activeBorderGradient != null) {
                        Modifier.keyboardGradientBorder(
                            backdrop = activeBorderGradient,
                            width = keyBorderWidth.dp,
                            radius = keyRadius.dp,
                            canvasWidth = groupBorder?.width ?: if (sharedBorder) gradientWidthPx else 0f,
                            canvasHeight = groupBorder?.height ?: if (sharedBorder) gradientHeightPx else 0f,
                            offsetX =
                                if (groupBorder !=
                                    null
                                ) {
                                    gradientOffsetXPx - groupBorder.left
                                } else if (sharedBorder) {
                                    gradientOffsetXPx
                                } else {
                                    0f
                                },
                            offsetY =
                                if (groupBorder !=
                                    null
                                ) {
                                    gradientOffsetYPx - groupBorder.top
                                } else if (sharedBorder) {
                                    gradientOffsetYPx
                                } else {
                                    0f
                                },
                            phaseDegrees = borderPhase,
                        )
                    } else {
                        Modifier.border(
                            keyBorderWidth.dp,
                            keyBorderColour,
                            shape = RoundedCornerShape(keyRadius.dp),
                        )
                    }
                } else {
                    Modifier
                },
            )
            // Note: pointerInput has a delay when switching keyboards, so you must use this
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                hapticFeedbackEnabled = false, // We manually trigger haptics instead
                onClick = {
                    actionEffects("CENTER", SoundTrigger.PRESS)
                    // Set the last key info, and the tap count
                    val cAction = key.center.action
                    lastAction.value?.let { (lastAction, time) ->
                        if (time.elapsedNow() < 1.seconds && lastAction == cAction && !ime.didCursorMove()) {
                            tapCount += 1
                        } else {
                            tapCount = 0
                        }
                    }
                    lastAction.value = Pair(cAction, TimeSource.Monotonic.markNow())

                    // Set the correct action
                    val action =
                        if (TaskerKeyBindings.dispatch(ctx, effectKeyId, "CENTER")) {
                            KeyAction.Noop
                        } else {
                            tapActions[
                                tapCount %
                                    tapActions.size,
                            ]
                        }
                    performKeyAction(
                        action = action,
                        ime = ime,
                        autoCapitalize = autoCapitalize,
                        keyboardSettings = keyboardSettings,
                        onToggleShiftMode = onToggleShiftMode,
                        onToggleCtrlMode = onToggleCtrlMode,
                        onToggleAltMode = onToggleAltMode,
                        onToggleNumericMode = onToggleNumericMode,
                        onToggleEmojiMode = onToggleEmojiMode,
                        onToggleClipboardMode = onToggleClipboardMode,
                        onToggleCapsLock = onToggleCapsLock,
                        onToggleHideLetters = onToggleHideLetters,
                        onAutoCapitalize = onAutoCapitalize,
                        onSwitchLanguage = onSwitchLanguage,
                        onChangePosition = onChangePosition,
                        onKeyEvent = onKeyEvent,
                    )
                    doneKeyAction(scope, action, isDragged, releasedKey, animationHelperSpeed)
                    actionEffects("CENTER", SoundTrigger.RELEASE)
                },
                onLongClick = {
                    (if (TaskerKeyBindings.dispatch(ctx, effectKeyId, "HOLD")) KeyAction.Noop else key.longPress)?.let { action ->
                        actionEffects("HOLD", SoundTrigger.PRESS)
                        performKeyAction(
                            action = action,
                            ime = ime,
                            autoCapitalize = autoCapitalize,
                            keyboardSettings = keyboardSettings,
                            onToggleShiftMode = onToggleShiftMode,
                            onToggleCtrlMode = onToggleCtrlMode,
                            onToggleAltMode = onToggleAltMode,
                            onToggleNumericMode = onToggleNumericMode,
                            onToggleEmojiMode = onToggleEmojiMode,
                            onToggleClipboardMode = onToggleClipboardMode,
                            onToggleCapsLock = onToggleCapsLock,
                            onToggleHideLetters = onToggleHideLetters,
                            onAutoCapitalize = onAutoCapitalize,
                            onSwitchLanguage = onSwitchLanguage,
                            onChangePosition = onChangePosition,
                            onKeyEvent = onKeyEvent,
                        )
                        doneKeyAction(scope, action, isDragged, releasedKey, animationHelperSpeed)
                        heldEffectPendingRelease = true
                        if (vibrateOnTap && com.dessalines.thumbkey.effects.FeedbackPreferences.hapticsAllowed(ctx)) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                    }
                },
            )
            // The key1 is necessary, otherwise new swipes wont work
            .pointerInput(key1 = id) {
                detectDragGestures(
                    onDragStart = {
                        if (!isPasswordField) accentTrail = listOf(AccentTrailPoint(it))
                        taskerReservesSwipe = TaskerKeyBindings.reservesSwipe(ctx, effectKeyId)
                        isDragged.value = true
                    },
                    onDrag = onDrag@{ change, dragAmount ->
                        if (!isPasswordField) accentTrail = (accentTrail + AccentTrailPoint(change.position)).takeLast(96)
                        change.consume()
                        val (x, y) = dragAmount
                        offsetX += x
                        offsetY += y
                        val offset = Offset(offsetX, offsetY)
                        positions += offset
                        if (offset.getDistanceSquared() > maxOffset.getDistanceSquared()) maxOffset = offset

                        // A replacement task owns its gesture before any legacy slide side effects.
                        if (taskerReservesSwipe) return@onDrag

                        // First detection is large enough to preserve swipe actions.
                        val slideOffsetTrigger = (keySize.dp.toPx() * 0.75) + minSwipeLength

                        // These keys have a lot of functionality.
                        // We can tap; swipe; slide the cursor left/right; select and delete text
                        // Spacebar:
                        //      Swipe up/down/left/right
                        //      Slide gesture
                        //          With slide gesture deadzone to allow normal swipes
                        //          Without deadzone
                        //      Slide up to enter selection mode.
                        // Backspace key:
                        //      Swipe left and right to delete whole word
                        //      Slide gesture delete
                        //          Wtih slide gesture deadzone to allow normal swipes
                        //          Without deadzone
                        if ((key.slideType == SlideType.MOVE_CURSOR || key.slideType == SlideType.DELETE) && slideHoldEnabled) {
                            handleSlideHold()
                        } else if (key.slideType == SlideType.MOVE_CURSOR && slideEnabled) {
                            val slideSelectionOffsetTrigger = (keySize.dp.toPx() * 1.25) + minSwipeLength
                            if (abs(offsetY) > slideSelectionOffsetTrigger) {
                                // If user slides upwards, enable selection
                                hasSlideMoveCursorTriggered = true
                                if (!selection.active) {
                                    // Activate selection
                                    selection = startSelection(ime)
                                }

                                val cursorMovement =
                                    slideCursorDistance(offsetX, timeOfLastAccelerationInput, slideCursorMovementMode, slideSensitivity)
                                timeOfLastAccelerationInput = System.currentTimeMillis()
                                if (cursorMovement >= 1 || cursorMovement <= -1) {
                                    if (cursorMovement < 0.00) {
                                        selection.left(abs(cursorMovement))
                                    } else {
                                        selection.right(abs(cursorMovement))
                                    }
                                    ime.currentInputConnection.setSelection(
                                        selection.start,
                                        selection.end,
                                    )
                                    // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                    offsetX = 0f
                                    // selection has changed; give feedback
                                    if (vibrateOnSlide && com.dessalines.thumbkey.effects.FeedbackPreferences.hapticsAllowed(ctx)) view.performHapticFeedback(slideHapticConstant)
                                }
                            } else if ((
                                    slideSpacebarDeadzoneEnabled &&
                                        (abs(offsetX) > slideOffsetTrigger) &&
                                        // if we've gone past the deadzone
                                        (!hasSlideMoveCursorTriggered)
                                ) ||
                                // OR we don't use the deadzone
                                ((!hasSlideMoveCursorTriggered) && (!slideSpacebarDeadzoneEnabled)) ||
                                // OR we have already started slide gesture mode.
                                hasSlideMoveCursorTriggered
                            ) {
                                // If user slides horizontally only, move cursor

                                // The first time we enter this, reset offsetX, because of the slideOffsetTrigger
                                if (!hasSlideMoveCursorTriggered) {
                                    // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                    offsetX = 0f
                                    hasSlideMoveCursorTriggered = true
                                }

                                var lengthOfSelectedText = 0
                                if (selection.active) {
                                    // Move the cursor to the beginning or end of the selection and exit selection.
                                    val location =
                                        if (offsetX < 0) {
                                            min(selection.start, selection.end)
                                        } else {
                                            max(selection.start, selection.end)
                                        }

                                    selection = Selection(location, location, false)
                                    ime.currentInputConnection.setSelection(
                                        selection.start,
                                        selection.end,
                                    )
                                } else {
                                    // Check if any text has been selected, but the selection wasn't done by this keyboard.
                                    val selectedText = ime.currentInputConnection.getSelectedText(0)
                                    if ((!selectedText.isNullOrEmpty()) && selectedText.isNotEmpty()) {
                                        lengthOfSelectedText = selectedText.length
                                    }
                                }

                                var cursorMovement =
                                    slideCursorDistance(offsetX, timeOfLastAccelerationInput, slideCursorMovementMode, slideSensitivity)
                                timeOfLastAccelerationInput = System.currentTimeMillis()
                                if (cursorMovement > 0) {
                                    // Increment distance by one, because a value of 2 moves the cursor by 1 character.
                                    cursorMovement += 1
                                }

                                // Move the cursor
                                // For some reason, '2' moves the cursor to the right by 1 character.
                                //                 '-1' moves the cursor to the left  by 1 character.
                                if (cursorMovement >= 2 || cursorMovement <= -1) {
                                    if (lengthOfSelectedText > 0) {
                                        // Deselect text that has been selected, but the selection wasn't done by this keyboard.
                                        selection = startSelection(ime)
                                        ime.currentInputConnection.setSelection(
                                            selection.start,
                                            selection.end,
                                        )
                                        // Reset the selection
                                        selection = Selection()

                                        // Move the cursor to the end of the selection if we swipe right.
                                        if (cursorMovement >= 2) {
                                            cursorMovement += lengthOfSelectedText
                                        }
                                    }
                                    ime.currentInputConnection.commitText("", cursorMovement)
                                    // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                    offsetX = 0f
                                    // selection has changed; give feedback
                                    if (vibrateOnSlide && com.dessalines.thumbkey.effects.FeedbackPreferences.hapticsAllowed(ctx)) view.performHapticFeedback(slideHapticConstant)
                                }
                            }
                        } else if (key.slideType == SlideType.DELETE && slideEnabled) {
                            if (!selection.active) {
                                timeOfLastAccelerationInput = System.currentTimeMillis()
                                // Activate selection, first detection is large enough to preserve swipe actions.
                                if ((
                                        slideBackspaceDeadzoneEnabled &&
                                            (abs(offsetX) > slideOffsetTrigger)
                                    ) ||
                                    !slideBackspaceDeadzoneEnabled
                                ) {
                                    // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                    offsetX = 0f
                                    selection = startSelection(ime)
                                }
                            } else {
                                val cursorMovement =
                                    slideCursorDistance(offsetX, timeOfLastAccelerationInput, slideCursorMovementMode, slideSensitivity)
                                timeOfLastAccelerationInput = System.currentTimeMillis()
                                if (cursorMovement >= 1 || cursorMovement <= -1) {
                                    if (cursorMovement < 0.00) {
                                        selection.left(abs(cursorMovement))
                                    } else {
                                        selection.right(abs(cursorMovement))
                                    }
                                    ime.currentInputConnection.setSelection(
                                        selection.start,
                                        selection.end,
                                    )
                                    // reset offsetX, do not reset offsetY when sliding, it will break selecting
                                    offsetX = 0f
                                    // selection has changed; give feedback
                                    if (vibrateOnSlide && com.dessalines.thumbkey.effects.FeedbackPreferences.hapticsAllowed(ctx)) view.performHapticFeedback(slideHapticConstant)
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        val effectDirection =
                            swipeDirection(maxOffset.x, maxOffset.y, minSwipeLength, SwipeNWay.EIGHT_WAY)?.name ?: "CENTER"
                        actionEffects(effectDirection, SoundTrigger.PRESS)
                        lateinit var action: KeyAction

                        val slideHoldTicks = resetSlideHoldVariables()

                        // Match ordinary swipe topology; return gestures retain the outward direction.
                        val taskerDirection =
                            swipeDirection(
                                offsetX,
                                offsetY,
                                minSwipeLength,
                                if (ghostKey == null) key.swipeType else SwipeNWay.EIGHT_WAY,
                            )?.name ?: effectDirection
                        if (TaskerKeyBindings.dispatch(ctx, effectKeyId, taskerDirection)) {
                            action = KeyAction.Noop
                            doneKeyAction(scope, action, isDragged, releasedKey, animationHelperSpeed)
                        } else if ((key.slideType == SlideType.MOVE_CURSOR || key.slideType == SlideType.DELETE) &&
                            slideHoldEnabled && slideHoldTicks > 0
                        ) {
                            // The repeat coroutine already handled all movement/deletion; nothing more to do.
                            action = KeyAction.Noop
                            doneKeyAction(scope, action, isDragged, releasedKey, animationHelperSpeed)
                        } else if (key.slideType == SlideType.NONE ||
                            !slideEnabled || taskerReservesSwipe ||
                            ((key.slideType == SlideType.DELETE) && !selection.active) ||
                            ((key.slideType == SlideType.MOVE_CURSOR) && !hasSlideMoveCursorTriggered)
                        ) {
                            hasSlideMoveCursorTriggered = false

                            // offset where we recognize if the swipe is back to the initial key
                            // this offset needs to take the minSwipeLength into consideration. Otherwise
                            // just a little (1px) swipe back would trigger the DragReturn action
                            val finalOffsetThreshold = minSwipeLength * DRAG_RETURN_THRESHOLD_FACTOR

                            // offset needed, at which the swipe qualifies for DragReturn or Circular
                            // depending on minSwipeLength setting to have consistent swipe lengths or circle sizes
                            val maxOffsetThreshold = minSwipeLength

                            val finalOffset = positions.last()
                            // we also consider the final offset small enough if it's kinda big, but
                            // in a different direction than the max offset. This ensures better
                            // swipe-and-return recognition
                            val finalOffsetSmallEnough =
                                finalOffset.getDistance() <= finalOffsetThreshold ||
                                    (
                                        swipeDirection(finalOffset.x, finalOffset.y, minSwipeLength, key.swipeType)?.equals(
                                            swipeDirection(maxOffset.x, maxOffset.y, minSwipeLength, key.swipeType),
                                        ) != true
                                    )

                            val maxOffsetDistance = maxOffset.getDistance().toDouble()
                            val maxOffsetBigEnough = maxOffsetDistance >= maxOffsetThreshold
                            action =
                                (
                                    if (maxOffsetBigEnough && finalOffsetSmallEnough) {
                                        (
                                            if (circularDragEnabled) {
                                                val circularDragActions =
                                                    mapOf(
                                                        CircularDragAction.OppositeCase to oppositeCaseKey?.center?.action,
                                                        CircularDragAction.Numeric to numericKey?.center?.action,
                                                    )
                                                circularDirection(positions, finalOffsetThreshold, minSwipeLength)?.let {
                                                    when (it) {
                                                        CircularDirection.Clockwise -> {
                                                            circularDragActions[clockwiseDragAction]
                                                        }

                                                        CircularDirection.Counterclockwise -> {
                                                            circularDragActions[counterclockwiseDragAction]
                                                        }
                                                    }
                                                }
                                            } else {
                                                null
                                            }
                                        ) ?: (
                                            if (dragReturnEnabled) {
                                                val swipeDirection =
                                                    swipeDirection(
                                                        maxOffset.x,
                                                        maxOffset.y,
                                                        minSwipeLength,
                                                        if (ghostKey == null) key.swipeType else SwipeNWay.EIGHT_WAY,
                                                    )
                                                key.getSwipe(swipeDirection)?.swipeReturnAction
                                                    ?: oppositeCaseKey?.getSwipe(swipeDirection)?.action
                                                    ?: ghostKey?.getSwipe(swipeDirection)?.swipeReturnAction
                                            } else {
                                                null
                                            }
                                        )
                                    } else {
                                        val swipeDirection =
                                            swipeDirection(
                                                offsetX,
                                                offsetY,
                                                minSwipeLength,
                                                if (ghostKey == null) key.swipeType else SwipeNWay.EIGHT_WAY,
                                            )
                                        key.getSwipe(swipeDirection)?.action ?: (
                                            ghostKey?.getSwipe(swipeDirection)?.action
                                        )
                                    }
                                ) ?: key.center.action

                            performKeyAction(
                                action = action,
                                ime = ime,
                                autoCapitalize = autoCapitalize,
                                keyboardSettings = keyboardSettings,
                                onToggleShiftMode = onToggleShiftMode,
                                onToggleCtrlMode = onToggleCtrlMode,
                                onToggleAltMode = onToggleAltMode,
                                onToggleNumericMode = onToggleNumericMode,
                                onToggleEmojiMode = onToggleEmojiMode,
                                onToggleClipboardMode = onToggleClipboardMode,
                                onToggleCapsLock = onToggleCapsLock,
                                onToggleHideLetters = onToggleHideLetters,
                                onAutoCapitalize = onAutoCapitalize,
                                onSwitchLanguage = onSwitchLanguage,
                                onChangePosition = onChangePosition,
                                onKeyEvent = onKeyEvent,
                            )
                            doneKeyAction(
                                scope,
                                action,
                                isDragged,
                                releasedKey,
                                animationHelperSpeed,
                            )
                        } else if (key.slideType == SlideType.DELETE) {
                            action =
                                KeyAction.SendEvent(
                                    KeyEvent(
                                        KeyEvent.ACTION_DOWN,
                                        KeyEvent
                                            .KEYCODE_DEL,
                                    ),
                                )
                            // only delete if valid selection
                            val sel = ime.currentInputConnection.getSelectedText(0)
                            sel?.let {
                                if (it.isNotEmpty()) {
                                    performKeyAction(
                                        action = action,
                                        ime = ime,
                                        autoCapitalize = autoCapitalize,
                                        keyboardSettings = keyboardSettings,
                                        onToggleShiftMode = onToggleShiftMode,
                                        onToggleCtrlMode = onToggleCtrlMode,
                                        onToggleAltMode = onToggleAltMode,
                                        onToggleNumericMode = onToggleNumericMode,
                                        onToggleEmojiMode = onToggleEmojiMode,
                                        onToggleClipboardMode = onToggleClipboardMode,
                                        onToggleCapsLock = onToggleCapsLock,
                                        onToggleHideLetters = onToggleHideLetters,
                                        onAutoCapitalize = onAutoCapitalize,
                                        onSwitchLanguage = onSwitchLanguage,
                                        onChangePosition = onChangePosition,
                                        onKeyEvent = onKeyEvent,
                                    )
                                }
                                // Play an extra haptic effect on supported devices when slide deleting text
                                if (vibrateOnSlide && com.dessalines.thumbkey.effects.FeedbackPreferences.hapticsAllowed(ctx) && Build.VERSION.SDK_INT >= 30) {
                                    view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                                }
                            }
                            doneKeyAction(
                                scope,
                                action,
                                isDragged,
                                releasedKey,
                                animationHelperSpeed,
                            )
                        } else {
                            hasSlideMoveCursorTriggered = false
                            action =
                                KeyAction.SendEvent(
                                    KeyEvent(
                                        KeyEvent.ACTION_UP,
                                        KeyEvent.KEYCODE_DPAD_RIGHT,
                                    ),
                                )
                            doneKeyAction(
                                scope,
                                action,
                                isDragged,
                                releasedKey,
                                animationHelperSpeed,
                            )
                        }

                        actionEffects(effectDirection, SoundTrigger.RELEASE)

                        // Set tapCount and lastAction to avoid issues with multitap after slide
                        tapCount = 0
                        lastAction.value = Pair(action, TimeSource.Monotonic.markNow())

                        // Reset the drags
                        offsetX = 0f
                        offsetY = 0f
                        maxOffset = Offset(0f, 0f)
                        positions = listOf()

                        // Reset selection
                        selection = Selection()
                    },
                )
            }

    // Nine visual legend slots; the whole-key gesture detector above stays unchanged.
    // Some magic padding numbers so that large radii don't obscure the legends
    val radiusPercent = keyRadius / 100F
    val keyRadiusAdd = 20.dp
    val xPadding = (2 + keyBorderWidth).dp
    val yPadding = (0 + keyBorderWidth).dp

    val diagonalXPadding =
        lerp(
            xPadding,
            xPadding +
                keyRadiusAdd,
            radiusPercent,
        )
    val diagonalYPadding =
        lerp(
            yPadding,
            yPadding + keyRadiusAdd,
            radiusPercent,
        )

    // Replacement tasks own their gesture; do not advertise a new native hint
    // for a gesture which now runs a Tasker task instead.
    val taskerRevision = TaskerKeyBindings.revision
    val replacedDirections = remember(ctx, effectKeyId, taskerRevision, showControlLegends) {
        if (showControlLegends) {
            (SwipeDirection.entries.map { it.name } + "CENTER" + "HOLD").filter { direction ->
                TaskerKeyBindings.get(ctx, effectKeyId, direction)?.mode ==
                    com.dessalines.thumbkey.effects.TaskerBindingMode.REPLACE
            }.toSet()
        } else emptySet()
    }
    val slideHintAllowed = showControlLegends && (slideEnabled || slideHoldEnabled) &&
        replacedDirections.none { it != "CENTER" && it != "HOLD" }
    val hasCursorSlide = slideHintAllowed && key.slideType == SlideType.MOVE_CURSOR
    fun showSwipeControl(direction: SwipeDirection): Boolean =
        showControlLegends && direction.name !in replacedDirections &&
            controlLegendSwipeReachable(direction, key.swipeType, ghostKey != null)

    CompositionLocalProvider(LocalKeyGlyphColor provides if (appearanceEnabled) keyTheme.glyphColor else null) {
    Box(
        modifier = keyboardKeyModifier,
    ) {
        GestureLabelSlot(
            alignment = Alignment.TopStart,
            horizontalInset = diagonalXPadding,
            verticalInset = diagonalYPadding,
        ) {
            if (!hideSwipeHints) {
                TaskerCommandLegend(effectKeyId, "TOP_LEFT", ((keySize - keyBorderWidth) * .28).dp) {
                    key.getSwipe(SwipeDirection.TOP_LEFT)?.let {
                        KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, showSwipeControl(SwipeDirection.TOP_LEFT))
                    }
                }
            }
        }
        GestureLabelSlot(
            alignment = Alignment.TopCenter,
            horizontalInset = 0.dp,
            verticalInset = yPadding,
        ) {
            if (!hideSwipeHints) {
                TaskerCommandLegend(effectKeyId, "TOP", ((keySize - keyBorderWidth) * .28).dp) {
                    key.getSwipe(SwipeDirection.TOP)?.let {
                        KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, showSwipeControl(SwipeDirection.TOP))
                    }
                }
            }
        }
        GestureLabelSlot(
            alignment = Alignment.TopEnd,
            horizontalInset = diagonalXPadding,
            verticalInset = diagonalYPadding,
        ) {
            if (!hideSwipeHints) {
                TaskerCommandLegend(effectKeyId, "TOP_RIGHT", ((keySize - keyBorderWidth) * .28).dp) {
                    key.getSwipe(SwipeDirection.TOP_RIGHT)?.let {
                        KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, showSwipeControl(SwipeDirection.TOP_RIGHT))
                    }
                }
            }
        }
        GestureLabelSlot(
            alignment = Alignment.CenterStart,
            horizontalInset = xPadding,
            verticalInset = 0.dp,
        ) {
            if (!hideSwipeHints) {
                TaskerCommandLegend(effectKeyId, "LEFT", ((keySize - keyBorderWidth) * .28).dp) {
                    key.getSwipe(SwipeDirection.LEFT)?.let {
                        KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, showSwipeControl(SwipeDirection.LEFT))
                    } ?: if (hasCursorSlide) {
                        val legend = ControlLegend("←", "Slide cursor left")
                        ControlFallbackText(legend, (keySize - keyBorderWidth).dp, LocalKeyGlyphColor.current ?: MaterialTheme.colorScheme.onSurface)
                    } else Unit
                }
            }
        }
        GestureLabelSlot(
            alignment = Alignment.Center,
            horizontalInset = 0.dp,
            verticalInset = 0.dp,
        ) {
            TaskerCommandLegend(effectKeyId, "CENTER", ((keySize - keyBorderWidth) * .4).dp) {
                KeyText(key.center, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, showControlLegends && "CENTER" !in replacedDirections)
            }
        }

        GestureLabelSlot(
            alignment = Alignment.CenterEnd,
            horizontalInset = xPadding,
            verticalInset = 0.dp,
        ) {
            if (!hideSwipeHints) {
                TaskerCommandLegend(effectKeyId, "RIGHT", ((keySize - keyBorderWidth) * .28).dp) {
                    key.getSwipe(SwipeDirection.RIGHT)?.let {
                        KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, showSwipeControl(SwipeDirection.RIGHT))
                    } ?: if (hasCursorSlide) {
                        val legend = ControlLegend("→", "Slide cursor right")
                        ControlFallbackText(legend, (keySize - keyBorderWidth).dp, LocalKeyGlyphColor.current ?: MaterialTheme.colorScheme.onSurface)
                    } else Unit
                }
            }
        }
        GestureLabelSlot(
            alignment = Alignment.BottomStart,
            horizontalInset = diagonalXPadding,
            verticalInset = diagonalYPadding,
        ) {
            if (!hideSwipeHints) {
                TaskerCommandLegend(effectKeyId, "BOTTOM_LEFT", ((keySize - keyBorderWidth) * .28).dp) {
                    key.getSwipe(SwipeDirection.BOTTOM_LEFT)?.let {
                        KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, showSwipeControl(SwipeDirection.BOTTOM_LEFT))
                    }
                }
            }
        }
        GestureLabelSlot(
            alignment = Alignment.BottomCenter,
            horizontalInset = 0.dp,
            verticalInset = yPadding,
        ) {
            if (!hideSwipeHints) {
                TaskerCommandLegend(effectKeyId, "BOTTOM", ((keySize - keyBorderWidth) * .28).dp) {
                    key.getSwipe(SwipeDirection.BOTTOM)?.let {
                        KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, showSwipeControl(SwipeDirection.BOTTOM))
                    }
                }
            }
        }
        GestureLabelSlot(
            alignment = Alignment.BottomEnd,
            horizontalInset = diagonalXPadding,
            verticalInset = diagonalYPadding,
        ) {
            if (!hideSwipeHints) {
                TaskerCommandLegend(effectKeyId, "BOTTOM_RIGHT", ((keySize - keyBorderWidth) * .28).dp) {
                    key.getSwipe(SwipeDirection.BOTTOM_RIGHT)?.let {
                        KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, showSwipeControl(SwipeDirection.BOTTOM_RIGHT))
                    }
                }
            }
        }

        if (!hideSwipeHints) {
            GestureLabelSlot(Alignment.BottomCenter, verticalInset = (keySize * .2).dp) {
                TaskerCommandLegend(effectKeyId, "HOLD", 12.dp) {}
            }
        }

        KeyAccentOverlay(
            pressed = isPressed || isDragged.value,
            modifier = Modifier.matchParentSize(),
            points = accentTrail,
            suppressed = isPasswordField,
        )

        // The animated key letter that falls downwards and then fades out.
        AnimatedVisibility(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(color = Color(0, 0, 0, 0)),
            visible = releasedKey.value != null && !isPasswordField && KeywiPowerPreferences.advancedThemingEnabled,
            enter = slideInVertically(tween(animationSpeed)),
            exit = fadeOut(tween(animationSpeed)),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                val spSize =
                    fontSizeVariantToFontSize(
                        fontSizeVariant = FontSizeVariant.LARGE,
                        keySize = keySize.dp,
                        isUpperCase = false,
                    ).toPx.pxToSp
                releasedKey.value?.let { text ->
                    Text(
                        text = text,
                        fontWeight = FontWeight.Bold,
                        fontSize = spSize,
                        lineHeight = spSize,
                        color = LocalKeyGlyphColor.current ?: MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
    }
}

@Composable
fun KeyText(
    key: KeyC,
    keySize: Dp,
    hideLetters: Boolean,
    hideSymbols: Boolean,
    capsLock: Boolean,
    showControlLegends: Boolean = false,
) {
    val color = LocalKeyGlyphColor.current ?: colorVariantToColor(colorVariant = key.color)
    if (key.action == KeyAction.CycleFeedbackMode) {
        com.dessalines.thumbkey.effects.FeedbackModeLegend(Modifier.size(keySize / 5f), color)
        return
    }
    val isUpperCase =
        when (key.display) {
            is KeyDisplay.TextDisplay -> {
                key.display.text
                    .firstOrNull()
                    ?.isUpperCase() == true
            }

            else -> {
                false
            }
        }
    val fontSize =
        fontSizeVariantToFontSize(
            fontSizeVariant = key.size,
            keySize = keySize,
            isUpperCase = isUpperCase,
        )

    val legend = if (showControlLegends) controlLegend(key.action) else null
    val display = controlLegendDisplay(key, capsLock, showControlLegends)

    when (display) {
        is KeyDisplay.IconDisplay -> {
            Icon(
                imageVector = display.icon,
                contentDescription = legend?.description ?: display.icon.name,
                tint = color,
                modifier = Modifier.size(fontSize),
            )
        }

        is KeyDisplay.TextDisplay -> {
            // Only  hide the letters for text, not symbols
            val containsLetters = display.text.any { it.isLetter() }
            val containsNumbers = display.text.any { it.isDigit() }

            // If its a letter key, use the hide letter setting
            val hideKey =
                if (containsLetters) {
                    hideLetters
                } else {
                    if (containsNumbers) {
                        false
                    } else {
                        hideSymbols
                    }
                }
            if ((!hideKey || legend != null) && display.text.isNotEmpty()) {
                val spSize = fontSize.toPx.pxToSp
                FittedGestureText(
                    label = display.text,
                    accessibilityLabel = legend?.description ?: display.text,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = display.fontFamily ?: androidx.compose.material3.LocalTextStyle.current.fontFamily,
                        fontSize = spSize,
                        lineHeight = spSize,
                        color = color,
                    ),
                )
            }
        }

        null -> {}
    }
}

/** A genuine slide action may exist even when its swipe slot is empty. */
@Composable
private fun ControlFallbackText(legend: ControlLegend, keySize: Dp, color: Color) {
    val size = (keySize.value * .22f).coerceAtLeast(6f).sp
    FittedGestureText(
        label = legend.label,
        accessibilityLabel = legend.description,
        style = androidx.compose.material3.LocalTextStyle.current.copy(
            color = color, fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold,
        ),
    )
}
