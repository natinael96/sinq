package com.sinq.app.ui.home

import com.sinq.app.ui.theme.sinqColors
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.SearchTopBar
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.HeroCard
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.model.excerpt
import com.sinq.app.model.author
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.outlined.Check
import androidx.compose.foundation.layout.heightIn
import com.sinq.app.search.AmharicSearch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sinq.app.data.DailyQuoteRepository
import com.sinq.app.data.UserDataRepository
import com.sinq.app.model.DailyQuote
import com.sinq.app.model.toBookmark
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont
import kotlinx.coroutines.launch

/** What a saying is about, found by the words it uses: the source files none under a subject. */
internal enum class SayingTopic(val words: Regex, val label: (com.sinq.app.ui.strings.Strings) -> String) {
    PRAYER("pray", { it.topicPrayer }),
    HUMILITY("humil|humble", { it.topicHumility }),
    SILENCE("silen|quiet", { it.topicSilence }),
    OBEDIENCE("obedien|obey", { it.topicObedience }),
    FASTING("fast(ed|ing|s)?\\b", { it.topicFasting }),
    PATIENCE("patien|endur", { it.topicPatience }),
    JUDGING("judg|condemn", { it.topicJudging }),
    LOVE("charity|\\blove", { it.topicLove }),
    REPENTANCE("repent|weep|\\btears|compunction", { it.topicRepentance }),
    THOUGHTS("\\bthoughts\\b", { it.topicThoughts }),
    POVERTY("poverty|possess", { it.topicPoverty }),
    ANGER("\\banger|\\bangry", { it.topicAnger }),
    WORK("manual work|\\bwork(ed|ing)?\\b", { it.topicWork }),
    DEATH("\\bdeath\\b|\\bdying\\b", { it.topicDeath });

    constructor(words: String, label: (com.sinq.app.ui.strings.Strings) -> String) : this(Regex(words, RegexOption.IGNORE_CASE), label)
}

