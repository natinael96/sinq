package com.sinq.app.ui.gitsawe

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.sinq.app.data.GitsaweLinks
import com.sinq.app.data.GitsaweRepository
import com.sinq.app.data.ReadingTarget
import com.sinq.app.model.GitsaweReading
import com.sinq.app.model.GitsaweService
import com.sinq.app.model.SundayCycleEntry
import com.sinq.app.ui.common.LoadingPanel
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import com.sinq.app.ui.theme.inReadingFont
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import com.sinq.app.data.MisbakLanguage
import com.sinq.app.data.SettingsRepository
import com.sinq.app.ui.common.SelectPill
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Optional Sunday/mezmur material opened from the end of the dated Gitsawe. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SundayCycleScreen(
    epochDay: Long,
    onBack: () -> Unit,
    onOpenReading: (ReadingTarget, String, com.sinq.app.model.GitsaweReading) -> Unit,
    onOpenBook: (String, Int) -> Unit = { _, _ -> },
    onOpenKidase: (textId: String) -> Unit = {},
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val date = LocalDate.ofEpochDay(epochDay)
    val entriesLoad = com.sinq.app.ui.common.rememberContentLoad(epochDay) { GitsaweRepository.sundayCycleFor(context, date) }
    val entries = entriesLoad.value
    if (com.sinq.app.ui.common.contentLoadScreen(entriesLoad, s.sundayCycleTitle, onBack)) return
    // The book's own first entry for the day opens by itself; a day that
    // answers to several titles lists the rest underneath.
    var selectedIndex by rememberSaveable(epochDay) { mutableStateOf<Int?>(null) }
    val selected = entries?.firstOrNull { it.index == selectedIndex } ?: entries?.firstOrNull()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.sundayCycleTitle,
                subtitle = com.sinq.app.ui.common.formatEthiopian(date, s),
                onBack = onBack,
            )
        },
    ) { padding ->
        when {
            entries == null -> LoadingPanel(Modifier.padding(padding))
            selected == null -> com.sinq.app.ui.common.StatePanel(title = s.noGitsaweToday, modifier = Modifier.padding(padding))
            else -> SundayReading(
                entry = selected,
                others = entries.filter { it.index != selected.index },
                modifier = Modifier.padding(padding),
                onSelect = { selectedIndex = it.index },
                onOpenReading = onOpenReading,
                onOpenBook = onOpenBook,
                onOpenKidase = onOpenKidase,
            )
        }
    }
}

@Composable
private fun SundayReading(
    entry: SundayCycleEntry,
    others: List<SundayCycleEntry>,
    modifier: Modifier,
    onSelect: (SundayCycleEntry) -> Unit,
    onOpenReading: (ReadingTarget, String, com.sinq.app.model.GitsaweReading) -> Unit,
    onOpenBook: (String, Int) -> Unit,
    onOpenKidase: (String) -> Unit,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(entry.index) { listState.scrollToItem(0) }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(key = "hymn") {
            // The ግጻዌ gives the መዝሙር by its opening words only. When the
            // shelf has the hymn those words belong to, the card becomes a
            // door into it rather than a name with nothing behind it.
            val found by androidx.compose.runtime.produceState<com.sinq.app.data.BookRepository.BookLocation?>(
                null, entry.mezmur,
            ) { value = entry.mezmur?.let { com.sinq.app.data.BookRepository.byIncipit(context, it) } }
            com.sinq.app.ui.common.HeroCard {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (entry.mezmur != null) s.sundayMezmurTitle else s.sundayCycleSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = sinqColors.onHeroMuted,
                    )
                    Text(
                        entry.mezmur ?: entry.title,
                        style = MaterialTheme.typography.titleLarge.inReadingFont(),
                        color = sinqColors.onHero,
                    )
                    if (entry.mezmur != null && entry.title != entry.mezmur) {
                        Text(
                            entry.title,
                            style = MaterialTheme.typography.bodyMedium.inReadingFont(),
                            color = sinqColors.onHeroMuted,
                        )
                    }
                    found?.let { loc ->
                        Spacer(Modifier.height(Spacing.md))
                        com.sinq.app.ui.common.HeroButton(s.mezmurFullHymn(loc.book.title)) { onOpenBook(loc.book.id, loc.chapter) }
                    }
                }
            }
        }
        entry.rubric?.let {
            item(key = "rubric") {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        listOf("ነግህ" to entry.negh, "ቅዳሴ" to entry.kidassie, "ሠርክ" to entry.serk).forEach { (office, service) ->
            if (service != null && service.hasReadings()) {
                item(key = office) {
                    com.sinq.app.ui.common.SectionHeader(office, Modifier.padding(top = Spacing.sm, bottom = Spacing.sm))
                    if (office == "ቅዳሴ") {
                        KidaseDoors(
                            com.sinq.app.data.Anaphora.ofDay(entry), onOpenKidase, Modifier.padding(bottom = Spacing.md),
                        )
                    }
                    ServiceReadings(service, onOpenReading)
                }
            }
        }
        if (others.isNotEmpty()) {
            item(key = "others") {
                com.sinq.app.ui.common.SectionHeader(s.sundayOther, Modifier.padding(top = Spacing.sm, bottom = Spacing.sm))
                com.sinq.app.ui.common.RowGroup(
                    others.map { other ->
                        {
                            com.sinq.app.ui.common.NavRow(
                                title = other.title,
                                subtitle = other.mezmur?.takeIf { it != other.title },
                                onClick = { onSelect(other) },
                            )
                        }
                    },
                )
            }
        }
        item { Spacer(Modifier.height(Spacing.xxl)) }
    }
}

private fun GitsaweService.hasReadings(): Boolean =
    listOf(msbak, wengel, firstDeacon, secondDeacon, secondKahn).any { it.isNotEmpty() }
