package com.sinq.app.ui.settings

import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import java.time.LocalDateTime
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.rememberUndo
import com.sinq.app.ui.common.SwipeToRemove
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.GroupedRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.sinq.app.ui.common.SinqPrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.SettingsRepository
import com.sinq.app.model.HabitSchedule
import com.sinq.app.model.SpecialReminder
import com.sinq.app.reminders.SpecialHabit
import com.sinq.app.reminders.SpecialHabitReminderScheduler
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * The page for one scheduled intention — ምጽዋት, ንስሐ or አስራት — and its list of
 * reminders, each with a name, its days, its time and a switch, saying when it
 * next rings. The intentions stay what they are — reminders, not habits — so
 * nothing here is recorded or shown as done.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SpecialHabitScreen(
    habit: SpecialHabit,
    onBack: () -> Unit,
    onOpenConfessionPrep: (() -> Unit)? = null,
    onOpenPenance: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val undo = rememberUndo()
    val scope = rememberCoroutineScope()
    val setup = rememberReminderSetup()
    var editing by rememberSaveable { mutableStateOf<String?>(null) }

    val load = com.sinq.app.ui.common.rememberFlowLoad(habit) { when (habit) {
        SpecialHabit.ALMS -> SettingsRepository.almsReminders(context)
        SpecialHabit.REPENTANCE -> SettingsRepository.repentanceReminders(context)
        // ስዕለት and ቀኖና never route here — each carries a record of its own, so
        // each has its own page — but the branch keeps the `when` exhaustive.
        SpecialHabit.TITHE, SpecialHabit.VOW, SpecialHabit.PENANCE ->
            SettingsRepository.titheReminders(context)
    } }
    if (com.sinq.app.ui.common.contentLoadScreen(load, s.remindersSettingsTitle, onBack)) return
    val reminders = load.value ?: return
    val now = LocalDateTime.now()

    suspend fun persist(next: List<SpecialReminder>) {
        when (habit) {
            SpecialHabit.ALMS -> SettingsRepository.setAlmsReminders(context, next)
            SpecialHabit.REPENTANCE -> SettingsRepository.setRepentanceReminders(context, next)
            SpecialHabit.TITHE, SpecialHabit.VOW, SpecialHabit.PENANCE -> SettingsRepository.setTitheReminders(context, next)
        }
        SpecialHabitReminderScheduler.sync(context, habit)
    }
    fun put(entry: SpecialReminder) = scope.launch {
        persist(if (reminders.any { it.id == entry.id }) reminders.map { if (it.id == entry.id) entry else it } else reminders + entry)
        if (entry.enabled) setup()
    }

    val title = when (habit) {
        SpecialHabit.ALMS -> s.settingsAlmsReminder
        SpecialHabit.REPENTANCE -> s.settingsRepentReminder
        SpecialHabit.TITHE, SpecialHabit.VOW, SpecialHabit.PENANCE -> s.titheRemindersRow
    }
    val hint = when (habit) {
        SpecialHabit.ALMS -> s.reminderNameHintAlms
        SpecialHabit.REPENTANCE -> s.reminderNameHintRepent
        SpecialHabit.TITHE, SpecialHabit.VOW, SpecialHabit.PENANCE -> s.reminderNameHintTithe
    }
    // The likeliest one, offered whole while there is none.
    val suggested = when (habit) {
        SpecialHabit.ALMS -> SpecialReminder(NEW, s.suggestAlms, HabitSchedule.DEFAULT_ALMS, SettingsRepository.DEFAULT_ALMS_REMINDER_MIN)
        SpecialHabit.REPENTANCE -> SpecialReminder(NEW, s.suggestRepent, HabitSchedule.DEFAULT_REPENTANCE, SettingsRepository.DEFAULT_REPENTANCE_REMINDER_MIN)
        // A tithe is reckoned by the month, so it starts monthly rather than on a weekday.
        SpecialHabit.TITHE, SpecialHabit.VOW, SpecialHabit.PENANCE -> SpecialReminder(
            NEW, s.suggestTithe, HabitSchedule(kind = HabitSchedule.Kind.MONTHLY, monthDay = 1), SettingsRepository.DEFAULT_TITHE_REMINDER_MIN,
        )
    }
    @Composable
    fun ReminderRow(entry: SpecialReminder, onTap: () -> Unit, onSwitch: (Boolean) -> Unit) = ListRow(
        title = entry.label.ifBlank { title },
        subtitle = nextRing(entry.schedule, entry.minute, now)?.takeIf { entry.enabled }
            ?.let { s.ringsNext(ringText(it, now.toLocalDate(), s, both = false)) }
            ?: "${scheduleSummary(entry.schedule, s, context)} · ${com.sinq.app.ui.common.clockTime(entry.minute, s.isAmharic)}",
        onClick = onTap,
        modifier = Modifier.heightIn(min = 56.dp),
    ) { com.sinq.app.ui.common.SinqSwitch(entry.enabled, onSwitch, entry.label.ifBlank { title }) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = { SinqTopBar(title = title, onBack = onBack) },
        bottomBar = {
            PageActions { SinqPrimaryButton(onClick = { editing = NEW }, modifier = Modifier.weight(1f)) { Text(s.addSpecialReminder) } }
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item(key = "blocked") { CannotRingRow(reminders.any { it.enabled }, Modifier.padding(bottom = Spacing.lg)) }
            if (reminders.isEmpty()) item(key = "suggested") {
                RowGroup(
                    listOf {
                        ReminderRow(suggested.copy(enabled = false), onTap = { editing = NEW }) {
                            put(suggested.copy(id = UUID.randomUUID().toString()))
                        }
                    },
                )
            }
            items(reminders.size, key = { reminders[it].id }) { i ->
                val entry = reminders[i]
                GroupedRow(first = i == 0, last = i == reminders.lastIndex) {
                    SwipeToRemove(onRemove = {
                        undo.run(s.removedNotice(entry.label.ifBlank { title }), undo = { persist(reminders) }) { persist(reminders - entry) }
                    }) {
                        ReminderRow(entry, onTap = { editing = entry.id }) { put(entry.copy(enabled = it)) }
                    }
                }
            }
            // The ንስሐ page also opens what the reminding is FOR: the
            // examination, and the ቀኖና carried home from it.
            if (habit == SpecialHabit.REPENTANCE) item(key = "related") {
                SectionHeader(s.relatedHeader, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    listOfNotNull(
                        onOpenConfessionPrep?.let { open -> { NavRow(s.confessionPrepTitle, open, subtitle = s.confessionPrepDesc, leadingIcon = Icons.Outlined.Lock) } },
                        onOpenPenance?.let { open -> { NavRow(s.settingsPenanceTitle, open, leadingIcon = Icons.Outlined.FavoriteBorder) } },
                    ),
                )
            }
        }
    }
    editing?.let { id ->
        val entry = reminders.firstOrNull { it.id == id } ?: suggested.copy(id = UUID.randomUUID().toString(), label = "")
        WhenSheet(
            title = s.whenTitle, label = entry.label, labelHint = hint, schedule = entry.schedule, minute = entry.minute,
            onDismiss = { editing = null },
        ) {
            editing = null
            put(entry.copy(label = it.label, schedule = it.schedule, minute = it.minute, enabled = true))
        }
    }
}

private const val NEW = "new"
