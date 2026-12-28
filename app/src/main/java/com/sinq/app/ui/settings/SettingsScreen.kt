@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sinq.app.ui.settings


import com.sinq.app.ui.common.SinqCard
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.sinq.app.data.SettingsRepository
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.theme.Spacing
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch



@Composable
internal fun EditableRow(
    label: String,
    value: String,
    emptyLabel: String,
    onSave: (String) -> Unit,
) {
    val s = com.sinq.app.ui.strings.LocalStrings.current
    var editing by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable { editing = true }
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.weight(1f))
        Text(
            text = value.ifBlank { emptyLabel },
            style = MaterialTheme.typography.bodyMedium,
            color = if (value.isBlank()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
    if (editing) com.sinq.app.ui.common.TextSheet(label, value, emptyLabel, onDismiss = { editing = false }) {
        onSave(it)
        editing = false
    }
}

@Composable
internal fun BackupRows(s: com.sinq.app.ui.strings.Strings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Headline plus an explanation. A failed backup or a rejected file has to
    // say what happened AND that nothing of the user's was lost — that second
    // half is the one people actually need.
    var message by remember { mutableStateOf<Pair<String, String?>?>(null) }
    // The file the user chose, held while they confirm the preview.
    var pending by remember { mutableStateOf<android.net.Uri?>(null) }
    var preview by remember { mutableStateOf<com.sinq.app.data.BackupRepository.Summary?>(null) }
    // What to write, chosen before the file dialog opens. A backup is no longer
    // all-or-nothing: it can now carry money and the journal, and neither
    // should ride along unasked.
    var choosing by remember { mutableStateOf(false) }
    var selection by androidx.compose.runtime.saveable.rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.listSaver(
            save = { listOf(it.habits, it.bookmarks, it.highlights, it.prayerList, it.setup, it.offerings, it.journal) },
            restore = { com.sinq.app.data.BackupRepository.Selection(it[0], it[1], it[2], it[3], it[4], it[5], it[6]) },
        ),
    ) { mutableStateOf(com.sinq.app.data.BackupRepository.Selection()) }
    var askingPassphrase by remember { mutableStateOf(false) }
    val journalLocked by com.sinq.app.data.JournalLock.isLocked(context)
        .collectAsState(initial = true)

    val createDoc = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val today = java.time.LocalDate.now().toString()
            val ok = com.sinq.app.data.BackupRepository.writeTo(context, uri, today, selection)
            if (ok) SettingsRepository.setLastBackupAt(context, System.currentTimeMillis())
            message = if (ok) s.backupSaved to null else s.backupFailed to s.backupFailedBody
        }
    }

    val openDoc = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val summary = com.sinq.app.data.BackupRepository.peek(context, uri)
            if (summary == null) {
                message = s.restoreFailed to s.restoreFailedBody
            } else {
                pending = uri
                preview = summary
            }
        }
    }

    NavRow(
        s.backupExport,
        onClick = { choosing = true },
        leadingIcon = Icons.Outlined.Upload,
    )
    NavRow(
        s.backupImport,
        onClick = { openDoc.launch(arrayOf("application/json", "text/plain", "*/*")) },
        leadingIcon = Icons.Outlined.Download,
    )
    if (com.sinq.app.data.BackupRepository.hasSafetyNetBackup(context)) {
        NavRow(
            title = s.restorePreviousState,
            subtitle = s.restorePreviousStateDesc,
            onClick = {
                scope.launch {
                    val ok = com.sinq.app.data.BackupRepository.restorePreviousState(context)
                    message = if (ok) s.safetyBackupRestored to null else s.restoreFailed to s.restoreFailedBody
                }
            },
            leadingIcon = Icons.Outlined.RestartAlt,
        )
    }

    // Preview: what's in the file, and what a restore would actually add.
    val summary = preview
    if (summary != null) {
        fun restore(replaceAll: Boolean) {
            val uri = pending
            preview = null
            pending = null
            if (uri != null) scope.launch {
                val ok = com.sinq.app.data.BackupRepository.restore(context, uri, replaceAll = replaceAll)
                message = if (ok) s.restoreDone to null else s.restoreFailed to s.restoreFailedBody
            }
        }
        com.sinq.app.ui.common.SinqSheet(s.restorePreviewTitle, { preview = null; pending = null }) {
            val quiet = MaterialTheme.colorScheme.onSurfaceVariant
            if (summary.created.isNotBlank()) Text(s.backupCreated(summary.created), style = MaterialTheme.typography.bodyMedium, color = quiet)
            SinqCard(Modifier.fillMaxWidth().padding(vertical = Spacing.md)) {
                Text(s.backupContains(summary.days, summary.bookmarks, summary.highlights))
                Text("${s.exportSectionPrayerList}: ${summary.prayerPeople}")
                Text("${s.exportSectionJournal}: ${summary.journalEntries}")
                Text("${s.exportSectionOfferings}: ${summary.offeringEntries}")
                Text("${s.readingTitle}: ${summary.readChapters}")
                if (summary.hasSetup) Text(s.exportSectionSetup)
                Text(s.restoreWillAdd(summary.newDays, summary.newBookmarks), color = MaterialTheme.colorScheme.secondary)
            }
            Text(s.restoreMergeNote, style = MaterialTheme.typography.bodyMedium, color = quiet)
            com.sinq.app.ui.common.SinqPrimaryButton({ restore(replaceAll = false) }, Modifier.fillMaxWidth().padding(top = Spacing.lg)) { Text(s.restoreOptionMerge) }
            com.sinq.app.ui.common.SinqDestructiveButton({ restore(replaceAll = true) }, Modifier.fillMaxWidth().padding(top = Spacing.sm)) { Text(s.restoreOptionReplace) }
        }
    }

    fun launchWriter() = createDoc.launch(com.sinq.app.data.BackupRepository.defaultBackupFilename())

    if (choosing) {
        ExportPickerDialog(
            s = s,
            selection = selection,
            onSelection = { selection = it },
            onDismiss = { choosing = false },
            onConfirm = {
                choosing = false
                // Including the journal means proving it is yours first. The
                // gate protects the act, not the file — the file is plaintext,
                // which the dialog says in as many words.
                if (selection.journal && journalLocked) askingPassphrase = true else launchWriter()
            },
        )
    }

    if (askingPassphrase) {
        com.sinq.app.ui.journal.PassphrasePrompt(
            title = s.exportSectionJournal,
            body = s.exportJournalWarning,
            onDismiss = { askingPassphrase = false },
            onVerified = {
                askingPassphrase = false
                launchWriter()
            },
        )
    }

    message?.let { (headline, detail) ->
        com.sinq.app.ui.common.SinqSheet(headline, { message = null }) {
            if (detail != null) Text(detail, Modifier.padding(bottom = Spacing.lg), style = MaterialTheme.typography.bodyLarge)
            com.sinq.app.ui.common.SinqPrimaryButton({ message = null }, Modifier.fillMaxWidth()) { Text(s.ok) }
        }
    }
}

