package com.dessalines.thumbkey.ui.components.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.dessalines.thumbkey.R
import com.dessalines.thumbkey.db.AppSettingsViewModel
import com.dessalines.thumbkey.db.DEFAULT_KEYBOARD_LAYOUT
import com.dessalines.thumbkey.ui.components.common.SettingsNoticeBanners
import com.dessalines.thumbkey.ui.components.common.TestOutTextField
import com.dessalines.thumbkey.ui.components.settings.about.KEYWI_USER_GUIDE_URL
import com.dessalines.thumbkey.ui.components.settings.lookandfeel.ThemeEditorPage
import com.dessalines.thumbkey.ui.components.settings.lookandfeel.openThemeEditorPage
import com.dessalines.thumbkey.utils.KeyboardLayout
import com.dessalines.thumbkey.utils.getVersionCode
import com.dessalines.thumbkey.utils.keyboardLayoutsSetFromDbIndexString
import com.dessalines.thumbkey.utils.openLink
import com.dessalines.thumbkey.utils.updateLayouts
import com.dessalines.thumbkey.ui.components.common.SearchableMultiSelectListPreference
import java.text.Normalizer
import java.util.Locale
import me.zhanghai.compose.preference.ProvidePreferenceTheme

/** Home and its six directories share the same searchable catalog and existing controls. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    appSettingsViewModel: AppSettingsViewModel,
    thumbkeyEnabled: Boolean,
    thumbkeySelected: Boolean,
    section: SettingsSection? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val settings by appSettingsViewModel.appSettings.observeAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val searching = query.isNotBlank()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scroll = rememberLazyListState()
    val results = settingsDirectory.filter { entry ->
        if (searching) {
            matchesSettingsSearch(
                query,
                resources.getString(entry.title),
                resources.getString(entry.summary),
                resources.getString(entry.keywords),
                resources.getString(entry.section.title),
            )
        } else {
            entry.section == section
        }
    }
    val displayedResults = if (searching) results.distinctBy { it.route ?: it.id } else results
    LaunchedEffect(query) { scroll.scrollToItem(0) }

    fun openEntry(entry: SettingsDirectoryEntry) {
        focus.clearFocus()
        keyboard?.hide()
        if (entry.id == "guide") {
            openLink(KEYWI_USER_GUIDE_URL, context)
        } else {
            val page = ThemeEditorPage.entries.firstOrNull { it.route == entry.route }
            if (page != null) {
                // Preserve the existing named-theme editing protection on direct search links.
                openThemeEditorPage(context, navController, page)
            } else {
                entry.route?.let { navController.navigate(it) }
            }
        }
    }

    Scaffold(
        containerColor = if (LocalSettingsDrip.current != null) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            if (section == null) SettingsHomeHeader() else GemSettingsTopAppBar(stringResource(section.title), navController)
        },
    ) { padding ->
        CompactMainSettings {
            Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.settings_search)) },
                    placeholder = { Text(stringResource(R.string.settings_search_hint)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.settings_search_clear))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
                LazyColumn(state = scroll, modifier = Modifier.weight(1f).testTag("settings-directory")) {
                    if (searching) {
                        item("search-scope") {
                            Text(
                                stringResource(R.string.settings_search_scope),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        if (displayedResults.isEmpty()) {
                            item("empty") {
                                Text(stringResource(R.string.settings_search_empty), modifier = Modifier.padding(16.dp))
                            }
                        }
                    } else if (section == null) {
                        if (!thumbkeyEnabled || !thumbkeySelected) {
                            item("setup") {
                                SettingsDirectoryPreference(settingsDirectory.first { it.id == "setup" }, false, ::openEntry)
                            }
                        }
                        item("tutorial-home") {
                            SettingsDirectoryPreference(settingsDirectory.first { it.id == "tutorial" }, false, ::openEntry)
                        }
                        items(SettingsSection.entries, key = { it.route }) { category ->
                            GemNavigationPreference(
                                title = { Text(stringResource(category.title)) },
                                summary = { Text(stringResource(category.summary)) },
                                icon = { Icon(category.icon, contentDescription = null) },
                                onClick = {
                                    focus.clearFocus()
                                    keyboard?.hide()
                                    navController.navigate(category.route)
                                },
                            )
                        }
                        item("notices") {
                            SettingsNoticeBanners(
                                versionCode = context.getVersionCode(),
                                lastViewedVersion = settings?.lastVersionCodeViewed,
                                onWelcomeViewed = { appSettingsViewModel.updateLastVersionCodeViewed(context.getVersionCode()) },
                            )
                        }
                        item("preview") { TestOutTextField() }
                    }
                    items(displayedResults, key = { it.id }) { entry ->
                        when (entry.id) {
                            "layouts" -> CharacterLayoutsPreference(appSettingsViewModel)
                            "settings_appearance" -> SettingsAppearancePreference()
                            "feedback" -> DirectoryFeedbackPreference()
                            else -> SettingsDirectoryPreference(entry, searching, ::openEntry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsDirectoryPreference(
    entry: SettingsDirectoryEntry,
    searching: Boolean,
    onOpen: (SettingsDirectoryEntry) -> Unit,
) {
    GemNavigationPreference(
        title = { Text(stringResource(entry.title)) },
        summary = {
            val summary = stringResource(entry.summary)
            Text(if (searching) "${stringResource(entry.section.title)} · $summary" else summary)
        },
        icon = { Icon(entry.section.icon, contentDescription = null) },
        onClick = { onOpen(entry) },
    )
}

@Composable
private fun DirectoryFeedbackPreference() {
    val context = LocalContext.current
    val mode = com.dessalines.thumbkey.effects.rememberFeedbackMode()
    GemNavigationPreference(
        title = { Text(stringResource(R.string.settings_entry_feedback)) },
        summary = { Text(stringResource(R.string.settings_feedback_cycle, mode.title, mode.next().title)) },
        icon = { com.dessalines.thumbkey.effects.FeedbackModeLegend() },
        onClick = { com.dessalines.thumbkey.effects.FeedbackPreferences.cycle(context) },
    )
}

@Composable
private fun CharacterLayoutsPreference(appSettingsViewModel: AppSettingsViewModel) {
    val settings by appSettingsViewModel.appSettings.observeAsState()
    val layouts = keyboardLayoutsSetFromDbIndexString(settings?.keyboardLayouts)
    SearchableMultiSelectListPreference(
        modifier = gemPreferenceModifier(),
        value = layouts,
        values = KeyboardLayout.entries.sortedBy { it.keyboardDefinition.title },
        valueToText = { AnnotatedString(it.keyboardDefinition.title) },
        searchPlaceholder = stringResource(R.string.settings_layout_search),
        emptySearchText = stringResource(R.string.settings_layout_search_empty),
        searchFilter = { _, label, query ->
            fun fold(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
            fold(label).contains(fold(query.trim()))
        },
        onValueChange = {
            val update = it.ifEmpty { keyboardLayoutsSetFromDbIndexString(DEFAULT_KEYBOARD_LAYOUT.toString()) }
            updateLayouts(appSettingsViewModel, update)
        },
        title = { Text(stringResource(R.string.settings_entry_layouts)) },
        summary = { Text(layouts.joinToString(", ") { it.keyboardDefinition.title }) },
    )
}

/** Tighten text leading only in the directory; font scaling and touch targets remain intact. */
@Composable
private fun CompactMainSettings(content: @Composable () -> Unit) {
    val typography = MaterialTheme.typography
    MaterialTheme(
        typography = typography.copy(
            bodyLarge = typography.bodyLarge.copy(lineHeight = 20.sp),
            bodyMedium = typography.bodyMedium.copy(lineHeight = 17.sp),
            bodySmall = typography.bodySmall.copy(lineHeight = 15.sp),
        ),
    ) {
        ProvidePreferenceTheme(content = content)
    }
}
