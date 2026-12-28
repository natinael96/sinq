package com.sinq.app.ui.marks

import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.rememberUndo
import com.sinq.app.ui.common.SwipeToRemove
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.SearchTopBar
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.GroupedRow
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.data.HighlightRepository
import com.sinq.app.data.JournalRepository
import com.sinq.app.data.MarksRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.UserDataRepository
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import kotlinx.coroutines.launch

/**
 * ምልክቶቼ — one home for every mark.
 *
 * Bookmarks, highlights and the notes written from a passage were in three
 * places, two of which had no list at all: a highlight could only be found by
 * remembering where it was. Three lists, one export, and every row is the
 * citation with two lines of the text under it — resolved from the bundle each
 * time, never stored, so a mark cannot go stale against a corrected text.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun MarksScreen(
    onBack: () -> Unit,
    onOpen: (hourId: String, sectionIndex: Int, sectionId: String) -> Unit,
    onOpenRoute: (route: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val undo = rememberUndo()
    var naming by rememberSaveable { mutableStateOf(false) }
    var sourceFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var colorFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    val bookmarks by UserDataRepository.bookmarks(context).collectAsState(initial = emptyList())
    val highlightMap by HighlightRepository.highlights(context).collectAsState(initial = emptyMap())
    var exportTab by rememberSaveable { mutableIntStateOf(0) }
    var exportResult by remember { mutableStateOf<Boolean?>(null) }
    val names by SettingsRepository.highlightNames(context).collectAsState(initial = emptyMap())
    val highlights by produceState(emptyList<MarksRepository.Mark>(), highlightMap, s) {
        value = MarksRepository.highlights(context, highlightMap, s.psalmName, s.psalterTitle)
    }

    val exporter = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = marksExportText(
                if (exportTab == 0) bookmarks else emptyList(),
                if (exportTab == 1) highlights else emptyList(), emptyList(), names, s,
            )
            exportResult = runCatching {
                val stream = context.contentResolver.openOutputStream(uri) ?: error("Cannot open export")
                stream.use { it.write(text.toByteArray()) }
            }.isSuccess
        }
    }

    var searching by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(undo.host) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (searching) SearchTopBar(query, { query = it }, s.tabSearch) { searching = false; query = "" }
            else SinqTopBar(
                title = s.marksTitle,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { searching = true }) {
                        Icon(Icons.Outlined.Search, s.tabSearch, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OverflowMenu(
                        listOf(
                            MenuAction(if (tab == 2) s.backupExport else s.exportMarksFile, Icons.Outlined.FileDownload) {
                                if (tab == 2) onOpenRoute("settings/records")
                                else { exportTab = tab; exporter.launch("marks-${java.time.LocalDate.now()}.txt") }
                            },
                            MenuAction(s.nameColours, Icons.Outlined.Palette) { naming = true },
                        ),
                    )
                },
            )
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            SwitchBar(
                options = listOf(0 to s.marksTabBookmarks, 1 to s.marksTabHighlights, 2 to s.marksTabNotes),
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.xs),
            )
            if (tab == 2) {
                com.sinq.app.ui.journal.JournalAccess(onBack) {
                    val notes by JournalRepository.fromPassages(context).collectAsState(initial = emptyList())
                    val shown = notes.filter { it.body.contains(query, ignoreCase = true) || it.anchorLabel.orEmpty().contains(query, ignoreCase = true) }
                    if (shown.isEmpty()) MarksEmpty(query.isNotBlank())
                    else LazyColumn(contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md)) {
                        items(shown.size, key = { shown[it].id }) { i ->
                            val entry = shown[i]
                            GroupedRow(first = i == 0, last = i == shown.lastIndex) {
                                com.sinq.app.ui.common.NavRow(
                                    title = entry.anchorLabel.orEmpty().ifBlank { entry.preview },
                                    subtitle = entry.preview.takeIf { it.isNotBlank() },
                                    onClick = { onOpenRoute("journal/entry?id=${android.net.Uri.encode(entry.id)}") },
                                )
                            }
                        }
                    }
                }
                return@Column
            }
            fun String?.has() = this?.contains(query, ignoreCase = true) == true
            val sourceOf = { bm: com.sinq.app.model.Bookmark -> sourceName(bm, bookmarks, s) }
            val rows: List<MarkItem> = if (tab == 0) bookmarks.map { bm ->
                MarkItem(
                    key = "${bm.hourId}|${bm.sectionId}", group = sourceOf(bm), title = bm.title, text = bm.subtitle,
                    onOpen = { if (bm.route != null) onOpenRoute(bm.route) else onOpen(bm.hourId, bm.sectionIndex, bm.sectionId) },
                    onRemove = {
                        undo.run(s.removedNotice(bm.title), undo = { UserDataRepository.mergeBookmarks(context, listOf(bm)) }) {
                            UserDataRepository.removeBookmark(context, bm.hourId, bm.sectionId)
                        }
                    },
                )
            } else highlights.map { mark ->
                MarkItem(
                    key = "${mark.group}|${mark.citation}|${mark.colorKey}", group = mark.group, title = mark.citation, text = mark.snippet, color = mark.colorKey,
                    onOpen = { mark.route?.let(onOpenRoute) },
                    onRemove = {
                        undo.run(s.removedNotice(mark.citation), undo = { HighlightRepository.setHighlights(context, mark.keys, mark.colorKey) }) {
                            HighlightRepository.setHighlights(context, mark.keys, null)
                        }
                    },
                )
            }
            val groups = rows.map { it.group }.distinct()
            // One filter row: where the bookmark is from, or what colour the verse was given.
            if (rows.isNotEmpty() && (tab == 1 || groups.size > 1)) androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                item { SelectPill(s.filterAll, if (tab == 0) sourceFilter == null else colorFilter == null, { sourceFilter = null; colorFilter = null }) }
                if (tab == 0) items(groups.size) { i ->
                    SelectPill(groups[i], sourceFilter == groups[i], { sourceFilter = groups[i].takeIf { it != sourceFilter } })
                } else items(HighlightRepository.COLOR_KEYS.size) { i ->
                    val color = HighlightRepository.COLOR_KEYS[i]
                    SelectPill(
                        names[color]?.takeIf { it.isNotBlank() } ?: s.highlightColor(color), colorFilter == color,
                        { colorFilter = color.takeIf { it != colorFilter } }, dot = sinqColors.highlight(color).copy(alpha = 1f),
                    )
                }
            }
            val shown = rows.filter { row ->
                (row.title.has() || row.text.has() || row.group.has()) &&
                    if (tab == 0) sourceFilter == null || sourceFilter !in groups || row.group == sourceFilter else colorFilter == null || row.color == colorFilter
            }.groupBy { it.group }
            if (shown.isEmpty()) {
                MarksEmpty(rows.isNotEmpty())
                return@Column
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxl),
            ) {
                shown.forEach { (group, items) ->
                    item(key = "h_$group") {
                        SectionHeader(group, Modifier.padding(top = Spacing.lg, bottom = Spacing.sm), trailing = {
                            Text(s.numeral(items.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        })
                    }
                    items(items.size, key = { items[it].key }) { i ->
                        val row = items[i]
                        GroupedRow(first = i == 0, last = i == items.lastIndex) {
                            SwipeToRemove(row.onRemove) {
                                ListRow(
                                    title = row.title,
                                    subtitle = row.text?.takeIf { it.isNotBlank() },
                                    onClick = row.onOpen,
                                    leadingIcon = row.color?.let { Icons.Filled.Circle },
                                    leadingTint = row.color?.let { sinqColors.highlight(it).copy(alpha = 1f) },
                                    modifier = Modifier.heightIn(min = 56.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (naming) com.sinq.app.ui.settings.HighlightNamesSheet { naming = false }
    exportResult?.let { ok ->
        com.sinq.app.ui.common.SinqSheet(if (ok) s.backupSaved else s.backupFailed, { exportResult = null }) {
            com.sinq.app.ui.common.SinqPrimaryButton({ exportResult = null }, Modifier.fillMaxWidth()) { Text(s.ok) }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.bookmarkTab(
    bookmarks: List<com.sinq.app.model.Bookmark>,
    s: com.sinq.app.ui.strings.Strings,
    onOpen: (String, Int, String) -> Unit,
    onOpenRoute: (String) -> Unit,
    onRemove: (com.sinq.app.model.Bookmark) -> Unit,
) {
    // Grouped by source, and the header resolves its label live: the stored
    // hourName is a creation-time snapshot, so one hour can carry two of them.
    bookmarks.groupBy { it.hourId }.forEach { (hourId, items) ->
        item(key = "h_$hourId") {
            Spacer(Modifier.height(Spacing.md))
            SectionHeader(
                when (hourId) {
                    com.sinq.app.ui.psalter.PSALTER_BOOKMARK_ID -> s.psalterTitle
                    "scripture_library" -> s.bookmarkGroupScripture
                    "sinksar_verse" -> s.bookmarkGroupSynaxarium
                    "daily_quote" -> s.dailyQuoteChannelName
                    else -> items.last().hourName
                },
            )
            Spacer(Modifier.height(Spacing.xs))
        }
        items(items.size, key = { "$hourId|${items[it].sectionId}" }) { i ->
            val bm = items[i]
            ListRow(
                title = bm.title,
                subtitle = bm.subtitle,
                onClick = {
                    if (bm.route != null) onOpenRoute(bm.route) else onOpen(bm.hourId, bm.sectionIndex, bm.sectionId)
                },
            ) {
                RemoveButton(s.removeAction) { onRemove(bm) }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.markTab(
    marks: List<MarksRepository.Mark>,
    names: Map<String, String>,
    s: com.sinq.app.ui.strings.Strings,
    onOpenRoute: (String) -> Unit,
    onRemove: (MarksRepository.Mark) -> Unit,
) {
    marks.groupBy { it.group }.forEach { (group, items) ->
        item(key = "g_$group") {
            Spacer(Modifier.height(Spacing.md))
            SectionHeader(group)
            Spacer(Modifier.height(Spacing.xs))
        }
        items(items.size, key = { "$group|${items[it].citation}|${items[it].colorKey}" }) { i ->
            MarkRow(
                mark = items[i],
                colorName = items[i].colorKey?.let { key ->
                    names[key]?.takeIf { it.isNotBlank() } ?: s.highlightColor(key)
                },
                removeLabel = s.removeAction,
                onOpen = { items[i].route?.let(onOpenRoute) },
                onRemove = { onRemove(items[i]) },
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.noteTab(
    notes: List<com.sinq.app.model.JournalEntry>,
    onOpenRoute: (String) -> Unit,
) {
    items(notes.size, key = { notes[it].id }) { i ->
        val entry = notes[i]
        ListRow(
            title = entry.anchorLabel.orEmpty().ifBlank { entry.preview },
            subtitle = entry.preview.takeIf { it.isNotBlank() },
            onClick = { onOpenRoute("journal/entry?id=${android.net.Uri.encode(entry.id)}") },
        )
    }
}

/** The citation, the colour it was painted in, and two lines of the text. */
@Composable
private fun MarkRow(
    mark: MarksRepository.Mark,
    colorName: String?,
    removeLabel: String,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val sinq = sinqColors
    ListRow(
        title = mark.citation,
        subtitle = mark.snippet.takeIf { it.isNotBlank() },
        onClick = onOpen,
        leadingIcon = mark.colorKey?.let { androidx.compose.material.icons.Icons.Filled.Circle },
        leadingTint = mark.colorKey?.let { sinq.highlight(it).copy(alpha = 1f) },
    ) {
        Column(horizontalAlignment = Alignment.End) {
            colorName?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        RemoveButton(removeLabel, onRemove)
    }
}

@Composable
private fun RemoveButton(label: String, onRemove: () -> Unit) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    IconButton(onClick = {
        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        onRemove()
    }) {
        Icon(
            Icons.Outlined.Close,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(IconSize.small),
        )
    }
}

