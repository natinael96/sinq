package com.sinq.app.ui.settings

import com.sinq.app.search.AmharicSearch
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.NumberCell
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.data.HolidayCalendar
import com.sinq.app.model.HabitSchedule
import com.sinq.app.ui.common.EthiopianDatePickerDialog
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.PeriodStepper
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SinqStepperButton
import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.common.ordinaryTime
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The cadence in one line. A monthly day names the saint kept on it — "በየወሩ በ12
 * ቀን · ቅዱስ ሚካኤል ሊቀ መላእክት" says far more than the number alone.
 */
fun scheduleSummary(
    schedule: HabitSchedule,
    s: Strings,
    context: android.content.Context? = null,
): String = when (schedule.kind) {
    HabitSchedule.Kind.WEEKLY -> when {
        schedule.days.size == 7 -> s.daysSummaryDaily
        schedule.days.isEmpty() -> s.noDaySelected
        else -> schedule.days.sorted().joinToString("፣ ") { s.weekdayNames[it - 1] }
    }
    HabitSchedule.Kind.EVERY_OTHER_DAY -> s.scheduleEveryOtherDay
    HabitSchedule.Kind.MONTHLY -> {
        val saint = context?.let { HolidayCalendar.monthlyOn(it, schedule.monthDay)?.primary }
        listOfNotNull(s.monthlyOnDay(schedule.monthDay), saint).joinToString(" · ")
    }
    HabitSchedule.Kind.YEARLY -> s.yearlyOn(
        s.ethMonths.getOrElse(schedule.monthNum - 1) { "" },
        schedule.monthDay,
    )
    HabitSchedule.Kind.ONCE -> runCatching { LocalDate.parse(schedule.anchor) }.getOrNull()
        ?.let { com.sinq.app.ui.common.formatEthiopian(it, s) } ?: s.noDaySelected
    HabitSchedule.Kind.FEAST -> HolidayCalendar.annualByKey(schedule.feastKey)
        ?.let { if (s.isAmharic) it.nameAm else it.nameEn }
        ?: s.chooseFeast
}

/** The next moment a reminder on [schedule] at [minute] rings after [now], or null if it never will. */
internal fun nextRing(schedule: HabitSchedule, minute: Int, now: LocalDateTime): LocalDateTime? {
    val time = LocalTime.of(minute / 60 % 24, minute % 60)
    val from = if (time > now.toLocalTime()) now.toLocalDate() else now.toLocalDate().plusDays(1)
    return schedule.nextDueOnOrAfter(from)?.atTime(time)
}

/** "ነገ ጧት ፲፪:፴ (6:30 AM)" — both ways of telling the time, since they stand six hours apart. */
internal fun ringText(at: LocalDateTime, today: LocalDate, s: Strings, both: Boolean = true): String {
    val day = when (at.toLocalDate().toEpochDay() - today.toEpochDay()) {
        0L -> s.todayLabel
        1L -> s.tomorrowLabel
        in 2L..6L -> s.weekdayNames[at.dayOfWeek.value - 1]
        else -> formatEthiopianShort(at.toLocalDate(), s)
    }
    val minute = at.hour * 60 + at.minute
    val time = clockTime(minute, s.isAmharic)
    return if (both && s.isAmharic) "$day $time (${ordinaryTime(minute)})" else "$day $time"
}

/**
 * The hour 1..12 of a half day, put on the ordinary clock. In Amharic the
 * halves are day and night, counted from six; in English they are AM and PM.
 */
internal fun minuteOfDay(secondHalf: Boolean, hour: Int, minute: Int, amharic: Boolean): Int {
    val base = hour % 12 + (if (secondHalf) 12 else 0) + (if (amharic) 6 else 0)
    return base % 24 * 60 + minute
}

/** The same hour taken apart again: which half of the day, and 1..12. */
internal fun halfAndHour(minuteOfDay: Int, amharic: Boolean): Pair<Boolean, Int> {
    val hour = (minuteOfDay / 60 - (if (amharic) 6 else 0) + 24) % 24
    return (hour >= 12) to ((hour + 11) % 12 + 1)
}

/** What was chosen in [WhenSheet]; what was not asked for comes back as it was given. */
class Ring(val label: String, val schedule: HabitSchedule, val minute: Int)

/**
 * መቼ — the one picker for a time, for days, or for both. Leave out what is not
 * asked for. The line above the button says when it will next ring, by both
 * clocks.
 */
