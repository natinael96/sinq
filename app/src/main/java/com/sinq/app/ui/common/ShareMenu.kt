package com.sinq.app.ui.common

import com.sinq.app.ui.theme.Spacing
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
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
import kotlinx.coroutines.launch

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

/**
 * Compact reader toolbar for narrow screens. Font controls, optional display
 * toggles, and sharing live behind one overflow icon.
 */
@Composable
fun ReaderToolsMenu(
    fontStep: Int,
    maxFontStep: Int,
    onFontChange: (Int) -> Unit,
    shareEnabled: Boolean = true,
    sharePayload: (() -> SharePayload?)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    /** Opens a journal entry anchored to what is being read. */
    onWriteNote: (() -> Unit)? = null,
    onToggleReadingMode: (() -> Unit)? = null,
    readingMode: com.sinq.app.data.ReadingMode? = null,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var appearanceOpen by remember { mutableStateOf(false) }
    val readingFont by com.sinq.app.data.SettingsRepository.readingFont(context)
        .collectAsState(initial = com.sinq.app.data.ReadingFont.ABYSSINICA)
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

    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = s.more,
                modifier = Modifier.size(IconSize.medium),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(s.appearance) },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.AutoStories,
                        contentDescription = null,
                        modifier = Modifier.size(IconSize.medium),
                    )
                },
                onClick = {
                    open = false
                    appearanceOpen = true
                },
            )
            // Stays open while the size is stepped, so finding the right one is
            // a few taps in one place and not a trip through the menu for each.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = { onFontChange(fontStep - 1) },
                    enabled = fontStep > 0,
                    modifier = Modifier.semantics { contentDescription = s.textSmaller },
                ) { Text("A−", style = MaterialTheme.typography.titleSmall) }
                Text(
                    s.readingFontTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = { onFontChange(fontStep + 1) },
                    enabled = fontStep < maxFontStep,
                    modifier = Modifier.semantics { contentDescription = s.textLarger },
                ) { Text("A+", style = MaterialTheme.typography.titleMedium) }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                DropdownMenuItem(
                    text = { Text(secondaryActionLabel) },
                    onClick = {
                        open = false
                        onSecondaryAction()
                    },
                )
            }
            if (onWriteNote != null) {
                DropdownMenuItem(
                    text = { Text(s.writeAboutThis) },
                    onClick = {
                        open = false
                        onWriteNote()
                    },
                )
            }
            if (onToggleReadingMode != null) {
                DropdownMenuItem(
                    text = {
                        Text(when (readingMode) {
                            com.sinq.app.data.ReadingMode.VERTICAL -> s.readingModeVertical
                            com.sinq.app.data.ReadingMode.HORIZONTAL -> s.readingModeHorizontal
                            null -> s.readingModeToggle
                        })
                    },
                    onClick = {
                        open = false
                        onToggleReadingMode()
                    },
                )
            }
            if (sharePayload != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(s.copyAction) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    enabled = shareEnabled,
                    onClick = {
                        open = false
                        sharePayload()?.let { Sharing.copy(context, textOf(it), s) }
                    },
                )
                DropdownMenuItem(
                    text = { Text(s.shareAction) },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                    enabled = shareEnabled,
                    onClick = {
                        open = false
                        sharePayload()?.let { Sharing.share(context, textOf(it), it.title ?: it.kicker, s) }
                    },
                )
            }
        }
    }

    if (appearanceOpen) {
        ReaderAppearanceSheet(
            fontStep = fontStep,
            onFontStepChange = onFontChange,
            currentFont = readingFont,
            onFontChange = { newFont ->
                scope.launch { com.sinq.app.data.SettingsRepository.setReadingFont(context, newFont) }
            },
            readingMode = readingMode,
            onToggleReadingMode = onToggleReadingMode,
            onDismiss = { appearanceOpen = false },
        )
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
