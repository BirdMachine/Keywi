package com.dessalines.thumbkey.ui.components.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.dessalines.thumbkey.R
import me.zhanghai.compose.preference.Preference
import me.zhanghai.compose.preference.ProvidePreferenceTheme

/** Route-scoped chrome. It never applies a ThemeDocument or writes keyboard preferences. */
fun usesGemSettingsTheme(route: String?): Boolean = route != null && route != "setup"

internal val LocalGemSettingsChrome = staticCompositionLocalOf { false }

val LocalKeyboardPreviewColorScheme = staticCompositionLocalOf<ColorScheme?> { null }

fun gemSettingsColors(dark: Boolean): AdvancedSettingsColors =
    if (dark) {
        AdvancedSettingsColors(
            background = Color(0xFF050E1B),
            surface = Color(0xFF0B1B2E),
            surfaceRaised = Color(0xFF251333),
            outline = Color(0xFF344766),
            text = Color(0xFFF4EDFF),
            textMuted = Color(0xFFE0D4EF),
            accent = Color(0xFFEAA6FF),
            onAccent = Color(0xFF180B2A),
        )
    } else {
        AdvancedSettingsColors(
            background = Color(0xFFFAF7FF),
            surface = Color(0xFFF1EAFB),
            surfaceRaised = Color(0xFFE4D4FF),
            outline = Color(0xFFC0AED5),
            text = Color(0xFF211332),
            textMuted = Color(0xFF493553),
            accent = Color(0xFF59218E),
            onAccent = Color.White,
        )
    }

@Composable
fun GemSettingsTheme(
    enabled: Boolean,
    dripEnabled: Boolean = false,
    route: String? = null,
    content: @Composable () -> Unit,
) {
    val power = com.dessalines.thumbkey.ui.components.keyboard.rememberKeywiPowerMode()
    if (power == com.dessalines.thumbkey.ui.components.keyboard.KeywiPowerMode.DESPERATE) {
        val basic = MaterialTheme.colorScheme
        val plain = AdvancedSettingsColors(
            background = basic.background, surface = basic.surface, surfaceRaised = basic.surfaceVariant,
            outline = basic.outline, text = basic.onSurface, textMuted = basic.onSurfaceVariant,
            accent = basic.primary, onAccent = basic.onPrimary,
        )
        CompositionLocalProvider(LocalAdvancedSettingsColors provides plain, LocalSettingsDrip provides null, LocalGemSettingsChrome provides false, LocalKeyboardPreviewColorScheme provides basic) { content() }
        return
    }
    if (!enabled) {
        content()
        return
    }
    val keyboardScheme = MaterialTheme.colorScheme
    val followsKeyboard = rememberSettingsFollowKeyboard()
    val sectionAccents = rememberSettingsSectionAccents()
    // Removing the media composition also disposes animation callbacks and optics.
    val drip = if (dripEnabled && followsKeyboard) rememberSettingsDrip() else null
    val dark =
        remember(drip?.image, drip?.backdrop, keyboardScheme.background) {
            settingsArtworkIsDark(drip, keyboardScheme.background)
        }
    val baseColors = gemSettingsColors(dark)
    val themeEdge =
        drip?.keys?.let { keys ->
            if (keys.borderStyle == com.dessalines.thumbkey.ui.components.keyboard.KeyBorderStyle.GRADIENT) {
                keys.borderGradient.stops
                    .maxByOrNull { it.color.luminance() }
                    ?.color
            } else {
                keys.borderColor
            }
        }
    val readableAccent =
        themeEdge?.takeIf { edge ->
            listOf(
                baseColors.background,
                baseColors.surface,
                baseColors.surfaceRaised,
                Color.White.copy(alpha = .04f).compositeOver(baseColors.surfaceRaised.copy(alpha = .84f).compositeOver(Color.White)),
                Color.Black.copy(alpha = .04f).compositeOver(baseColors.surfaceRaised.copy(alpha = .84f).compositeOver(Color.Black)),
            ).all { settingsContrastRatio(edge, it) >= 4.5f }
        }
    val baseline = baseColors.copy(accent = readableAccent ?: baseColors.accent)
    val section = settingsSectionForRoute(route)
    val colors = if (sectionAccents && drip != null && section != null) {
        sectionSettingsColors(baseline, section, sectionAccentCandidates(drip))
    } else baseline
    val scheme = gemSettingsScheme(dark, colors)
    CompositionLocalProvider(
        LocalAdvancedSettingsColors provides colors,
        LocalGemSettingsChrome provides true,
        androidx.compose.material3.LocalContentColor provides colors.text,
        LocalSettingsDrip provides drip,
        LocalKeyboardPreviewColorScheme provides keyboardScheme,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            shapes =
                Shapes(
                    extraSmall = CutCornerShape(3.dp),
                    small = RoundedCornerShape(6.dp),
                    medium = RoundedCornerShape(10.dp),
                    large = RoundedCornerShape(12.dp),
                    extraLarge = RoundedCornerShape(16.dp),
                ),
        ) {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier
                    .background(colors.background),
            ) {
                if (drip != null) SettingsDripBackdrop(Modifier.matchParentSize())
                content()
            }
        }
    }
}

/** Decorates existing preference controls without replacing their dialog or persistence logic. */
@Composable
fun gemPreferenceModifier(selected: Boolean = false): Modifier {
    val colors = LocalAdvancedSettingsColors.current
    val shape = RoundedCornerShape(10.dp)
    return Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp)
        .clip(shape)
        .background(
            Brush.horizontalGradient(
                listOf(
                    if (selected) colors.surfaceRaised else colors.surface,
                    colors.surface,
                ),
            ),
        ).settingsDripSurface(selected)
        .border(
            if (selected) 1.5.dp else 1.dp,
            if (LocalSettingsDrip.current !=
                null
            ) {
                settingsDripBorder()
            } else {
                Brush.linearGradient(
                    listOf(if (selected) colors.accent else colors.outline, if (selected) colors.accent else colors.outline),
                )
            },
            shape,
        )
}

