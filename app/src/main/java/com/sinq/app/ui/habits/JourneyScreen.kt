package com.sinq.app.ui.habits

import com.sinq.app.ui.common.shiftedEthiopianMonth
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.common.ethiopianMonthCells
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.SinqStepperButton
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.devotion.CandleIcon
import com.sinq.app.ui.devotion.ChaliceIcon
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.strings.AmharicStrings
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import com.sinq.app.ui.common.PrayerDisplay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.model.JournalEntry
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import com.sinq.app.data.JournalRepository
import com.sinq.app.data.SettingsRepository
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.HabitsRepository
import com.sinq.app.data.PrayerJourney
import com.sinq.app.model.HabitsState
import com.sinq.app.ui.common.Candle
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.common.HeroCard
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import com.sinq.app.ui.common.rememberCurrentDate
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import kotlinx.coroutines.launch
import java.time.LocalDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.sinq.app.ui.settings.scheduleSummary
import androidx.compose.foundation.lazy.LazyListScope
import com.sinq.app.ui.common.SinqCard

private fun builtInName(id: String, s: Strings): String = when (id) {
    "prayer" -> s.habitPrayer
    "sinksar" -> s.habitSynaxarium
    "church" -> s.habitChurch
    "prostrate" -> s.habitProstrate
    "bible" -> s.habitBible
    else -> id
}

fun habitName(id: String, state: HabitsState, s: Strings): String =
    state.names[id] ?: state.custom.find { it.id == id }?.name ?: builtInName(id, s)

/**
 * The one sentence Home and Journey both lead with: distinct days prayed in
 * the current period. During a fast the period is the fast (named in Amharic —
 * fast names are content, like psalm text); otherwise the Ethiopian month.
 */
fun journeyLine(summary: PrayerJourney.Summary, s: Strings): String {
    val fast = summary.fast
    return if (fast != null && summary.fastDay != null) {
        val name = when (s.languageMode) {
            com.sinq.app.data.Language.ENGLISH -> fast.nameEn
            com.sinq.app.data.Language.AMHARIC -> fast.nameAm
        }
        s.journeyFastLine(name, summary.fastDay, summary.daysPrayed)
    } else {
        s.journeyMonthLine(summary.daysPrayed)
    }
}

/**
 * ጉዞ — where have I walked?
 *
 * Today's candle leads, then the year walked so far with the month as its closer
 * look, then one short list to tick for today. Nothing on this screen is consecutive,
 * so nothing here can "break": a returning user sees the same screen as a
 * faithful one, with today's candle waiting.
 */
