package com.sinq.app.ui.reading

import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.groupedCardColor
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.NumberCell
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import com.sinq.app.data.ReadingPlanRepository
import com.sinq.app.model.ReadingPlanContent
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing

/**
 * Every day of the plan, read or not.
 *
 * A grid of days in thirties, not a progress chart: the honest picture of a
 * year's reading is which days were kept, not a percentage of a book. Days
 * ahead are openable too — nothing here is locked behind yesterday.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ReadingPlanDaysScreen(planId: String, onBack: () -> Unit, onOpenRoute: (String) -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val action = com.sinq.app.ui.common.rememberUserAction()
    val today by com.sinq.app.ui.common.rememberCurrentDate()

    val contentLoad = com.sinq.app.ui.common.rememberContentLoad { ReadingPlanRepository.content(context) }
    val content = contentLoad.value ?: ReadingPlanContent()
    if (com.sinq.app.ui.common.contentLoadScreen(contentLoad, s.readingTitle, onBack, content.plans.isEmpty())) return
    val bookNames by produceState(emptyMap<String, String>()) {
        value = runCatching { com.sinq.app.data.ScriptureRepository.bookNames(context) }.getOrDefault(emptyMap())
    }
    val stateLoad = com.sinq.app.ui.common.rememberFlowLoad { ReadingPlanRepository.state(context) }
    if (com.sinq.app.ui.common.contentLoadScreen(stateLoad, s.readingTitle, onBack)) return
    val state = stateLoad.value ?: return
    val kept = state.kept(planId)
    val plan = content.plans.firstOrNull { it.id == planId }
    val currentDay = plan?.let { ReadingPlanRepository.dayOn(kept?.startedOn.orEmpty(), today, it.days) } ?: 1
    // The days as they now stand: repacked from the day the reader chose to
    // finish on time, and the bundled days before it.
    val days = remember(plan, state) { plan?.let { ReadingPlanRepository.effectiveDays(it, state) }.orEmpty() }
    val read = remember(days, state) { ReadingPlanRepository.readDayNumbers(state, planId, days).toSet() }
    var filter by rememberSaveable { mutableStateOf(DayFilter.ALL) }
    var picked by rememberSaveable { mutableIntStateOf(-1) }
    val chosen = if (picked > 0) picked else currentDay
    // The thirties that hold a day the filter keeps; the rest are left out whole.
    val blocks = remember(days, read, filter) {
        days.chunked(BLOCK).filter { block ->
            block.any { filter == DayFilter.ALL || (it.d in read) == (filter == DayFilter.READ) }
        }
    }
    val listState = rememberLazyListState()
    // Open where the person actually is, not at day 1 of a year.
    LaunchedEffect(plan?.id, filter) {
        val at = blocks.indexOfFirst { block -> block.any { it.d == currentDay } }
        if (at >= 0) listState.scrollToItem(at)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.readingAllDays,
                subtitle = plan?.let { "${it.title} · ${s.readOf(read.size, days.size)}" },
                onBack = onBack,
            )
        },
    ) { inner ->
        if (plan == null) {
            Text(
                s.readingNoPlan,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(inner).padding(Spacing.screen),
            )
            return@Scaffold
        }
        val columns = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.4f) 4 else 6
        Column(Modifier.fillMaxSize().padding(inner), horizontalAlignment = Alignment.CenterHorizontally) {
            SwitchBar(
                options = listOf(DayFilter.ALL to s.filterAll, DayFilter.UNREAD to s.unreadOnly, DayFilter.READ to s.readOnly),
                selected = filter,
                onSelect = { filter = it },
                modifier = Modifier.widthIn(max = 640.dp).padding(horizontal = Spacing.screen, vertical = Spacing.xs),
            )
            LazyColumn(
                Modifier.weight(1f).widthIn(max = 640.dp),
                state = listState,
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxl),
            ) {
                if (blocks.isEmpty()) item {
                    Text(
                        if (filter == DayFilter.UNREAD) s.nothingUnread else s.readingUnread,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Spacing.xl),
                    )
                }
                items(blocks.size, key = { blocks[it].first().d }) { b ->
                    val block = blocks[b]
                    SectionHeader(
                        s.dayRange(block.first().d, block.last().d),
                        Modifier.padding(top = Spacing.lg, bottom = Spacing.sm),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        block.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                row.forEach { day ->
                                    val done = day.d in read
                                    val dim = filter != DayFilter.ALL && done != (filter == DayFilter.READ)
                                    val chapters = day.r.flatMap { r -> r.chapters.map { ReadingPlanRepository.chapterKey(r.b, it) } }
                                    val gold = MaterialTheme.colorScheme.secondary
                                    NumberCell(
                                        label = s.numeral(day.d),
                                        fill = when {
                                            dim -> Color.Transparent
                                            done -> gold
                                            day.d == currentDay -> gold.copy(alpha = 0.32f)
                                            else -> groupedCardColor()
                                        },
                                        ink = when {
                                            dim -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                            done -> MaterialTheme.colorScheme.onSecondary
                                            else -> MaterialTheme.colorScheme.onBackground
                                        },
                                        spoken = listOfNotNull(
                                            s.readingDayLabel(s.numeral(day.d)),
                                            s.todayLabel.takeIf { day.d == currentDay },
                                            s.dayRead(chapters.count { it in state.readFor(planId) }, chapters.size),
                                        ).joinToString(", "),
                                        selected = day.d == chosen,
                                        onClick = { picked = day.d },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    // The chosen day's passages stand under its own thirty.
                    block.firstOrNull { it.d == chosen }?.let { day ->
                        SectionHeader(
                            listOfNotNull(s.readingDayLabel(s.numeral(day.d)), s.todayLabel.takeIf { day.d == currentDay }).joinToString(" · "),
                            Modifier.padding(top = Spacing.lg, bottom = Spacing.sm),
                        )
                        RowGroup(
                            day.r.flatMap { reading -> reading.chapters.map { reading.b to it } }.map { (book, chapter) ->
                                {
                                    val key = ReadingPlanRepository.chapterKey(book, chapter)
                                    val name = "${bookName(book, bookNames)} ${s.numeral(chapter)}"
                                    ListRow(
                                        title = name,
                                        trailing = {
                                            if (kept != null) androidx.compose.material3.Checkbox(
                                                checked = key in state.readFor(planId),
                                                enabled = !action.busy,
                                                onCheckedChange = {
                                                    action.run { ReadingPlanRepository.toggleReading(context, planId, listOf(key), today) }
                                                },
                                                modifier = Modifier.semantics {
                                                    contentDescription = "$name · ${s.readingMarkChapterDone}"
                                                },
                                            )
                                        },
                                        onClick = { onOpenRoute(planReadingRoute(book, chapter, planId, day.d)) },
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

private enum class DayFilter { ALL, UNREAD, READ }

private const val BLOCK = 30
