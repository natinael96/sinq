package com.sinq.app.ui.habits

import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.data.FastingCalendar
import com.sinq.app.data.HabitsRepository
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.common.EthiopianDatePickerDialog
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import java.time.LocalDate
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.snapshotFlow
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqStepperButton
import com.sinq.app.ui.common.groupedCardColor
import com.sinq.app.ui.common.numeral
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

// A 17dp cell with 1.5dp around it on every side, so a week column is 20dp wide.
private val CELL = 17.dp
private val GAP = 1.5.dp

/** Nothing can be logged before Hamle 1, 2018 EC — the app's first day. */
internal val APP_EPOCH_EC = EthiopianDate(2018, 11, 1)

/** Days in [ecYear] for which this installation can possibly hold records. */
internal fun journeyYearSelectableRange(
    ecYear: Int,
    today: LocalDate,
    earliest: LocalDate = APP_EPOCH_EC.toGregorian(),
): ClosedRange<LocalDate>? {
    val yearStart = EthiopianDate(ecYear, 1, 1).toGregorian()
    val yearEnd = EthiopianDate(ecYear + 1, 1, 1).toGregorian().minusDays(1)
    val first = maxOf(yearStart, earliest)
    val last = minOf(yearEnd, today)
    return if (first <= last) first..last else null
}

/** "፳፻፲፱ ዓ.ም" — an Ethiopian year as the map's own heading. */
@Composable
internal fun ethiopianYearLabel(ecYear: Int): String {
    val s = LocalStrings.current
    return "${s.numeral(ecYear)} ${s.eraSuffix}"
}

/** Days from [first] to [last], and none after [today], on which something was prayed or kept. */
internal fun daysPrayedBetween(records: Map<String, Set<String>>, first: LocalDate, last: LocalDate, today: LocalDate): Int =
    generateSequence(first) { it.plusDays(1) }
        .takeWhile { !it.isAfter(last) && !it.isAfter(today) }
        .count { HabitsRepository.dayCount(records, it) > 0 }

/**
 * The head of the map's card, the same over the year, the month and the list:
 * the period and its days prayed, then choosing a day outright, then one step
 * back or forward.
 */