@Composable
private fun MarksSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(s.tabSearch) },
        leadingIcon = {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(IconSize.small),
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = s.cancel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(IconSize.small),
                    )
                }
            }
        },
        singleLine = true,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            cursorColor = MaterialTheme.colorScheme.secondary,
        ),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screen, vertical = Spacing.xs),
    )
}

/** One row of either list, with what it does. */
private class MarkItem(
    val key: String,
    val group: String,
    val title: String,
    val text: String?,
    val color: String? = null,
    val onOpen: () -> Unit,
    val onRemove: () -> Unit,
)

/**
 * The source's name resolved live: the stored hourName is a creation-time
 * snapshot, so one hour can carry two of them.
 */
private fun sourceName(bm: com.sinq.app.model.Bookmark, all: List<com.sinq.app.model.Bookmark>, s: com.sinq.app.ui.strings.Strings): String =
    when (bm.hourId) {
        com.sinq.app.ui.psalter.PSALTER_BOOKMARK_ID -> s.psalterTitle
        "scripture_library" -> s.bookmarkGroupScripture
        "sinksar_verse" -> s.bookmarkGroupSynaxarium
        "daily_quote" -> s.dailyQuoteChannelName
        else -> all.last { it.hourId == bm.hourId }.hourName
    }

/** Nothing here: a verse as it looks once marked, and how to make one. */
@Composable
private fun MarksEmpty(filtered: Boolean) {
    val s = LocalStrings.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!filtered) {
            Text(
                s.marksSample,
                style = MaterialTheme.typography.bodyLarge.inReadingFont(),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.background(sinqColors.highlight(HighlightRepository.COLOR_KEYS.first()), MaterialTheme.shapes.medium).padding(Spacing.md),
            )
            Spacer(Modifier.height(Spacing.lg))
        }
        Text(if (filtered) s.noResults else s.marksEmptyTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        if (!filtered) Text(
            s.marksEmptyBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

/**
 * Every mark as one plain-text file: citation, colour, and the text itself.
 *
 * Plain text and nothing else. This is a reading record, not a backup — the
 * backup already carries the marks in a form the app can restore, and a file a
 * person opens on a laptop should be readable there without this app.
 */
internal fun marksExportText(
    bookmarks: List<com.sinq.app.model.Bookmark>,
    highlights: List<MarksRepository.Mark>,
    notes: List<com.sinq.app.model.JournalEntry>,
    names: Map<String, String>,
    s: com.sinq.app.ui.strings.Strings,
): String = buildString {
    appendLine(s.marksTitle)
    appendLine()
    if (bookmarks.isNotEmpty()) {
        appendLine(s.marksTabBookmarks)
        bookmarks.forEach { bm ->
            appendLine("· ${bm.title}")
            bm.subtitle?.takeIf { it.isNotBlank() }?.let { appendLine("  $it") }
        }
        appendLine()
    }
    if (highlights.isNotEmpty()) {
        appendLine(s.marksTabHighlights)
        highlights.forEach { mark ->
            val colour = mark.colorKey?.let { names[it]?.takeIf { n -> n.isNotBlank() } ?: s.highlightColor(it) }
            appendLine("· " + listOfNotNull(mark.citation, colour).joinToString("  ·  "))
            if (mark.snippet.isNotBlank()) appendLine("  ${mark.snippet}")
        }
        appendLine()
    }
    if (notes.isNotEmpty()) {
        appendLine(s.marksTabNotes)
        notes.forEach { entry ->
            appendLine("· " + listOfNotNull(entry.anchorLabel, entry.date).joinToString("  ·  "))
            if (entry.body.isNotBlank()) appendLine("  ${entry.body.replace("\n", "\n  ")}")
        }
    }
}
