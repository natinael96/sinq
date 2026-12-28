package com.sinq.app.ui.library

import kotlinx.coroutines.launch
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.ChapterSheet
import com.sinq.app.data.UserDataRepository
import com.sinq.app.data.ReadingPlanRepository
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ScriptureRepository
import com.sinq.app.model.ScriptureBookMeta
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.theme.Spacing

/**
 * Where each book sits in the Church's own catalogue.
 *
 * `canon.json` comes from the upstream Bible data, which files the books
 * beyond the Hebrew thirty-nine as one undifferentiated "deuterocanonical"
 * block and leaves the books of church order with no section at all. The EOTC
 * has no such block: ፍትሐ ነገሥት አንቀጽ ፪ enumerates forty-six ብሉይ ኪዳን and
 * thirty-five ሐዲስ ኪዳን, and every one of these books is counted inside a
 * section that already exists here — several of them inside another book.
 *
 * - ኩፋሌ is counted as one with ኦሪት ዘፍጥረት, and ሄኖክ is read beside it.
 * - The seventeen histories run "from ኢያሱ ወልደ ነዌ to ዜና አይሁድ", which is why
 *   ዮሴፍ ወልደ ኮርዮን is here and not among the books of order, and why that
 *   group is eight books rather than nine.
 * - ባሮክ, ተረፈ ኤርምያስ and the letter are counted inside ትንቢተ ኤርምያስ; ሶስና,
 *   ሠለስቱ ደቂቅ and ተረፈ ዳንኤል inside ትንቢተ ዳንኤል.
 * - ወደ ዕብራውያን is the first of the fourteen Pauline epistles, not a catholic
 *   one; the upstream catalogue follows the Protestant ordering there.
 *
 * Corrected here rather than in the asset, which `tools/extract_bible_editions.py`
 * copies wholesale from the upstream repository on every rebuild.
 */
private val EOTC_SECTION: Map<String, String> = buildMap {
    listOf("kufale", "enoch").forEach { put(it, "Pentateuch") }
    listOf(
        "tobit", "yodit", "esther-greek",
        "1-maccabees", "2-maccabees", "3-maccabees",
        "1-maccabees-greek", "2-maccabees-greek",
        "ezra-sutuel", "ezra-kalie", "1-esdras", "2-esdras",
        JOSIPPON,
    ).forEach { put(it, "Historical") }
    listOf("wisdom-of-solomon", "sirach", "admonition", "prayer-of-manasseh")
        .forEach { put(it, "PoetryWisdom") }
    listOf("baruch", "teref-ermias", "jeremys-letter", "seleste-dekik", "susanna", "teref-daniel")
        .forEach { put(it, "MajorProphet") }
    put("hebrews", "PaulineEpistle")
}

/** ዮሴፍ ወልደ ኮርዮን — ዜና አይሁድ, the last of the ብሉይ ኪዳን histories. */
internal const val JOSIPPON = "josippon"

/**
 * Which testament a book is listed under. Only Josippon moves: the bundle
 * files it after ራእየ ዮሐንስ with the books of order.
 */
internal fun canonTestament(book: ScriptureBookMeta): String =
    if (book.key == JOSIPPON) "old" else book.testament

/**
 * Whether [book] is listed under [testament]. ብሉይ carries the deuterocanon with
 * it: tagged as a testament of their own, those books matched neither list.
 */
internal fun inTestament(book: ScriptureBookMeta, testament: String): Boolean {
    val t = canonTestament(book)
    return t == testament || (testament == "old" && t == "deuterocanonical")
}

/**
 * Which heading a book sits under: the Church's own placement where the
 * upstream catalogue differs, the catalogue's otherwise, and the books of
 * church order for what it leaves unplaced.
 */
internal fun canonSectionKey(book: ScriptureBookMeta): String =
    EOTC_SECTION[book.key] ?: book.section.ifBlank { "ChurchOrder" }

