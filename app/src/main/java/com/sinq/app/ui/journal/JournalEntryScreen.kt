package com.sinq.app.ui.journal

import com.sinq.app.ui.common.rememberUndo
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.common.Undo
import com.sinq.app.ui.common.SwipeToRemove
import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.ConfirmSheet
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.settings.rememberReminderSetup
import com.sinq.app.ui.settings.TimeDial
import com.sinq.app.reminders.ChecklistReminderScheduler
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.SnackbarHost
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.sinq.app.data.JournalRepository
import com.sinq.app.model.ChecklistItem
import com.sinq.app.model.ChecklistParser
import com.sinq.app.model.JournalEntry
import com.sinq.app.model.JournalKind
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** How long typing must pause before the entry is written. */
private const val AUTOSAVE_DELAY_MS = 1000L

/**
 * Writing, or re-reading, one entry.
 *
 * There is no Save button: the entry saves itself a moment after you stop
 * typing, and again as the screen closes. A tick in the header says when it is
 * safely down — without that, "is this saved?" is a question the screen gives
 * no way to answer, which is worse than a button would have been.
 *
 * An entry left blank is deleted rather than stored, so the month view never
 * claims a day was written on when it was not.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun JournalEntryScreenContent(
    editor: JournalEditorState,
    entryId: String?,
    initialKind: JournalKind,
    confessionOnly: Boolean,
    anchorRoute: String?,
    anchorLabel: String?,
    onBack: () -> Unit,
    /** Opens the passage the entry was written about. */
    onOpenAnchor: (route: String) -> Unit,
    onOpenPenance: () -> Unit,
    targetDate: LocalDate? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current

    // No screenshots, and nothing in the recents thumbnail.
    SecureScreen()

    var entry by editor::entry
    var body by editor::body
    var kind by editor::kind
    var deleting by remember { mutableStateOf(false) }
    var absolving by remember { mutableStateOf(false) }
    var penancePrompt by remember { mutableStateOf(false) }
    // A draft opened from the month is as private, and is discharged the same way.
    val confession = confessionOnly || kind == JournalKind.CONFESSION_DRAFT

    var loadFailed by remember { mutableStateOf(false) }
    var loadAttempt by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // Load an existing entry, or mint a draft stamped with today's Church day.
    LaunchedEffect(entryId, loadAttempt) {
        if (entry != null) return@LaunchedEffect
        loadFailed = false
        try {
            val isTargetFuture = targetDate != null && targetDate.isAfter(LocalDate.now())
            val effectiveInitialKind = if (isTargetFuture) JournalKind.CHECKLIST else initialKind
            val loaded = if (entryId != null) {
                JournalRepository.byId(context, entryId) ?: error("Entry no longer exists")
            } else (if (confessionOnly) JournalRepository.latestConfessionDraft(context) else null) ?: JournalRepository.draft(
                context = context,
                date = targetDate ?: LocalDate.now(),
                kind = effectiveInitialKind,
                anchorRoute = anchorRoute,
                anchorLabel = anchorLabel,
            )
            entry = loaded
            body = loaded.body
            kind = if (loaded.localDate?.isAfter(LocalDate.now()) == true) JournalKind.CHECKLIST else loaded.kind
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { loadFailed = true }
    }

    // Saved a second after typing stops, so nothing depends on leaving the
    // screen cleanly: switching apps, a crash, or the system killing the
    // process all leave the text on disk. `saved` drives the header, because a
    // journal that saves invisibly is indistinguishable from one that does not.
    var saved by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var saveAttempt by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(entry, body, kind, saveAttempt) {
        val current = entry ?: return@LaunchedEffect
        if (body.trim() == current.body && kind == current.kind) return@LaunchedEffect
        saved = false
        delay(AUTOSAVE_DELAY_MS)
        saveFailed = false
        try {
            JournalRepository.save(context, current.copy(body = body.trim(), kind = kind))
            entry = current.copy(body = body.trim(), kind = kind)
            saved = true
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { saveFailed = true }
    }

    // The last write, as the screen goes. It must NOT use the screen's own
    // scope: Compose cancels a rememberCoroutineScope at exactly the moment
    // onDispose runs, so a save launched there raced the cancellation and could
    // lose the final keystrokes. saveDetached hands it to a process-lived scope.
    val latestBody by rememberUpdatedState(body)
    val latestKind by rememberUpdatedState(kind)
    val latestEntry by rememberUpdatedState(entry)
    DisposableEffect(Unit) {
        onDispose {
            val current = editor.entry ?: return@onDispose
            JournalRepository.saveDetached(
                context,
                current.copy(body = editor.body.trim(), kind = editor.kind),
            )
        }
    }

    val loaded = entry
    val undo = rememberUndo()
    val focus = remember { FocusRequester() }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = {
            SinqTopBar(
                title = if (confession) s.confessionPrepTitle else loaded?.localDate?.let { formatEthiopian(it, s) } ?: s.journalTitle,
                subtitle = when {
                    loaded == null || saveFailed || body.isBlank() -> null
                    saved || body.trim() == loaded.body -> s.entrySaved
                    else -> s.entrySaving
                },
                // The fast the day carried, in the app's gold accent
                accentLine = if (confession) null else loaded?.context?.fast,
                onBack = onBack,
                actions = {
                    if (loaded != null && (entryId != null || body.isNotBlank())) {
                        OverflowMenu(listOf(MenuAction(s.delete, Icons.Outlined.Delete) { deleting = true }))
                    }
                },
            )
        },
        bottomBar = {
            if (confession && body.isNotBlank()) PageActions {
                SinqSoftButton(onClick = { absolving = true }, modifier = Modifier.weight(1f)) { Text(s.confessionAbsolveAction) }
            }
        },
    ) { inner ->
        if (loaded == null) {
            if (loadFailed) com.sinq.app.ui.common.StatePanel(
                title = s.contentUnavailable, actionLabel = s.retryAction,
                onAction = { loadAttempt++ }, modifier = Modifier.padding(inner),
            ) else if (!penancePrompt) com.sinq.app.ui.common.LoadingPanel(Modifier.padding(inner))
            return@Scaffold
        }
        Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen, vertical = Spacing.md),
            ) {
                val date = loaded.localDate ?: targetDate ?: LocalDate.now()
                if (saveFailed) RowGroup(
                    listOf {
                        ListRow(s.entrySaveFailed, Modifier.heightIn(min = 56.dp)) {
                            TextButton(onClick = { saveAttempt++ }) { Text(s.retryAction) }
                        }
                    },
                    Modifier.padding(bottom = Spacing.md),
                )
                // The passage this was written about, as a way back to it.
                if (!confession) loaded.anchorLabel?.let { label ->
                    RowGroup(
                        listOf {
                            loaded.anchorRoute?.let { route -> NavRow(label, { onOpenAnchor(route) }, leadingIcon = Icons.Outlined.AutoStories) }
                                ?: ListRow(label, leadingIcon = Icons.Outlined.AutoStories)
                        },
                        Modifier.padding(bottom = Spacing.md),
                    )
                }
                if (!confessionOnly) Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    val plannable = date.isAfter(LocalDate.now())
                    JournalKind.entries
                        // A day that has not come holds only what is to be done on it.
                        .filter { if (plannable) it.hasTasks else it != JournalKind.PASSAGE || loaded.anchorLabel != null || kind == it }
                        .forEach { choice ->
                            SelectPill(kindName(choice, s), kind == choice, {
                                if (kind.hasTasks && !choice.hasTasks) {
                                    // The words stay; the ticks and bells belong to a list.
                                    val (tasks, note) = ChecklistParser.parse(body)
                                    ChecklistReminderScheduler.sync(context, loaded.id, before = tasks, after = emptyList(), date = date)
                                    body = (tasks.map { it.text } + note).filter { it.isNotBlank() }.joinToString("\n")
                                }
                                kind = choice
                            })
                        }
                }
                // Said plainly, because it is the one kind whose handling the
                // person needs to be able to rely on.
                if (confession) Row(Modifier.padding(bottom = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(IconSize.medium))
                    Text(
                        s.confessionPrivateLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
                if (!confession && kind.hasTasks) ChecklistEditor(body, { body = it }, undo, loaded.id, date, kind == JournalKind.KENONA)
                else {
                    PageField(body, { body = it }, if (confession) s.noteAction else s.entryBodyHint, Modifier.focusRequester(focus).heightIn(min = 320.dp))
                    // A blank page is opened to be written on at once.
                    LaunchedEffect(loaded.id) { if (body.isEmpty()) runCatching { focus.requestFocus() } }
                }
            }
        }
    }

    if (deleting) ConfirmSheet(s.delete, s.deleteEntryConfirm, s.delete, onDismiss = { deleting = false }) {
        val id = loaded?.id
        // Clear the body first so the save-on-dispose cannot write
        // the entry back after the delete has run.
        body = ""
        entry = null
        scope.launch {
            if (id != null) JournalRepository.delete(context, id)
            onBack()
        }
    }
    if (absolving) ConfirmSheet(s.confessionAbsolveAction, s.confessionAbsolvedConfirm, s.confessionAbsolveAction, onDismiss = { absolving = false }) {
        // Raised before the page is emptied, so nothing in between looks like loading.
        penancePrompt = true
        body = ""
        entry = null
        scope.launch { JournalRepository.absolveConfession(context) }
    }
    // The one moment a ቀኖና is fresh in hand is on the way home from
    // confessing, so it is offered here and nowhere else.
    if (penancePrompt) SinqSheet(s.penanceTitle, onDismiss = { onBack() }) {
        Text(s.confessionPrepPenancePrompt, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xl), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SinqSoftButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text(s.laterButton) }
            SinqPrimaryButton(onClick = onOpenPenance, modifier = Modifier.weight(1f)) { Text(s.penanceTitle) }
        }
    }
}