/**
 * What goes into the backup file.
 *
 * Everything is on by default except the journal, which has to be asked for:
 * a backup gets mailed to oneself and handed to relatives, and the journal is
 * the one thing in the app whose accidental inclusion would be a real harm.
 */
@Composable
private fun ExportPickerDialog(
    s: com.sinq.app.ui.strings.Strings,
    selection: com.sinq.app.data.BackupRepository.Selection,
    onSelection: (com.sinq.app.data.BackupRepository.Selection) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val rows = listOf<Triple<String, Boolean, (Boolean) -> com.sinq.app.data.BackupRepository.Selection>>(
        Triple(s.exportSectionHabits, selection.habits) { selection.copy(habits = it) },
        Triple(s.exportSectionBookmarks, selection.bookmarks) { selection.copy(bookmarks = it) },
        Triple(s.exportSectionHighlights, selection.highlights) { selection.copy(highlights = it) },
        Triple(s.exportSectionPrayerList, selection.prayerList) { selection.copy(prayerList = it) },
        Triple(s.exportSectionSetup, selection.setup) { selection.copy(setup = it) },
        Triple(s.exportSectionOfferings, selection.offerings) { selection.copy(offerings = it) },
        Triple(s.exportSectionJournal, selection.journal) { selection.copy(journal = it) },
    )
    val anyChosen = rows.any { it.second }
    com.sinq.app.ui.common.SinqSheet(s.exportChooseTitle, onDismiss) {
        Text(s.exportChooseBody, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        com.sinq.app.ui.common.RowGroup(
            rows.map { (label, checked, toggle) -> { com.sinq.app.ui.common.ToggleRow(label, checked, { onSelection(toggle(it)) }) } },
            Modifier.padding(vertical = Spacing.md),
        )
        val warning = when {
            !anyChosen -> s.exportNothingChosen
            selection.journal -> s.exportJournalWarning
            else -> null
        }
        if (warning != null) Text(
            warning, Modifier.padding(bottom = Spacing.md),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
        )
        com.sinq.app.ui.common.SinqPrimaryButton(onConfirm, Modifier.fillMaxWidth(), enabled = anyChosen) { Text(s.backupExport) }
    }
}

/**
 * A nightly window in which every reminder stays silent.
 * Configured directly on the split button/card without expanding sub-rows.
 */

@Composable
internal fun SettingsRadioRow(
    label: String,
    selected: Boolean,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.small).selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(Spacing.sm))
        Column(Modifier.weight(1f).padding(vertical = Spacing.sm)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
/** Four honest previews; each sample is rendered in the font it selects. */
