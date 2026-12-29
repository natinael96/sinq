package com.sinq.app.ui.habits

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sinq.app.data.FastingCalendar
import com.sinq.app.data.HabitsRepository
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import java.time.LocalDate
import androidx.compose.foundation.layout.PaddingValues
import com.sinq.app.ui.common.SinqCard

/**
 * Accessible non-visual alternative to the EthiopianYearHeatmap.
 *
 * Displays weeks as scrollable, screen-reader friendly rows with identical
 * underlying data (prayer levels, fasting indicators, today markers, and journal markers).
 */
@Composable
fun JourneyListView(
    records: Map<String, Set<String>>,
    today: LocalDate,
    ecYear: Int,
    selectedDay: LocalDate?,
    earliest: LocalDate,
    modifier: Modifier = Modifier,
    onYearChange: (Int) -> Unit,
    onDaySelect: (LocalDate) -> Unit,
) {
    val s = LocalStrings.current
    val start = remember(ecYear) { EthiopianDate(ecYear, 1, 1).toGregorian() }
    val end = remember(ecYear) { EthiopianDate(ecYear + 1, 1, 1).toGregorian().minusDays(1) }
    val selectableRange = remember(ecYear, today, earliest) { journeyYearSelectableRange(ecYear, today, earliest) }

    // Week rows covering [start..end]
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

    val fasts = remember(ecYear) {
        (ecYear - 1..ecYear + 1).flatMap {
            runCatching { FastingCalendar.fastsOf(it) }.getOrDefault(emptyList())
        }
    }
    fun inFast(date: LocalDate): Boolean = fasts.any { it.contains(date) } || FastingCalendar.isWeeklyFastDay(date)

    val sinq = com.sinq.app.ui.theme.sinqColors
    val goldFillet = sinq.goldFillet
    val fastingBorder = sinq.fastingBorder
    val fastingDot = sinq.fastingDot

    SinqCard(modifier, contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.md)) {
            JourneyMapHeader(
                label = ethiopianYearLabel(ecYear),
                daysPrayed = remember(records, start, end, today) { daysPrayedBetween(records, start, end, today) },
                previousDescription = s.previousYear,
                nextDescription = s.nextYear,
                previousEnabled = ecYear > EthiopianDate.from(earliest).year,
                nextEnabled = ecYear < EthiopianDate.from(today).year,
                onPrevious = { onYearChange(ecYear - 1) },
                onNext = { onYearChange(ecYear + 1) },
                earliest = earliest, today = today, selectedDay = selectedDay,
                onPickDay = { onYearChange(EthiopianDate.from(it).year); onDaySelect(it) },
            )
            Spacer(Modifier.height(Spacing.xs))

            // Scrollable list of weeks
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                weeks.forEachIndexed { weekIdx, week ->
                    val weekDaysInRange = week.filter { !it.isBefore(start) && !it.isAfter(end) }
                    if (weekDaysInRange.isNotEmpty()) {
                        val firstDate = weekDaysInRange.first()
                        val lastDate = weekDaysInRange.last()
                        val weekPrays = weekDaysInRange.count { HabitsRepository.dayCount(records, it) > 0 }
                        val weekFasts = weekDaysInRange.count { inFast(it) }
                        val hasToday = weekDaysInRange.any { it == today }

                        var expanded by remember { mutableStateOf(hasToday) }

                        val weekDesc = buildString {
                            append(formatEthiopian(firstDate, s))
                            append(" - ")
                            append(formatEthiopian(lastDate, s))
                            append("፣ ")
                            append(s.weekSummary(weekPrays, weekFasts))
                            if (hasToday) append(" (${s.weekHasToday})")
                        }

                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (hasToday) goldFillet.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    contentDescription = weekDesc
                                    role = Role.Button
                                }
                                .clickable { expanded = !expanded },
                        ) {
                            Column(Modifier.padding(Spacing.sm)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "${formatEthiopian(firstDate, s)} – ${formatEthiopian(lastDate, s)}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = s.weekSummary(weekPrays, weekFasts),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        tint = goldFillet,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }

                                AnimatedVisibility(visible = expanded) {
                                    Column(
                                        modifier = Modifier.padding(top = Spacing.xs),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        weekDaysInRange.forEach { date ->
                                            val inRange = selectableRange?.contains(date) == true
                                            val count = HabitsRepository.dayCount(records, date)
                                            val level = HabitsRepository.level(count)
                                            val isFast = inFast(date)
                                            val isToday = date == today
                                            val isSelected = date == selectedDay

                                            val dayDesc = buildString {
                                                append(formatEthiopian(date, s))
                                                append("፡ ")
                                                if (count > 0) {
                                                    append(s.hoursPrayedOnDay(count))
                                                } else {
                                                    append(s.noPrayerRecorded)
                                                }
                                                if (isFast) append("፣ ${s.fastingDayLower}")
                                                if (isToday) append("፣ ${s.todayLabel}")
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(MaterialTheme.shapes.extraSmall)
                                                    .background(
                                                        if (isSelected) goldFillet.copy(alpha = 0.25f)
                                                        else if (isToday) goldFillet.copy(alpha = 0.1f)
                                                        else Color.Transparent
                                                    )
                                                    .semantics {
                                                        contentDescription = dayDesc
                                                        role = Role.Button
                                                    }
                                                    .clickable(enabled = inRange) { onDaySelect(date) }
                                                    .padding(horizontal = Spacing.xs, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                                                ) {
                                                    // Status dot/indicator
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (count > 0) MaterialTheme.colorScheme.secondary
                                                                else MaterialTheme.colorScheme.outlineVariant
                                                            )
                                                            .then(
                                                                if (isFast) Modifier.border(1.dp, fastingBorder, CircleShape)
                                                                else Modifier
                                                            )
                                                    )
                                                    Text(
                                                        text = formatEthiopian(date, s),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    )
                                                }

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                                                ) {
                                                    if (isFast) {
                                                        Text(
                                                            text = s.fastingDayLabel,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = fastingDot,
                                                            fontWeight = FontWeight.SemiBold,
                                                        )
                                                    }
                                                    if (count > 0) {
                                                        Text(
                                                            text = s.hoursShort(count),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = goldFillet,
                                                            fontWeight = FontWeight.Bold,
                                                        )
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
    }
}