/** The page itself: no box around the words, only the words. */
@Composable
private fun PageField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground)
    BasicTextField(
        value, onChange, modifier.fillMaxWidth(), textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { field ->
            Box {
                if (value.isEmpty()) Text(hint, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                field()
            }
        },
    )
}

@Composable
fun JournalEntryScreen(
    entryId: String?,
    initialKind: JournalKind,
    anchorRoute: String?,
    anchorLabel: String?,
    onBack: () -> Unit,
    onOpenAnchor: (String) -> Unit,
    onOpenPenance: () -> Unit = {},
    confessionOnly: Boolean = false,
    targetDate: LocalDate? = null,
) {
    val isTargetFuture = targetDate != null && targetDate.isAfter(LocalDate.now())
    val effectiveKind = if (isTargetFuture) JournalKind.CHECKLIST else initialKind
    // Keep the draft in memory while the private UI is removed on relock.
    val editor = androidx.compose.runtime.saveable.rememberSaveable(entryId,
        saver = androidx.compose.runtime.saveable.Saver<JournalEditorState, String>(
            save = { state -> state.entry?.copy(body = state.body, kind = state.kind)?.let {
                kotlinx.serialization.json.Json.encodeToString(JournalEntry.serializer(), it)
            }.orEmpty() },
            restore = { encoded -> JournalEditorState(effectiveKind).apply {
                if (encoded.isNotEmpty()) {
                    entry = kotlinx.serialization.json.Json.decodeFromString(JournalEntry.serializer(), encoded)
                    body = entry!!.body; kind = entry!!.kind
                }
            } },
        ),
    ) { JournalEditorState(effectiveKind) }
    com.sinq.app.ui.journal.JournalAccess(onBack) {
        JournalEntryScreenContent(editor, entryId, effectiveKind, confessionOnly, anchorRoute, anchorLabel, onBack, onOpenAnchor, onOpenPenance, targetDate)
    }
}

