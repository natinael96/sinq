package com.sinq.app.ui.mahlet

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.data.BookRepository
import com.sinq.app.data.MahletRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.model.MahletKind
import com.sinq.app.model.MahletOrder
import com.sinq.app.model.MahletPart
import com.sinq.app.model.MahletVersion
import com.sinq.app.ui.common.ChapterSheet
import com.sinq.app.ui.common.CollapsibleHeader
import com.sinq.app.ui.common.EditionMenu
import com.sinq.app.ui.common.EditionOption
import com.sinq.app.ui.common.Passage
import com.sinq.app.ui.common.ReaderTitleBar
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.reading.SelectionBar
import com.sinq.app.ui.reading.advanceFlatSelection
import com.sinq.app.ui.reading.flatSelectionRange
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.theme.readingBodyStyle
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

/**
 * One feast's order of service, sung in order.
 *
 * The book writes each order as a numbered run of movements — ነግሥ, ዚቅ, ወረብ,
 * አመላለስ, መልክአ ሥላሴ — each with its Ge'ez verse. That is the same shape as an
 * hour of the Agpeya, so it reads the same way and the selection bar comes with
 * it: a ዚቅ copies, shares and becomes a card like any other passage.
 *
 * Where a movement is named after a book on the ሌሎች መጻሕፍት shelf, its name is a
 * door: the ማኅሌት gives the stanza the feast appoints, and the shelf has the
 * whole hymn.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun MahletScreen(
    orderId: String,
    onWriteNote: ((String, String) -> Unit)? = null,
    onBack: () -> Unit,
    onOpenBook: (String, Int, Int) -> Unit = { _, _, _ -> },
) {
    com.sinq.app.ui.common.ReaderAwake()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var contentsOpen by remember { mutableStateOf(false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val s = LocalStrings.current
    val fontStep by SettingsRepository.fontStep(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val bodyFontSp = SettingsRepository.FONT_STEPS_SP[
        fontStep.coerceIn(0, SettingsRepository.FONT_STEPS_SP.lastIndex),
    ]

    // The whole feast, not only the order that was tapped: the ዋዜማ and the
    // ማኅሌት belong to one night and one morning, so they are two tabs rather
    // than two pages a reader has to go back and forth between.
    var tab by rememberSaveable(orderId) { mutableIntStateOf(-1) }
    val ordersLoad = com.sinq.app.ui.common.rememberContentLoad(orderId) {
        val opened = MahletRepository.order(context, orderId)
        if (opened == null) emptyList() else {
            val matching = MahletRepository.month(context, opened.month ?: 0)
                .filter { it.feast.trim() == opened.feast.trim() && it.day == opened.day }
                .sortedBy { MahletKind.rank(it.kind) }.ifEmpty { listOf(opened) }
            if (tab < 0) tab = matching.indexOfFirst { it.id == orderId }.coerceAtLeast(0)
            matching
        }
    }
    val orders = ordersLoad.value.orEmpty()
    if (com.sinq.app.ui.common.contentLoadScreen(ordersLoad, s.mahletTitle, onBack, orders.isEmpty())) return
    val shown = orders.getOrNull(tab.coerceIn(0, (orders.size - 1).coerceAtLeast(0)))
    // Which text of the order is on the page: -1 the book's own (or the edition
    // standing in for it), n the nth further edition. An edition replaces the
    // text wholesale — it is never read on after the book's.
    var edition by rememberSaveable(orderId, tab) { mutableIntStateOf(-1) }
    val editions = shown?.versions.orEmpty()
    val written = if (edition in editions.indices) editions[edition].parts else shown?.parts.orEmpty()
    // Where the book says "ወይም", one of the choices is on the page at a time.
    val choices = remember(written) { eitherOr(written) }
    var picked by rememberSaveable(orderId, tab, edition) { mutableStateOf(IntArray(0)) }
    val parts = remember(choices, picked) {
        choices.flatMapIndexed { c, options -> options[(picked.getOrNull(c) ?: 0).coerceIn(options.indices)] }
    }

    // Resolved once per feast rather than per part: 137 of the book's movements
    // are named after a book on the shelf. Keyed by name AND opening words, not
    // by name alone — one feast can sing several stanzas of the same መልክእ, and
    // each of them opens the hymn at a different place.
    val bookByPart by produceState(emptyMap<String, BookRepository.BookLocation>(), orders) {
        val wanted = orders.flatMap { it.parts + it.versions.flatMap { v -> v.parts } }
            .filter { it.key.isNotBlank() && it.verse.isNotBlank() }
            .distinctBy { partAnchor(it.key, it.verse) }
        value = wanted.mapNotNull { part ->
            BookRepository.byPartVerse(context, part.key, part.verse)
                ?.let { partAnchor(part.key, part.verse) to it }
        }.toMap()
    }

    var selA by rememberSaveable(orderId, tab) { mutableIntStateOf(-1) }
    var selB by rememberSaveable(orderId, tab) { mutableIntStateOf(-1) }
    val selRange = flatSelectionRange(selA, selB)
    val selBody = if (selRange.isEmpty()) null
    else parts.filterIndexed { i, _ -> i in selRange }
        .joinToString("\n\n") { it.verse }
        .ifBlank { null }

    // The kind tabs, where a feast has both services, stand above the parts.
    val leading = if (orders.size > 1) 1 else 0
    val atPart by remember(parts, leading) {
        derivedStateOf { (listState.firstVisibleItemIndex - leading).coerceIn(0, parts.lastIndex.coerceAtLeast(0)) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = shown?.feast.orEmpty(),
                onBack = onBack,
                titleContent = {
                    ReaderTitleBar(
                        title = shown?.feast.orEmpty(),
                        chapterLabel = parts.getOrNull(atPart)
                            ?.let { "${s.mahletNth(atPart + 1, parts.size)}  ·  ${partLabel(it)}" },
                        pickable = parts.size > 2,
                        onPick = { contentsOpen = true },
                    )
                },
                actions = {
                    // The book's text and the further editions of it, read one
                    // in place of another: none is the preferred wording, and
                    // one may be a fragment.
                    if (editions.isNotEmpty()) {
                        EditionMenu(
                            options = editionLabels(editions, s).mapIndexed { i, label ->
                                EditionOption(i - 1, label)
                            },
                            selected = edition,
                            onSelect = {
                                edition = it; selA = -1; selB = -1
                                scope.launch { listState.scrollToItem(0) }
                            },
                        )
                    }
                    // The screen has always obeyed the reader's text size and
                    // never offered the control, so the only way to resize the
                    // chant was to leave, change it in another reader and come
                    // back. It is the longest reading in the app.
                    com.sinq.app.ui.common.ReaderToolsMenu(
                        fontStep = fontStep,
                        maxFontStep = SettingsRepository.FONT_STEPS_SP.lastIndex,
                        onFontChange = { step ->
                            scope.launch { SettingsRepository.setFontStep(context, step) }
                        },
                        onWriteNote = shown?.let { order -> onWriteNote?.let { write -> {
                            write("mahlet/${order.id}", order.feast)
                        } } },
                        shareEnabled = parts.isNotEmpty(),
                        sharePayload = { com.sinq.app.ui.common.SharePayload(
                            body = parts.joinToString("\n\n") { it.verse }, kicker = s.mahletTitle,
                            title = shown?.feast,
                        ) },
                    )
                },
            )
        },
        bottomBar = {
            SelectionBar(
                visible = selA >= 0,
                onDismiss = { selA = -1; selB = -1 },
                passage = selBody?.let {
                    Passage(
                        verses = listOf(null to it),
                        citation = listOfNotNull(
                            shown?.feast,
                            parts.getOrNull(selRange.first)?.key?.takeIf { k -> k.isNotBlank() },
                        ).joinToString("  ·  "),
                    )
                },
                imageKicker = s.mahletTitle,
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize()) {
            if (contentsOpen) {
                ChapterSheet(
                    count = parts.size,
                    current = atPart,
                    onPick = { i ->
                        contentsOpen = false
                        scope.launch { listState.scrollToItem(leading + i) }
                    },
                    onDismiss = { contentsOpen = false },
                    labelFor = { partLabel(parts[it]) },
                )
            }
            ReadingColumn(innerPadding = inner, state = listState) {
                if (orders.size > 1) {
                    item(key = "tabs") {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = Spacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            orders.forEachIndexed { index, order ->
                                SelectPill(
                                    // Not ነግሥ: that is also the name of a part,
                                    // sixty times over, so the tab and a header
                                    // inside it would read as the same word.
                                    label = if (order.kind == MahletKind.MAHLET) s.mahletTitle
                                    else s.mahletKindLabel(order.kind),
                                    selected = index == tab,
                                    onClick = { tab = index; selA = -1; selB = -1; scope.launch { listState.scrollToItem(0) } },
                                )
                            }
                        }
                    }
                }
                items(parts.size, key = { "$tab:$edition:$it" }) { index ->
                    val choice = choices.indexOfFirst { it.size > 1 && it.any { o -> o.firstOrNull() === parts[index] } }
                    if (choice >= 0) {
                        val options = choices[choice]
                        EitherOr(
                            options = options,
                            selected = options.indexOfFirst { it.first() === parts[index] },
                            onSelect = { option ->
                                picked = IntArray(choices.size) { picked.getOrElse(it) { 0 } }
                                    .also { it[choice] = option }
                                selA = -1
                                selB = -1
                            },
                        )
                    }
                    MahletPartRow(
                        part = parts[index],
                        bodyFontSp = bodyFontSp,
                        selected = index in selRange,
                        location = bookByPart[partAnchor(parts[index].key, parts[index].verse)],
                        onOpenBook = onOpenBook,
                        onTap = {
                            val (a, b) = advanceFlatSelection(selA, index)
                            selA = a
                            selB = b
                        },
                    )
                }
                item(key = "source") { shown?.let { MahletSources(it, telegramReferences(it, s)) } }
                item { Spacer(Modifier.height(Spacing.huge)) }
            }
            com.sinq.app.ui.common.ReadingProgressBar(
                progress = com.sinq.app.ui.common.rememberLazyListProgress(listState),
                topPadding = inner.calculateTopPadding(),
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

/** A part's name, or how it opens when the book leaves it unnamed. */
private fun partLabel(part: MahletPart): String = part.key.ifBlank { part.verse.take(40) }