/** The Bible's books, one testament at a time, grouped by canon section. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ScriptureListScreen(
    testament: String,
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
    onSearch: (() -> Unit)? = null,
    onOpenChapter: (bookKey: String, chapter: Int) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val booksLoad = com.sinq.app.ui.common.rememberContentLoad { ScriptureRepository.books(context) }
    val books = booksLoad.value.orEmpty()
    if (com.sinq.app.ui.common.contentLoadScreen(booksLoad, s.scripturesTitle, onBack, books.isEmpty())) return
    var shown by rememberSaveable { mutableStateOf(testament) }
    val places by UserDataRepository.positions(context).collectAsState(initial = emptyMap())
    val planState by ReadingPlanRepository.state(context).collectAsState(initial = com.sinq.app.model.ReadingPlanState())
    // Books are already in canonical order, so the groups are too.
    val groups = remember(books, shown) {
        books.filter { inTestament(it, shown) }.groupBy(::canonSectionKey).toList()
    }
    // Where each section's heading sits: the headings and the books are items alike.
    val starts = remember(groups) { groups.runningFold(0) { at, (_, inIt) -> at + 1 + inIt.size }.dropLast(1) }
    val listState = rememberLazyListState()
    val atGroup by remember(starts, listState) {
        derivedStateOf {
            if (!listState.canScrollForward && listState.canScrollBackward) starts.lastIndex
            else starts.indexOfLast { it <= listState.firstVisibleItemIndex }.coerceAtLeast(0)
        }
    }
    val pills = rememberLazyListState()
    LaunchedEffect(atGroup) { pills.animateScrollToItem(atGroup) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.scripturesTitle,
                onBack = onBack,
                actions = {
                    if (onSearch != null) {
                        IconButton(onClick = onSearch) {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = s.tabSearch,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            Modifier.fillMaxSize().padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SwitchBar(
                options = listOf("old" to s.oldTestamentLabel, "new" to s.newTestamentLabel),
                selected = shown,
                onSelect = { shown = it; scope.launch { listState.scrollToItem(0) } },
                modifier = Modifier.widthIn(max = 840.dp).padding(horizontal = Spacing.screen),
            )
            LazyRow(
                state = pills,
                modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(groups.size, key = { groups[it].first }) { i ->
                    SelectPill(s.canonSection(groups[i].first), i == atGroup, { scope.launch { listState.scrollToItem(starts[i]) } })
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxl),
            ) {
                groups.forEach { (label, inIt) ->
                    stickyHeader(key = "h_$label") {
                        SectionHeader(
                            text = s.canonSection(label),
                            modifier = Modifier.background(MaterialTheme.colorScheme.background)
                                .padding(top = Spacing.md, bottom = Spacing.sm),
                            trailing = {
                                Text(
                                    s.numeral(inIt.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )
                    }
                    itemsIndexed(inIt, key = { _, b -> b.key }) { i, book ->
                        val read = remember(planState, book) {
                            (1..book.chapters).count { ReadingPlanRepository.chapterKey(book.key, it) in planState.readChapters }
                        }
                        // Begun when a place is kept in it or a plan has read from it.
                        val started = read > 0 || "bible:${book.key}" in places || (book.key == "psalms" && "psalter" in places)
                        GroupedRow(first = i == 0, last = i == inIt.lastIndex) {
                            NavRow(
                                title = if (s.isAmharic) book.nameAm else book.nameEn,
                                subtitle = listOfNotNull(
                                    "${s.numeral(book.chapters)} ${s.chapterUnit}",
                                    places["bible:${book.key}"]?.let { "${s.continueReading} ${s.numeral(it.index)}" },
                                    s.readingDone.takeIf { read >= book.chapters && read > 0 },
                                ).joinToString(" · "),
                                onClick = { if (started || book.key == "psalms" || book.chapters == 1) onOpenBook(book.key) else picking = book.key },
                            )
                        }
                    }
                }
            }
        }
    }
    picking?.let { key ->
        val book = books.firstOrNull { it.key == key } ?: return@let
        ChapterSheet(
            count = book.chapters,
            current = -1,
            onPick = { picking = null; onOpenChapter(key, it + 1) },
            onDismiss = { picking = null },
            header = {
                Text(
                    if (s.isAmharic) book.nameAm else book.nameEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Spacing.md),
                )
            },
        )
    }
}
