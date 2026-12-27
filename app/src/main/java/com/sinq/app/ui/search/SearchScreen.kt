package com.sinq.app.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.data.UserDataRepository
import com.sinq.app.search.AmharicSearch
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.theme.sinqColors
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.LoadingPanel
import com.sinq.app.ui.common.StatePanel
import com.sinq.app.ui.theme.Spacing
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.outlined.Close

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenResult: (AmharicSearch.Result) -> Unit,
) {
    val context = LocalContext.current
    val s = com.sinq.app.ui.strings.LocalStrings.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AmharicSearch.Result>>(emptyList()) }
    val recent by UserDataRepository.recentSearches(context).collectAsState(initial = emptyList())
    // A typed reference ("መዝሙር 23", "ሉቃስ 10") jumps straight to the page.
    var reference by remember { mutableStateOf<AmharicSearch.Result?>(null) }
    var filter by rememberSaveable { mutableStateOf<AmharicSearch.Source?>(null) }
    // A first search used to build the whole index inside itself while the page,
    // holding nothing yet, said "nothing found". Read the corpora on arrival,
    // and say plainly when a query is still being answered.
    var searching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { AmharicSearch.open(context) } }
    // Groups the reader has asked to see in full; a new query starts them closed.
    var expanded by remember(query) { mutableStateOf(emptySet<AmharicSearch.Source>()) }

    LaunchedEffect(query, attempt, s) {
        failed = false
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            results = emptyList()
            reference = null
            searching = false
            return@LaunchedEffect
        }
        searching = true
        try {
            // Long enough to swallow a fast run of letters, too short to notice.
            delay(40)
            val labels = AmharicSearch.Labels(
                psalter = s.psalterTitle,
                psalterGeez = "${s.psalterTitle} · ${s.wudaseLangGeez}",
                scripture = s.scripturesTitle,
                synaxarium = s.synaxariumTitle,
                wudase = s.wudaseMariam,
            )
            val newRef = AmharicSearch.referenceMatch(context, query, labels)
            val newResults = AmharicSearch.search(context, query, labels)
            reference = newRef
            results = newResults
            searching = false
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
            searching = false
        }
    }

    fun open(result: AmharicSearch.Result) {
        scope.launch { UserDataRepository.addRecentSearch(context, query) }
        focusManager.clearFocus()
        onOpenResult(result)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = s.tabSearch, onBack = onBack) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = androidx.compose.ui.Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .imePadding()
                    .padding(horizontal = Spacing.screen),
            ) {
            Spacer(Modifier.height(Spacing.md))
            // The screen exists to be typed into, so the keyboard is up when it
            // opens; and a query can be cleared without holding backspace.
            val focus = remember { androidx.compose.ui.focus.FocusRequester() }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                runCatching { focus.requestFocus() }
            }
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(s.searchHint) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        androidx.compose.material3.IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = s.cancel,
                                modifier = Modifier.size(com.sinq.app.ui.theme.IconSize.medium),
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    cursorColor = MaterialTheme.colorScheme.secondary,
                ),
                shape = MaterialTheme.shapes.large,
            )
            Spacer(Modifier.height(Spacing.sm))

            when {
                // Idle: what was looked for lately, and where to look.
                query.trim().length < 2 -> LazyColumn(contentPadding = PaddingValues(vertical = Spacing.sm)) {
                    item {
                        SectionHeader(s.searchPlaces, Modifier.padding(bottom = Spacing.sm))
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            SelectPill(s.filterAll, filter == null, { filter = null })
                            SOURCE_ORDER.forEach { source ->
                                SelectPill(sourceTitle(source, s), filter == source, { filter = source })
                            }
                        }
                        Text(
                            s.searchReferenceHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = Spacing.md),
                        )
                    }
                    if (recent.isNotEmpty()) {
                        item {
                            SectionHeader(
                                s.recentSearches,
                                trailing = {
                                    TextButton(onClick = { scope.launch { UserDataRepository.clearRecentSearches(context) } }) {
                                        Text(s.clearAction, style = MaterialTheme.typography.labelMedium)
                                    }
                                },
                            )
                            com.sinq.app.ui.common.RowGroup(
                                recent.map { term ->
                                    {
                                        ListRow(
                                            title = term,
                                            leadingIcon = Icons.Outlined.History,
                                            leadingTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            onClick = { query = term },
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
                // Only while there is nothing to show: typing on into a query
                // that already has results keeps them rather than flashing.
                searching && results.isEmpty() && reference == null -> {
                    LoadingPanel()
                }
                failed -> {
                    StatePanel(
                        icon = Icons.Outlined.Search,
                        title = s.contentUnavailable,
                        actionLabel = s.retryAction,
                        onAction = { attempt++ },
                    )
                }
                results.isEmpty() && reference == null -> {
                    StatePanel(icon = Icons.Outlined.Search, title = s.noResults, body = s.noResultsBody)
                }
                else -> {
                    // Counts drive the filter row; grouping keeps a big corpus
                    // from burying a single prayer match.
                    val counts = remember(results) { results.groupingBy { it.source }.eachCount() }
                    // A filter chosen for an earlier query may name a source the
                    // new query doesn't match; fall back to "All" so results are
                    // never silently hidden behind a stale filter.
                    val activeFilter = if (filter != null && counts.containsKey(filter)) filter else null
                    val shown = remember(results, activeFilter) {
                        if (activeFilter == null) results else results.filter { it.source == activeFilter }
                    }
                    val grouped = remember(shown) { shown.groupBy { it.source } }

                    SourceFilters(counts, activeFilter) { filter = it }

                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        reference?.let { ref ->
                            item(key = "ref") {
                                ReferenceRow(ref) { open(ref) }
                                Spacer(Modifier.height(Spacing.xs))
                            }
                        }
                        SOURCE_ORDER.forEach { source ->
                            val rows = grouped[source].orEmpty()
                            if (rows.isEmpty()) return@forEach
                            // Every match is found; a long group is drawn a page
                            // at a time so one corpus cannot bury the others —
                            // and the rest stay one tap away rather than lost.
                            val whole = source in expanded || source == activeFilter || rows.size <= FIRST_PER_SOURCE
                            val visible = if (whole) rows else rows.take(FIRST_PER_SOURCE)
                            item(key = "h_$source") {
                                Spacer(Modifier.height(Spacing.sm))
                                SectionHeader(
                                    text = sourceTitle(source, s),
                                    modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.xs),
                                    trailing = {
                                        Text(
                                            geezNumeral(rows.size),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                )
                            }
                            items(
                                visible.size,
                                key = { visible[it].let { r -> "${r.source}:${r.targetId}:${r.targetIndex}" } },
                            ) { i ->
                                com.sinq.app.ui.common.GroupedRow(first = i == 0, last = i == visible.lastIndex) {
                                    ResultRow(visible[i]) { open(visible[i]) }
                                }
                            }
                            if (!whole) {
                                item(key = "more_$source") {
                                    TextButton(onClick = { expanded = expanded + source }) {
                                        Text(s.searchShowMore(rows.size - visible.size))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun ResultRow(result: AmharicSearch.Result, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.md),
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(
                text = result.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = highlighted(result),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
    }
}

/** Snippet with the matched span bolded and accented. */
@Composable
private fun highlighted(result: AmharicSearch.Result) = buildAnnotatedString {
    val text = result.snippet
    val start = result.snippetMatchStart
    val end = start + result.snippetMatchLen
    if (start in 0..text.length && end in start..text.length) {
        append(text.substring(0, start))
        pushStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.onSurface,
                background = MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f),
            ),
        )
        append(text.substring(start, end))
        pop()
        append(text.substring(end))
    } else {
        append(text)
    }
}

/** How much of a group is drawn before the reader asks for the rest. */
private const val FIRST_PER_SOURCE = 3

/** Fixed display order, so results don't reshuffle between queries. */
private val SOURCE_ORDER = listOf(
    AmharicSearch.Source.HOUR,
    AmharicSearch.Source.PSALTER,
    AmharicSearch.Source.SCRIPTURE,
    AmharicSearch.Source.SYNAXARIUM,
    AmharicSearch.Source.WUDASE,
    AmharicSearch.Source.BOOK,
)

private fun sourceTitle(source: AmharicSearch.Source, s: com.sinq.app.ui.strings.Strings): String =
    when (source) {
        AmharicSearch.Source.HOUR -> s.hoursHeader
        AmharicSearch.Source.PSALTER -> s.psalterTitle
        AmharicSearch.Source.SCRIPTURE -> s.scripturesTitle
        AmharicSearch.Source.SYNAXARIUM -> s.synaxariumTitle
        AmharicSearch.Source.WUDASE -> s.wudaseMariam
        AmharicSearch.Source.BOOK -> s.booksTitle
    }

/** Filter row: "All" plus one chip per corpus that actually matched. */
@Composable
private fun SourceFilters(
    counts: Map<AmharicSearch.Source, Int>,
    active: AmharicSearch.Source?,
    onSelect: (AmharicSearch.Source?) -> Unit,
) {
    if (counts.size < 2) return   // nothing to filter between
    val s = com.sinq.app.ui.strings.LocalStrings.current
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        item {
            FilterChipRow(s.filterAll, counts.values.sum(), active == null) { onSelect(null) }
        }
        SOURCE_ORDER.filter { counts.containsKey(it) }.forEach { source ->
            item {
                FilterChipRow(sourceTitle(source, s), counts[source] ?: 0, active == source) {
                    onSelect(if (active == source) null else source)
                }
            }
        }
    }
}

@Composable
private fun FilterChipRow(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    SelectPill("$label  ${geezNumeral(count)}", selected, onClick)
}

/** A typed reference resolved to a page — shown above the text matches. */
@Composable
private fun ReferenceRow(result: AmharicSearch.Result, onClick: () -> Unit) {
    com.sinq.app.ui.common.HeroCard(onClick = onClick) {
        Column(Modifier.weight(1f)) {
            Text(result.sourceLabel, style = MaterialTheme.typography.labelMedium, color = sinqColors.onHeroGold)
            Text(result.title, style = MaterialTheme.typography.titleLarge, color = sinqColors.onHero)
        }
        Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, tint = sinqColors.onHeroMuted)
    }
}
