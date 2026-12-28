package com.sinq.app.ui.library

import androidx.compose.material.icons.outlined.Info
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.RowGroup
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import com.sinq.app.data.UserDataRepository
import androidx.compose.runtime.getValue
import com.sinq.app.ui.common.numeral
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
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
    onOpenChapter: (bookKey: String, chapter: Int) -> Unit = { _, _ -> },
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val booksLoad = com.sinq.app.ui.common.rememberContentLoad { com.sinq.app.data.ScriptureRepository.books(context) }
    val books = booksLoad.value.orEmpty()
    // Counted from the bundle, exactly as the two lists behind these cards count.
    val otCount = books.count { inTestament(it, "old") }
    val ntCount = books.count { inTestament(it, "new") }
    val places by UserDataRepository.positions(context).collectAsState(initial = null)
    val recent by UserDataRepository.recentChapters(context).collectAsState(initial = emptyList())
    val last = places?.get(UserDataRepository.LAST_SCRIPTURE)
    var canonOpen by rememberSaveable { mutableStateOf(false) }
    fun nameOf(key: String): String? = if (key == "psalms") s.psalterTitle
    else books.firstOrNull { it.key == key }?.let { if (s.isAmharic) it.nameAm else it.nameEn }
    fun chaptersOf(key: String): Int = if (key == "psalms") 150 else books.firstOrNull { it.key == key }?.chapters ?: 0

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
            // Where the reading was left; on a first visit, a place to begin.
            if (places != null && books.isNotEmpty()) item(key = "continue") {
                val name = last?.let { nameOf(it.sectionId) }
                val key = if (name != null) last.sectionId else "matthew"
                val chapter = if (name != null) last.index.coerceAtLeast(1) else 1
                val of = chaptersOf(key).coerceAtLeast(chapter)
                LeadCard(
                    kicker = if (name != null) s.continueReading else s.firstReadTitle,
                    title = name ?: nameOf(key).orEmpty(),
                    body = if (key == "psalms") s.psalmTag(chapter) else s.chapterOf(chapter, of),
                    progress = if (name != null) chapter / of.toFloat() else null,
                    button = if (name != null) s.continueReading else s.startReading,
                    onClick = { onContinue(key) },
                )
            }
            item(key = "books") {
                val icon = Icons.AutoMirrored.Outlined.MenuBook
                RowGroup(
                    listOf(
                        { NavRow(s.oldTestamentLabel, onOpenOldTestament, subtitle = "${s.oldTestamentDesc} · ${s.scriptureBooksCount(otCount)}", leadingIcon = icon) },
                        { NavRow(s.newTestamentLabel, onOpenNewTestament, subtitle = "${s.newTestamentDesc} · ${s.scriptureBooksCount(ntCount)}", leadingIcon = icon) },
                        { NavRow(s.psalterTitle, onOpenPsalms, subtitle = s.psalterHubDesc, leadingIcon = icon) },
                    ),
                    Modifier.padding(top = Spacing.sm),
                )
            }
            // The chapter the card above already leads to is not said twice.
            val earlier = recent.filterNot { it.book == last?.sectionId && it.chapter == last.index }
                .mapNotNull { r -> nameOf(r.book)?.let { it to r } }.take(3)
            if (earlier.isNotEmpty()) item(key = "recent") {
                SectionHeader(s.recentlyRead, Modifier.padding(top = Spacing.md, bottom = Spacing.sm))
                val today = java.time.LocalDate.now().toEpochDay()
                RowGroup(
                    earlier.map { (name, r) ->
                        {
                            NavRow(
                                title = "$name ${s.numeral(r.chapter)}",
                                subtitle = when (today - r.epochDay) {
                                    0L -> s.todayLabel
                                    1L -> s.yesterdayLabel
                                    else -> com.sinq.app.ui.common.formatEthiopianShort(java.time.LocalDate.ofEpochDay(r.epochDay), s)
                                },
                                onClick = { onOpenChapter(r.book, r.chapter) },
                            )
                        }
                    },
                )
            }
            if (books.isNotEmpty()) item(key = "canon") {
                RowGroup(listOf { NavRow(s.canonRowTitle, { canonOpen = true }, leadingIcon = Icons.Outlined.Info) }, Modifier.padding(top = Spacing.sm))
            }
        }
    }
    if (canonOpen) SinqSheet(s.canonRowTitle, onDismiss = { canonOpen = false }) {
        Text(
            s.canonNote(books.size),
            style = MaterialTheme.typography.bodyLarge.inReadingFont(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = Spacing.md),
        )
    }
}