@Composable
fun WhenSheet(
    title: String,
    schedule: HabitSchedule? = null,
    minute: Int? = null,
    /** What the reminder is called, where it has a name of its own. */
    label: String? = null,
    labelHint: String = "",
    /** Days of the week and nothing else, for what is kept or rung by the week. */
    weekOnly: Boolean = false,
    /** A habit recurs; a reminder may also be for one day only. */
    allowOnce: Boolean = true,
    labelRequired: Boolean = false,
    onDismiss: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
    onSave: (Ring) -> Unit,
) {
    val s = LocalStrings.current
    var name by rememberSaveable { mutableStateOf(label.orEmpty()) }
    var days by rememberSaveable(stateSaver = ScheduleSaver) { mutableStateOf(schedule ?: HabitSchedule()) }
    var at by rememberSaveable { mutableIntStateOf(minute ?: 0) }
    SinqSheet(title, onDismiss = onDismiss) {
        if (label != null) SoftField(
            name, { name = it }, labelHint, Modifier.fillMaxWidth().padding(bottom = Spacing.lg), leadingIcon = null,
        )
        if (minute != null) TimeDial(at, s) { at = it }
        if (schedule != null) {
            if (minute != null) Spacer(Modifier.height(Spacing.lg))
            if (weekOnly) WeekDays(days.days, s) { days = days.copy(kind = HabitSchedule.Kind.WEEKLY, days = it) }
            else ScheduleFields(days, s, allowOnce) { days = it }
        }
        RingLine(days.takeIf { schedule != null }, at.takeIf { minute != null }, s)
        // A weekly with no day, or a feast with none chosen, would be saved and
        // then silently never ring.
        SinqPrimaryButton(
            onClick = { onSave(Ring(name.trim(), days, at)) },
            enabled = (schedule == null || days.canRing(minute?.let { at })) && !(labelRequired && name.isBlank()),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(s.save) }
        extra?.invoke()
    }
}

internal val ScheduleSaver = androidx.compose.runtime.saveable.Saver<HabitSchedule, String>(
    save = { kotlinx.serialization.json.Json.encodeToString(HabitSchedule.serializer(), it) },
    restore = { kotlinx.serialization.json.Json.decodeFromString(HabitSchedule.serializer(), it) },
)

/** Whether it has a day still to come; without a time, today counts. */
internal fun HabitSchedule.canRing(minute: Int?): Boolean = nextRing(this, minute ?: LAST_MINUTE, LocalDateTime.now()) != null

private const val LAST_MINUTE = 23 * 60 + 59

@Composable
internal fun RingLine(schedule: HabitSchedule?, minute: Int?, s: Strings) {
    val now = LocalDateTime.now()
    val next = schedule?.let { nextRing(it, minute ?: LAST_MINUTE, now) }
    val text = when {
        schedule == null -> minute?.let { if (s.isAmharic) ordinaryTime(it) else clockTime(it, true) } ?: return
        next == null -> s.neverRings
        minute == null -> s.ringsNext(formatEthiopian(next.toLocalDate(), s))
        else -> s.ringsNext(ringText(next, now.toLocalDate(), s))
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.md),
    )
}

/**
 * Which days: six rhythms, because that is the range people actually keep
 * things on. The feasts exist for ስዕለት in particular: a vow is usually promised
 * on a saint's day, and the monthly day already carries that saint's name from
 * the bundled ስንክሳር, so choosing "ቀን ፲፱" and choosing "ቅዱስ ገብርኤል" are the
 * same act.
 */
