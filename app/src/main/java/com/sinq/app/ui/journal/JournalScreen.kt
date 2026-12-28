package com.sinq.app.ui.journal

import com.sinq.app.ui.common.shiftedEthiopianMonth
import com.sinq.app.ui.common.rememberUndo
import com.sinq.app.ui.common.SwipeToRemove
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.SearchTopBar
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.PeriodStepper
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.ConfirmSheet
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.search.AmharicSearch
import com.sinq.app.model.ChecklistParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import com.sinq.app.ui.common.numeral
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sinq.app.data.JournalLock
import com.sinq.app.data.JournalRepository
import com.sinq.app.model.JournalEntry
import com.sinq.app.model.JournalKind
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import com.sinq.app.data.FastingCalendar
import com.sinq.app.ui.theme.sinqColors
import androidx.compose.ui.unit.dp

/**
 * ማስታወሻ — the journal, browsed one Ethiopian month at a time.
 *
 * There is no streak. The month is the unit because that is how the Church's
 * year is kept and how a person actually looks back; a search is there for the
 * one note someone knows they wrote, and it never reaches a confession.
 *
 * The app never reads what is written here. It counts nothing, scores nothing,
 * and never asks why a week is empty — the moment writing becomes a habit to
 * keep, honesty is the first thing lost.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun JournalScreenContent(
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onNewEntry: (kind: JournalKind, targetDate: LocalDate?) -> Unit,
    onStartConfessionPrep: () -> Unit,
    initialDate: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val undo = rememberUndo()

    // No screenshots, and nothing in the recents thumbnail.
    SecureScreen()

    val locked by JournalLock.isLocked(context).collectAsState(initial = true)
    val today by com.sinq.app.ui.common.rememberCurrentDate()
    val asked = remember(initialDate) { initialDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } }
    // The day being looked at. Its month is the page; it is what a new note is written on.
    var epochDay by rememberSaveable { mutableStateOf((asked ?: today).toEpochDay()) }
    val day = LocalDate.ofEpochDay(epochDay)
    val eth = EthiopianDate.from(day)

    val entries by remember(eth.year, eth.month) { JournalRepository.inEthiopianMonth(context, eth.year, eth.month) }
        .collectAsState(initial = null)
    val list = rememberLazyListState()
    fun show(date: LocalDate) {
        epochDay = date.toEpochDay()
        val index = entries.orEmpty().indexOfFirst { it.context.ethDay == EthiopianDate.from(date).day }
        if (index >= 0) scope.launch { list.animateScrollToItem(index + 1) }
    }
    LaunchedEffect(asked, entries != null) { if (asked != null && entries != null) show(asked) }

    var picking by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf<JournalKind?>(null) }
    var settingPassphrase by rememberSaveable { mutableStateOf(false) }
    var removingPassphrase by rememberSaveable { mutableStateOf(false) }

    fun remove(entry: JournalEntry) = undo.run(
        s.removedNotice(entry.localDate?.let { formatEthiopianShort(it, s) } ?: entry.date),
        undo = {
            JournalRepository.save(context, entry, now = entry.updatedAt)
            com.sinq.app.reminders.ChecklistReminderScheduler.rearmAll(context)
        },
    ) { JournalRepository.delete(context, entry.id) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = {
            if (searching) SearchTopBar(query, { query = it }, s.searchNotesHint) { searching = false; query = ""; kind = null }
            else SinqTopBar(
                title = s.journalTitle,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { searching = true }) {
                        Icon(Icons.Outlined.Search, s.searchNotesHint, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // A lock that is on can be changed or taken off — reachable only
                    // from inside, which is to say only by someone who has opened it.
                    OverflowMenu(
                        if (locked) listOf(
                            MenuAction(s.journalChangePassphrase, Icons.Outlined.Lock) { settingPassphrase = true },
                            MenuAction(s.journalRemovePassphrase, Icons.Outlined.LockOpen) { removingPassphrase = true },
                        ) else listOf(MenuAction(s.journalSetPassphrase, Icons.Outlined.Lock) { settingPassphrase = true }),
                    )
                },
            )
        },
        bottomBar = {
            if (!searching) PageActions {
                SinqPrimaryButton(
                    onClick = {
                        // A day that has not come can only be planned for.
                        if (day.isAfter(today)) onNewEntry(JournalKind.CHECKLIST, day) else onNewEntry(JournalKind.REFLECTION, day)
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(if (day == today) s.writeAction else "${s.writeAction} · ${formatEthiopianShort(day, s)}") }
            }
        },
    ) { inner ->
        if (searching) {
            NoteSearch(query, kind, { kind = it }, inner, onOpenEntry)
            return@Scaffold
        }
        ReadingColumn(innerPadding = inner, state = list) {
            item(key = "month") {
                val (backYear, backMonth) = shiftedEthiopianMonth(eth.year, eth.month, -1)
                val (nextYear, nextMonth) = shiftedEthiopianMonth(eth.year, eth.month, 1)
                val now = EthiopianDate.from(today)
                fun turn(year: Int, month: Int) {
                    epochDay = if (year == now.year && month == now.month) today.toEpochDay()
                    else EthiopianDate(year, month, 1).toGregorian().toEpochDay()
                }
                PeriodStepper(
                    label = "${s.ethMonths.getOrElse(eth.month - 1) { "" }} ${s.numeral(eth.year)}",
                    previousDescription = s.previousMonth, nextDescription = s.nextMonth,
                    onPrevious = { turn(backYear, backMonth) }, onNext = { turn(nextYear, nextMonth) },
                    nextEnabled = day.isBefore(today.plusYears(1)), onLabel = { picking = true },
                )
                MonthStrip(eth.year, eth.month, entries.orEmpty().map { it.context.ethDay }.toSet(), day, today, ::show)
                if (entries?.isEmpty() == true) Text(
                    s.journalEmpty, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Spacing.xl),
                )
            }
            val shown = entries.orEmpty()
            items(shown.size, key = { shown[it].id }) { i ->
                val entry = shown[i]
                GroupedRow(first = i == 0, last = i == shown.lastIndex) {
                    SwipeToRemove(onRemove = { remove(entry) }, enabled = !entry.isDraft) { EntryRow(entry) { onOpenEntry(entry.id) } }
                }
            }
            // The guided examination — the journal is where its draft lands, so
            // the journal is where it begins.
            item(key = "confession") {
                RowGroup(
                    listOf {
                        NavRow(
                            s.confessionPrepTitle, onStartConfessionPrep, Modifier.heightIn(min = 56.dp),
                            subtitle = s.confessionPrivateLine, leadingIcon = Icons.Outlined.Lock,
                        )
                    },
                    Modifier.padding(top = Spacing.xl),
                )
            }
        }
    }

    if (picking) com.sinq.app.ui.common.EthiopianDatePickerDialog(day, onDismiss = { picking = false }) { picking = false; show(it) }
    if (removingPassphrase) ConfirmSheet(
        s.journalRemovePassphrase, s.journalRemovePassphraseConfirm, s.journalRemovePassphrase, onDismiss = { removingPassphrase = false },
    ) { scope.launch { JournalLock.clearPassphrase(context) } }
    if (settingPassphrase) PassphraseSheet(onDismiss = { settingPassphrase = false }) { phrase ->
        settingPassphrase = false
        scope.launch { JournalLock.setPassphrase(context, phrase) }
    }
}

/** Every note but a confession, by its words and its kind, newest first. */
@Composable
private fun NoteSearch(query: String, kind: JournalKind?, onKind: (JournalKind?) -> Unit, inner: PaddingValues, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val all by produceState<List<JournalEntry>?>(null) { value = JournalRepository.exportable(context) }
    val found = remember(all, query, kind) {
        val needle = AmharicSearch.fold(query.trim())
        all.orEmpty().filter { (kind == null || it.kind == kind) && (needle.isEmpty() || AmharicSearch.fold("${it.body} ${it.anchorLabel.orEmpty()}").contains(needle)) }
    }
    ReadingColumn(innerPadding = inner) {
        item(key = "kinds") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                SelectPill(s.journalFilterAll, kind == null, { onKind(null) })
                JournalKind.entries.filter { it != JournalKind.CONFESSION_DRAFT }.forEach { SelectPill(kindName(it, s), kind == it, { onKind(it) }) }
            }
            if (all != null && found.isEmpty()) Text(
                s.noNotesFound, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.xl),
            )
        }
        items(found.size, key = { found[it].id }) { i ->
            GroupedRow(first = i == 0, last = i == found.lastIndex) { EntryRow(found[i]) { onOpen(found[i].id) } }
        }
    }
}

