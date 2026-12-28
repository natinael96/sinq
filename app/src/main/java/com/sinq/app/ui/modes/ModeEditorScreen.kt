package com.sinq.app.ui.modes

import com.sinq.app.ui.settings.scheduleSummary
import com.sinq.app.ui.settings.rememberReminderSetup
import com.sinq.app.ui.settings.WhenSheet
import com.sinq.app.reminders.BreathPrayerScheduler
import com.sinq.app.model.HabitSchedule
import com.sinq.app.data.HoursRepository
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.common.TextSheet
import com.sinq.app.ui.common.SinqSwitch
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.ConfirmSheet
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.reading.ReadingColumn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.sinq.app.ui.common.SinqTopBar
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ModesRepository
import com.sinq.app.model.Hour
import com.sinq.app.model.ReminderEntry
import com.sinq.app.reminders.ReminderScheduler
import kotlinx.coroutines.launch
import java.util.UUID
import com.sinq.app.ui.theme.Spacing

/** One list of alarms, the time first, in the order the day keeps them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeEditorScreen(modeId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val setup = rememberReminderSetup(exact = true)
    val loaded by ModesRepository.state(context).collectAsState(initial = null)
    val mode = loaded?.modes?.find { it.id == modeId }
    var leaving by remember { mutableStateOf(false) }
    if (mode == null) {
        if (!leaving) Scaffold(topBar = { SinqTopBar(s.modesTitle, onBack) }) { padding ->
            if (loaded == null) com.sinq.app.ui.common.LoadingPanel(Modifier.padding(padding))
            else com.sinq.app.ui.common.StatePanel(title = s.contentUnavailable, modifier = Modifier.padding(padding))
        }
        return
    }
    val hours by produceState<List<Hour>>(emptyList()) { value = HoursRepository.visibleHours(context) }
    val names = remember(hours) { hours.associate { it.id to it.name } }
    var editing by remember { mutableStateOf<ReminderEntry?>(null) }
    var hourId by rememberSaveable { mutableStateOf("") }
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    // Hidden hours are synced out: their entries don't show here
    // (and the scheduler skips them too).
    val entries = mode.entries.filter { it.hourId in names }.sortedBy { it.hour * 60 + it.minute }

    fun change(act: suspend () -> Unit) = scope.launch {
        act()
        ReminderScheduler.rescheduleAll(context, names)
        BreathPrayerScheduler.schedule(context)
    }
    fun put(entry: ReminderEntry) {
        change { ModesRepository.upsertEntry(context, modeId, entry) }
        if (entry.enabled) setup()
    }
    fun open(entry: ReminderEntry) { hourId = entry.hourId; editing = entry }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = mode.name, onBack = onBack,
                actions = {
                    OverflowMenu(
                        if (mode.isBuiltIn) listOf(MenuAction(s.resetTimes, Icons.Outlined.RestartAlt) { asking = "reset" })
                        else listOf(
                            MenuAction(s.rename, Icons.Outlined.Edit) { asking = "rename" },
                            MenuAction(s.delete, Icons.Outlined.Delete) { asking = "delete" },
                        ),
                    )
                },
            )
        },
        bottomBar = {
            if (!mode.isBuiltIn) PageActions {
                SinqPrimaryButton(
                    onClick = { open(ReminderEntry(id = UUID.randomUUID().toString(), hourId = hours.firstOrNull()?.id ?: "morning", hour = 6, minute = 0)) },
                    modifier = Modifier.weight(1f),
                ) { Text(s.addReminder) }
            }
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item {
                if (entries.isNotEmpty()) RowGroup(
                    entries.map { entry ->
                        {
                            val name = names[entry.hourId] ?: entry.hourId
                            ListRow(
                                clockTime(entry.hour * 60 + entry.minute, s.isAmharic), Modifier.heightIn(min = 56.dp),
                                subtitle = "$name · ${scheduleSummary(entry.weekly(), s, context)}", onClick = { open(entry) },
                            ) { SinqSwitch(entry.enabled, { put(entry.copy(enabled = it)) }, name) }
                        }
                    },
                )
            }
        }
    }
    editing?.let { entry ->
        WhenSheet(
            title = names[hourId] ?: s.addReminder, schedule = entry.weekly(), minute = entry.hour * 60 + entry.minute, weekOnly = true,
            onDismiss = { editing = null },
            extra = if (mode.isBuiltIn) null else {
                {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        hours.forEach { SelectPill(it.name, it.id == hourId, { hourId = it.id }) }
                    }
                    if (mode.entries.any { it.id == entry.id }) TextButton(
                        onClick = { editing = null; change { ModesRepository.deleteEntry(context, modeId, entry.id) } }, modifier = Modifier.fillMaxWidth(),
                    ) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
                }
            },
        ) {
            editing = null
            put(entry.copy(hourId = hourId, hour = it.minute / 60, minute = it.minute % 60, days = it.schedule.days, enabled = true))
        }
    }
    val done = { asking = null }
    when (asking) {
        "rename" -> TextSheet(s.rename, mode.name, s.modeNameLabel, done, valid = { it.isNotBlank() }) { done(); scope.launch { ModesRepository.renameMode(context, mode.id, it) } }
        "reset" -> ConfirmSheet(s.resetTimes, s.resetTimesBody, s.resetTimes, done) { change { ModesRepository.resetBuiltIn(context) } }
        "delete" -> ConfirmSheet(s.deleteModeTitle, s.deleteModeBody(mode.name, mode.entries.size), s.delete, done) {
            leaving = true
            change { ModesRepository.deleteMode(context, mode.id) }.invokeOnCompletion { onBack() }
        }
    }
}

/** The days it rings on, in the words every other reminder uses. */
internal fun ReminderEntry.weekly() = HabitSchedule(kind = HabitSchedule.Kind.WEEKLY, days = days)