@Composable
internal fun ScheduleFields(value: HabitSchedule, s: Strings, allowOnce: Boolean = true, onChange: (HabitSchedule) -> Unit) {
    val today = LocalDate.now()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        listOfNotNull(
            HabitSchedule.Kind.WEEKLY to s.scheduleWeekly,
            HabitSchedule.Kind.MONTHLY to s.scheduleMonthly,
            HabitSchedule.Kind.FEAST to s.scheduleFeast,
            (HabitSchedule.Kind.ONCE to s.scheduleOnce).takeIf { allowOnce },
            HabitSchedule.Kind.EVERY_OTHER_DAY to s.scheduleEveryOtherDay,
            HabitSchedule.Kind.YEARLY to s.scheduleYearly,
        ).forEach { (kind, label) ->
            SelectPill(label, value.kind == kind, {
                val dated = kind == HabitSchedule.Kind.ONCE || kind == HabitSchedule.Kind.EVERY_OTHER_DAY
                // Every other day counts from the day it was chosen; once begins there.
                onChange(value.copy(kind = kind, anchor = if (dated && value.kind != kind) today.toString() else value.anchor))
            })
        }
    }
    Spacer(Modifier.height(Spacing.md))
    when (value.kind) {
        HabitSchedule.Kind.WEEKLY -> WeekDays(value.days, s) { onChange(value.copy(days = it)) }
        // Nothing to configure: the rhythm starts today.
        HabitSchedule.Kind.EVERY_OTHER_DAY -> Unit
        HabitSchedule.Kind.MONTHLY -> {
            PickGrid(30, value.monthDay, s) { onChange(value.copy(monthDay = it)) }
            // The saint whose day this is, so the number stops being an arbitrary one.
            HolidayCalendar.monthlyOn(LocalContext.current, value.monthDay)?.let {
                Text(
                    s.monthlyFeastOf(it.summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
            }
        }
        HabitSchedule.Kind.YEARLY -> {
            // ጳጉሜ is five or six days long, so a date chosen there cannot run to 30.
            fun month(to: Int) = onChange(value.copy(monthNum = to, monthDay = value.monthDay.coerceAtMost(if (to == 13) 6 else 30)))
            PeriodStepper(
                label = s.ethMonths[value.monthNum.coerceIn(1, 13) - 1],
                previousDescription = s.previousMonth, nextDescription = s.nextMonth,
                onPrevious = { month((value.monthNum + 11) % 13 + 1) },
                onNext = { month(value.monthNum % 13 + 1) },
            )
            PickGrid(if (value.monthNum == 13) 6 else 30, value.monthDay, s) { onChange(value.copy(monthDay = it)) }
        }
        HabitSchedule.Kind.ONCE -> RowGroup(
            listOf {
                ListRow(
                    s.dateLabel, Modifier.heightIn(min = 56.dp), onClick = { pickingDate = true },
                    subtitle = scheduleSummary(value, s),
                )
            },
        )
        HabitSchedule.Kind.FEAST -> FeastList(value.feastKey, s) { onChange(value.copy(feastKey = it)) }
    }
    if (pickingDate) EthiopianDatePickerDialog(
        initial = runCatching { LocalDate.parse(value.anchor) }.getOrDefault(today),
        onDismiss = { pickingDate = false },
        onSelect = { onChange(value.copy(anchor = it.toString())); pickingDate = false },
    )
}

@Composable
private fun FeastList(chosen: String, s: Strings, onPick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    SoftField(query, { query = it }, s.findFeast, Modifier.fillMaxWidth().padding(bottom = Spacing.sm))
    val q = AmharicSearch.fold(query.trim().lowercase())
    val feasts = HolidayCalendar.annual.filter { q in AmharicSearch.fold("${it.nameAm} ${it.nameEn}".lowercase()) }
    LazyColumn(Modifier.heightIn(max = 280.dp)) {
        items(feasts.size, key = { feasts[it].key }) { i ->
            val feast = feasts[i]
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .selectable(selected = chosen == feast.key, onClick = { onPick(feast.key) })
                    .padding(horizontal = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (s.isAmharic) feast.nameAm else feast.nameEn, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    if (feast.movable) Text(s.feastMovableNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (chosen == feast.key) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

/** One to [last], six to a line, one of them chosen. */
@Composable
internal fun PickGrid(last: Int, chosen: Int, s: Strings, onPick: (Int) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        (1..last).chunked(6).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                line.forEach { n ->
                    NumberCell(
                        label = s.numeral(n),
                        fill = if (n == chosen) sinqColors.hero else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                        ink = if (n == chosen) sinqColors.onHero else MaterialTheme.colorScheme.onSurface,
                        spoken = s.numeral(n), selected = n == chosen, onClick = { onPick(n) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(6 - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The hour from a grid of twelve, its half of the day above, its minutes below. */
@Composable
internal fun TimeDial(at: Int, s: Strings, onChange: (Int) -> Unit) {
    val (half, hour) = halfAndHour(at, s.isAmharic)
    val minute = at % 60
    Text(
        clockTime(at, s.isAmharic),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.md).semantics { liveRegion = LiveRegionMode.Polite },
    )
    SwitchBar(
        options = listOf(false to s.dayHalf, true to s.nightHalf),
        selected = half,
        onSelect = { onChange(minuteOfDay(it, hour, minute, s.isAmharic)) },
    )
    Spacer(Modifier.height(Spacing.md))
    PickGrid(12, hour, s) { onChange(minuteOfDay(half, it, minute, s.isAmharic)) }
    Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(s.minuteLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        // Fives, and landing on a five from wherever an older time stood.
        SinqStepperButton(Icons.Outlined.Remove, s.minuteLess, { onChange(at - minute + (minute + 59) / 5 * 5 % 60) })
        Text(
            if (s.isAmharic) com.sinq.app.ui.reading.geezCount(minute) else "%02d".format(minute),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(48.dp),
        )
        SinqStepperButton(Icons.Outlined.Add, s.minuteMore, { onChange(at - minute + (minute / 5 + 1) * 5 % 60) })
    }
}

/** Seven circles, and the two choices most people want in one tap. */
@Composable
internal fun WeekDays(days: Set<Int>, s: Strings, onChange: (Set<Int>) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
        s.dayLabels.forEachIndexed { index, label ->
            val day = index + 1
            val on = day in days
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (on) sinqColors.hero else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
                    .toggleable(value = on, role = Role.Checkbox, onValueChange = { onChange(if (on) days - day else days + day) })
                    .clearAndSetSemantics {
                        contentDescription = s.weekdayNames[index]
                        role = Role.Checkbox
                        toggleableState = ToggleableState(on)
                        onClick { onChange(if (on) days - day else days + day); true }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) sinqColors.onHero else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    Row(Modifier.padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SelectPill(s.daysSummaryDaily, days.size == 7, { onChange((1..7).toSet()) })
        SelectPill(s.weekdaysShortcut, days == (1..5).toSet(), { onChange((1..5).toSet()) })
    }
}