@Composable
fun GemNavigationPreference(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: @Composable (() -> Unit)? = null,
    summary: @Composable (() -> Unit)? = null,
    widgetContainer: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    selected: Boolean = false,
    showChevron: Boolean = true,
) {
    val trailing: @Composable (() -> Unit)? =
        widgetContainer ?: if (showChevron && onClick != null) {
            {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        } else {
            null
        }
    // A navigation row is also used outside preference pages (e.g. Theme Manager).
    // Own the required provider rather than relying on callers to supply it.
    ProvidePreferenceTheme {
        Preference(
            title = title,
            modifier = modifier.then(gemPreferenceModifier(selected)),
            enabled = enabled,
            icon = icon,
            summary = summary,
            onClick = onClick,
            widgetContainer = trailing,
        )
    }
}

@Composable
fun GemSettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalGemSettingsChrome.current) {
        Column(modifier.fillMaxWidth().gemPanel(), content = content)
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            content = content,
        )
    }
}

@Composable
fun gemSectionModifier(): Modifier {
    val colors = LocalAdvancedSettingsColors.current
    val shape = RoundedCornerShape(10.dp)
    return Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 7.dp)
        .clip(shape)
        .background(colors.surface)
        .settingsDripSurface()
        .border(
            1.dp,
            if (LocalSettingsDrip.current !=
                null
            ) {
                settingsDripBorder()
            } else {
                Brush.linearGradient(listOf(colors.outline, colors.outline))
            },
            shape,
        ).padding(12.dp)
}

@Composable
fun GemSettingsGroupLabel(
    title: String,
    description: String,
) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(
            title,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            description,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GemSettingsTopAppBar(
    text: String,
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    showBack: Boolean = true,
) {
    val activity = LocalActivity.current
    TopAppBar(
        modifier = Modifier.settingsDripSurface(),
        scrollBehavior = scrollBehavior,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Diamond, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        navigationIcon = {
            if (showBack) {
                IconButton(onClick = {
                    if (navController.previousBackStackEntry == null) activity?.finish() else navController.popBackStack()
                }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.settings),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = if (LocalSettingsDrip.current != null) Color.Transparent else MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
    )
}

/** Explicit shapes also cover Material controls whose default is always a pill. */
@Composable
fun GemButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    androidx.compose.material3.Button(
        onClick = onClick,
        modifier =
            if (LocalSettingsDrip.current !=
                null
            ) {
                modifier.clip(CutCornerShape(5.dp)).settingsDripSurface().border(1.dp, settingsDripBorder(), CutCornerShape(5.dp))
            } else {
                modifier
            },
        enabled = enabled,
        colors =
            if (LocalSettingsDrip.current !=
                null
            ) {
                androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                androidx.compose.material3.ButtonDefaults
                    .buttonColors()
            },
        shape = CutCornerShape(5.dp),
        content = content,
    )
}

@Composable
fun GemOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = CutCornerShape(5.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) .7f else .25f)),
        content = content,
    )
}

/** Existing settings artwork is behind the page. Avoid opaque Scaffold layers hiding it. */
@Composable
fun gemSettingsScaffoldColor(): Color =
    if (LocalSettingsDrip.current != null) Color.Transparent else MaterialTheme.colorScheme.background

/** Faceted panel for newly unified destinations; leave the home directory's existing finish alone. */
@Composable
internal fun Modifier.gemPanel(selected: Boolean = false): Modifier {
    val colors = LocalAdvancedSettingsColors.current
    val shape = CutCornerShape(8.dp)
    val border = if (LocalSettingsDrip.current != null) settingsDripBorder()
        else Brush.linearGradient(listOf(if (selected) colors.accent else colors.outline, colors.outline))
    return clip(shape)
        .background(if (selected) colors.surfaceRaised else colors.surface)
        .settingsDripSurface(selected)
        .border(if (selected) 1.5.dp else 1.dp, border, shape)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GemSettingsStaticTopBar(text: String) {
    TopAppBar(
        modifier = Modifier.settingsDripSurface(),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Diamond, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = gemSettingsScaffoldColor()),
    )
}

/** Faceted selection chips keep Material's native selection semantics and touch handling. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GemChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!LocalGemSettingsChrome.current) {
        androidx.compose.material3.FilterChip(selected = selected, onClick = onClick, label = label, modifier = modifier)
        return
    }
    val colors = LocalAdvancedSettingsColors.current
    androidx.compose.material3.FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier.gemPanel(selected),
        shape = CutCornerShape(5.dp),
        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            selectedContainerColor = Color.Transparent,
            labelColor = colors.text,
            selectedLabelColor = colors.text,
        ),
        border = null,
    )
}

/** A compact diamond switch with its original 48dp accessible toggle target. */
@Composable
internal fun GemToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    description: String? = null,
) {
    if (!LocalGemSettingsChrome.current) {
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        return
    }
    val colors = LocalAdvancedSettingsColors.current
    val color = if (enabled) colors.accent else colors.textMuted
    androidx.compose.foundation.layout.Box(
        Modifier
            .size(56.dp, 48.dp)
            .semantics { if (description != null) contentDescription = description }
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(40.dp, 24.dp)
                .clip(CutCornerShape(5.dp))
                .background(if (checked) colors.surfaceRaised else colors.surface)
                .settingsDripSurface(checked)
                .border(1.dp, if (checked) color else colors.outline, CutCornerShape(5.dp))
                .padding(4.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Icon(
                Icons.Outlined.Diamond,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}
