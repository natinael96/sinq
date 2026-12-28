package com.sinq.app.ui.common

import androidx.compose.material.icons.outlined.Report
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize

/**
 * The share affordance used in readers: copy and share as text.
 *
 * [payload] is a producer, not a value: the passage is assembled only when the
 * user actually picks an action, so scrolling a long reader never pays for it.
 */
@Composable
fun ShareMenuAction(
    enabled: Boolean = true,
    payload: () -> SharePayload?,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    var open by remember { mutableStateOf(false) }
    val format by com.sinq.app.data.SettingsRepository.copyFormat(context)
        .collectAsState(initial = CopyFormat())
    fun textOf(p: SharePayload): String = PassageFormat.text(
        Passage(
            verses = listOf(null to p.body),
            citation = p.title ?: p.kicker,
            edition = p.dateLabel,
        ),
        format,
    )

    Box {
        IconButton(onClick = { open = true }, enabled = enabled) {
            Icon(
                Icons.Outlined.Share,
                contentDescription = s.shareAction,
                modifier = Modifier.size(IconSize.medium),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuItem(s.copyAction, Icons.Outlined.ContentCopy) {
                open = false
                payload()?.let { Sharing.copy(context, textOf(it), s) }
            }
            MenuItem(s.shareAction, Icons.Outlined.Share) {
                open = false
                payload()?.let { Sharing.share(context, textOf(it), it.title ?: it.kicker, s) }
            }
        }
    }
}

/** One language or edition a reader can be switched to, and why not where it cannot. */
class ReaderEdition(
    val label: String,
    val selected: Boolean,
    val unavailable: String? = null,
    val onSelect: () -> Unit,
)

/**
 * What every reader's bar carries: how the text looks, and ⋮ for the rest,
 * always in one order — language, what is this reader's own, note, share.
 */
@Composable
fun ReaderToolsMenu(
    editions: List<ReaderEdition> = emptyList(),
    /** What only this reader offers. */
    actions: List<MenuAction> = emptyList(),
    shareEnabled: Boolean = true,
    sharePayload: (() -> SharePayload?)? = null,
    /** Opens a journal entry anchored to what is being read. */
    onWriteNote: (() -> Unit)? = null,
    onToggleReadingMode: (() -> Unit)? = null,
    readingMode: com.sinq.app.data.ReadingMode? = null,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    var open by remember { mutableStateOf(false) }
    var appearanceOpen by remember { mutableStateOf(false) }
    val format by com.sinq.app.data.SettingsRepository.copyFormat(context)
        .collectAsState(initial = CopyFormat())
    fun textOf(payload: SharePayload): String = PassageFormat.text(
        Passage(
            verses = listOf(null to payload.body),
            citation = payload.title ?: payload.kicker,
            edition = payload.dateLabel,
        ),
        format,
    )

    IconButton(onClick = { appearanceOpen = true }) {
        Icon(Icons.Outlined.FormatSize, contentDescription = s.textAppearance, modifier = Modifier.size(IconSize.medium))
    }
    if (editions.size > 1 || actions.isNotEmpty() || sharePayload != null || onWriteNote != null) Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = s.more,
                modifier = Modifier.size(IconSize.medium),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (editions.size > 1) {
                editions.forEach { edition ->
                    DropdownMenuItem(
                        modifier = Modifier.semantics { selected = edition.selected },
                        text = {
                            androidx.compose.foundation.layout.Column {
                                Text(
                                    edition.label,
                                    color = if (edition.selected) MaterialTheme.colorScheme.secondary else androidx.compose.ui.graphics.Color.Unspecified,
                                )
                                edition.unavailable?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            }
                        },
                        trailingIcon = if (edition.selected) ({
                            Icon(
                                Icons.Outlined.Check, contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(IconSize.small),
                            )
                        }) else null,
                        enabled = edition.unavailable == null,
                        onClick = {
                            open = false
                            if (!edition.selected) edition.onSelect()
                        },
                    )
                }
                HorizontalDivider()
            }
            actions.forEach { action ->
                MenuItem(action.label, action.icon) {
                    open = false
                    action.onClick()
                }
            }
            if (onWriteNote != null) {
                MenuItem(s.writeAboutThis, Icons.Outlined.EditNote) {
                    open = false
                    onWriteNote()
                }
            }
            if (sharePayload != null) {
                MenuItem(s.copyAction, Icons.Outlined.ContentCopy, shareEnabled) {
                    open = false
                    sharePayload()?.let { Sharing.copy(context, textOf(it), s) }
                }
                MenuItem(s.shareAction, Icons.Outlined.Share, shareEnabled) {
                    open = false
                    sharePayload()?.let { Sharing.share(context, textOf(it), it.title ?: it.kicker, s) }
                }
                MenuItem(s.reportMistake, Icons.Outlined.Report, shareEnabled) {
                    open = false
                    sharePayload()?.let { reportMistake(context, listOfNotNull(it.kicker, it.title, it.dateLabel).distinct().joinToString(" · "), s) }
                }
            }
        }
    }

    if (appearanceOpen) {
        ReaderAppearanceSheet(readingMode, onToggleReadingMode, onDismiss = { appearanceOpen = false })
    }
}

@Composable
private fun MenuItem(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize.medium)) },
        enabled = enabled,
        onClick = onClick,
    )
}
