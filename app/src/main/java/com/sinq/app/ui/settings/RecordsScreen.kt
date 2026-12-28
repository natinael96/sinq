package com.sinq.app.ui.settings

import com.sinq.app.data.UserDataRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.PrayerListRepository
import com.sinq.app.data.PenanceRepository
import com.sinq.app.data.OfferingRepository
import com.sinq.app.data.JournalLock
import com.sinq.app.data.HighlightRepository
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.reading.ReadingColumn
import java.time.ZoneId
import java.time.LocalDateTime
import java.time.Instant
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * መዝገብ — what the app keeps a record of, each row saying where it stands.
 *
 * A reminder is something that rings. A record is something that is kept. They
 * are different things and they are on different pages. With a journal
 * passphrase set, the lines about money, vows and ቀኖና say nothing.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun RecordsScreen(
    onBack: () -> Unit,
    onOpenTithe: () -> Unit,
    onOpenVows: () -> Unit,
    onOpenPenance: () -> Unit,
    onOpenMarks: () -> Unit,
    onOpenPrayerList: () -> Unit,
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = LocalDateTime.now()
    val name by SettingsRepository.profileName(context).collectAsState(initial = "")
    val christianName by SettingsRepository.christianName(context).collectAsState(initial = "")
    val lastBackupAt by SettingsRepository.lastBackupAt(context).collectAsState(initial = null)
    val locked by JournalLock.isLocked(context).collectAsState(initial = true)
    val entries by OfferingRepository.titheEntries(context).collectAsState(initial = null)
    val percent by OfferingRepository.tithePercent(context).collectAsState(initial = OfferingRepository.DEFAULT_TITHE_PERCENT)
    val currency by OfferingRepository.currency(context).collectAsState(initial = "")
    val vows by OfferingRepository.vows(context).collectAsState(initial = emptyList())
    val penances by PenanceRepository.penances(context).collectAsState(initial = emptyList())
    val people by PrayerListRepository.people(context).collectAsState(initial = emptyList())
    val bookmarks by UserDataRepository.bookmarks(context).collectAsState(initial = emptyList())
    val highlights by HighlightRepository.highlights(context).collectAsState(initial = emptyMap())

    val tithe = entries?.let { all ->
        val month = EthiopianDate.from(now.toLocalDate())
        val reckoning = OfferingRepository.reckon(OfferingRepository.inEthiopianMonth(all, month.year, month.month), percent)
        if (reckoning.owed > 0) s.titheLeftThisMonth(shortCents(reckoning.owed, currency.ifBlank { s.currencyDefault })) else null
    }
    val vow = vows.filter { it.remindsStill }.mapNotNull { nextRing(it.schedule, it.minute, now) }.minOrNull()
        ?.let { s.ringsNext(ringDay(it.toLocalDate(), now.toLocalDate(), s)) }
    val penance = penances.count { !it.settled }.takeIf { it > 0 }?.let { s.inProgress(it) }
    fun private(line: String?) = if (locked) s.hiddenByLock.takeIf { line != null } else line
    val marks = bookmarks.size + highlights.size
    val backup = lastBackupAt?.takeIf { it > 0L }?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(s.settingsGroupRecords, onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item {
                val row = Modifier.heightIn(min = 56.dp)
                RowGroup(
                    listOf(
                        { NavRow(s.titheTitle, onOpenTithe, row, subtitle = private(tithe), leadingIcon = Icons.Outlined.CardGiftcard) },
                        { NavRow(s.vowsTitle, onOpenVows, row, subtitle = private(vow), leadingIcon = Icons.Outlined.VolunteerActivism) },
                        { NavRow(s.penanceTitle, onOpenPenance, row, subtitle = private(penance), leadingIcon = Icons.Outlined.FavoriteBorder) },
                    ),
                    Modifier.padding(top = Spacing.xs),
                )
                SectionHeader(s.settingsGroupReading, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    listOf(
                        { NavRow(s.marksTitle, onOpenMarks, row, subtitle = marks.takeIf { it > 0 }?.let { s.bookmarksCountLine(it) }, leadingIcon = Icons.Outlined.Bookmarks) },
                        {
                            NavRow(
                                s.prayerListTitle, onOpenPrayerList, row, leadingIcon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                                subtitle = people.size.takeIf { it > 0 }?.let { s.prayerListCount(it) },
                            )
                        },
                    ),
                )
                SectionHeader(s.settingsGroupData, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    listOf(
                        { EditableRow(s.yourNameLabel, name, s.addName) { scope.launch { SettingsRepository.setProfileName(context, it) } } },
                        { EditableRow(s.christianNameLabel, christianName, s.addName) { scope.launch { SettingsRepository.setChristianName(context, it) } } },
                        { BackupRows(s) },
                    ),
                )
                if (lastBackupAt != null) Text(
                    backup?.let { s.backupLast(formatEthiopian(it, s)) } ?: s.backupNever,
                    style = MaterialTheme.typography.bodyMedium,
                    // Gold after a month: a copy that old would lose something by now.
                    color = if (backup != null && backup.isBefore(now.toLocalDate().minusDays(30))) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.md),
                )
            }
        }
    }
}