/** የአበው ምክር: the day's saying to read, and the rest to look through by Father or by subject. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesertFathersHubScreen(
    onBack: () -> Unit,
    onReflectInJournal: (DailyQuote) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val today by com.sinq.app.ui.common.rememberCurrentDate()

    val quotesLoad = com.sinq.app.ui.common.rememberContentLoad { DailyQuoteRepository.quotes(context) }
    if (com.sinq.app.ui.common.contentLoadScreen(quotesLoad, s.desertFathersHubTitle, onBack)) return
    val all = quotesLoad.value.orEmpty()
    val bookmarks by UserDataRepository.bookmarks(context).collectAsState(initial = emptyList())
    val saved = remember(bookmarks) { bookmarks.filter { it.hourId == "daily_quote" }.mapTo(mutableSetOf()) { it.sectionId } }
    val daily by produceState<DailyQuote?>(null, today) { value = DailyQuoteRepository.quoteFor(context, today) }

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var father by rememberSaveable { mutableStateOf<String?>(null) }
    var topic by rememberSaveable { mutableStateOf<SayingTopic?>(null) }
    var onlySaved by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    var glossary by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }

    val fathers = remember(all) { all.groupingBy { it.authorEn }.eachCount().toList().sortedByDescending { it.second } }
    val nameOf = remember(all, s) { all.associate { it.authorEn to it.author(s.isAmharic) } }
    // Folded once: ሰ/ሠ, ሀ/ሐ/ኀ and አ/ዐ are one letter to search, as they are in
    // every other search in the app.
    val haystacks = remember(all) {
        all.associate { it.quoteId to AmharicSearch.fold("${it.authorEn} ${it.authorAm} ${it.quote}".lowercase()) }
    }
    // The saved ones are looked at as they stood when the filter was chosen,
    // so un-saving one by mistake does not take it out from under the finger.
    val savedThen = remember(onlySaved, bookmarks.isEmpty()) { saved.toSet() }
    val shown = remember(all, query, father, topic, onlySaved, savedThen) {
        val q = AmharicSearch.fold(query.trim().lowercase())
        all.filter {
            (q.isBlank() || haystacks[it.quoteId].orEmpty().contains(q)) &&
                (father == null || it.authorEn == father) &&
                (topic == null || topic!!.words.containsMatchIn(it.quote)) &&
                (!onlySaved || it.quoteId in savedThen)
        }
    }
    fun save(quote: DailyQuote) = scope.launch { UserDataRepository.toggleBookmark(context, quote.toBookmark(s.dailyQuoteChannelName)) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (searching) SearchTopBar(query, { query = it }, s.searchHint) { searching = false; query = "" }
            else SinqTopBar(
                title = s.desertFathersHubTitle,
                subtitle = if (s.isAmharic) s.sayingsInEnglish else s.sayingsCount(all.size),
                onBack = onBack,
                actions = {
                    IconButton(onClick = { searching = true }) {
                        Icon(Icons.Outlined.Search, s.tabSearch, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OverflowMenu(listOf(MenuAction(s.monasticGlossaryTitle, Icons.Outlined.AutoStories) { glossary = true }))
                },
            )
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            val plain = !searching && father == null && topic == null && !onlySaved
            daily?.takeIf { plain }?.let { quote ->
                item(key = "today") {
                    HeroCard(Modifier.padding(top = Spacing.xs, bottom = Spacing.md), onClick = { openId = quote.quoteId }) {
                        Column(Modifier.weight(1f)) {
                            Text(s.dailyQuoteTitle + " · " + s.todayLabel, style = MaterialTheme.typography.labelMedium, color = sinqColors.onHeroMuted)
                            Text(
                                "«${quote.excerpt(220)}»",
                                style = MaterialTheme.typography.titleMedium.inReadingFont().copy(fontWeight = FontWeight.Normal),
                                color = sinqColors.onHero,
                                modifier = Modifier.padding(vertical = Spacing.sm),
                            )
                            Text(quote.byline(s), style = MaterialTheme.typography.bodyMedium, color = sinqColors.onHeroMuted)
                        }
                    }
                }
            }
            item(key = "filters") {
                LazyRow(
                    contentPadding = PaddingValues(vertical = Spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    item { SelectPill(s.filterAll, father == null && topic == null && !onlySaved, { father = null; topic = null; onlySaved = false }) }
                    item { SelectPill(s.filterSaved, onlySaved, { onlySaved = !onlySaved }) }
                    item { SelectPill(father?.let { nameOf[it] } ?: s.filterFather, father != null, { choosing = "father" }) }
                    item { SelectPill(topic?.label?.invoke(s) ?: s.filterTopic, topic != null, { choosing = "topic" }) }
                }
                Text(
                    s.sayingsCount(shown.size).takeIf { shown.isNotEmpty() } ?: s.noResults,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Spacing.sm),
                )
            }
            items(shown.size, key = { shown[it].quoteId }) { i ->
                val quote = shown[i]
                GroupedRow(first = i == 0, last = i == shown.lastIndex) {
                    Row(
                        Modifier.fillMaxWidth().clickable { openId = quote.quoteId }.padding(vertical = Spacing.md),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "«${quote.excerpt(260)}»",
                                style = MaterialTheme.typography.bodyLarge.inReadingFont(),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                quote.byline(s),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(top = Spacing.xs),
                            )
                        }
                        SaveIcon(quote.quoteId in saved) { save(quote) }
                    }
                }
            }
        }
    }

    all.firstOrNull { it.quoteId == openId }?.let { quote ->
        DailyQuoteSheet(quote, onDismiss = { openId = null }, onReflectInJournal = { openId = null; onReflectInJournal(it) })
    }
    if (choosing != null) SinqSheet(if (choosing == "father") s.filterFather else s.filterTopic, onDismiss = { choosing = null }) {
        if (choosing == "topic") {
            RowGroup(
                SayingTopic.entries.map { subject ->
                    {
                        PickRow(subject.label(s), all.count { subject.words.containsMatchIn(it.quote) }, subject == topic) {
                            topic = subject.takeIf { it != topic }; choosing = null
                        }
                    }
                },
            )
        } else {
            var name by rememberSaveable { mutableStateOf("") }
            SoftField(name, { name = it }, s.findFather, Modifier.fillMaxWidth().padding(bottom = Spacing.md))
            val q = AmharicSearch.fold(name.trim().lowercase())
            RowGroup(
                fathers.filter { (en, _) -> q in AmharicSearch.fold("$en ${nameOf[en]}".lowercase()) }.map { (en, count) ->
                    { PickRow(nameOf[en] ?: en, count, en == father) { father = en.takeIf { it != father }; choosing = null } }
                },
            )
        }
    }
    if (glossary) SinqSheet(s.monasticGlossaryTitle, onDismiss = { glossary = false }) {
        val terms = remember { DailyQuoteRepository.glossary(context) }
        RowGroup(
            terms.map { term ->
                {
                    ListRow(term.term, subtitle = if (s.isAmharic) term.meaningAm.ifBlank { term.meaningEn } else term.meaningEn)
                }
            },
        )
    }
}

/** Who said it, and which of his sayings it is. */
internal fun DailyQuote.byline(s: com.sinq.app.ui.strings.Strings): String = listOfNotNull(
    author(s.isAmharic), sayingNumberGeez?.takeIf { it.isNotBlank() }?.let { s.sayingNumber(it, sayingNumber) },
).joinToString(" · ")

@Composable
internal fun SaveIcon(saved: Boolean, onClick: () -> Unit) {
    val s = LocalStrings.current
    androidx.compose.material3.IconToggleButton(checked = saved, onCheckedChange = { onClick() }) {
        Icon(
            if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = s.bookmarkAction,
            tint = if (saved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(IconSize.medium),
        )
    }
}

@Composable
private fun PickRow(label: String, count: Int, chosen: Boolean, onClick: () -> Unit) {
    val s = LocalStrings.current
    ListRow(
        label,
        onClick = onClick,
        leadingIcon = if (chosen) Icons.Outlined.Check else null,
        modifier = Modifier.heightIn(min = 52.dp).semantics { selected = chosen },
    ) {
        Text(s.numeral(count), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
