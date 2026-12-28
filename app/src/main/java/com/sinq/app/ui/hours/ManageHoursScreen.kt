package com.sinq.app.ui.hours

import com.sinq.app.ui.settings.scheduleSummary
import com.sinq.app.ui.settings.rememberReminderSetup
import com.sinq.app.ui.settings.WhenSheet
import com.sinq.app.ui.settings.CannotRingRow
import com.sinq.app.ui.modes.weekly
import androidx.compose.material.icons.outlined.Checklist
import com.sinq.app.ui.common.reorderable
import com.sinq.app.ui.common.rememberReorder
import com.sinq.app.ui.common.movedTo
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.common.TextSheet
import com.sinq.app.ui.common.SinqSwitch
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.DragHandle
import com.sinq.app.ui.common.ConfirmSheet
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import com.sinq.app.ui.common.SinqPrimaryButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ContentRepository
import com.sinq.app.data.HoursRepository
import com.sinq.app.data.ModesRepository
import com.sinq.app.model.Hour
import com.sinq.app.model.HoursConfig
import com.sinq.app.model.ModesState
import com.sinq.app.model.ReminderEntry
import com.sinq.app.reminders.ReminderScheduler
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * ሰዓታት — every hour of the day, and everything about it, on one page.
 *
 * This used to be two screens in two branches of Settings. Whether an hour
 * existed at all was set here, under ጸሎት; what time it rang was set four taps
 * away under ማንቂያዎች, beneath a heading about sound. Nothing linked them, and
 * the second silently dropped any hour the first had hidden — so an hour could
 * be switched on in one place and be incapable of ringing because of the other.
 *
 * Now a row is the whole hour: its name, when it rings, and one switch. A tap
 * opens everything else about it on one sheet, and a drag moves it.
 *
 * The times belong to the active mode. Modes still exist for anyone keeping
 * more than one rule of prayer, and the row at the top says which is in force
 * and opens them; but a reader who never thinks about modes never has to.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageHoursScreen(
    onBack: () -> Unit,
    onEditHour: (String) -> Unit,
    onOpenModes: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val setup = rememberReminderSetup(exact = true)
    val config by HoursRepository.config(context).collectAsState(initial = HoursConfig())
    val modes by ModesRepository.state(context)
        .collectAsState(initial = ModesState(ModesRepository.BUILT_IN_ID, emptyList()))
    val builtIn by produceState(emptyList<Hour>()) { value = ContentRepository.hours(context) }
    val all = remember(builtIn, config) { HoursRepository.merge(builtIn, config, includeHidden = true) }
    val byId = remember(all) { all.associateBy { it.id } }
    // Held here so a row follows the finger; written down when it is let go.
    var ids by remember(all) { mutableStateOf(all.map { it.id }) }
    val active = modes.activeMode
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }

    fun change(act: suspend () -> Unit) = scope.launch {
        act()
        runCatching {
            val names = HoursRepository.visibleHours(context).associate { it.id to it.name }
            ReminderScheduler.rescheduleAll(context, names)
        }
    }
    fun entriesOf(id: String) = active?.entries.orEmpty().filter { it.hourId == id }

    /** The active mode's entries for an hour, or a fresh one at a sensible time. */
    fun ringing(id: String) = entriesOf(id).ifEmpty { listOf(ReminderEntry(id = UUID.randomUUID().toString(), hourId = id, hour = 6, minute = 0)) }
    fun put(entries: List<ReminderEntry>) {
        val modeId = active?.id ?: return
        change { entries.forEach { ModesRepository.upsertEntry(context, modeId, it) } }
        if (entries.any { it.enabled }) setup()
    }
    fun keep(next: List<String>) { ids = next; scope.launch { HoursRepository.setOrder(context, next) } }

    val list = rememberLazyListState()
    val order = rememberReorder(list, move = { from, to -> ids = ids.movedTo(from as String, to as String) }) { keep(ids) }
    val shown = ids.filter { it in byId && it !in config.hidden }
    val hidden = ids.filter { it in byId && it in config.hidden }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.manageHours, onBack = onBack, subtitle = active?.name,
                actions = { OverflowMenu(listOf(MenuAction(s.modesTitle, Icons.Outlined.Checklist, onOpenModes))) },
            )
        },
        bottomBar = { PageActions { SinqPrimaryButton(onClick = { creating = true }, modifier = Modifier.weight(1f)) { Text(s.newHour) } } },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner), state = list,
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.sm),
        ) {
            item(key = "blocked") { CannotRingRow(active?.entries?.any { it.enabled } == true, Modifier.padding(bottom = Spacing.lg)) }
            items(shown.size, key = { shown[it] }) { i ->
                val id = shown[i]
                val hour = byId.getValue(id)
                val entries = entriesOf(id)
                Box(
                    Modifier.reorderable(
                        order, id,
                        onUp = if (i > 0) { { keep(ids.movedTo(id, shown[i - 1])) } } else null,
                        onDown = if (i < shown.lastIndex) { { keep(ids.movedTo(id, shown[i + 1])) } } else null,
                    ),
                ) {
                    GroupedRow(first = i == 0, last = i == shown.lastIndex) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DragHandle(order, id)
                            ListRow(
                                hour.name, Modifier.weight(1f).heightIn(min = 56.dp), onClick = { openId = id },
                                subtitle = when (entries.size) {
                                    0 -> s.remindersOff
                                    1 -> "${clockTime(entries[0].hour * 60 + entries[0].minute, s.isAmharic)} · ${scheduleSummary(entries[0].weekly(), s, context)}"
                                    else -> entries.joinToString(" · ") { clockTime(it.hour * 60 + it.minute, s.isAmharic) }
                                },
                            ) {
                                SinqSwitch(entries.any { it.enabled }, { on -> put(ringing(id).map { it.copy(enabled = on) }) }, hour.name)
                            }
                        }
                    }
                }
            }
            if (hidden.isNotEmpty()) item(key = "hidden") {
                SectionHeader(s.hiddenGroup, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    hidden.map { id ->
                        {
                            ListRow(byId.getValue(id).name, Modifier.heightIn(min = 56.dp)) {
                                TextButton(onClick = { change { HoursRepository.setHidden(context, id, false) } }) { Text(s.showHour) }
                            }
                        }
                    },
                )
            }
        }
    }

    openId?.let { id ->
        val hour = byId[id] ?: return@let
        val entries = ringing(id)
        val close = { openId = null }
        WhenSheet(
            title = hour.name, label = hour.name, labelHint = s.modeNameLabel, labelRequired = true, weekOnly = true,
            schedule = entries[0].weekly(), minute = entries[0].hour * 60 + entries[0].minute, onDismiss = close,
            extra = {
                RowGroup(
                    listOfNotNull(
                        { NavRow(s.changePrayers, { close(); onEditHour(id) }, Modifier.heightIn(min = 56.dp)) },
                        // More than one alarm for an hour is set in the list that holds them.
                        if (entries.size > 1) ({ NavRow(s.modesTitle, { close(); onOpenModes() }, Modifier.heightIn(min = 56.dp)) }) else null,
                        { ListRow(s.hideHour, Modifier.heightIn(min = 56.dp), onClick = { close(); change { HoursRepository.setHidden(context, id, true) } }) },
                        if (id.startsWith("custom_")) ({ ListRow(s.delete, Modifier.heightIn(min = 56.dp), onClick = { close(); deletingId = id }) }) else null,
                    ),
                    Modifier.padding(top = Spacing.md),
                )
            },
        ) { ring ->
            close()
            if (ring.label != hour.name) scope.launch { HoursRepository.renameHour(context, id, ring.label) }
            val changed = entries[0].copy(hour = ring.minute / 60, minute = ring.minute % 60, days = ring.schedule.days)
            // Renaming alone must not switch an alarm on.
            if (changed != entries[0]) put(listOf(changed.copy(enabled = true)))
        }
    }
    byId[deletingId]?.let { hour ->
        ConfirmSheet(hour.name, s.deleteHourBody, s.delete, onDismiss = { deletingId = null }) { change { HoursRepository.deleteCustomHour(context, hour.id) } }
    }
    if (creating) TextSheet(s.newHour, "", s.modeNameLabel, onDismiss = { creating = false }, valid = { it.isNotBlank() }) { name ->
        creating = false
        scope.launch { onEditHour(HoursRepository.addCustomHour(context, name).id) }
    }
}
