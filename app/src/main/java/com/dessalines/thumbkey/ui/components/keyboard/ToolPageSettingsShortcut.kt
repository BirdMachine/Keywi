package com.dessalines.thumbkey.ui.components.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Fixed, editor-independent routes shared by the IME and MainActivity navigation graph. */
internal enum class ToolPageSettingsDestination(val page: ToolbarPage, val section: String) {
    FORMATTING(ToolbarPage.FORMATTING, "formatting"),
    KAOMOJI(ToolbarPage.KAOMOJI, "kaomoji"),
    UNICODE(ToolbarPage.UNICODE, "pages"),
    QUICK_SETTINGS(ToolbarPage.QUICK_SETTINGS, "quick"),
    SNIPPETS(ToolbarPage.SNIPPETS, "snippets"),
    ;

    val route: String get() = "toolPageSettings/${name.lowercase(java.util.Locale.ROOT)}"
    val label: String get() = if (page == ToolbarPage.QUICK_SETTINGS) "Customize Quick Settings" else "${page.title} settings"

    companion object {
        fun forPage(page: ToolbarPage): ToolPageSettingsDestination? = entries.firstOrNull { it.page == page }
    }
}

/** Independent sibling to title/return and switcher targets; never inserted in character input. */
@Composable
internal fun ToolPageSettingsShortcut(
    page: ToolbarPage,
    pickerOpen: Boolean,
    pageAllowed: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pickerOpen || !pageAllowed) return
    val destination = ToolPageSettingsDestination.forPage(page) ?: return
    Box(
        modifier = modifier
            .padding(end = 4.dp)
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = .78f))
            .clickable(
                role = Role.Button,
                onClickLabel = destination.label,
                onClick = { onOpen(destination.route) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = destination.label,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp),
        )
    }
}
