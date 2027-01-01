package com.dessalines.thumbkey

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.lifecycleScope
import com.dessalines.thumbkey.automation.TaskerThemeAutomation
import com.dessalines.thumbkey.db.AppSettingsRepository
import com.dessalines.thumbkey.db.ClipboardRepository
import com.dessalines.thumbkey.db.DEFAULT_KEY_BORDER_WIDTH
import com.dessalines.thumbkey.db.DEFAULT_KEY_RADIUS
import com.dessalines.thumbkey.db.DEFAULT_SOUND_ON_TAP
import com.dessalines.thumbkey.db.DEFAULT_VIBRATE_ON_TAP
import com.dessalines.thumbkey.diagnostics.KeywiDiagnostics
import com.dessalines.thumbkey.emoji.EmojiShortcodeStrip
import com.dessalines.thumbkey.inlineformat.InlineFormatterStrip
import com.dessalines.thumbkey.inputcontext.ContextEnginePolicy
import com.dessalines.thumbkey.inputcontext.ContextEnginePreferences
import com.dessalines.thumbkey.ui.components.keyboard.ActionGifOverlayLayer
import com.dessalines.thumbkey.ui.components.keyboard.ActionGifPreferences
import com.dessalines.thumbkey.ui.components.keyboard.BackdropMode
import com.dessalines.thumbkey.ui.components.keyboard.BackdropThemePreferences
import com.dessalines.thumbkey.ui.components.keyboard.BackdropVisualLayer
import com.dessalines.thumbkey.ui.components.keyboard.ExpandedInputPaletteHost
import com.dessalines.thumbkey.ui.components.keyboard.FacetId
import com.dessalines.thumbkey.ui.components.keyboard.FancyTextFormatter
import com.dessalines.thumbkey.ui.components.keyboard.GemCutPreferences
import com.dessalines.thumbkey.ui.components.keyboard.InputPalette
import com.dessalines.thumbkey.ui.components.keyboard.KeyboardScreen
import com.dessalines.thumbkey.ui.components.keyboard.KeywiAppearancePreferences
import com.dessalines.thumbkey.ui.components.keyboard.MachineCutSkeleton
import com.dessalines.thumbkey.ui.components.keyboard.PaletteSearchCapture
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionBarV2
import com.dessalines.thumbkey.ui.components.keyboard.SuggestionPreferences
import com.dessalines.thumbkey.ui.components.keyboard.ToolDeckOverlay
import com.dessalines.thumbkey.ui.components.keyboard.ToolPagePreferences
import com.dessalines.thumbkey.ui.components.keyboard.availableToolbarPages
import com.dessalines.thumbkey.ui.components.keyboard.rememberToolDeckStyle
import com.dessalines.thumbkey.ui.components.keyboard.rememberToolPageConfig
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarBorderPreferences
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarKeyboardGap
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarPage
import com.dessalines.thumbkey.ui.components.keyboard.ToolbarThemePreferences
import com.dessalines.thumbkey.ui.theme.ThumbkeyTheme
import com.dessalines.thumbkey.utils.KeyboardPosition
import com.dessalines.thumbkey.utils.keyboardLayoutsSetFromDbIndexString
import com.dessalines.thumbkey.utils.toBool
import com.dessalines.thumbkey.utils.toInt
import kotlinx.coroutines.launch

