package com.dessalines.thumbkey.ui.components.settings.lookandfeel

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.BorderBottom
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Crop75
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.LinearScale
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Padding
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RoundedCorner
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WebAssetOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.dessalines.thumbkey.R
import com.dessalines.thumbkey.db.AppSettingsViewModel
import com.dessalines.thumbkey.db.DEFAULT_ANIMATION_HELPER_SPEED
import com.dessalines.thumbkey.db.DEFAULT_ANIMATION_SPEED
import com.dessalines.thumbkey.db.DEFAULT_AUTO_SIZE_KEYS
import com.dessalines.thumbkey.db.DEFAULT_DISABLE_FULLSCREEN_EDITOR
import com.dessalines.thumbkey.db.DEFAULT_HIDE_LETTERS
import com.dessalines.thumbkey.db.DEFAULT_HIDE_SYMBOLS
import com.dessalines.thumbkey.db.DEFAULT_IGNORE_BOTTOM_PADDING
import com.dessalines.thumbkey.db.DEFAULT_KEY_BORDER_WIDTH
import com.dessalines.thumbkey.db.DEFAULT_KEY_HEIGHT
import com.dessalines.thumbkey.db.DEFAULT_KEY_PADDING
import com.dessalines.thumbkey.db.DEFAULT_KEY_RADIUS
import com.dessalines.thumbkey.db.DEFAULT_KEY_WIDTH
import com.dessalines.thumbkey.db.DEFAULT_NON_SQUARE_KEYS
import com.dessalines.thumbkey.db.DEFAULT_POSITION
import com.dessalines.thumbkey.db.DEFAULT_POSITION_PADDING
import com.dessalines.thumbkey.db.DEFAULT_PUSHUP_SIZE
import com.dessalines.thumbkey.db.DEFAULT_SHOW_TOAST_ON_LAYOUT_SWITCH
import com.dessalines.thumbkey.db.DEFAULT_THEME
import com.dessalines.thumbkey.db.DEFAULT_THEME_COLOR
import com.dessalines.thumbkey.db.DEFAULT_VIBRATE_ON_SLIDE
import com.dessalines.thumbkey.db.DEFAULT_VIBRATE_ON_TAP
import com.dessalines.thumbkey.db.TuningField
import com.dessalines.thumbkey.ui.components.common.TestOutTextField
import com.dessalines.thumbkey.ui.components.keyboard.ControlLegendPreferences
import com.dessalines.thumbkey.ui.components.keyboard.FacetCapability
import com.dessalines.thumbkey.ui.components.keyboard.GemCutPreferences
import com.dessalines.thumbkey.ui.components.keyboard.KeywiFacets
import com.dessalines.thumbkey.ui.components.keyboard.rememberControlLegendsEnabled
import com.dessalines.thumbkey.ui.components.settings.about.SettingsDivider
import com.dessalines.thumbkey.ui.components.settings.GemNavigationPreference
import com.dessalines.thumbkey.ui.components.settings.SettingsSection
import com.dessalines.thumbkey.ui.components.settings.gemPreferenceModifier
import com.dessalines.thumbkey.utils.KeyboardPosition
import com.dessalines.thumbkey.utils.TAG
import com.dessalines.thumbkey.utils.ThemeColor
import com.dessalines.thumbkey.utils.ThemeMode
import com.dessalines.thumbkey.utils.toBool
import com.dessalines.thumbkey.utils.toInt
import me.zhanghai.compose.preference.ListPreference
import me.zhanghai.compose.preference.ListPreferenceType
import me.zhanghai.compose.preference.ProvidePreferenceTheme
import me.zhanghai.compose.preference.SliderPreference
import me.zhanghai.compose.preference.SwitchPreference
import com.dessalines.thumbkey.ui.components.settings.GemSettingsTopAppBar as SimpleTopAppBar

