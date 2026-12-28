package com.sinq.app.ui.mahlet

import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.NumberedRow
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.SearchTopBar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.data.MahletComputus
import com.sinq.app.data.MahletRepository
import com.sinq.app.model.MahletIndex
import com.sinq.app.model.MahletKind
import com.sinq.app.model.MahletOrder
import com.sinq.app.model.MahletOrderMeta
import com.sinq.app.model.MahletSeason
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The whole year of ማኅሌት, in the order it is sung.
 *
 * A hundred and forty-two orders is too many for one list to be read down, so
 * the screen is built to be *entered* rather than scrolled: the next feast sits
 * at the top, a month strip moves the year under the thumb, and ዘመነ ጽጌ —
 * forty-one of the hundred and forty-two — folds into a single row rather than
 * burying ጥቅምት under twenty-nine near-identical dates.
 *
 * One row is a feast, not a service. A feast is given a ዋዜማ the evening before
 * and the ማኅሌት at dawn, so listing those apart broke each feast in half and
 * made the index twice as long as the book; the page of the feast switches
 * between them.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun MahletListScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onOpenSeason: () -> Unit,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()

    val indexLoad = com.sinq.app.ui.common.rememberContentLoad { MahletRepository.index(context) }
    val index = indexLoad.value ?: MahletIndex()
    if (com.sinq.app.ui.common.contentLoadScreen(indexLoad, s.mahletTitle, onBack, index.months.isEmpty())) return
    val currentDate by com.sinq.app.ui.common.rememberCurrentDate()
    val next by produceState<Pair<LocalDate, List<MahletOrder>>?>(null, currentDate) {
        value = MahletRepository.nextFrom(context, currentDate)
    }

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val tsigeCount = remember(index) {
        index.months.sumOf { m -> m.orders.count { it.season == MahletSeason.TSIGE } }
    }
    // The year's thirteen months, then the orders no book dates (month 0),
    // under their own heading rather than a month's name.
    val pages = remember(index) {
        ((1..13) + 0).map { m ->
            m to groupByFeast(index.months.firstOrNull { it.month == m }?.orders.orEmpty().filter { it.season != MahletSeason.TSIGE })
        }.filter { (m, feasts) -> m != 0 || feasts.isNotEmpty() }
    }
    if (pages.all { it.second.isEmpty() }) {
        MahletEmpty(s.mahletTitle, onBack)
        return
    }
    // Open on the month the year is actually in, so the book arrives where the
    // reader is rather than at መስከረም every time.
    val pager = rememberPagerState(
        initialPage = remember { (EthiopianDate.from(LocalDate.now()).month - 1).coerceIn(0, pages.lastIndex) },
    ) { pages.size }
    val pills = rememberLazyListState((pager.currentPage - 1).coerceAtLeast(0))
    LaunchedEffect(pager.currentPage) { pills.animateScrollToItem((pager.currentPage - 1).coerceAtLeast(0)) }
    fun monthName(m: Int) = if (m == 0) s.mahletUndated else s.ethMonths.getOrNull(m - 1).orEmpty()
    val hits = remember(index, query) { searchOrders(index, query) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (searching) {
                SearchTopBar(query, { query = it }, s.mahletSearchHint) { searching = false; query = "" }
            } else {
                SinqTopBar(
                    title = s.mahletTitle,
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = { searching = true }) {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = s.tabSearch,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(IconSize.medium),
                            )
                        }
                    },
                )
            }
        },
    ) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val wide = Modifier.widthIn(max = 840.dp)
            if (searching && query.isNotBlank()) {
                if (hits.isEmpty()) MonthHasNothing(s.noResults)
                LazyColumn(wide.fillMaxSize(), contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.sm)) {
                    items(hits.size, key = { hits[it].second.first().id }) { i ->
                        val (month, feast) = hits[i]
                        GroupedRow(first = i == 0, last = i == hits.lastIndex) { FeastRow(feast, onOpen, monthName(month)) }
                    }
                }
                return@Column
            }
            next?.let { (day, orders) ->
                val first = orders.first()
                LeadCard(
                    kicker = when (val ahead = day.toEpochDay() - currentDate.toEpochDay()) {
                        0L -> s.mahletToday
                        1L -> "${s.tomorrowLabel} · ${formatEthiopianShort(day, s)}"
                        else -> "${s.nextFeast} · ${formatEthiopianShort(day, s)} · ${s.inDays(ahead.toInt())}"
                    },
                    title = first.feast,
                    body = orders.map { s.mahletKindLabel(it.kind) }.distinct().joinToString(" · "),
                    button = s.openLabel,
                    onClick = { onOpen((orders.firstOrNull { it.kind == MahletKind.MAHLET } ?: first).id) },
                    modifier = wide.padding(horizontal = Spacing.screen, vertical = Spacing.xs),
                )
            }
            LazyRow(
                state = pills,
                modifier = wide.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(pages.size) { i ->
                    SelectPill(monthName(pages[i].first), i == pager.currentPage, { scope.launch { pager.animateScrollToPage(i) } })
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                val (month, feasts) = pages[page]
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        wide.fillMaxSize(),
                        contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxl),
                    ) {
                        // ዘመነ ጽጌ runs from መስከረም ፳፮ to ኅዳር ፮, so its door
                        // stands in the three months it touches.
                        if (month in 1..3 && tsigeCount > 0) item(key = "tsige") {
                            RowGroup(
                                listOf {
                                    NavRow(s.mahletTsige, onOpenSeason, subtitle = s.mahletTsigeSubtitle(tsigeCount), leadingIcon = Icons.Outlined.LocalFlorist)
                                },
                                Modifier.padding(bottom = Spacing.md),
                            )
                        }
                        items(feasts.size, key = { feasts[it].first().id }) { i ->
                            GroupedRow(first = i == 0, last = i == feasts.lastIndex) { FeastRow(feasts[i], onOpen) }
                        }
                        if (feasts.isEmpty()) item(key = "none") {
                            MonthHasNothing(s.mahletNone)
                            val to = (1..13).map { (page + it) % 13 }.firstOrNull { pages[it].second.isNotEmpty() }
                            if (to != null) SinqSoftButton({ scope.launch { pager.animateScrollToPage(to) } }, Modifier.fillMaxWidth()) { Text(s.goToMonth(monthName(pages[to].first))) }
                        }
                    }
                }
            }
        }
    }
}

