package com.sinq.app.ui.settings

import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.TextSheet
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.PeriodStepper
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.ConfirmSheet
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Notifications
import com.sinq.app.ui.common.numeral
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.SinqPrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sinq.app.data.OfferingRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.model.TitheEntry
import com.sinq.app.model.TitheEntryKind
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.util.UUID

/** Whether the reckoning is read a month at a time or a year at a time. */
private enum class Period { MONTH, YEAR }

/**
 * አስራት — the tithe.
 *
 * The page answers one question: what is still owed. Income recorded here is
 * only ever a means to that answer — the app works out the tenth (or whatever
 * share the person keeps) and sets it against what has actually been given.
 * Everything is read over an Ethiopian month or year, because that is the
 * calendar the obligation is kept on.
 *
 * There is no streak, no score, and no history chart. A tithe fully paid says
 * so once and then stops talking about it.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TitheScreen(onBack: () -> Unit, onOpenReminders: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current

    val entries by OfferingRepository.titheEntries(context).collectAsState(initial = emptyList())
    val percent by OfferingRepository.tithePercent(context)
        .collectAsState(initial = OfferingRepository.DEFAULT_TITHE_PERCENT)
    val storedCurrency by OfferingRepository.currency(context).collectAsState(initial = "")
    val reminders by SettingsRepository.titheReminders(context).collectAsState(initial = emptyList())
    val currency = storedCurrency.ifBlank { s.currencyDefault }

    val today by com.sinq.app.ui.common.rememberCurrentDate()
    val todayEth = remember(today) { EthiopianDate.from(today) }
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    // How many periods back from today we are looking; 0 is the current one.
    var offset by rememberSaveable { mutableIntStateOf(0) }

    // The window being read. Months walk backwards through the 13-month year,
    // so ጳጉሜ is included rather than skipped — a gift given in it still counts.
    val (year, month) = remember(period, offset, todayEth) {
        when (period) {
            Period.YEAR -> todayEth.year - offset to null
            Period.MONTH -> {
                val total = todayEth.year * 13 + (todayEth.month - 1) - offset
                total / 13 to (total % 13) + 1
            }
        }
    }
    val periodEntries = remember(entries, year, month) {
        if (month == null) {
            OfferingRepository.inEthiopianYear(entries, year)
        } else {
            OfferingRepository.inEthiopianMonth(entries, year, month)
        }
    }
    val reckoning = remember(periodEntries, percent) {
        OfferingRepository.reckon(periodEntries, percent)
    }
    val periodLabel = if (month == null) {
        "${s.numeral(year)} ${s.eraSuffix}"
    } else {
        "${s.ethMonths.getOrElse(month - 1) { "" }} ${s.numeral(year)}"
    }

    var adding by rememberSaveable { mutableStateOf<TitheEntryKind?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    var setting by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.titheTitle, onBack = onBack,
                actions = {
                    IconButton(onClick = onOpenReminders) {
                        Icon(
                            if (reminders.any { it.enabled }) Icons.Outlined.NotificationsActive else Icons.Outlined.Notifications,
                            contentDescription = s.titheRemindersRow,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OverflowMenu(
                        listOf(
                            MenuAction("${s.tithePercentLabel} · ${s.numeral(percent)}", Icons.Outlined.Percent) { setting = "percent" },
                            MenuAction("${s.currencyLabel} · $currency", Icons.Outlined.Payments) { setting = "currency" },
                        ),
                    )
                },
            )
        },
        bottomBar = {
            PageActions {
                val none = reckoning.income == 0L
                SinqSoftButton(onClick = { adding = if (none) TitheEntryKind.GIVEN else TitheEntryKind.INCOME }, modifier = Modifier.weight(1f)) {
                    Text(if (none) s.gaveShort else s.titheIncome)
                }
                SinqPrimaryButton(onClick = { adding = if (none) TitheEntryKind.INCOME else TitheEntryKind.GIVEN }, modifier = Modifier.weight(1f)) {
                    Text(if (none) s.addIncome else s.gaveShort)
                }
            }
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item(key = "period") {
                SwitchBar(
                    options = listOf(Period.MONTH to s.periodMonth, Period.YEAR to s.periodYear),
                    selected = period,
                    // The offset counts periods, so keeping it across a switch would jump years back.
                    onSelect = { period = it; offset = 0 },
                )
                PeriodStepper(
                    label = periodLabel,
                    previousDescription = s.previousPeriod,
                    nextDescription = s.nextPeriod,
                    onPrevious = { offset += 1 },
                    onNext = { offset -= 1 },
                    // Nothing beyond the present to look at.
                    nextEnabled = offset > 0,
                )
            }
            item(key = "lead") {
                val due = shortCents(reckoning.due, currency)
                when {
                    reckoning.income == 0L && reckoning.given == 0L -> LeadCard(s.titheTitle, s.titheNoIncome)
                    // More than the tithe is a gift, never a minus.
                    reckoning.owed < 0 -> LeadCard(s.titheTitle, s.titheSettledNote, body = s.titheGift(shortCents(-reckoning.owed, currency)))
                    reckoning.settled -> LeadCard(s.titheTitle, s.titheSettledNote, body = s.titheOf(due, shortCents(reckoning.given, currency)))
                    else -> LeadCard(
                        s.titheOwed, shortCents(reckoning.owed, currency),
                        body = s.titheOf(due, shortCents(reckoning.given, currency)),
                        progress = (reckoning.given.toFloat() / reckoning.due).coerceIn(0f, 1f),
                    )
                }
            }
            item(key = "ledger") {
                SectionHeader(s.titheLedgerHeader, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                if (periodEntries.isEmpty()) Text(
                    s.noTitheEntries,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(periodEntries.size, key = { periodEntries[it].id }) { i ->
                val entry = periodEntries[i]
                val given = entry.kind == TitheEntryKind.GIVEN
                GroupedRow(first = i == 0, last = i == periodEntries.lastIndex) {
                    ListRow(
                        title = if (given) s.givenLabel else s.incomeLabel,
                        subtitle = listOfNotNull(
                            entry.localDate?.let { formatEthiopianShort(it, s) } ?: entry.date,
                            entry.note.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        leadingIcon = if (given) Icons.Outlined.VolunteerActivism else Icons.Outlined.Add,
                        onClick = { editingId = entry.id },
                        modifier = Modifier.heightIn(min = 56.dp),
                    ) {
                        Text(shortCents(entry.amount, ""), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }

    adding?.let { kind ->
        AmountSheet(
            title = if (kind == TitheEntryKind.INCOME) s.addIncome else s.addGiven,
            currency = currency, s = s, onDismiss = { adding = null },
        ) { amount, date, note ->
            adding = null
            scope.launch {
                OfferingRepository.addTitheEntry(
                    context, TitheEntry(id = UUID.randomUUID().toString(), kind = kind, amount = amount, date = date.toString(), note = note),
                )
            }
        }
    }
    entries.firstOrNull { it.id == editingId }?.let { entry ->
        AmountSheet(
            title = if (entry.kind == TitheEntryKind.INCOME) s.incomeLabel else s.givenLabel, currency = currency, s = s,
            initialAmount = entry.amount, initialDate = entry.localDate ?: today, initialNote = entry.note,
            onDismiss = { editingId = null },
            onDelete = { editingId = null; deletingId = entry.id },
        ) { amount, date, note ->
            editingId = null
            scope.launch { OfferingRepository.addTitheEntry(context, entry.copy(amount = amount, date = date.toString(), note = note)) }
        }
    }
    entries.firstOrNull { it.id == deletingId }?.let { entry ->
        ConfirmSheet(shortCents(entry.amount, currency), s.deleteTitheConfirm, s.delete, onDismiss = { deletingId = null }) {
            scope.launch { OfferingRepository.deleteTitheEntry(context, entry.id) }
        }
    }
    when (setting) {
        "percent" -> TextSheet(
            s.tithePercentLabel, percent.toString(), s.tithePercentHint, onDismiss = { setting = null },
            keyboard = KeyboardType.Number, valid = { it.toIntOrNull() in 1..100 },
        ) { setting = null; scope.launch { OfferingRepository.setTithePercent(context, it.toInt()) } }
        "currency" -> TextSheet(
            s.currencyLabel, storedCurrency, s.currencyDefault, onDismiss = { setting = null }, valid = { it.length <= 8 },
        ) { setting = null; scope.launch { OfferingRepository.setCurrency(context, it) } }
    }
}
