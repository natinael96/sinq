package com.sinq.app.ui.fasting

import kotlinx.coroutines.launch
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.formatGregorianShort
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.common.ToggleRow
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.CollapsibleHeader
import com.sinq.app.reminders.FastEveScheduler
import com.sinq.app.data.SettingsRepository
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.foundation.layout.heightIn
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sinq.app.data.FastingCalendar
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.rememberCurrentDate
import com.sinq.app.ui.theme.Spacing
import java.time.LocalDate

/**
 * አጽዋማት — the fasts of the church year: where today stands, then what is
 * coming, the weekly rule, and last the ones already kept.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FastingScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val today by rememberCurrentDate()
    val ethYear = remember(today) { EthiopianDate.from(today).year }
    // From ታኅሣሥ on, the next year's first fast can be the nearest one coming.
    val fasts = remember(ethYear) { (ethYear..ethYear + 1).flatMap { y -> runCatching { FastingCalendar.fastsOf(y) }.getOrDefault(emptyList()) } }
    val active = remember(today) { FastingCalendar.fastOn(today) }
    val weekly = remember(today) { FastingCalendar.isWeeklyFastDay(today) }
    val coming = fasts.filter { it.start.isAfter(today) }.take(6)
    val past = fasts.filter { it.end.isBefore(today) && EthiopianDate.from(it.start).year == ethYear }
    val eve by SettingsRepository.fastEveReminder(context).collectAsState(initial = false)
    var pastOpen by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf<Long?>(null) }
    var asking by rememberSaveable { mutableStateOf(false) }
    fun setEve(on: Boolean) = scope.launch {
        SettingsRepository.setFastEveReminder(context, on)
        FastEveScheduler.sync(context, on)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) setEve(true) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.fastingTitle,
                subtitle = "${s.numeral(ethYear)} ${s.eraSuffix}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { asking = true }) {
                        Icon(
                            if (eve) Icons.Outlined.NotificationsActive else Icons.Outlined.Notifications,
                            contentDescription = s.fastEveTitle,
                            tint = if (eve) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        ReadingColumn(innerPadding = innerPadding) {
            item(key = "today") {
                val next = coming.firstOrNull()
                when {
                    active != null -> LeadCard(
                        kicker = s.fastingToday,
                        title = active.name(s),
                        body = "${s.fastingDayOf(active.dayNumber(today), active.days)} · ${s.untilDate(formatEthiopianShort(active.end, s))}",
                        progress = active.dayNumber(today) / active.days.toFloat(),
                    )
                    weekly -> LeadCard(kicker = s.fastingToday, title = s.fastingWeekly, body = next?.let { "${s.nextFast}፦ ${it.name(s)} · ${it.countdown(today, s)}" })
                    next != null -> LeadCard(kicker = s.nextFast, title = next.name(s), body = next.countdown(today, s))
                }
            }
            item(key = "coming") {
                SectionHeader(s.fastingUpcoming, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(coming.map { fast -> { FastRow(fast, s) { opened = fast.start.toEpochDay() } } })
            }
            item(key = "weekly") {
                SectionHeader(s.fastsWeeklyTitle, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(listOf { ListRow(s.wednesdayFriday, subtitle = s.fastingWeeklyNote, leadingIcon = Icons.Outlined.CalendarMonth) })
            }
            if (past.isNotEmpty()) item(key = "past") {
                CollapsibleHeader(
                    s.fastsPast, pastOpen, { pastOpen = !pastOpen },
                    Modifier.padding(top = Spacing.lg), badge = s.numeral(past.size),
                )
                if (pastOpen) RowGroup(past.map { fast -> { FastRow(fast, s) { opened = fast.start.toEpochDay() } } })
            }
        }
    }

    fasts.firstOrNull { it.start.toEpochDay() == opened }?.let { fast ->
        SinqSheet(fast.name(s), onDismiss = { opened = null }) {
            Text(s.fastingDays(fast.days), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(Spacing.md))
            RowGroup(
                listOf(s.fastFrom to fast.start, s.fastTo to fast.end).map { (label, date) ->
                    { ListRow(formatEthiopianShort(date, s), subtitle = "$label · ${formatGregorianShort(date, s)}") }
                },
            )
            Text(
                if (fast.movable) s.fastMovable else s.fastFixed,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.md),
            )
        }
    }
    if (asking) SinqSheet(s.fastEveTitle, onDismiss = { asking = false }) {
        RowGroup(
            listOf {
                ToggleRow(
                    title = s.fastEveBody,
                    checked = eve,
                    onCheckedChange = { on ->
                        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                        if (on && !allowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else setEve(on)
                    },
                )
            },
        )
    }
}

private fun FastingCalendar.Fast.name(s: Strings): String = if (s.isAmharic) nameAm else nameEn

/** Which day of the fast [date] is (1-based). */
private fun FastingCalendar.Fast.dayNumber(date: LocalDate): Int =
    (date.toEpochDay() - start.toEpochDay()).toInt() + 1

private fun FastingCalendar.Fast.countdown(today: LocalDate, s: Strings): String {
    val away = (start.toEpochDay() - today.toEpochDay()).toInt()
    return "${formatEthiopianShort(start, s)} · ${if (away == 1) s.tomorrowLabel else s.inDays(away)}"
}

@Composable
private fun FastRow(fast: FastingCalendar.Fast, s: Strings, onClick: () -> Unit) {
    ListRow(
        fast.name(s),
        subtitle = if (fast.days == 1) formatEthiopianShort(fast.start, s)
        else "${formatEthiopianShort(fast.start, s)} – ${formatEthiopianShort(fast.end, s)}",
        onClick = onClick,
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Text(s.fastingDays(fast.days), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
    }
}
