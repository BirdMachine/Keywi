package com.dessalines.thumbkey.ui.components.keyboard

import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.R
import com.dessalines.thumbkey.unicode.UnicodeCatalog
import com.dessalines.thumbkey.unicode.UnicodeCategories
import com.dessalines.thumbkey.unicode.UnicodeEntry
import com.dessalines.thumbkey.unicode.UnicodeLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

private const val UNICODE_PAGE_SIZE = 120

private enum class UnicodeFilterPicker { CATEGORY, BLOCK }

/** The search query stays inside Keywi; insertion always bypasses palette search capture. */
@Composable
fun UnicodeLibraryTool(
    onInsert: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var catalog by remember { mutableStateOf<UnicodeCatalog?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    // Start with useful symbols, rather than a screen of C0 controls. The first
    // search covers the full catalog unless the user deliberately chose a filter.
    var categoryId by rememberSaveable { mutableStateOf("symbols") }
    var initialBrowseCategory by rememberSaveable { mutableStateOf(true) }
    var block by rememberSaveable { mutableStateOf<String?>(null) }
    var filterPicker by remember { mutableStateOf<UnicodeFilterPicker?>(null) }
    var help by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<UnicodeEntry?>(null) }
    val backdrop = rememberToolPageConfig().unicodeFilterBackdrop
    val query = PaletteSearchCapture.query
    val searchActive = PaletteSearchCapture.active
    var page by remember(query, categoryId, block) { mutableIntStateOf(0) }
    val gridState = rememberLazyGridState()
    var results by remember { mutableStateOf<List<UnicodeEntry>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var support by remember { mutableStateOf<Map<Int, Boolean>>(emptyMap()) }

    DisposableEffect(Unit) {
        onDispose { PaletteSearchCapture.release(clear = true) }
    }
    LaunchedEffect(retry) {
        loadFailed = false
        try {
            catalog = UnicodeLibraryRepository.load(context.applicationContext)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadFailed = true
        }
    }
    LaunchedEffect(catalog, query, categoryId, block, page) {
        val loaded = catalog ?: return@LaunchedEffect
        searching = true
        // Avoid retaining stale cells while a different query or filter is being evaluated.
        results = emptyList()
        support = emptyMap()
        if (query.isNotEmpty()) delay(120)
        val found = withContext(Dispatchers.Default) {
            val searchContext = coroutineContext
            loaded.search(
                query, categoryId, block,
                limit = UNICODE_PAGE_SIZE + 1,
                offset = page * UNICODE_PAGE_SIZE,
                ensureActive = { searchContext.ensureActive() },
            )
        }
        hasMore = found.size > UNICODE_PAGE_SIZE
        results = found.take(UNICODE_PAGE_SIZE)
        searching = false
        // A detail/help subpage can temporarily remove the grid. Request a
        // position for its next layout instead of awaiting that hidden grid.
        if (results.isNotEmpty()) gridState.requestScrollToItem(0)
    }
    LaunchedEffect(results) {
        val checked = withContext(Dispatchers.Default) {
            val paint = Paint().apply { typeface = Typeface.SANS_SERIF }
            buildMap {
                for (entry in results) {
                    coroutineContext.ensureActive()
                    // Combining marks need a shaping context. A standalone failure does not
                    // establish that their font is missing. Never probe the dotted-circle aid.
                    if (entry.hasStandaloneGlyphPreview()) put(entry.codePoint, paint.hasGlyph(entry.text))
                }
            }
        }
        support = checked
    }

    fun close() {
        PaletteSearchCapture.release(clear = true)
        onBack()
    }
    fun insert(entry: UnicodeEntry) {
        PaletteSearchCapture.bypass { onInsert(entry.text) }
    }

    BoxWithConstraints(modifier.toolPageBackground().padding(horizontal = 8.dp, vertical = 4.dp)) {
        val activePicker = filterPicker
        // Three 48dp controls leave too little room for a touchable list on a
        // short keyboard. In that case use the whole measured page for the sheet.
        val compactFilter = activePicker != null && maxHeight < 210.dp
        Column(
            Modifier.fillMaxSize()
                .then(if (compactFilter) Modifier.clearAndSetSemantics {} else Modifier),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
        // A focusable Popup or Dialog is another Android window. Inside an IME that can
        // take the host editor's focus and hide the keyboard. All Unicode subpages
        // stay in the same bounded Compose hierarchy, even on a short search layout.
        val selectedDetail = detail
        if (selectedDetail != null) {
            UnicodeCharacterDetails(
                entry = selectedDetail,
                supported = support[selectedDetail.codePoint],
                onInsert = { insert(selectedDetail); detail = null },
                onClose = { detail = null },
            )
            return@Column
        }
        if (help) {
            UnicodeGlyphHelp(results, support, onClose = { help = false })
            return@Column
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.unicode_library_title, catalog?.version ?: "…"),
                modifier = Modifier.weight(1f).padding(top = 13.dp),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = { filterPicker = null; PaletteSearchCapture.release(); help = true }) {
                Text(stringResource(R.string.unicode_library_help))
            }
            TextButton(onClick = ::close) { Text(stringResource(R.string.unicode_library_keyboard)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ToolPageSurface(
                onClick = {
                    if (initialBrowseCategory) {
                        categoryId = "all"
                        initialBrowseCategory = false
                    }
                    filterPicker = null
                    PaletteSearchCapture.activate()
                },
                modifier = Modifier.weight(1f),
                selected = searchActive,
                designId = "unicode-search",
            ) {
                Text(
                    when {
                        query.isNotEmpty() -> if (searchActive) "$query ▏" else query
                        searchActive -> stringResource(R.string.unicode_library_search_active)
                        else -> stringResource(R.string.unicode_library_search)
                    },
                    Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (query.isNotEmpty()) {
                TextButton(onClick = { PaletteSearchCapture.clear() }) {
                    Text(stringResource(R.string.unicode_library_clear))
                }
            }
            if (searchActive) {
                TextButton(onClick = { PaletteSearchCapture.release() }) {
                    Text(stringResource(R.string.unicode_library_done))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val categoryLabel = UnicodeCategories.groups.firstOrNull { it.id == categoryId }?.label ?: "All"
            TextButton(
                onClick = {
                    filterPicker = if (filterPicker == UnicodeFilterPicker.CATEGORY) null else UnicodeFilterPicker.CATEGORY
                },
                modifier = Modifier.weight(1f).testTag("unicode-category-toggle"),
            ) {
                Text(
                    categoryLabel + if (filterPicker == UnicodeFilterPicker.CATEGORY) " ▴" else " ▾",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = {
                    filterPicker = if (filterPicker == UnicodeFilterPicker.BLOCK) null else UnicodeFilterPicker.BLOCK
                },
                modifier = Modifier.weight(1f).testTag("unicode-block-toggle"),
            ) {
                Text(
                    (block ?: stringResource(R.string.unicode_library_all_blocks)) +
                        if (filterPicker == UnicodeFilterPicker.BLOCK) " ▴" else " ▾",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Keep the measured result area and editor focus stable. Draw the grid beneath
        // the filter sheet, but hide its accessibility actions while the sheet is open.
        Box(Modifier.weight(1f).fillMaxWidth().testTag("unicode-filter-host")) {
            Column(
                Modifier.matchParentSize()
                    .then(if (filterPicker != null) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                when {
                    loadFailed -> {
                        Text(stringResource(R.string.unicode_library_error))
                        TextButton(onClick = { retry++ }) { Text(stringResource(R.string.unicode_library_retry)) }
                    }
                    catalog == null || searching -> Text(stringResource(R.string.unicode_library_loading))
                    results.isEmpty() -> Text(stringResource(R.string.unicode_library_empty), style = MaterialTheme.typography.bodyMedium)
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(88.dp),
                            state = gridState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(results, key = { it.codePoint }) { entry ->
                                UnicodeCharacterCell(entry, support[entry.codePoint], onClick = {
                                    if (entry.isIntentionallyInvisible()) detail = entry else insert(entry)
                                }, onDetails = { detail = entry })
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        TextButton(onClick = { page-- }, enabled = page > 0) {
                                            Text(stringResource(R.string.unicode_library_previous))
                                        }
                                        Text(stringResource(R.string.unicode_library_page, page + 1), modifier = Modifier.padding(top = 13.dp))
                                        TextButton(onClick = { page++ }, enabled = hasMore) {
                                            Text(stringResource(R.string.unicode_library_next))
                                        }
                                    }
                                    Text(
                                        stringResource(R.string.unicode_library_results, results.size),
                                        Modifier.padding(8.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (activePicker != null && !compactFilter) {
                UnicodeFilterSheet(
                    picker = activePicker,
                    backdrop = backdrop,
                    categoryId = categoryId,
                    block = block,
                    catalog = catalog,
                    onCategory = { selected ->
                        categoryId = selected
                        initialBrowseCategory = false
                        filterPicker = null
                    },
                    onBlock = { selected ->
                        block = selected
                        filterPicker = null
                    },
                    onDismiss = { filterPicker = null },
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        }
        if (activePicker != null && compactFilter) {
            UnicodeFilterSheet(
            picker = activePicker,
            backdrop = backdrop,
            categoryId = categoryId,
            block = block,
            catalog = catalog,
            onCategory = { selected ->
                categoryId = selected
                initialBrowseCategory = false
                filterPicker = null
            },
            onBlock = { selected ->
                block = selected
                filterPicker = null
            },
            onDismiss = { filterPicker = null },
            modifier = Modifier.matchParentSize(),
                fullPanel = true,
            )
        }
    }
}

@Composable
private fun UnicodeFilterSheet(
    picker: UnicodeFilterPicker,
    backdrop: ToolOverlayBackdrop,
    categoryId: String,
    block: String?,
    catalog: UnicodeCatalog?,
    onCategory: (String) -> Unit,
    onBlock: (String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    fullPanel: Boolean = false,
) {
    val title = stringResource(
        if (picker == UnicodeFilterPicker.CATEGORY) R.string.unicode_library_category_filter
        else R.string.unicode_library_block_filter,
    )
    ToolFilterOverlay(
        backdrop = backdrop,
        alignEnd = picker == UnicodeFilterPicker.BLOCK,
        title = title,
        dismissLabel = stringResource(R.string.unicode_library_dismiss_filter),
        onDismiss = onDismiss,
        modifier = modifier.testTag("unicode-filter-overlay"),
        fullPanel = fullPanel,
    ) {
        Column(Modifier.fillMaxSize()) {
            if (fullPanel) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.unicode_library_close)) }
                }
            }
            when (picker) {
                UnicodeFilterPicker.CATEGORY -> {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth().testTag("unicode-category-picker"),
                        contentPadding = PaddingValues(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(UnicodeCategories.groups, key = { it.id }) { category ->
                            UnicodeFilterOption(category.label, category.id == categoryId) { onCategory(category.id) }
                        }
                    }
                }
                UnicodeFilterPicker.BLOCK -> {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth().testTag("unicode-block-picker"),
                        contentPadding = PaddingValues(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item(key = "all") {
                            UnicodeFilterOption(stringResource(R.string.unicode_library_all_blocks), block == null) { onBlock(null) }
                        }
                        items(catalog?.blocks.orEmpty(), key = { it }) { name ->
                            UnicodeFilterOption(name, name == block) { onBlock(name) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnicodeFilterOption(label: String, selected: Boolean, onClick: () -> Unit) {
    ToolPageSurface(
        onClick = onClick,
        selected = selected,
        modifier = Modifier.fillMaxWidth(),
        designId = "unicode-filter:$label",
    ) {
        Text(label, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun UnicodeCharacterDetails(
    entry: UnicodeEntry,
    supported: Boolean?,
    onInsert: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().testTag("unicode-character-details"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(entry.displayName, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.unicode_library_details, entry.codePointLabel, entry.name, entry.block, entry.category))
            if (entry.aliases.isNotEmpty()) Text(stringResource(R.string.unicode_library_aliases, entry.aliases.joinToString()))
            if (entry.isIntentionallyInvisible()) Text(stringResource(R.string.unicode_library_special))
            if (entry.category.startsWith("M")) Text(stringResource(R.string.unicode_library_mark))
            if (supported == false) Text(stringResource(R.string.unicode_library_missing))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onClose) { Text(stringResource(R.string.unicode_library_close)) }
            TextButton(onClick = onInsert) { Text(stringResource(R.string.unicode_library_insert)) }
        }
    }
}

@Composable
private fun UnicodeCharacterCell(entry: UnicodeEntry, supported: Boolean?, onClick: () -> Unit, onDetails: () -> Unit) {
    ToolPageSurface(
        onClick = onClick,
        onLongClick = onDetails,
        designId = "unicode:${entry.codePoint}",
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = "${entry.displayName}, ${entry.codePointLabel}"
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = when {
                    entry.isIntentionallyInvisible() -> stringResource(R.string.unicode_library_invisible)
                    supported == false -> "□"
                    entry.category.startsWith("M") -> "◌${entry.text}"
                    else -> entry.text
                },
                fontFamily = FontFamily.SansSerif,
                style =
                    if (entry.isIntentionallyInvisible()) {
                        MaterialTheme.typography.labelSmall
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(entry.codePointLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            Text(entry.displayName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun UnicodeEntry.isIntentionallyInvisible(): Boolean =
    category.startsWith("C") || category.startsWith("Z") || codePoint == 0x034F ||
        codePoint in 0xFE00..0xFE0F || codePoint in 0xE0100..0xE01EF ||
        codePoint in 0x115F..0x1160 || codePoint == 0x3164 || codePoint == 0xFFA0

private fun UnicodeEntry.hasStandaloneGlyphPreview(): Boolean = !isIntentionallyInvisible() && !category.startsWith("M")

@Composable
private fun UnicodeGlyphHelp(entries: List<UnicodeEntry>, support: Map<Int, Boolean>, onClose: () -> Unit) {
    val context = LocalContext.current
    val missing = entries.filter { support[it.codePoint] == false }
    val checking = entries.any { it.hasStandaloneGlyphPreview() && it.codePoint !in support }
    fun openFonts(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Toast.makeText(context, R.string.unicode_library_link_error, Toast.LENGTH_SHORT).show() }
    }
    Column(
        Modifier.fillMaxSize().testTag("unicode-glyph-help"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text(stringResource(R.string.unicode_library_help_title), style = MaterialTheme.typography.titleMedium) }
            item { Text(stringResource(R.string.unicode_library_help_body)) }
            item {
                Text(
                    if (checking) stringResource(R.string.unicode_library_support_checking)
                    else stringResource(R.string.unicode_library_missing_count, missing.size, entries.size),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (!checking && missing.isEmpty()) item { Text(stringResource(R.string.unicode_library_no_missing)) }
            items(missing, key = { it.codePoint }) { entry ->
                Text(stringResource(R.string.unicode_library_missing_item, entry.codePointLabel, entry.displayName))
            }
            item {
                TextButton(onClick = { openFonts("https://fonts.google.com/noto/") }) {
                    Text(stringResource(R.string.unicode_library_noto))
                }
                TextButton(onClick = { openFonts("https://notofonts.github.io/") }) {
                    Text(stringResource(R.string.unicode_library_font_downloads))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onClose) { Text(stringResource(R.string.unicode_library_close)) }
        }
    }
}