@SuppressLint("ViewConstructor")
class ComposeKeyboardView(
    context: Context,
    private val settingsRepo: AppSettingsRepository,
    private val clipboardRepo: ClipboardRepository,
) : AbstractComposeView(context) {
    @Composable
    override fun Content() {
        val settingsState = settingsRepo.appSettings.observeAsState()
        val settings by settingsState
        val ctx = context as IMEService

        ThumbkeyTheme(settings = settings) {
            val themeAutomationRevision = TaskerThemeAutomation.revision
            var quickSettingsRevision by remember { mutableIntStateOf(0) }
            val powerMode = com.dessalines.thumbkey.ui.components.keyboard.rememberKeywiPowerMode()
            val advanced = powerMode != com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerMode.DESPERATE
            val keywiEnabled = advanced && remember(quickSettingsRevision, themeAutomationRevision) { KeywiAppearancePreferences.load(ctx) }
            val mainBackdrop = BackdropThemePreferences.load(ctx)
            val toolbarBackdrop = ToolbarThemePreferences.load(ctx)
            val keyboardColorScheme =
                if (keywiEnabled) {
                    MaterialTheme.colorScheme.copy(
                        background = Color.Transparent,
                    )
                } else {
                    MaterialTheme.colorScheme
                }
            val density = LocalDensity.current
            remember(ctx) { ActionGifPreferences.load(ctx) }
            var keyboardHeightPx by remember { mutableIntStateOf(0) }
            var activePalette by remember { mutableStateOf<InputPalette?>(null) }
            val toolConfig = rememberToolPageConfig()
            val pickerStyle = rememberToolDeckStyle()
            var pickerOpen by remember { mutableStateOf(false) }
            fun allowedPalettes() = ContextEnginePolicy
                .evaluate(ctx.inputContext, ContextEnginePreferences.load(ctx))
                .canOfferInputPalettes
            val availablePages = availableToolbarPages(toolConfig.visiblePages(), allowedPalettes())
            LaunchedEffect(availablePages, keywiEnabled, advanced) {
                if (ToolbarPage.from(activePalette) !in availablePages) {
                    PaletteSearchCapture.release(clear = true)
                    activePalette = null
                }
                if (!keywiEnabled && advanced) pickerOpen = false
            }
            // Recheck policy at action time as well as during composition.
            val selectPage: (ToolbarPage) -> Unit = { page ->
                pickerOpen = false
                val selectable = availableToolbarPages(ToolPagePreferences.load(ctx).visiblePages(), allowedPalettes())
                if (page in selectable && ToolbarPage.from(activePalette) != page) {
                    PaletteSearchCapture.release(clear = true)
                    activePalette = page.palette
                }
            }
            val paletteStateHolder = rememberSaveableStateHolder()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                MaterialTheme(colorScheme = keyboardColorScheme) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val applyFancyText: (String) -> Unit = { style ->
                            val connection = ctx.activeInputConnectionOrNull()
                            val selected = connection?.getSelectedText(0)?.toString().orEmpty()
                            if (selected.isNotEmpty()) {
                                connection?.commitText(FancyTextFormatter.transform(selected, style), 1)
                            } else {
                                Toast.makeText(ctx, "Select text to format", Toast.LENGTH_SHORT).show()
                            }
                        }
                        if (keywiEnabled || !advanced) {
                            Box(Modifier.fillMaxWidth().zIndex(1f)) {
                                if (advanced && toolbarBackdrop.mode !=
                                    BackdropMode.NONE
                                ) {
                                    BackdropVisualLayer(toolbarBackdrop, Modifier.fillMaxWidth().height(42.dp))
                                }
                                SuggestionBarV2(
                                    ctx,
                                    page = ToolbarPage.from(activePalette),
                                    onPage = selectPage,
                                    availablePages = availablePages,
                                    pickerOpen = pickerOpen,
                                    onTogglePicker = { pickerOpen = !pickerOpen },
                                    onDismissPicker = { pickerOpen = false },
                                    onKaomoji = {
                                        selectPage(if (activePalette == InputPalette.KAOMOJI) ToolbarPage.CHARACTERS else ToolbarPage.KAOMOJI)
                                    },
                                    onFancyOpen = {
                                        selectPage(if (activePalette == InputPalette.FANCY_TEXT) ToolbarPage.CHARACTERS else ToolbarPage.FORMATTING)
                                    },
                                )
                                val width = if (advanced) ToolbarBorderPreferences.loadWidth(ctx) else 0f
                                val color = ToolbarBorderPreferences.loadColor(ctx)
                                if (width > 0f) {
                                    Canvas(Modifier.fillMaxWidth().height(42.dp)) {
                                        val stroke = width.coerceAtLeast(1f)
                                        drawLine(
                                            color,
                                            androidx.compose.ui.geometry
                                                .Offset(0f, stroke / 2f),
                                            androidx.compose.ui.geometry.Offset(
                                                size.width,
                                                stroke / 2f,
                                            ),
                                            strokeWidth = stroke,
                                        )
                                        drawLine(
                                            color,
                                            androidx.compose.ui.geometry
                                                .Offset(0f, size.height - stroke / 2f),
                                            androidx.compose.ui.geometry.Offset(
                                                size.width,
                                                size.height - stroke / 2f,
                                            ),
                                            strokeWidth = stroke,
                                        )
                                    }
                                }
                            }
                            ToolbarKeyboardGap(ctx)
                        }

                        InlineFormatterStrip(ctx, visible = activePalette == null && !pickerOpen && advanced)
                        EmojiShortcodeStrip(ctx, active = activePalette == null && !pickerOpen && advanced && !ctx.inlineFormatter.active)

                        Box(Modifier.fillMaxWidth().clipToBounds().zIndex(0f)) {
                          Box(Modifier.fillMaxWidth().then(if (pickerOpen) Modifier.clearAndSetSemantics {} else Modifier)) {
                            if (keywiEnabled && keyboardHeightPx > 0 && mainBackdrop.mode != BackdropMode.COLORFUL &&
                                mainBackdrop.mode != BackdropMode.NONE
                            ) {
                                BackdropVisualLayer(
                                    mainBackdrop,
                                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(with(density) { keyboardHeightPx.toDp() }),
                                )
                            }
                            val keyboardSettings =
                                if (!keywiEnabled) {
                                    settings
                                } else if (mainBackdrop.mode ==
                                    BackdropMode.COLORFUL
                                ) {
                                    settings?.copy(backdropEnabled = 1)
                                } else {
                                    settings?.copy(backdropEnabled = 0)
                                }
                            ActionGifOverlayLayer(aboveKeys = false, modifier = Modifier.matchParentSize())
                            Box(
                                Modifier.align(Alignment.BottomCenter).onSizeChanged {
                                    if (it.height !=
                                        keyboardHeightPx
                                    ) {
                                        keyboardHeightPx = it.height
                                    }
                                },
                            ) {
                                when (GemCutPreferences.load(ctx)) {
                                    FacetId.HK_LIKE -> {
                                        MachineCutSkeleton(
                                            keyBorderWidth = (settings?.keyBorderWidth ?: DEFAULT_KEY_BORDER_WIDTH) / 10f,
                                            keyRadius = settings?.keyRadius ?: DEFAULT_KEY_RADIUS,
                                        )
                                    }

                                    FacetId.ME_LIKE -> {
                                        KeyboardScreen(
                                            settings = keyboardSettings,
                                            onTyped = {
                                                KeywiDiagnostics.inputPulse()
                                            },
                                            clipboardRepository = clipboardRepo,
                                            onSwitchLanguage = {
                                                ctx.lifecycleScope.launch {
                                                    settingsState.value?.let { s ->
                                                        val layouts = keyboardLayoutsSetFromDbIndexString(s.keyboardLayouts).toList()
                                                        val index = layouts.map { it.ordinal }.indexOf(s.keyboardLayout)
                                                        val nextIndex = (index + 1).mod(layouts.size)
                                                        layouts.getOrNull(nextIndex)?.let { layout ->
                                                            settingsRepo.update(s.copy(keyboardLayout = layout.ordinal))
                                                            ctx.currentKeyboardDefinition
                                                                ?.settings
                                                                ?.textProcessor
                                                                ?.handleFinishInput(ctx)
                                                            ctx.currentKeyboardDefinition = layouts[nextIndex].keyboardDefinition
                                                            ctx.currentKeyboardDefinition
                                                                ?.settings
                                                                ?.textProcessor
                                                                ?.updateCursorPosition(ctx)
                                                            if (s.showToastOnLayoutSwitch.toBool()) {
                                                                Toast
                                                                    .makeText(
                                                                        context,
                                                                        layout.keyboardDefinition.title,
                                                                        Toast.LENGTH_SHORT,
                                                                    ).show()
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            onChangePosition = { f ->
                                                ctx.lifecycleScope.launch {
                                                    settingsState.value?.let {
                                                        settingsRepo.update(
                                                            it.copy(position = f(KeyboardPosition.entries[it.position]).ordinal),
                                                        )
                                                    }
                                                }
                                            },
                                            onToggleHideLetters = {
                                                ctx.lifecycleScope.launch {
                                                    settingsState.value?.let {
                                                        settingsRepo.update(
                                                            it.copy(hideLetters = (!it.hideLetters.toBool()).toInt()),
                                                        )
                                                    }
                                                }
                                            },
                                            onGoToClipboardSettings = {
                                                context.startActivity(
                                                    Intent(context, MainActivity::class.java).apply {
                                                        putExtra("startRoute", "clipboardSettings")
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                                    },
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                            ActionGifOverlayLayer(aboveKeys = true, modifier = Modifier.matchParentSize().zIndex(4f))
                            activePalette?.let { palette ->
                                paletteStateHolder.SaveableStateProvider(palette.name) {
                                    ExpandedInputPaletteHost(
                                        palette = palette,
                                        ime = ctx,
                                        vibrateOnTap = (settings?.vibrateOnTap ?: DEFAULT_VIBRATE_ON_TAP).toBool(),
                                        soundOnTap = (settings?.soundOnTap ?: DEFAULT_SOUND_ON_TAP).toBool(),
                                        onDismiss = {
                                            PaletteSearchCapture.release(clear = true)
                                            activePalette = null
                                        },
                                        keyboardHeight = with(density) { keyboardHeightPx.toDp() },
                                        modifier = Modifier.align(Alignment.BottomCenter).zIndex(5f),
                                        onFancyApply = applyFancyText,
                                        onPreferencesChanged = { quickSettingsRevision++ },
                                        onSwitchPalette = { next -> selectPage(ToolbarPage.from(next)) },
                                    )
                                }
                            }
                          }
                          // Match the measured panel instead of contributing to IME height.
                          if (pickerOpen && (keywiEnabled || !advanced)) {
                              ToolDeckOverlay(
                                  style = pickerStyle,
                                  pages = availablePages,
                                  selected = ToolbarPage.from(activePalette),
                                  modifier = Modifier.matchParentSize().zIndex(6f),
                                  onSelect = selectPage,
                                  onDismiss = { pickerOpen = false },
                                  suggestionsEnabled = SuggestionPreferences.enabled(ctx),
                                  onSuggestionsChanged = { enabled ->
                                      SuggestionPreferences.setEnabled(ctx, enabled)
                                      quickSettingsRevision++
                                  },
                              )
                          }
                        }
                    }
                }
            }
        }
    }
}