internal fun kindName(kind: JournalKind, s: Strings): String = when (kind) {
    JournalKind.REFLECTION -> s.journalKindReflection
    JournalKind.PASSAGE -> s.journalKindPassage
    JournalKind.CHECKLIST -> s.journalKindChecklist
    JournalKind.KENONA -> s.journalKindKenona
    JournalKind.CONFESSION_DRAFT -> s.journalKindConfession
}

/** The month as a strip of days: a dot under a written one, a wash on a fast, a ring on today. */
@Composable
private fun MonthStrip(year: Int, month: Int, written: Set<Int>, selected: LocalDate, today: LocalDate, onDay: (LocalDate) -> Unit) {
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    val days = remember(year, month, s) {
        (1..(if (month == 13) EthiopianDate.pagumeLength(year) else 30)).mapNotNull { day ->
            runCatching {
                val date = EthiopianDate(year, month, day).toGregorian()
                date to (FastingCalendar.fastOn(date) != null || FastingCalendar.isWeeklyFastDay(date))
            }.getOrNull()
        }
    }
    // Each month opens with its chosen day in view.
    val row = androidx.compose.runtime.key(year, month) { rememberLazyListState((EthiopianDate.from(selected).day - 3).coerceAtLeast(0)) }
    LazyRow(
        state = row, modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs, bottom = Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        items(days.size) { i ->
            val (date, fast) = days[i]
            val isSelected = date == selected
            val ink = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface
            Column(
                Modifier
                    .widthIn(min = 48.dp)
                    .heightIn(min = 68.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(
                        when {
                            isSelected -> gold
                            fast -> sinqColors.hero.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
                        },
                    )
                    .then(if (date == today && !isSelected) Modifier.border(2.dp, sinqColors.todayRing, MaterialTheme.shapes.medium) else Modifier)
                    .selectable(isSelected, role = Role.Button) { onDay(date) }
                    .semantics(mergeDescendants = true) {
                        contentDescription = formatEthiopian(date, s) + if (i + 1 in written) "፣ ${s.journalTitle}" else ""
                    }
                    .padding(vertical = Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    s.dayLabels.getOrElse(date.dayOfWeek.value - 1) { "" }, style = MaterialTheme.typography.labelMedium,
                    color = ink.copy(alpha = 0.75f), modifier = Modifier.clearAndSetSemantics {},
                )
                Text(s.numeral(i + 1), style = MaterialTheme.typography.titleMedium, color = ink, modifier = Modifier.clearAndSetSemantics {})
                Box(Modifier.size(6.dp).clip(CircleShape).background(if (i + 1 in written) (if (isSelected) ink else gold) else Color.Transparent))
            }
        }
    }
}

/** A dated list entry. Confession rows show a fixed label instead of note text. */
@Composable
private fun EntryRow(entry: JournalEntry, onClick: () -> Unit) {
    val s = LocalStrings.current
    val tasks = remember(entry.body, entry.kind) { if (entry.kind.hasTasks) ChecklistParser.parse(entry.body).first else emptyList() }
    val date = entry.localDate?.let { formatEthiopianShort(it, s) } ?: entry.date
    ListRow(
        title = when {
            entry.isDraft -> s.journalKindConfession
            tasks.isNotEmpty() -> (tasks.firstOrNull { !it.isDone } ?: tasks.first()).text
            else -> entry.preview
        },
        subtitle = listOfNotNull(date, entry.anchorLabel ?: entry.context.fast?.takeIf { it.isNotBlank() }).joinToString(" · "),
        leadingIcon = when (entry.kind) {
            JournalKind.REFLECTION -> Icons.Outlined.EditNote
            JournalKind.PASSAGE -> Icons.Outlined.AutoStories
            JournalKind.CHECKLIST, JournalKind.KENONA -> Icons.Outlined.Checklist
            JournalKind.CONFESSION_DRAFT -> Icons.Outlined.Lock
        },
        onClick = onClick,
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        if (tasks.isNotEmpty()) Text(
            s.hoursPart(tasks.count { it.isDone }.let { if (it == 0) "0" else s.numeral(it) }, s.numeral(tasks.size)),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun JournalScreen(
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onNewEntry: (JournalKind, LocalDate?) -> Unit,
    onStartConfessionPrep: () -> Unit,
    initialDate: String? = null,
) {
    com.sinq.app.ui.journal.JournalAccess(onBack) {
        JournalScreenContent(onBack, onOpenEntry, onNewEntry, onStartConfessionPrep, initialDate)
    }
}
