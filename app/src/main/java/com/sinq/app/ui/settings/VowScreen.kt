package com.sinq.app.ui.settings

import com.sinq.app.ui.common.EthiopianDate
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.CheckCircle
import java.time.LocalDateTime
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.ConfirmSheet
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.SinqPrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.OfferingRepository
import com.sinq.app.model.HabitSchedule
import com.sinq.app.model.Vow
import com.sinq.app.model.VowFulfilment
import com.sinq.app.reminders.SpecialHabit
import com.sinq.app.reminders.SpecialHabitReminderScheduler
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.ToggleRow
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

/**
 * ስዕለት — vows and pledges, to be read before they are edited.
 *
 * A vow is usually made to a saint and kept on that saint's day, so choosing
 * its day reaches the whole ወርኀዊ and ዓመታዊ calendar; but it is never forced to,
 * because promises are also made for a particular date, or for every Sunday, or
 * for no reason the calendar knows about.
 *
 * Unlike ምጽዋት, a vow IS recorded. That is not a change of heart about hiding
 * one's giving — it is that a vow is a debt a person chose to take on, and the
 * only way to know it has been discharged is to have written it down.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun VowScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val setup = rememberReminderSetup()
    val load = com.sinq.app.ui.common.rememberFlowLoad { OfferingRepository.vows(context) }
    if (com.sinq.app.ui.common.contentLoadScreen(load, s.vowsTitle, onBack)) return
    val vows = load.value ?: return
    val storedCurrency by OfferingRepository.currency(context).collectAsState(initial = "")
    val currency = storedCurrency.ifBlank { s.currencyDefault }
    val now = LocalDateTime.now()

    // Renaming or annotating a vow changes nothing about when it is due, but a
    // moved date or a discharged one-time vow does, so every write re-arms.
    fun persist(next: List<Vow>) = scope.launch {
        OfferingRepository.setVows(context, next)
        SpecialHabitReminderScheduler.sync(context, SpecialHabit.VOW)
    }
    fun put(vow: Vow) = persist(if (vows.any { it.id == vow.id }) vows.map { if (it.id == vow.id) vow else it } else vows + vow)

    var adding by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var recordingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }

    val (kept, standing) = vows.partition { it.oneTime && it.settled }
    val byDate = standing.sortedBy { nextRing(it.schedule, it.minute, now) ?: LocalDateTime.MAX }
    val lead = byDate.firstOrNull()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = s.vowsTitle, onBack = onBack) },
        bottomBar = {
            PageActions { SinqPrimaryButton(onClick = { adding = true }, modifier = Modifier.weight(1f)) { Text(s.addVow) } }
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item(key = "blocked") { CannotRingRow(vows.any { it.remindsStill }, Modifier.padding(bottom = Spacing.lg)) }
            if (vows.isEmpty()) item(key = "none") {
                com.sinq.app.ui.common.StatePanel(s.noVows, Modifier.padding(top = Spacing.xxl), body = s.vowsIntro, icon = Icons.Outlined.VolunteerActivism)
            }
            if (lead != null) item(key = "lead") {
                val next = nextRing(lead.schedule, lead.minute, now)
                LeadCard(
                    kicker = listOfNotNull(s.nextVow, next?.let { ringDay(it.toLocalDate(), now.toLocalDate(), s) }).joinToString(" · "),
                    title = lead.label.ifBlank { s.untitledReminder },
                    body = vowState(lead, currency, s),
                    progress = if (lead.pledged > 0) (lead.given.toFloat() / lead.pledged).coerceIn(0f, 1f) else null,
                    button = if (lead.pledged > 0) s.recordPayment else s.vowDone,
                    onClick = { recordingId = lead.id },
                )
            }
            // The vow that leads can be opened too, so its form is never out of reach.
            if (byDate.isNotEmpty()) item(key = "all") {
                SectionHeader(s.vowsTitle, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(byDate.map { vow -> { VowRow(vow, currency) { openId = vow.id } } })
            }
            if (kept.isNotEmpty()) item(key = "kept") {
                SectionHeader(s.fulfilledHeader, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm), trailing = {
                    Text(s.numeral(kept.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                })
                RowGroup(kept.map { vow -> { VowRow(vow, currency) { openId = vow.id } } })
            }
        }
    }

    if (adding) VowSteps(currency, onDismiss = { adding = false }) { adding = false; put(it); if (it.enabled) setup() }
    vows.firstOrNull { it.id == openId }?.let { vow ->
        SinqSheet(vow.label.ifBlank { s.untitledReminder }, onDismiss = { openId = null }) {
            Text(
                listOfNotNull(scheduleSummary(vow.schedule, s, context), vowState(vow, currency, s)).joinToString("\n"),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (vow.fulfilments.isNotEmpty()) RecordGroup(
                s.vowPaymentsHeader,
                vow.fulfilments.sortedByDescending { it.date }.map { paid ->
                    RecordLine(
                        paid.id, paid.localDate?.let { formatEthiopianShort(it, s) } ?: paid.date,
                        listOfNotNull(paid.amount.takeIf { it > 0 }?.let { shortCents(it, currency) }, paid.note.takeIf { it.isNotBlank() }).joinToString(" · "),
                    )
                },
            ) { id -> put(vow.copy(fulfilments = vow.fulfilments.filterNot { it.id == id })) }
            Row(Modifier.fillMaxWidth().padding(top = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SinqSoftButton(onClick = { openId = null; editingId = vow.id }, modifier = Modifier.weight(1f)) { Text(s.editPerson) }
                SinqPrimaryButton(onClick = { openId = null; recordingId = vow.id }, modifier = Modifier.weight(1f)) {
                    Text(if (vow.pledged > 0) s.recordPayment else s.vowDone)
                }
            }
        }
    }
    vows.firstOrNull { it.id == editingId }?.let { vow ->
        VowForm(vow, currency, onDismiss = { editingId = null }, onDelete = { editingId = null; deletingId = vow.id }) {
            editingId = null
            put(it)
            if (it.enabled) setup()
        }
    }
    vows.firstOrNull { it.id == recordingId }?.let { vow ->
        AmountSheet(
            title = vow.label.ifBlank { s.recordPayment }, currency = currency, s = s,
            withAmount = vow.pledged > 0, onDismiss = { recordingId = null },
        ) { amount, date, note ->
            recordingId = null
            put(vow.copy(fulfilments = vow.fulfilments + VowFulfilment(UUID.randomUUID().toString(), date.toString(), amount, note)))
        }
    }
    vows.firstOrNull { it.id == deletingId }?.let { vow ->
        ConfirmSheet(vow.label.ifBlank { s.untitledReminder }, s.deleteVowConfirm, s.delete, onDismiss = { deletingId = null }) {
            persist(vows.filterNot { it.id == vow.id })
        }
    }
}

/** ዛሬ, ነገ, or the date: how near a day is. */
internal fun ringDay(day: LocalDate, today: LocalDate, s: Strings): String = when (day.toEpochDay() - today.toEpochDay()) {
    0L -> s.todayLabel
    1L -> s.tomorrowLabel
    else -> formatEthiopianShort(day, s)
}