/**
 * What the menu calls each text: the book's own, then the further ones.
 *
 * Editions count among themselves and translations among themselves: "እትም ፪" is
 * the second Ge'ez text, "ትርጉም ፪" the second Amharic, and the number never
 * skips because the other kind sat between.
 */
private fun editionLabels(versions: List<MahletVersion>, s: Strings): List<String> {
    val translations = versions.count { it.translation }
    return listOf(s.mahletBookTextPlain) + versions.mapIndexed { i, v ->
        val nth = versions.take(i + 1).count { it.translation == v.translation }
        if (v.translation) s.mahletTranslation(nth, translations) else s.mahletEdition(nth)
    }
}

/**
 * The parts in order, with what the book offers "ወይም" gathered beside what it
 * stands in for. Each element is the ways of singing one place: a single one
 * almost always.
 *
 * An alternative can be several parts long (another ዚቅ and its ወረብ), so a new
 * one begins only when a name comes round again; and the pair it replaces then
 * begins at the part of the same name.
 */
internal fun eitherOr(parts: List<MahletPart>): List<List<List<MahletPart>>> {
    val out = mutableListOf<MutableList<List<MahletPart>>>()
    var i = 0
    while (i < parts.size) {
        if (!parts[i].alternative || out.isEmpty()) {
            out += mutableListOf(listOf(parts[i++]))
            continue
        }
        val others = mutableListOf<MutableList<MahletPart>>()
        while (i < parts.size && parts[i].alternative) {
            if (others.isEmpty() || others.last().any { it.key == parts[i].key }) others += mutableListOf<MahletPart>()
            others.last() += parts[i++]
        }
        val back = out.takeLast(others.first().size)
        val from = back.indexOfFirst { it.size == 1 && it.single().single().key == others.first().first().key }
        val replaced = if (from < 0) out.takeLast(1) else back.drop(from)
        repeat(replaced.size) { out.removeAt(out.lastIndex) }
        out += (listOf(replaced.flatMap { it.first() }) + others).toMutableList()
    }
    return out
}

