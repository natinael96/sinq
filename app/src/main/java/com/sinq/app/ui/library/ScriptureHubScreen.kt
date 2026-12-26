package com.sinq.app.ui.library

import androidx.compose.runtime.getValue
import com.sinq.app.ui.common.numeral
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont

/**
 * ፹፩ዱ ቅዱሳት መጻሕፍት (The 81 Books of the Ethiopian Orthodox Tewahedo Church).
 *
 * The canon is counted as eighty-one; the bundle holds more files than that,
 * because several books the canon counts inside another open on their own. The
 * page says both, and takes its numbers from the bundle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptureHubScreen(
    onSearch: () -> Unit,
    onBack: () -> Unit,
    onOpenOldTestament: () -> Unit,
    onOpenNewTestament: () -> Unit,
    onOpenPsalms: () -> Unit,
    onContinue: (bookKey: String) -> Unit = {},
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val booksLoad = com.sinq.app.ui.common.rememberContentLoad { com.sinq.app.data.ScriptureRepository.books(context) }
    val books = booksLoad.value.orEmpty()
    // Counted from the bundle, exactly as the two lists behind these cards count.
    val otCount = books.count { inTestament(it, "old") }
    val ntCount = books.count { inTestament(it, "new") }
    val last by androidx.compose.runtime.produceState<com.sinq.app.data.UserDataRepository.ReaderPosition?>(null) {
        value = com.sinq.app.data.UserDataRepository.readerPosition(
            context, com.sinq.app.data.UserDataRepository.LAST_SCRIPTURE,
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.scripturesTitle,
                subtitle = books.size.takeIf { it > 0 }?.let(s::scriptureHubSubtitle),
                onBack = onBack,
                actions = {
                    IconButton(onClick = onSearch) {
                        Icon(
                            Icons.Outlined.Search,
                            contentDescription = s.tabSearch,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            last?.let { place ->
                val name = if (place.sectionId == "psalms") s.psalterTitle
                else books.firstOrNull { it.key == place.sectionId }?.let { if (s.isAmharic) it.nameAm else it.nameEn }
                if (name != null) item(key = "continue") {
                    SinqCard(accented = true, contentPadding = PaddingValues(horizontal = Spacing.lg)) {
                        com.sinq.app.ui.common.NavRow(
                            title = s.continueReading,
                            subtitle = "$name ${s.numeral(place.index)}",
                            onClick = { onContinue(place.sectionId) },
                        )
                    }
                }
            }
            item {
                SectionHeader(
                    text = s.bibleTitle,
                    modifier = Modifier.padding(bottom = Spacing.xs),
                )
            }

            // ── ብሉይ ኪዳን (Old Testament) ──────────────────────────────────────────
            item {
                ScriptureCodexCard(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    countGe = geezNumeral(otCount),
                    countLabel = s.scriptureBooksCount(otCount),
                    title = s.oldTestamentLabel,
                    subtitle = s.oldTestamentDesc,
                    editionTag = s.amharicEdition,
                    onClick = onOpenOldTestament,
                )
            }

            // ── ሐዲስ ኪዳን (New Testament) ──────────────────────────────────────────
            item {
                ScriptureCodexCard(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    countGe = geezNumeral(ntCount),
                    countLabel = s.scriptureBooksCount(ntCount),
                    title = s.newTestamentLabel,
                    subtitle = s.newTestamentDesc,
                    editionTag = s.amharicEdition,
                    onClick = onOpenNewTestament,
                )
            }

            item {
                Spacer(Modifier.height(Spacing.sm))
                SectionHeader(
                    text = s.psalterHubHeader,
                    modifier = Modifier.padding(bottom = Spacing.xs),
                )
            }

            // ── መዝሙረ ዳዊት (150 Psalms + 15 Canticles) ──────────────────────
            item {
                ScriptureCodexCard(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    countGe = "፻፶",
                    countLabel = s.psalmsCount,
                    title = s.psalterTitle,
                    subtitle = s.psalterHubDesc,
                    editionTag = "${s.amharicEdition} · ${s.geezEdition}",
                    onClick = onOpenPsalms,
                )
            }

            // ── Canonical Tradition Summary Note ─────────────────────────────
            item {
                Spacer(Modifier.height(Spacing.sm))
                if (books.isNotEmpty()) CanonNoticeCard(s.canonNote(books.size))
                Spacer(Modifier.height(Spacing.xl))
            }
        }
    }
}

@Composable
private fun ScriptureCodexCard(
    icon: ImageVector,
    countGe: String,
    countLabel: String,
    title: String,
    subtitle: String,
    editionTag: String,
    onClick: () -> Unit,
) {
    SinqCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Ge'ez Numeral Codex Emblem
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                        shape = MaterialTheme.shapes.medium,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = countGe,
                    style = MaterialTheme.typography.titleMedium.inReadingFont(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.inReadingFont(),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(Spacing.xs))
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelSmall.inReadingFont(),
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(Modifier.height(2.dp))

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.inReadingFont(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = editionTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(IconSize.small),
            )
        }
    }
}

@Composable
private fun CanonNoticeCard(note: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = "✝",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall.inReadingFont(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = MaterialTheme.typography.bodySmall.lineHeight * 1.25f,
            )
        }
    }
}