/** What has been kept of it. A promise of prayer has no figure to show, only that it was kept. */
private fun vowState(vow: Vow, currency: String, s: Strings): String? = when {
    vow.settled -> listOfNotNull(s.vowSettled, vow.fulfilments.maxByOrNull { it.date }?.localDate?.let { formatEthiopianShort(it, s) }).joinToString(" · ")
    vow.pledged > 0 -> s.paidOf(shortCents(vow.given, ""), shortCents(vow.pledged, currency))
    else -> null
}

@Composable
private fun VowRow(vow: Vow, currency: String, onOpen: () -> Unit) {
    val s = LocalStrings.current
    NavRow(
        vow.label.ifBlank { s.untitledReminder }, onOpen, Modifier.heightIn(min = 56.dp),
        subtitle = listOfNotNull(scheduleSummary(vow.schedule, s), vowState(vow, currency, s)).joinToString(" · "),
        leadingIcon = if (vow.oneTime && vow.settled) Icons.Outlined.CheckCircle else Icons.Outlined.VolunteerActivism,
    )
}

/** Three short questions: to whom, on which day, and what — the last may be left empty. */
@Composable
private fun VowSteps(currency: String, onDismiss: () -> Unit, onSave: (Vow) -> Unit) {
    val s = LocalStrings.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var label by rememberSaveable { mutableStateOf("") }
    // A new vow starts on the monthly commemoration of today's Ethiopian day —
    // the likeliest one to be promising something.
    var schedule by rememberSaveable(stateSaver = ScheduleSaver) {
        mutableStateOf(HabitSchedule(kind = HabitSchedule.Kind.MONTHLY, monthDay = EthiopianDate.from(LocalDate.now()).day.coerceIn(1, 30)))
    }
    var amount by rememberSaveable { mutableStateOf("") }
    val pledged = parseAmount(amount)
    SinqSheet(listOf(s.vowToWhom, s.vowWhichDay, s.vowWhatPromised)[step], onDismiss = onDismiss) {
        when (step) {
            0 -> SoftField(label, { label = it }, s.vowNameHint, Modifier.fillMaxWidth(), leadingIcon = null)
            1 -> { ScheduleFields(schedule, s) { schedule = it }; RingLine(schedule, null, s) }
            else -> PledgeField(amount, currency) { amount = it }
        }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (step > 0) SinqSoftButton(onClick = { step-- }, modifier = Modifier.weight(1f)) { Text(s.back) }
            SinqPrimaryButton(
                onClick = {
                    if (step < 2) step++ else onSave(
                        Vow(
                            id = UUID.randomUUID().toString(), label = label.trim(), schedule = schedule, pledged = pledged ?: 0L,
                            oneTime = schedule.kind == HabitSchedule.Kind.ONCE,
                        ),
                    )
                },
                enabled = when (step) { 0 -> label.isNotBlank(); 1 -> schedule.canRing(null); else -> amount.isBlank() || pledged != null },
                modifier = Modifier.weight(1f),
            ) { Text(if (step < 2) s.nextStep else s.save) }
        }
    }
}