/** The switch above a place with more than one way of singing it. */
@Composable
private fun EitherOr(options: List<List<MahletPart>>, selected: Int, onSelect: (Int) -> Unit) {
    val s = LocalStrings.current
    FlowRow(
        Modifier.fillMaxWidth().padding(top = Spacing.xl),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { i, option ->
            if (i > 0) {
                Text(
                    s.mahletOr,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SelectPill(
                label = "${geezNumeral(i + 1)}  ${partLabel(option.first())}",
                selected = i == selected,
                onClick = { onSelect(i) },
            )
        }
    }
}

/** One line of the reference list: the text it belongs to, and the post. */
private data class MahletReference(val label: String, val url: String)

/**
 * The posts behind an order, in the order the pills show them: the text on
 * the page first (its own post if it is a Telegram order, then the posts
 * folded into it as the same text), then each edition with its own folded
 * posts. Labels are the pills' labels, so a line answers to a pill.
 */
private fun telegramReferences(order: MahletOrder, s: Strings): List<MahletReference> {
    val out = mutableListOf<MahletReference>()
    val base = order.source ?: s.mahletBookText
    order.url?.let { out += MahletReference(base, it) }
    order.also.forEach { out += MahletReference("$base · ${s.mahletRepeats}", it) }
    editionLabels(order.versions, s).drop(1).zip(order.versions).forEach { (label, v) ->
        v.url?.let { out += MahletReference(label, it) }
        v.also.forEach { out += MahletReference("$label · ${s.mahletRepeats}", it) }
    }
    return out
}

/**
 * ምንጭ, one row at the foot of the chant: the book or channel the order is from,
 * and folded under it the posts, each named as the edition menu names its text.
 */
@Composable
private fun MahletSources(order: MahletOrder, references: List<MahletReference>) {
    val s = LocalStrings.current
    val uriHandler = LocalUriHandler.current
    var open by rememberSaveable(order.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = Spacing.xxl, bottom = Spacing.md)) {
        val from = "${s.mahletSource}  ·  ${order.source ?: s.mahletBookText}"
        if (references.isEmpty()) {
            Text(
                from,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        CollapsibleHeader(from, expanded = open, onToggle = { open = !open })
        if (!open) return@Column
        references.forEach { r ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { uriHandler.openUri(r.url) }
                    .padding(vertical = Spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    r.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    r.url.removePrefix("https://"),
                    style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}


/**
 * The three that recur between movements rather than carrying one.
 *
 * Half the book is these — ዚቅ four hundred times, ወረብ two hundred and eighty —
 * and they are also the shortest thing in it, because they answer rather than
 * carry. Set as peers of the movements they follow, they made the page a flat
 * list of one word repeated; set in from the edge under smaller names, the movements carry the
 * structure and the eye can find them.
 */
private val REFRAINS = Regex("ዚቅ|ወረብ|አመላለስ|እመላለስ|ዓዲ")

/**
 * One part: its name, then its verse.
 *
 * The name is the whole navigation and cannot do that job alone — inside a
 * single order one name repeats up to thirteen times — so the ordinal
 * and the name of the part being sung stand in the bar above.
 */
@Composable
private fun MahletPartRow(
    part: MahletPart,
    bodyFontSp: Int,
    selected: Boolean,
    location: BookRepository.BookLocation?,
    onOpenBook: (String, Int, Int) -> Unit,
    onTap: () -> Unit,
) {
    val s = LocalStrings.current
    val refrain = part.key.isNotBlank() && REFRAINS.containsMatchIn(part.key)
    // A rubric is read, not sung: smaller, muted, and without a name, since
    // the instruction is its own heading.
    val rubric = part.rubric
    Column(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onTap)
            .background(
                if (selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f)
                else Color.Transparent,
            )
            .padding(
                start = if (refrain) Spacing.lg else 0.dp,
                end = 0.dp,
                top = if (refrain) Spacing.lg else Spacing.xxl,
                bottom = Spacing.xs,
            ),
    ) {
        if (part.key.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    part.key,
                    style = if (refrain) MaterialTheme.typography.titleSmall.inReadingFont()
                    else MaterialTheme.typography.titleMedium.inReadingFont(),
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (location != null) {
                    Spacer(Modifier.width(Spacing.xs))
                    Text(
                        s.booksFullHymn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable {
                                onOpenBook(location.book.id, location.chapter, location.block)
                            }
                            .wrapContentHeight(Alignment.CenterVertically),
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xs))
        }
        // MAHLET: an order is sung about the saint whose feast it is, so the
        // saint's name reddens with the Name of God. A rubric is left plain —
        // it is a direction for singing, not text that is sung, and it is
        // already set apart in its own muted colour.
        Text(
            if (rubric) androidx.compose.ui.text.AnnotatedString(part.verse)
            else com.sinq.app.ui.common.rubricated(
                part.verse,
                com.sinq.app.ui.books.Rubrication.Scope.MAHLET,
            ),
            style = when {
                rubric -> MaterialTheme.typography.bodySmall.inReadingFont()
                else -> readingBodyStyle(bodyFontSp)
            },
            color = if (rubric) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onBackground,
        )
    }
}

/**
 * What identifies a part for the shelf lookup: its name and how it opens.
 *
 * The name alone is not enough — a feast can sing several stanzas of one መልክእ,
 * and they are the same book at different verses.
 */
private fun partAnchor(key: String, verse: String): String = key + "\u0000" + verse.take(24)