/** Feasts by name, folded the way the app's search folds, with the month each is in. */
private fun searchOrders(index: MahletIndex, query: String): List<Pair<Int, List<MahletOrderMeta>>> {
    val q = com.sinq.app.search.AmharicSearch.fold(query.trim())
    if (q.isBlank()) return emptyList()
    return index.months
        .sortedBy { if (it.month == 0) 99 else it.month }
        .flatMap { m ->
            groupByFeast(m.orders.filter { com.sinq.app.search.AmharicSearch.fold(it.feast).contains(q) }).map { m.month to it }
        }
}

/** Said on the three mornings in four that appoint nothing. */
@Composable
private fun MonthHasNothing(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xxl),
        textAlign = TextAlign.Center,
    )
}

/** A blank index is a broken install, not an empty month; say so rather than nothing. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MahletEmpty(title: String, onBack: () -> Unit) {
    val s = LocalStrings.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = title, onBack = onBack) },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) { MonthHasNothing(s.mahletNone) }
    }
}

/**
 * Orders of the same feast on the same day, together.
 *
 * The book gives a feast its ዋዜማ on the eve and its ማኅሌት at dawn, and names
 * them so nearly alike that two rows read as a repetition rather than a pair.
 */
private fun groupByFeast(orders: List<MahletOrderMeta>): List<List<MahletOrderMeta>> =
    orders.groupBy { it.feast.trim() to it.day }
        .toList()
        .sortedBy { (key, _) -> key.second ?: 99 }
        .map { (_, group) -> group.sortedBy { MahletKind.rank(it.kind) } }

/** One feast: its day in gold, its name, and the services it is given. */
@Composable
private fun FeastRow(group: List<MahletOrderMeta>, onOpen: (String) -> Unit, month: String? = null) {
    val s = LocalStrings.current
    val first = group.first()
    val thisYear = remember(first.movable) {
        first.movable?.let { MahletComputus.dateOf(it, EthiopianDate.from(LocalDate.now()).year) }
    }
    NumberedRow(
        number = first.day?.let { s.numeral(it) } ?: "—",
        title = first.feast,
        subtitle = listOfNotNull(
            month,
            thisYear?.let { s.mahletThisYearOn(formatEthiopianShort(it, s)) },
            group.map { s.mahletKindLabel(it.kind) }.distinct().joinToString(" · "),
        ).joinToString(" · "),
        onClick = { onOpen((group.find { it.kind == MahletKind.MAHLET } ?: first).id) },
    )
}