enum class KeyboardTuningPage(val route: String, val title: Int, val summary: Int) {
    DISPLAY("tuningDisplay", R.string.settings_entry_display, R.string.settings_entry_display_summary),
    SIZE("tuningSize", R.string.settings_entry_tuning, R.string.settings_entry_tuning_summary),
    LABELS("tuningLabels", R.string.settings_entry_labels, R.string.settings_entry_labels_summary),
    MOTION("tuningMotion", R.string.settings_entry_motion, R.string.settings_entry_motion_summary),
    VIBRATION("tuningVibration", R.string.settings_entry_vibration, R.string.settings_entry_vibration_summary),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LookAndFeelScreen(
    navController: NavController,
    appSettingsViewModel: AppSettingsViewModel,
    page: KeyboardTuningPage? = null,
) {
    Log.d(TAG, "Got to lookAndFeel activity")

    val resources = LocalResources.current
    val settings by appSettingsViewModel.appSettings.observeAsState()
    val themeState = ThemeMode.entries[settings?.theme ?: DEFAULT_THEME]
    val themeColorState = ThemeColor.entries[settings?.themeColor ?: DEFAULT_THEME_COLOR]
    val autoSizeKeysState = (settings?.autoSizeKeys ?: DEFAULT_AUTO_SIZE_KEYS).toBool()
    val nonSquareKeysState = (settings?.nonSquareKeys ?: DEFAULT_NON_SQUARE_KEYS).toBool()
    val keyHeightState = (settings?.keyHeight ?: DEFAULT_KEY_HEIGHT).toFloat()
    var keyHeightSliderState by remember(keyHeightState) { mutableFloatStateOf(keyHeightState) }
    val keyWidthState = (settings?.keyWidth ?: DEFAULT_KEY_WIDTH).toFloat()
    var keyWidthSliderState by remember(keyWidthState) { mutableFloatStateOf(keyWidthState) }

    val pushupSizeState = (settings?.pushupSize ?: DEFAULT_PUSHUP_SIZE).toFloat()
    var pushupSizeSliderState by remember(pushupSizeState) { mutableFloatStateOf(pushupSizeState) }

    val animationSpeedState = (settings?.animationSpeed ?: DEFAULT_ANIMATION_SPEED).toFloat()
    var animationSpeedSliderState by remember(animationSpeedState) { mutableFloatStateOf(animationSpeedState) }

    val animationHelperSpeedState = (settings?.animationHelperSpeed ?: DEFAULT_ANIMATION_HELPER_SPEED).toFloat()
    var animationHelperSpeedSliderState by remember(animationHelperSpeedState) { mutableFloatStateOf(animationHelperSpeedState) }

    val keyPaddingState = (settings?.keyPadding ?: DEFAULT_KEY_PADDING).toFloat()
    var keyPaddingSliderState by remember(keyPaddingState) { mutableFloatStateOf(keyPaddingState) }

    val keyBorderWidthState = (settings?.keyBorderWidth ?: DEFAULT_KEY_BORDER_WIDTH).toFloat()
    var keyBorderWidthSliderState by remember(keyBorderWidthState) { mutableFloatStateOf(keyBorderWidthState) }

    val keyRadiusState = (settings?.keyRadius ?: DEFAULT_KEY_RADIUS).toFloat()
    var keyRadiusSliderState by remember(keyRadiusState) { mutableFloatStateOf(keyRadiusState) }

    val positionState = KeyboardPosition.entries[settings?.position ?: DEFAULT_POSITION]

    val positionPaddingState = (settings?.positionPadding ?: DEFAULT_POSITION_PADDING).toFloat()
    var positionPaddingSliderState by remember(positionPaddingState) { mutableFloatStateOf(positionPaddingState) }

    val vibrateOnTapState = (settings?.vibrateOnTap ?: DEFAULT_VIBRATE_ON_TAP).toBool()
    val vibrateOnSlideState = (settings?.vibrateOnSlide ?: DEFAULT_VIBRATE_ON_SLIDE).toBool()
    val hideLettersState = (settings?.hideLetters ?: DEFAULT_HIDE_LETTERS).toBool()
    val hideSymbolsState = (settings?.hideSymbols ?: DEFAULT_HIDE_SYMBOLS).toBool()
    val ignoreBottomPaddingState = (settings?.ignoreBottomPadding ?: DEFAULT_IGNORE_BOTTOM_PADDING).toBool()
    val showToastOnLayoutSwitchState = (settings?.showToastOnLayoutSwitch ?: DEFAULT_SHOW_TOAST_ON_LAYOUT_SWITCH).toBool()

    val disableFullscreenEditorState = (settings?.disableFullscreenEditor ?: DEFAULT_DISABLE_FULLSCREEN_EDITOR).toBool()

    val snackbarHostState = remember { SnackbarHostState() }

    val scrollState = rememberScrollState()

    Scaffold(
        containerColor = com.dessalines.thumbkey.ui.components.settings.gemSettingsScaffoldColor(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            SimpleTopAppBar(
                text = if (page == null) stringResource(R.string.settings_tuning_hub) else stringResource(page.title),
                navController = navController,
            )
        },
        content = { padding ->
            Column(
                modifier =
                    Modifier
                        .padding(padding)
                        .verticalScroll(scrollState)
                        .background(color = com.dessalines.thumbkey.ui.components.settings.gemSettingsScaffoldColor())
                        .imePadding(),
            ) {
                if (page == null) {
                    KeyboardTuningPage.entries.forEach { destination ->
                        GemNavigationPreference(
                            title = { Text(stringResource(destination.title)) },
                            summary = { Text(stringResource(destination.summary)) },
                            onClick = { navController.navigate(destination.route) },
                        )
                    }
                    AdvancedThemeEditorEntry(navController)
                } else {
                    ProvidePreferenceTheme {
                        when (page) {
                            KeyboardTuningPage.DISPLAY -> {
                                ListPreference(
                                    modifier = gemPreferenceModifier(),
                                    type = ListPreferenceType.DROPDOWN_MENU,
                                    value = themeState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.THEME, it.ordinal)
                                    },
                                    values = ThemeMode.entries,
                                    valueToText = {
                                        AnnotatedString(resources.getString(it.resId))
                                    },
                                    title = {
                                        Text("Display mode")
                                    },
                                    summary = {
                                        Text(stringResource(themeState.resId))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Palette,
                                            contentDescription = null,
                                        )
                                    },
                                )

                                ListPreference(
                                    modifier = gemPreferenceModifier(),
                                    type = ListPreferenceType.DROPDOWN_MENU,
                                    value = themeColorState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.THEME_COLOR, it.ordinal)
                                    },
                                    values = ThemeColor.entries,
                                    valueToText = {
                                        AnnotatedString(resources.getString(it.resId))
                                    },
                                    title = {
                                        Text("Base keyboard palette")
                                    },
                                    summary = {
                                        Text(stringResource(themeColorState.resId))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Colorize,
                                            contentDescription = null,
                                        )
                                    },
                                )

                            }
                            KeyboardTuningPage.SIZE -> {
                                val facet = KeywiFacets.spec(GemCutPreferences.load(LocalContext.current))
                                if (!facet.supports(FacetCapability.SIZE_AND_POSITION)) {
                                    Text(
                                        stringResource(R.string.settings_tuning_fixed_frame),
                                        modifier = Modifier.padding(16.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                ListPreference(
                                    modifier = gemPreferenceModifier(),
                                    type = ListPreferenceType.DROPDOWN_MENU,
                                    value = positionState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.POSITION, it.ordinal)
                                    },
                                    values = KeyboardPosition.entries,
                                    valueToText = {
                                        AnnotatedString(resources.getString(it.resId))
                                    },
                                    summary = {
                                        Text(stringResource(positionState.resId))
                                    },
                                    title = {
                                        Text(stringResource(R.string.position))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.LinearScale,
                                            contentDescription = null,
                                        )
                                    },
                                )

                                SliderPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = positionPaddingState,
                                    sliderValue = positionPaddingSliderState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.POSITION_PADDING, it.toInt())
                                    },
                                    onSliderValueChange = {
                                        positionPaddingSliderState = it
                                    },
                                    valueRange = -200f..200f,
                                    title = {
                                        val positionPaddingStr =
                                            stringResource(
                                                R.string.position_padding,
                                                positionPaddingSliderState.toInt().toString(),
                                            )
                                        Text(positionPaddingStr)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.LinearScale,
                                            contentDescription = null,
                                        )
                                    },
                                )

                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = ignoreBottomPaddingState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.IGNORE_BOTTOM_PADDING, it.toInt())
                                    },
                                    title = {
                                        Text(stringResource(R.string.ignore_bottom_padding))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.BorderBottom,
                                            contentDescription = null,
                                        )
                                    },
                                )

                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = autoSizeKeysState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.AUTO_SIZE_KEYS, it.toInt())
                                    },
                                    title = {
                                        Text(stringResource(R.string.auto_size_keys))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Fullscreen,
                                            contentDescription = null,
                                        )
                                    },
                                )

                                if (!autoSizeKeysState) {
                                    SliderPreference(
                                        modifier = gemPreferenceModifier(),
                                        value = keyWidthState,
                                        sliderValue = keyWidthSliderState,
                                        onValueChange = {
                                            appSettingsViewModel.updateTuningField(TuningField.KEY_WIDTH, it.toInt())
                                        },
                                        onSliderValueChange = {
                                            keyWidthSliderState = it
                                        },
                                        valueRange = 10f..200f,
                                        title = {
                                            val keyHeightStr =
                                                stringResource(
                                                    if (nonSquareKeysState) R.string.key_width else R.string.key_size,
                                                    keyWidthSliderState.toInt().toString(),
                                                )
                                            Text(keyHeightStr)
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Outlined.FormatSize,
                                                contentDescription = null,
                                            )
                                        },
                                    )
                                }

                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = nonSquareKeysState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.NON_SQUARE_KEYS, it.toInt())
                                    },
                                    title = {
                                        Text(stringResource(R.string.key_non_square))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Crop75,
                                            contentDescription = null,
                                        )
                                    },
                                )

                                if (nonSquareKeysState) {
                                    SliderPreference(
                                        modifier = gemPreferenceModifier(),
                                        value = keyHeightState,
                                        sliderValue = keyHeightSliderState,
                                        onValueChange = {
                                            appSettingsViewModel.updateTuningField(TuningField.KEY_HEIGHT, it.toInt())
                                        },
                                        onSliderValueChange = {
                                            keyHeightSliderState = it
                                        },
                                        valueRange = 10f..200f,
                                        title = {
                                            val keyHeightStr =
                                                stringResource(
                                                    R.string.key_height,
                                                    keyHeightSliderState.toInt().toString(),
                                                )
                                            Text(keyHeightStr)
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Crop75,
                                                contentDescription = null,
                                            )
                                        },
                                    )
                                }

                                SliderPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = keyPaddingState,
                                    sliderValue = keyPaddingSliderState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.KEY_PADDING, it.toInt())
                                    },
                                    onSliderValueChange = { keyPaddingSliderState = it },
                                    valueRange = 0f..10f,
                                    title = {
                                        val keyPaddingStr = stringResource(R.string.key_padding, keyPaddingSliderState.toInt().toString())
                                        Text(keyPaddingStr)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Padding,
                                            contentDescription = null,
                                        )
                                    },
                                )
                                SliderPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = pushupSizeState,
                                    sliderValue = pushupSizeSliderState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.PUSHUP_SIZE, it.toInt())
                                    },
                                    onSliderValueChange = { pushupSizeSliderState = it },
                                    valueRange = 0f..250f,
                                    title = {
                                        val bottomOffsetStr = stringResource(R.string.bottom_offset, pushupSizeSliderState.toInt().toString())
                                        Text(bottomOffsetStr)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.VerticalAlignTop,
                                            contentDescription = null,
                                        )
                                    },
                                )
                            }
                            KeyboardTuningPage.LABELS -> {
                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = hideLettersState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.HIDE_LETTERS, it.toInt())
                                    },
                                    title = {
                                        Text(stringResource(R.string.hide_letters))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.HideImage,
                                            contentDescription = null,
                                        )
                                    },
                                )

                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = hideSymbolsState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.HIDE_SYMBOLS, it.toInt())
                                    },
                                    title = {
                                        Text(stringResource(R.string.hide_symbols))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.HideImage,
                                            contentDescription = null,
                                        )
                                    },
                                )

                                val legendContext = LocalContext.current
                                val showControlLegends = rememberControlLegendsEnabled()
                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = showControlLegends,
                                    onValueChange = { ControlLegendPreferences.setEnabled(legendContext, it) },
                                    title = { Text(stringResource(R.string.show_control_legends)) },
                                    summary = { Text(stringResource(R.string.show_control_legends_description)) },
                                    icon = { Icon(Icons.Outlined.Visibility, contentDescription = null) },
                                )

                                SliderPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = keyBorderWidthState,
                                    sliderValue = keyBorderWidthSliderState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.KEY_BORDER_WIDTH, it.toInt())
                                    },
                                    onSliderValueChange = { keyBorderWidthSliderState = it },
                                    valueRange = 0f..50f,
                                    title = {
                                        val keyBorderWidthStr = stringResource(R.string.key_border_width, keyBorderWidthSliderState.toInt().toString())
                                        Text(keyBorderWidthStr)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.BorderOuter,
                                            contentDescription = null,
                                        )
                                    },
                                )
                                SliderPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = keyRadiusState,
                                    sliderValue = keyRadiusSliderState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.KEY_RADIUS, it.toInt())
                                    },
                                    onSliderValueChange = { keyRadiusSliderState = it },
                                    valueRange = 0f..100f,
                                    title = {
                                        val keyRadiusStr = stringResource(R.string.key_radius, keyRadiusSliderState.toInt().toString())
                                        Text(keyRadiusStr)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.RoundedCorner,
                                            contentDescription = null,
                                        )
                                    },
                                )
                            }
                            KeyboardTuningPage.MOTION -> {
                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = showToastOnLayoutSwitchState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.SHOW_TOAST_ON_LAYOUT_SWITCH, it.toInt())
                                    },
                                    title = {
                                        Text(stringResource(R.string.show_toast_on_layout_switch))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Mail,
                                            contentDescription = null,
                                        )
                                    },
                                )
                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = disableFullscreenEditorState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.DISABLE_FULLSCREEN_EDITOR, it.toInt())
                                    },
                                    title = {
                                        Text(stringResource(R.string.disable_fullscreen_editor))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.WebAssetOff,
                                            contentDescription = null,
                                        )
                                    },
                                )

                                SliderPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = animationSpeedState,
                                    sliderValue = animationSpeedSliderState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.ANIMATION_SPEED, it.toInt())
                                    },
                                    onSliderValueChange = { animationSpeedSliderState = it },
                                    valueRange = 0f..500f,
                                    title = {
                                        val animationSpeedStr = stringResource(R.string.animation_speed, animationSpeedSliderState.toInt().toString())
                                        Text(animationSpeedStr)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Animation,
                                            contentDescription = null,
                                        )
                                    },
                                )
                                SliderPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = animationHelperSpeedState,
                                    sliderValue = animationHelperSpeedSliderState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.ANIMATION_HELPER_SPEED, it.toInt())
                                    },
                                    onSliderValueChange = { animationHelperSpeedSliderState = it },
                                    valueRange = 0f..500f,
                                    title = {
                                        val animationHelperSpeedStr =
                                            stringResource(
                                                R.string.animation_helper_speed,
                                                animationHelperSpeedSliderState
                                                    .toInt()
                                                    .toString(),
                                            )
                                        Text(animationHelperSpeedStr)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Visibility,
                                            contentDescription = null,
                                        )
                                    },
                                )
                            }
                            KeyboardTuningPage.VIBRATION -> {
                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    value = vibrateOnTapState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.VIBRATE_ON_TAP, it.toInt())
                                    },
                                    title = {
                                        Text(stringResource(R.string.vibrate_on_tap))
                                    },
                                    summary = {
                                        Text(stringResource(R.string.vibrate_warning))
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Vibration,
                                            contentDescription = null,
                                        )
                                    },
                                )
                                SwitchPreference(
                                    modifier = gemPreferenceModifier(),
                                    enabled = settings?.slideEnabled?.toBool() == true,
                                    value = vibrateOnSlideState,
                                    onValueChange = {
                                        appSettingsViewModel.updateTuningField(TuningField.VIBRATE_ON_SLIDE, it.toInt())
                                    },
                                    title = {
                                        Text(stringResource(R.string.vibrate_on_slide))
                                    },
                                    summary = {
                                        if (settings?.slideEnabled?.toBool() == true) {
                                            Text(stringResource(R.string.vibrate_slide_note))
                                        } else {
                                            Text(stringResource(R.string.vibrate_slide_warning))
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.LinearScale,
                                            contentDescription = null,
                                        )
                                    },
                                )
                                GemNavigationPreference(
                                    title = { Text(stringResource(R.string.settings_entry_feedback)) },
                                    summary = { Text(stringResource(R.string.settings_entry_feedback_summary)) },
                                    onClick = { navController.navigate(SettingsSection.SOUND.route) },
                                )
                            }
                        }
                        SettingsDivider()
                        TestOutTextField()
                    }
                }
            }
        },
    )
}