private class JournalEditorState(initialKind: JournalKind) {
    var entry by mutableStateOf<JournalEntry?>(null)
    var body by mutableStateOf("")
    var kind by mutableStateOf(initialKind)
}

/** Things to do, ticked as they are done: type one and press enter for the next. */
@Composable
private fun ChecklistEditor(body: String, onBodyChange: (String) -> Unit, undo: Undo, entryId: String, entryDate: LocalDate, isKenona: Boolean) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val s = LocalStrings.current
    val setup = rememberReminderSetup(exact = true)
    val latest by rememberUpdatedState(body)
    val (items, note) = remember(body) { ChecklistParser.parse(body) }
    var draft by rememberSaveable { mutableStateOf("") }
    var timing by rememberSaveable { mutableStateOf<Int?>(null) }

    // Every change to the list goes through here, so the alarms always follow it.
    fun commit(change: (List<ChecklistItem>) -> List<ChecklistItem>) {
        val (before, words) = ChecklistParser.parse(latest)
        val after = change(before)
        onBodyChange(ChecklistParser.serialize(after, words))
        ChecklistReminderScheduler.sync(context, entryId, before = before, after = after, date = entryDate)
    }
    fun add(text: String) = commit { it + ChecklistItem(text) }

    if (items.isNotEmpty()) RowGroup(
        items.mapIndexed { index, item ->
            {
                SwipeToRemove(onRemove = {
                    undo.run(s.removedNotice(item.text), undo = { commit { now -> now.toMutableList().apply { add(index.coerceAtMost(size), item) } } }) {
                        commit { now -> now.filterIndexed { i, _ -> i != index } }
                    }
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).heightIn(min = 56.dp).toggleable(item.isDone, role = Role.Checkbox) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                commit { now -> now.mapIndexed { i, it -> if (i == index) it.copy(isDone = !it.isDone) else it } }
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (item.isDone) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null,
                                tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(IconSize.medium),
                            )
                            Column(Modifier.padding(start = Spacing.md, top = Spacing.xs, bottom = Spacing.xs)) {
                                Text(
                                    item.text, style = MaterialTheme.typography.bodyLarge,
                                    color = if (item.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                )
                                if (item.scheduledHour != null) Text(
                                    clockTime(minuteOf(item.scheduledHour), s.isAmharic),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(onClick = { timing = index }) {
                            Icon(
                                if (item.hasReminder) Icons.Outlined.NotificationsActive else Icons.Outlined.Notifications,
                                contentDescription = "${s.remindMe}፣ ${item.text}፣ ${if (item.hasReminder) s.checklistAlarmOn else s.checklistAlarmOff}",
                                tint = if (item.hasReminder) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(IconSize.medium),
                            )
                        }
                    }
                }
            }
        },
        Modifier.padding(bottom = Spacing.md),
    )
    SoftField(
        draft, { draft = it }, s.checklistAddItemHint, Modifier.fillMaxWidth(), leadingIcon = Icons.Outlined.Add,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        // The keyboard stays up, so a whole list can be typed in one go.
        keyboardActions = KeyboardActions(onDone = { if (draft.isNotBlank()) { add(draft.trim()); draft = "" } }),
    )
    // Suggestions are a way to begin, not a second list to read past.
    if (isKenona && items.isEmpty()) Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        listOf(
            s.kenonaPresetMetanias, s.kenonaPresetWudase, s.kenonaPresetPsalter,
            s.kenonaPresetHours, s.kenonaPresetKirielayson, s.kenonaPresetSynaxarium,
        ).forEach { SelectPill(it, false, { add(it) }) }
    }
    PageField(
        note, { words -> onBodyChange(ChecklistParser.serialize(items, words)) }, s.checklistNotesHint,
        Modifier.padding(top = Spacing.xl).heightIn(min = 120.dp),
    )
    timing?.let { index ->
        val item = items.getOrNull(index) ?: return@let
        fun set(change: ChecklistItem.() -> ChecklistItem) = commit { now -> now.mapIndexed { i, it -> if (i == index) it.change() else it } }
        TaskTimeSheet(
            item, onDismiss = { timing = null },
            onClear = { timing = null; set { copy(scheduledHour = null, hasReminder = false) } },
        ) { minute ->
            timing = null
            set { copy(scheduledHour = "%02d:%02d".format(java.util.Locale.ROOT, minute / 60, minute % 60), hasReminder = true) }
            setup()
        }
    }
}

private fun minuteOf(scheduledHour: String?): Int = ChecklistReminderScheduler.resolveTime(scheduledHour).toSecondOfDay() / 60

/** When one task rings: at one of the four hours of prayer, or at a time of its own. */
@Composable
private fun TaskTimeSheet(item: ChecklistItem, onDismiss: () -> Unit, onClear: () -> Unit, onSave: (Int) -> Unit) {
    val s = LocalStrings.current
    var at by rememberSaveable { mutableIntStateOf(minuteOf(item.scheduledHour)) }
    SinqSheet(item.text, onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            listOf(6 to s.checklistHourMorning, 12 to s.checklistHourNoon, 18 to s.checklistHourVespers, 21 to s.checklistHourCompline)
                .forEach { (hour, label) -> SelectPill(label.substringBefore(" ("), at == hour * 60, { at = hour * 60 }) }
        }
        TimeDial(at, s) { at = it }
        SinqPrimaryButton(onClick = { onSave(at) }, modifier = Modifier.fillMaxWidth().padding(top = Spacing.lg)) { Text(s.save) }
        if (item.scheduledHour != null || item.hasReminder) {
            TextButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) { Text(s.taskNoReminder) }
        }
    }
}
