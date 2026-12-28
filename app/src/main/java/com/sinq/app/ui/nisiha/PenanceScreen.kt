package com.sinq.app.ui.nisiha

import com.sinq.app.ui.settings.scheduleSummary
import com.sinq.app.ui.settings.ringText
import com.sinq.app.ui.settings.rememberReminderSetup
import com.sinq.app.ui.settings.nextRing
import com.sinq.app.ui.settings.WhenSheet
import com.sinq.app.ui.settings.ScheduleSaver
import com.sinq.app.ui.settings.RecordLine
import com.sinq.app.ui.settings.RecordGroup
import com.sinq.app.ui.settings.CannotRingRow
import com.sinq.app.ui.common.SinqStepperButton
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.horizontalScroll
import java.time.LocalDateTime
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.ToggleRow
import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.ConfirmSheet
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.SinqPrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.PenanceRepository
import com.sinq.app.model.HabitSchedule
import com.sinq.app.model.Penance
import com.sinq.app.model.PenanceKind
import com.sinq.app.model.PenanceProgress
import com.sinq.app.reminders.SpecialHabit
import com.sinq.app.reminders.SpecialHabitReminderScheduler
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.util.UUID

/** ቀኖና: what was given, how much of it is done, and one quick way to record more. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PenanceScreenContent(onBack: () -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val setup = rememberReminderSetup()
    val load = com.sinq.app.ui.common.rememberFlowLoad { PenanceRepository.penances(context) }
    if (com.sinq.app.ui.common.contentLoadScreen(load, s.penanceTitle, onBack)) return
    val penances = load.value ?: return
    val now = LocalDateTime.now()

    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var recordingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    var info by rememberSaveable { mutableStateOf(false) }

    fun persist(next: List<Penance>) = scope.launch {
        PenanceRepository.setPenances(context, next)
        SpecialHabitReminderScheduler.sync(context, SpecialHabit.PENANCE)
    }
    fun put(value: Penance) = persist(
        if (penances.any { it.id == value.id }) penances.map { if (it.id == value.id) value else it } else penances + value,
    )
    val (finished, open) = penances.partition { it.settled }
    val byDate = open.sortedBy { value -> nextRing(value.schedule, value.minute, now).takeIf { value.enabled } ?: LocalDateTime.MAX }
    val lead = byDate.firstOrNull()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                s.penanceTitle, onBack, subtitle = s.penancePrivateShort,
                actions = {
                    IconButton(onClick = { info = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = s.moreActions, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
            )
        },
        bottomBar = {
            PageActions { SinqPrimaryButton(onClick = { adding = true }, modifier = Modifier.weight(1f)) { Text(s.penanceAdd) } }
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item(key = "blocked") { CannotRingRow(penances.any { it.remindsStill }, Modifier.padding(bottom = Spacing.lg)) }
            if (penances.isEmpty()) item(key = "none") {
                com.sinq.app.ui.common.StatePanel(s.noPenances, Modifier.padding(top = Spacing.xxl), body = s.penanceIntro, icon = Icons.Outlined.FavoriteBorder)
            }
            if (lead != null) item(key = "lead") {
                LeadCard(
                    kicker = penanceName(lead, s),
                    title = penanceState(lead, s),
                    body = nextRing(lead.schedule, lead.minute, now)?.takeIf { lead.enabled }?.let { s.ringsNext(ringText(it, now.toLocalDate(), s, both = false)) },
                    progress = if (lead.quota > 0) (lead.done.toFloat() / lead.quota).coerceIn(0f, 1f) else null,
                    button = s.penanceLogProgress,
                    onClick = { recordingId = lead.id },
                )
            }
            if (byDate.isNotEmpty()) item(key = "open") {
                SectionHeader(s.penanceTitle, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(byDate.map { value -> { PenanceRow(value) { openId = value.id } } })
            }
            if (finished.isNotEmpty()) item(key = "finished") {
                SectionHeader(s.fulfilledHeader, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm), trailing = {
                    Text(s.numeral(finished.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                })
                RowGroup(finished.map { value -> { PenanceRow(value) { openId = value.id } } })
            }
        }
    }

    if (adding) PenanceForm(
        Penance(
            UUID.randomUUID().toString(), kind = PenanceKind.PROSTRATIONS,
            schedule = HabitSchedule(kind = HabitSchedule.Kind.WEEKLY, days = (1..7).toSet()), assignedDate = now.toLocalDate().toString(),
        ),
        onDismiss = { adding = false },
    ) { adding = false; put(it); if (it.enabled) setup() }
    penances.firstOrNull { it.id == editingId }?.let { value ->
        PenanceForm(value, onDismiss = { editingId = null }, onDelete = { editingId = null; deletingId = value.id }) {
            editingId = null
            put(it)
            if (it.enabled) setup()
        }
    }
    penances.firstOrNull { it.id == openId }?.let { value ->
        SinqSheet(penanceName(value, s), onDismiss = { openId = null }) {
            Text(
                "${penanceState(value, s)}\n${scheduleSummary(value.schedule, s, context)}",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (value.progress.isNotEmpty()) RecordGroup(
                s.penanceProgressHeader,
                value.progress.sortedByDescending { it.date }.map { done ->
                    RecordLine(
                        done.id, done.localDate?.let { formatEthiopianShort(it, s) } ?: done.date,
                        listOfNotNull(done.amount.takeIf { it > 0 }?.let { s.numeral(it) }, done.note.takeIf { it.isNotBlank() }).joinToString(" · "),
                    )
                },
            ) { id -> put(value.copy(progress = value.progress.filterNot { it.id == id })) }
            Row(Modifier.fillMaxWidth().padding(top = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SinqSoftButton(onClick = { openId = null; editingId = value.id }, modifier = Modifier.weight(1f)) { Text(s.editPerson) }
                SinqPrimaryButton(onClick = { openId = null; recordingId = value.id }, modifier = Modifier.weight(1f)) { Text(s.penanceLogProgress) }
            }
        }
    }
    penances.firstOrNull { it.id == recordingId }?.let { value ->
        ProgressSheet(value, onDismiss = { recordingId = null }) { amount, note ->
            recordingId = null
            put(value.copy(progress = value.progress + PenanceProgress(UUID.randomUUID().toString(), now.toLocalDate().toString(), amount, note)))
        }
    }
    penances.firstOrNull { it.id == deletingId }?.let { value ->
        ConfirmSheet(penanceName(value, s), s.deletePenanceConfirm, s.delete, onDismiss = { deletingId = null }) {
            persist(penances.filterNot { it.id == value.id })
        }
    }
    if (info) SinqSheet(s.penanceTitle, onDismiss = { info = false }) {
        Text("${s.penanceIntro}\n\n${s.penancePrivacyNote}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun penanceName(value: Penance, s: Strings): String = value.label.ifBlank { kindName(value.kind, s) }

private fun penanceState(value: Penance, s: Strings): String = when {
    value.settled -> listOfNotNull(s.penanceSettled, value.progress.maxByOrNull { it.date }?.localDate?.let { formatEthiopianShort(it, s) }).joinToString(" · ")
    value.quota > 0 -> s.countOf(if (value.done == 0) "0" else s.numeral(value.done), s.numeral(value.quota))
    else -> s.amountOpen
}

@Composable
private fun PenanceRow(value: Penance, onOpen: () -> Unit) {
    val s = LocalStrings.current
    NavRow(
        penanceName(value, s), onOpen, Modifier.heightIn(min = 56.dp), subtitle = penanceState(value, s),
        leadingIcon = if (value.settled) Icons.Outlined.CheckCircle else Icons.Outlined.FavoriteBorder,
    )
}

/** What was given, how much, and when to be reminded of it, on one sheet. */
@Composable
private fun PenanceForm(value: Penance, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (Penance) -> Unit) {
    val s = LocalStrings.current
    var kind by rememberSaveable { mutableStateOf(value.kind) }
    var label by rememberSaveable { mutableStateOf(value.label) }
    var quota by rememberSaveable { mutableStateOf(if (value.quota > 0) value.quota.toString() else "") }
    var enabled by rememberSaveable { mutableStateOf(value.enabled) }
    var schedule by rememberSaveable(stateSaver = ScheduleSaver) { mutableStateOf(value.schedule) }
    var minute by rememberSaveable { mutableIntStateOf(value.minute) }
    var picking by rememberSaveable { mutableStateOf(false) }
    SinqSheet(if (onDelete == null) s.penanceAdd else s.editPerson, onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PenanceKind.entries.forEach { SelectPill(kindName(it, s), kind == it, { kind = it }) }
        }
        SoftField(
            quota, { typed -> quota = typed.filter(Char::isDigit).take(6) }, s.penanceQuotaLabel,
            Modifier.fillMaxWidth().padding(top = Spacing.md), leadingIcon = null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        SoftField(label, { label = it }, s.penanceNameLabel, Modifier.fillMaxWidth().padding(vertical = Spacing.sm), leadingIcon = null)
        RowGroup(
            listOfNotNull(
                { ToggleRow(s.remindMe, enabled, { enabled = it }) },
                if (enabled) {
                    {
                        NavRow(
                            s.whenTitle, { picking = true }, Modifier.heightIn(min = 56.dp),
                            subtitle = "${scheduleSummary(schedule, s, LocalContext.current)} · ${com.sinq.app.ui.common.clockTime(minute, s.isAmharic)}",
                        )
                    }
                } else null,
            ),
            Modifier.padding(bottom = Spacing.md),
        )
        SinqPrimaryButton(
            onClick = {
                onSave(value.copy(kind = kind, label = label.trim(), quota = quota.toIntOrNull() ?: 0, enabled = enabled, schedule = schedule, minute = minute))
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(s.save) }
        if (onDelete != null) TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
    }
    if (picking) WhenSheet(s.whenTitle, schedule = schedule, minute = minute, onDismiss = { picking = false }) {
        picking = false
        schedule = it.schedule
        minute = it.minute
    }
}

private fun kindName(kind: PenanceKind, s: Strings): String = when (kind) {
    PenanceKind.PROSTRATIONS -> s.penanceKindProstrations
    PenanceKind.FASTING_DAYS -> s.penanceKindFastingDays
    PenanceKind.ALMS -> s.penanceKindAlms
    PenanceKind.PRAYERS -> s.penanceKindPrayers
    PenanceKind.OTHER -> s.penanceKindOther
}

/** What was done today, counted in ones and tens. A ቀኖና without a measure is recorded by the day alone. */
@Composable
private fun ProgressSheet(value: Penance, onDismiss: () -> Unit, onSave: (Int, String) -> Unit) {
    val s = LocalStrings.current
    var amount by rememberSaveable { mutableIntStateOf(0) }
    var note by rememberSaveable { mutableStateOf("") }
    SinqSheet(penanceName(value, s), onDismiss = onDismiss) {
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            SinqStepperButton(Icons.Outlined.Remove, s.less, { amount-- }, enabled = amount > 0)
            Text(
                if (amount == 0) "0" else s.numeral(amount),
                style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            SinqStepperButton(Icons.Outlined.Add, s.more, { amount++ })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SinqSoftButton(onClick = { amount++ }, modifier = Modifier.weight(1f)) { Text("+${s.numeral(1)}") }
            SinqSoftButton(onClick = { amount += 10 }, modifier = Modifier.weight(1f)) { Text("+${s.numeral(10)}") }
            if (value.remaining > 0) SinqSoftButton(onClick = { amount = value.remaining }, modifier = Modifier.weight(1f)) { Text(s.penanceAll) }
        }
        SoftField(note, { note = it }, s.noteLabel, Modifier.fillMaxWidth().padding(vertical = Spacing.md), leadingIcon = null)
        SinqPrimaryButton(
            onClick = { onSave(amount, note.trim()) }, enabled = amount > 0 || value.quota == 0, modifier = Modifier.fillMaxWidth(),
        ) { Text(s.penanceLogProgress) }
    }
}

@Composable
fun PenanceScreen(onBack: () -> Unit) {
    com.sinq.app.ui.journal.JournalAccess(onBack) { PenanceScreenContent(onBack) }
}