@Composable
internal fun JourneyMapHeader(
    label: String,
    daysPrayed: Int,
    previousDescription: String,
    nextDescription: String,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    earliest: LocalDate,
    today: LocalDate,
    selectedDay: LocalDate?,
    onPickDay: (LocalDate) -> Unit,
) {
    val s = LocalStrings.current
    var pickingDate by remember { mutableStateOf(false) }
    if (pickingDate) {
        EthiopianDatePickerDialog(
            initial = selectedDay ?: today,
            onDismiss = { pickingDate = false },
            onSelect = { date ->
                onPickDay(date.coerceIn(earliest, today))
                pickingDate = false
            },
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(s.daysPrayed(daysPrayed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // The buttons' own margins would push the last chevron in from the card's edge.
        Row(Modifier.offset(x = Spacing.md)) {
            SinqStepperButton(Icons.Outlined.CalendarMonth, s.dateLabel, { pickingDate = true })
            SinqStepperButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, previousDescription, onPrevious, enabled = previousEnabled)
            SinqStepperButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, nextDescription, onNext, enabled = nextEnabled)
        }
    }
}

/**
 * One Ethiopian year on a card: a column to a week, a stronger gold for a day of
 * more prayer, a dot for a fast, a ring for today, and a line stepped along the
 * day each month begins. A tap on a day opens it.
 */
@Composable
fun EthiopianYearHeatmap(
    records: Map<String, Set<String>>,
    today: LocalDate,
    ecYear: Int,
    selectedDay: LocalDate?,
    earliest: LocalDate,
    modifier: Modifier = Modifier,
    onInteracting: (Boolean) -> Unit = {},
    onYearChange: (Int) -> Unit = {},
    onDaySelect: (LocalDate) -> Unit = {},
) {
    val s = LocalStrings.current
    val currentEc = remember(today) { EthiopianDate.from(today).year }

    // The whole Ethiopian year, መስከረም 1 → ጳጉሜን end.
    val start = remember(ecYear) { EthiopianDate(ecYear, 1, 1).toGregorian() }
    val end = remember(ecYear) { EthiopianDate(ecYear + 1, 1, 1).toGregorian().minusDays(1) }
    val selectableRange = remember(ecYear, today, earliest) { journeyYearSelectableRange(ecYear, today, earliest) }

    // Week columns, Monday-aligned, covering [start..end].
    val weeks = remember(start, end) {
        val firstCol = start.minusDays((start.dayOfWeek.value - 1).toLong())
        val list = mutableListOf<List<LocalDate>>()
        var col = firstCol
        while (!col.isAfter(end)) {
            list.add((0..6).map { col.plusDays(it.toLong()) })
            col = col.plusWeeks(1)
        }
        list
    }

    // Fasts touching the displayed year (seasonal fasts + weekly Wednesday/Friday)
    val fasts = remember(ecYear) {
        (ecYear - 1..ecYear + 1).flatMap {
            runCatching { FastingCalendar.fastsOf(it) }.getOrDefault(emptyList())
        }
    }
    fun inFast(date: LocalDate): Boolean = fasts.any { it.contains(date) } || FastingCalendar.isWeeklyFastDay(date)

    val prayedDays = remember(records, start, end, today) { daysPrayedBetween(records, start, end, today) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f
    val sinq = com.sinq.app.ui.theme.sinqColors
    val goldFillet = sinq.goldFillet
    val fastingDot = sinq.fastingDot
    val card = groupedCardColor()

    val empty = MaterialTheme.colorScheme.surfaceVariant
    val gold = MaterialTheme.colorScheme.secondary
    val todayBorderColor = sinq.todayRing

    fun cellColor(date: LocalDate, level: Int): Color {
        if (date.isBefore(start) || date.isAfter(end)) return Color.Transparent
        if (date.isAfter(today)) return empty.copy(alpha = 0.45f)
        return when (level) {
            0 -> empty
            1 -> if (isDark) gold.copy(alpha = 0.28f) else gold.copy(alpha = 0.30f)
            2 -> if (isDark) gold.copy(alpha = 0.55f) else gold.copy(alpha = 0.58f)
            3 -> if (isDark) gold.copy(alpha = 0.80f) else gold.copy(alpha = 0.82f)
            else -> gold
        }
    }

    // Month label spans: consecutive columns grouped by the EC month
    val monthSpans = remember(weeks, start, end) {
        val spans = mutableListOf<Pair<Int, Int>>() // (ecMonth, columns)
        var lastMonth = -1
        weeks.forEach { week ->
            // A month is named over the column its first day falls in.
            val anchor = week.lastOrNull { !it.isBefore(start) && !it.isAfter(end) }
            val m = anchor?.let { EthiopianDate.from(it).month } ?: lastMonth
            if (m == lastMonth && spans.isNotEmpty()) {
                val (mm, c) = spans.removeAt(spans.size - 1)
                spans.add(mm to c + 1)
            } else {
                spans.add(m to 1)
            }
            lastMonth = m
        }
        spans
    }

    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceAtLeast(1f)
    val cell = CELL * fontScale
    val gap = GAP * fontScale
    // The one width a week has: the month labels, the grid and the jump to today
    // all measure by it, or the labels drift off their months across the year.
    // Each part is rounded to whole pixels as it is laid out, so they are rounded here
    // before they are added; over fifty weeks the difference is several columns.
    val columnWidth = with(density) { (cell.roundToPx() + gap.roundToPx() * 2).toDp() }
    val rowHeight = columnWidth
    val monthHeaderHeight = 18.dp * fontScale

    LaunchedEffect(weeks.size, ecYear) {
        if (ecYear == currentEc && weeks.isNotEmpty()) {
            val todayIndex = weeks.indexOfFirst { week -> week.any { it == today } }
                .takeIf { it >= 0 } ?: weeks.lastIndex
            val colPx = density.run { columnWidth.toPx() }
            // Today and the week after it at the far end, and before them as many
            // whole weeks as there is room for.
            val shown = (snapshotFlow { scroll.viewportSize }.first { it > 0 } / colPx).toInt()
            scroll.scrollTo(((todayIndex + 2 - shown) * colPx).roundToInt().coerceIn(0, scroll.maxValue))
        } else {
            scroll.scrollTo(0)
        }
    }

    SinqCard(modifier, contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.md)) {
            JourneyMapHeader(
                label = ethiopianYearLabel(ecYear),
                daysPrayed = prayedDays,
                previousDescription = s.previousYear,
                nextDescription = s.nextYear,
                previousEnabled = ecYear > EthiopianDate.from(earliest).year,
                nextEnabled = ecYear < currentEc,
                onPrevious = { onYearChange(ecYear - 1) },
                onNext = { onYearChange(ecYear + 1) },
                earliest = earliest, today = today, selectedDay = selectedDay,
                onPickDay = { onYearChange(EthiopianDate.from(it).year); onDaySelect(it) },
            )
            Spacer(Modifier.height(Spacing.sm))

            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

            val stopParentScroll = remember {
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset = Offset(available.x, 0f)

                    override suspend fun onPostFling(
                        consumed: Velocity,
                        available: Velocity,
                    ): Velocity = Velocity(available.x, 0f)
                }
            }

            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(onInteracting) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onInteracting(true)
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                            onInteracting(false)
                        }
                    }
                    .nestedScroll(stopParentScroll),
            ) {
                        // Weekday labels (fixed), aligned under month header row
                        Column(Modifier.padding(top = monthHeaderHeight)) {
                            s.dayLabels.forEach { d ->
                                Box(
                                    modifier = Modifier
                                        .height(rowHeight)
                                        .width(columnWidth),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = d,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        // Horizontally Scrollable Month Spans & Week Grid
                        Column(Modifier.horizontalScroll(scroll)) {
                            // Month labels row
                            Row(Modifier.height(monthHeaderHeight), verticalAlignment = Alignment.CenterVertically) {
                                monthSpans.forEach { (m, cols) ->
                                    Text(
                                        // The months keep their own letters in either language.
                                        text = if (m in 1..13) com.sinq.app.ui.strings.AmharicStrings.ethMonths[m - 1] else "",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = goldFillet,
                                        maxLines = 1,
                                        overflow = TextOverflow.Visible,
                                        softWrap = false,
                                        // ጳጉሜን is one or two columns wide and its name is
                                        // longer; it may run on past its own weeks.
                                        modifier = Modifier
                                            .width(columnWidth * cols)
                                            .padding(start = gap)
                                            .wrapContentWidth(Alignment.Start, unbounded = true),
                                    )
                                }
                            }

                            // Day Grid
                            Row(Modifier.padding(end = columnWidth)) {
                                weeks.forEach { week ->
                                    Column {
                                        week.forEach { date ->
                                            val inRange = selectableRange?.contains(date) == true
                                            val isFast = inFast(date)
                                            val level = if (date.isAfter(today)) -1
                                            else HabitsRepository.level(HabitsRepository.dayCount(records, date))
                                            val bg = cellColor(date, level.coerceAtLeast(0))
                                            val isSelected = inRange && date == selectedDay
                                            val isToday = date == today

                                            val shape = RoundedCornerShape(3.5.dp)
                                            val a11yDesc = run {
                                                val ethDate = formatEthiopian(date, s)
                                                val prayStatus = when {
                                                    level <= 0 -> s.dayNoPrayers
                                                    level == 1 -> s.dayOnePrayer
                                                    else -> s.dayPrayers(level)
                                                }
                                                val fastStatus = if (isFast) (s.fastingDayLower) else ""
                                                listOf(ethDate, prayStatus, fastStatus).filter { it.isNotBlank() }.joinToString("፣ ")
                                            }

                                            Box(
                                                modifier = Modifier
                                                    // The line between two months, stepped along
                                                    // the very day the new one begins.
                                                    .drawBehind {
                                                        if (date.isBefore(start) || date.isAfter(end)) return@drawBehind
                                                        val month = EthiopianDate.from(date).month
                                                        fun begins(other: LocalDate) =
                                                            !other.isBefore(start) && EthiopianDate.from(other).month != month
                                                        val line = goldFillet.copy(alpha = 0.55f)
                                                        if (begins(date.minusWeeks(1))) {
                                                            drawLine(line, Offset.Zero, Offset(0f, size.height), 1.dp.toPx())
                                                        }
                                                        if (date.dayOfWeek.value > 1 && begins(date.minusDays(1))) {
                                                            drawLine(line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
                                                        }
                                                    }
                                                    .padding(gap)
                                                    .size(cell)
                                                    .clip(shape)
                                                    .background(bg)
                                                    .semantics { contentDescription = a11yDesc }
                                                    .then(
                                                        if (inRange) Modifier.clickable(
                                                            role = Role.Button,
                                                            onClick = {
                                                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                                onDaySelect(date)
                                                            },
                                                        ) else Modifier
                                                    )
                                                    .then(
                                                        if (isSelected) Modifier.border(1.8.dp, MaterialTheme.colorScheme.secondary, shape)
                                                        else if (isToday) Modifier.border(1.8.dp, todayBorderColor, shape)
                                                        else Modifier
                                                    )
                                                    .drawBehind {
                                                        if (isFast && !date.isBefore(start) && !date.isAfter(end)) {
                                                            // Light on the strong gold, dark on the rest.
                                                            drawCircle(if (level >= 3) card else fastingDot, radius = 1.7.dp.toPx())
                                                        }
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                        }
            }

            Spacer(Modifier.height(Spacing.sm))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    LegendText(s.heatLess)
                    listOf(0, 1, 2, 4).forEach { level ->
                        Box(Modifier.size(13.dp).clip(RoundedCornerShape(3.dp)).background(cellColor(start, level)))
                    }
                    LegendText(s.heatThreePlus)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(fastingDot))
                    LegendText(s.fastLegendLabel)
                    Spacer(Modifier.width(Spacing.xs))
                    Box(Modifier.size(12.dp).border(2.dp, todayBorderColor, RoundedCornerShape(3.dp)))
                    LegendText(s.todayLabel)
                }
            }
    }
}

@Composable
private fun LegendText(text: String) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