@Composable
fun JourneyScreen(
    onOpenJournal: () -> Unit,
    onOpenEntry: (String) -> Unit = {},
    onOpenManageHabits: () -> Unit = {},
    onOpenHour: (String) -> Unit = {},
    onOpenPrayerList: () -> Unit = {},
    onOpenReview: () -> Unit = {},
    onOpenCommunion: () -> Unit = {},
    onInteractingHeatmap: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val state by HabitsRepository.state(context).collectAsState(initial = HabitsState())
    val today by rememberCurrentDate()
    val todayKey = today.toString()
    val hours by androidx.compose.runtime.produceState(emptyList<com.sinq.app.model.Hour>()) {
        value = com.sinq.app.data.HoursRepository.visibleHours(context)
    }
    // Prayer hours group under a collapsible ጸሎት header; other habits are flat.
    // Hours hidden in Manage Hours are already filtered out by visibleHours.
    val hourItems = remember(hours, s) {
        hours.map { hour ->
            val displayName = PrayerDisplay.hourName(
                hourId = hour.id,
                rawName = hour.name,
                transliteration = hour.transliteration,
                mode = com.sinq.app.data.Language.AMHARIC,
                compact = true,
            )
            Triple(HabitsRepository.hourHabitId(hour.id), hour.id, displayName)
        }
    }
    // Only what today asks for. A habit kept on Wednesday and Friday is not a
    // thing missed on a Tuesday, so it is not on Tuesday's list at all.
    val habitItems = remember(state, s, today) {
        HabitsRepository.dueHabitIds(state, today).map { it to habitName(it, state, s) }
    }
    val summary = remember(state, today) { PrayerJourney.summarize(state.records, today) }
    // Per-habit summaries always count the Ethiopian month, even during a fast:
    // the hero speaks the period's language, the private records stay steady.
    val monthStart = remember(today) {
        EthiopianDate.from(today).let { EthiopianDate(it.year, it.month, 1).toGregorian() }
    }
    val currentEcYear = remember(today) { EthiopianDate.from(today).year }
    var displayedEcYear by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(currentEcYear) }
    var selectedEpochDay by rememberSaveable { androidx.compose.runtime.mutableStateOf<Long?>(null) }
    val selectedDay = selectedEpochDay?.let(LocalDate::ofEpochDay)
    val journeyViewMode by SettingsRepository.journeyViewMode(context).collectAsState(initial = com.sinq.app.data.JourneyViewMode.GRID)

    // ጉዞ opens on the whole year; the month is the closer look.
    var yearly by rememberSaveable { mutableStateOf(true) }
    var hoursOpen by rememberSaveable { mutableStateOf(false) }
    val done = state.records[todayKey].orEmpty()
    val earliest = remember(state.records) {
        state.records.filterValues { it.isNotEmpty() }.keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.minOrNull()
    }

    // Not before the third day: a first morning should not open on an empty year.
    val mapped = earliest != null && !earliest.isAfter(today.minusDays(2))
    val firstDay = minOf(earliest ?: today, APP_EPOCH_EC.toGregorian())
    val openDay = { day: LocalDate -> selectedEpochDay = day.toEpochDay() }
    // The year as a list runs to some fifty rows, which would bury today's under it.
    val listed = journeyViewMode == com.sinq.app.data.JourneyViewMode.LIST
    fun LazyListScope.map() {
        if (mapped) item(key = "map") {
            SectionHeader(
                if (yearly) s.yearJourneyHeader else s.monthJourneyHeader,
                Modifier.padding(top = Spacing.lg, bottom = Spacing.sm),
            ) {
                SwitchBar(
                    options = listOf(true to s.yearView, false to s.monthView),
                    selected = yearly, onSelect = { yearly = it }, compact = true,
                )
            }
            if (!yearly) JourneyMonth(state.records, today, firstDay, selectedDay, openDay)
            else if (listed) JourneyListView(
                records = state.records, today = today, ecYear = displayedEcYear, selectedDay = selectedDay,
                earliest = firstDay, onYearChange = { displayedEcYear = it }, onDaySelect = openDay,
            ) else EthiopianYearHeatmap(
                records = state.records, today = today, ecYear = displayedEcYear, selectedDay = selectedDay,
                earliest = firstDay, onInteracting = onInteractingHeatmap,
                onYearChange = { displayedEcYear = it }, onDaySelect = openDay,
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The bar belongs to the host that holds all four tabs, and it carries
        // its own navigation-bar padding; this page only insets for the status bar.
        contentWindowInsets = WindowInsets.statusBars,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(
                start = Spacing.screen,
                end = Spacing.screen,
                top = Spacing.md,
                bottom = Spacing.xxl + com.sinq.app.ui.common.LocalBottomBarPadding.current,
            ),
        ) {
            item(key = "today") {
                com.sinq.app.ui.common.TabHeader(title = s.tabJourney) {
                    OverflowMenu(listOf(MenuAction(s.manageHabits, Icons.Outlined.Checklist, onOpenManageHabits)))
                }
                // The one lead on this screen: today's candle and the period's
                // count of days prayed. Restrained on purpose — the point is a
                // life of prayer, not a score, and the wording stays true
                // however many days were missed.
                HeroCard(Modifier.padding(top = Spacing.xs), glow = summary.prayedToday) {
                    Column(Modifier.weight(1f)) {
                        Text(formatEthiopianShort(today, s), style = MaterialTheme.typography.labelMedium, color = sinqColors.onHeroMuted)
                        Text(
                            when {
                                summary.prayedToday -> s.journeyTodayLit
                                summary.returning -> s.welcomeBack
                                else -> s.journeyTodayUnlit
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = sinqColors.onHero,
                            modifier = Modifier.padding(vertical = Spacing.xxs),
                        )
                        Text(journeyLine(summary, s), style = MaterialTheme.typography.bodyMedium, color = sinqColors.onHeroMuted)
                    }
                    Spacer(Modifier.width(Spacing.lg))
                    Candle(
                        lit = summary.prayedToday,
                        contentDescription = if (summary.prayedToday) s.journeyTodayLit else s.journeyTodayUnlit,
                        bodyColor = sinqColors.onHeroMuted,
                        flameColor = sinqColors.onHeroGold,
                        modifier = Modifier.size(width = 26.dp, height = 44.dp),
                    )
                }
            }
            if (!listed) map()
            item(key = "list") {
                val prayed = hourItems.filter { it.first in done }
                val kept = habitItems.count { it.first in done } + if (prayed.isNotEmpty()) 1 else 0
                val asked = habitItems.size + if (hourItems.isNotEmpty()) 1 else 0
                SectionHeader(s.todayLabel, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm), trailing = {
                    Text(
                        s.countOf(if (kept == 0) "0" else s.numeral(kept), s.numeral(asked)),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                })
                RowGroup(
                    buildList {
                        if (hourItems.isNotEmpty()) add {
                            // Which hours, not just that some hour was prayed.
                            ListRow(
                                s.habitPrayer,
                                Modifier.heightIn(min = 56.dp).semantics { stateDescription = if (hoursOpen) s.expandedLabel else s.collapsedLabel },
                                subtitle = prayed.joinToString(if (s.isAmharic) "፣ " else ", ") { it.third }.ifBlank { null },
                                leadingIcon = if (prayed.isNotEmpty()) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                leadingTint = MaterialTheme.colorScheme.secondary,
                                onClick = { hoursOpen = !hoursOpen },
                            ) {
                                Text(
                                    s.hoursPart(if (prayed.isEmpty()) "0" else s.numeral(prayed.size), s.numeral(hourItems.size)),
                                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Icon(
                                    if (hoursOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(IconSize.medium),
                                )
                            }
                        }
                        if (hoursOpen) hourItems.forEach { (id, hour, name) ->
                            add {
                                TickRow(name, null, id in done, Modifier.padding(start = Spacing.md), onOpen = { onOpenHour(hour) }) {
                                    scope.launch { HabitsRepository.toggle(context, todayKey, id) }
                                }
                            }
                        }
                        habitItems.forEach { (id, name) ->
                            add {
                                TickRow(
                                    name, state.schedules[id]?.let { scheduleSummary(it, s, context) }, id in done,
                                    kept = habitKept(state, id, monthStart, today, s),
                                ) {
                                    scope.launch { HabitsRepository.toggle(context, todayKey, id) }
                                }
                            }
                        }
                    },
                )
                RowGroup(
                    listOf(
                        {
                            NavRow(
                                s.journalTitle, onOpenJournal, Modifier.heightIn(min = 56.dp),
                                leadingIcon = Icons.Outlined.EditNote,
                            )
                        },
                        { NavRow(s.prayerListTitle, onOpenPrayerList, Modifier.heightIn(min = 56.dp), leadingIcon = Icons.Outlined.VolunteerActivism) },
                        { NavRow(s.reviewTitle, onOpenReview, Modifier.heightIn(min = 56.dp), leadingIcon = CandleIcon) },
                        { NavRow(s.communionTitle, onOpenCommunion, Modifier.heightIn(min = 56.dp), leadingIcon = ChaliceIcon) },
                    ),
                    Modifier.padding(top = Spacing.md),
                )
            }

            if (listed) map()
        }
    }
    if (selectedDay != null) DaySheet(
        selectedDay, state, hourItems, today,
        earliest = firstDay,
        onDay = { selectedEpochDay = it.toEpochDay() },
        onDismiss = { selectedEpochDay = null },
        onOpenEntry = { selectedEpochDay = null; onOpenEntry(it) },
        onOpenHour = { selectedEpochDay = null; onOpenHour(it) },
    )
}

/** One thing kept or not yet kept today. The whole row ticks; an hour also has an arrow that opens it. */
@Composable
private fun TickRow(
    name: String,
    detail: String?,
    done: Boolean,
    modifier: Modifier = Modifier,
    /** At the end of the row: the days kept of the days asked for. */
    kept: String? = null,
    onOpen: (() -> Unit)? = null,
    onToggle: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .toggleable(value = done, role = Role.Checkbox, onValueChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle()
                }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, contentDescription = null,
                tint = gold, modifier = Modifier.size(IconSize.medium),
            )
            Spacer(Modifier.width(Spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (kept != null) Text(
                kept, Modifier.padding(start = Spacing.sm),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onOpen != null) IconButton(onClick = onOpen) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = s.openHour(name), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One month, large enough to touch a day of it. */
@Composable
private fun JourneyMonth(
    records: Map<String, Set<String>>,
    today: LocalDate,
    earliest: LocalDate,
    selectedDay: LocalDate?,
    onDay: (LocalDate) -> Unit,
) = SinqCard(contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.lg)) {
    val s = LocalStrings.current
    var back by rememberSaveable { mutableIntStateOf(0) }
    val now = EthiopianDate.from(today)
    val first = EthiopianDate.from(earliest)
    val (year, month) = shiftedEthiopianMonth(now.year, now.month, -back)
    val gold = MaterialTheme.colorScheme.secondary
    val cells = remember(year, month) { ethiopianMonthCells(year, month) }
    JourneyMapHeader(
        // The Church's own months, in either language, as on the year.
        label = "${AmharicStrings.ethMonths[month - 1]} ${s.numeral(year)}",
        daysPrayed = remember(records, year, month, today) {
            val start = EthiopianDate(year, month, 1).toGregorian()
            daysPrayedBetween(records, start, start.plusDays(cells.count { it != null } - 1L), today)
        },
        previousDescription = s.previousMonth, nextDescription = s.nextMonth,
        previousEnabled = year * 13 + month > first.year * 13 + first.month, nextEnabled = back > 0,
        onPrevious = { back++ }, onNext = { back-- },
        earliest = earliest, today = today, selectedDay = selectedDay,
        onPickDay = { day ->
            back = EthiopianDate.from(day).let { (now.year * 13 + now.month) - (it.year * 13 + it.month) }
            onDay(day)
        },
    )
    Row(Modifier.fillMaxWidth().padding(top = Spacing.xs).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        s.dayLabels.forEach {
            Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
    Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                week.forEach { day ->
                    if (day == null) { Spacer(Modifier.weight(1f)); return@forEach }
                    val date = EthiopianDate(year, month, day).toGregorian()
                    val count = HabitsRepository.dayCount(records, date)
                    val ahead = date.isAfter(today) || date.isBefore(earliest)
                    val strength = when (HabitsRepository.level(count)) { 0 -> 0f; 1 -> 0.28f; 2 -> 0.5f; 3 -> 0.75f; else -> 1f }
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (strength > 0f) gold.copy(alpha = strength) else MaterialTheme.colorScheme.onSurface.copy(alpha = if (ahead) 0.03f else 0.07f))
                            .then(if (date == today) Modifier.border(2.dp, sinqColors.todayRing, MaterialTheme.shapes.small) else Modifier)
                            .clickable(enabled = !ahead) { onDay(date) }
                            .semantics { contentDescription = "${formatEthiopian(date, s)}፣ ${if (count == 0) s.noRecordOnDay else s.numeral(count)}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            s.numeral(day), modifier = Modifier.clearAndSetSemantics {},
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                strength >= 0.7f -> MaterialTheme.colorScheme.onSecondary
                                ahead -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
}

/** One day looked back on: its hours and habits, its fast, and what was written. */
@Composable
private fun DaySheet(
    date: LocalDate,
    state: HabitsState,
    hourItems: List<Triple<String, String, String>>,
    today: LocalDate,
    earliest: LocalDate,
    onDay: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenHour: (String) -> Unit,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val done = state.records[date.toString()].orEmpty()
    val hours = hourItems.filter { it.first in done }
    val habits = done.filterNot { it.startsWith("hour_") }
    val fast = remember(date, s) { PrayerDisplay.fastName(date, s.languageMode) }
    val entries by produceState(emptyList<JournalEntry>(), date) { JournalRepository.onDate(context, date).collect { value = it } }
    SinqSheet(formatEthiopian(date, s), onDismiss = onDismiss) {
        if (fast != null) Text(
            fast, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(bottom = Spacing.md),
        )
        if (hours.isEmpty() && habits.isEmpty()) Text(
            s.noRecordOnDay, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        ) else RowGroup(
            hours.map { (_, hour, name) ->
                @Composable { NavRow(name, { onOpenHour(hour) }, Modifier.heightIn(min = 52.dp), leadingIcon = Icons.Filled.CheckCircle) }
            } + habits.map { id ->
                @Composable { ListRow(habitName(id, state, s), Modifier.heightIn(min = 52.dp), leadingIcon = Icons.Filled.CheckCircle) }
            },
        )
        if (entries.isNotEmpty()) {
            SectionHeader(s.notesOnDay, Modifier.padding(top = Spacing.lg, bottom = Spacing.sm))
            RowGroup(
                entries.map { entry ->
                    {
                        // With a lock on, or for a confession, the day says only that something was written.
                        NavRow(
                            if (entry.isDraft) s.journalKindConfession else s.journalTitle, { onOpenEntry(entry.id) }, Modifier.heightIn(min = 52.dp),
                            leadingIcon = if (entry.isDraft) Icons.Outlined.Lock else Icons.Outlined.EditNote,
                        )
                    }
                },
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.md), horizontalArrangement = Arrangement.SpaceBetween) {
            SinqStepperButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, s.previousDay, { onDay(date.minusDays(1)) }, enabled = date.isAfter(earliest))
            SinqStepperButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, s.nextDay, { onDay(date.plusDays(1)) }, enabled = date.isBefore(today))
        }
    }
}

/**
 * What a habit's row says on its right: days kept of this month's days so far —
 * or, for a habit kept on a cadence, of the days it was actually asked for. Four
 * Sundays out of four is a kept rule; four days out of thirty is not the same fact.
 */
private fun habitKept(state: HabitsState, habitId: String, monthStart: LocalDate, today: LocalDate, s: Strings): String {
    val schedule = state.schedules[habitId]
    val asked = if (schedule == null) daysBetweenInclusive(monthStart, today)
    else generateSequence(monthStart) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.count { schedule.isDueOn(it) }
    return s.keptOf(HabitsRepository.habitDaysBetween(state.records, habitId, monthStart, today), asked)
}

private fun daysBetweenInclusive(start: LocalDate, end: LocalDate): Int =
    (end.toEpochDay() - start.toEpochDay()).toInt() + 1