@Composable
private fun PledgeField(amount: String, currency: String, onChange: (String) -> Unit) = SoftField(
    amount, onChange, LocalStrings.current.vowNoMoneyHint, Modifier.fillMaxWidth(), leadingIcon = null,
    isError = amount.isNotBlank() && parseAmount(amount) == null,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    trailing = { Text(currency, modifier = Modifier.padding(end = Spacing.md)) },
)

/** Everything about a vow that is set once and rarely changed. */
@Composable
private fun VowForm(vow: Vow, currency: String, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Vow) -> Unit) {
    val s = LocalStrings.current
    var amount by rememberSaveable { mutableStateOf(if (vow.pledged > 0) shortCents(vow.pledged, "").trim() else "") }
    var oneTime by rememberSaveable { mutableStateOf(vow.oneTime) }
    var enabled by rememberSaveable { mutableStateOf(vow.enabled) }
    var label by rememberSaveable { mutableStateOf(vow.label) }
    var schedule by rememberSaveable(stateSaver = ScheduleSaver) { mutableStateOf(vow.schedule) }
    var minute by rememberSaveable { mutableIntStateOf(vow.minute) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val pledged = parseAmount(amount)
    SinqSheet(s.editPerson, onDismiss = onDismiss) {
        SoftField(label, { label = it }, s.vowNameHint, Modifier.fillMaxWidth().padding(bottom = Spacing.sm), leadingIcon = null)
        PledgeField(amount, currency) { amount = it }
        RowGroup(
            listOf(
                {
                    NavRow(
                        s.whenTitle, { picking = true }, Modifier.heightIn(min = 56.dp),
                        subtitle = "${scheduleSummary(schedule, s, LocalContext.current)} · ${com.sinq.app.ui.common.clockTime(minute, s.isAmharic)}",
                    )
                },
                { ToggleRow(s.remindMe, enabled, { enabled = it }) },
                { ToggleRow(s.vowOneTime, oneTime, { oneTime = it }, subtitle = s.vowOneTimeDesc) },
            ),
            Modifier.padding(vertical = Spacing.md),
        )
        SinqPrimaryButton(
            onClick = {
                onSave(vow.copy(label = label.trim(), pledged = pledged ?: 0L, schedule = schedule, minute = minute, oneTime = oneTime, enabled = enabled))
            },
            enabled = label.isNotBlank() && (amount.isBlank() || pledged != null),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(s.save) }
        TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
    }
    if (picking) WhenSheet(s.whenTitle, schedule = schedule, minute = minute, onDismiss = { picking = false }) {
        picking = false
        schedule = it.schedule
        minute = it.minute
    }
}
