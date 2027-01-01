package com.sinq.app.ui.reading

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.outlined.Image
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.ChapterSheet
import com.sinq.app.ui.common.SectionHeader
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ReadingPlanRepository
import com.sinq.app.data.ScriptureRepository
import com.sinq.app.model.ReadingPlanState
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.library.canonSectionKey
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing

/** One book on the map: what it is, how long, and how much of it has been read. */
internal data class ReadingMapBook(
    val slug: String,
    val name: String,
    val chapters: Int,
    val sectionKey: String,
    val readChapterNumbers: Set<Int>,
    /** What fits a small square. */
    val short: String = name,
) {
    val read: Int get() = readChapterNumbers.size
    val nextUnread: Int? get() = (1..chapters).firstOrNull { it !in readChapterNumbers }
}

/**
 * Every book the app carries, with what has been read of each.
 *
 * Drawn from [ReadingPlanState.readChapters] — the record of what has been
 * read by any plan — rather than from one plan's count, because a map of the
 * books is about the books and not about a schedule.
 */
internal suspend fun readingMapBooks(context: Context, read: Set<String>): List<ReadingMapBook> {
    val books = runCatching { ScriptureRepository.books(context) }.getOrDefault(emptyList())
    if (books.isEmpty()) return emptyList()
    // The catalogue may carry the Psalter too; it is added below, once, with its own reader.
    val all = books.filter { it.key != PSALMS_SLUG }.map { b ->
        ReadingMapBook(
            slug = b.key,
            name = b.nameAm,
            chapters = b.chapters,
            sectionKey = canonSectionKey(b),
            short = shortBookName(b.nameAm, b.abbr),
            readChapterNumbers = (1..b.chapters).filterTo(mutableSetOf()) {
                ReadingPlanRepository.chapterKey(b.key, it) in read
            },
        )
    }
    // The Psalter is kept out of the Bible catalogue — it has its own reader and
    // its own two editions — but it is a book of the canon and belongs here.
    val psalms = ReadingMapBook(
        slug = PSALMS_SLUG,
        name = "መዝሙረ ዳዊት",
        chapters = PSALTER_CHAPTERS,
        sectionKey = "PoetryWisdom",
        short = "ዳዊት",
        readChapterNumbers = (1..PSALTER_CHAPTERS).filterTo(mutableSetOf()) {
            ReadingPlanRepository.chapterKey(PSALMS_SLUG, it) in read
        },
    )
    return (all + psalms).sortedBy { SECTION_ORDER.indexOf(it.sectionKey) }
}

private const val PSALTER_CHAPTERS = 150

/**
 * A book in four or five letters: ዘፍጥ, ፩ሳሙ, ሱቱኤ.
 *
 * The bundle's own abbreviations serve where they are whole. For the books it
 * cuts at "መጽሐፈ መ" the name is read past that first word instead, and the
 * ordinal at its end is written as a numeral at its front.
 */
internal fun shortBookName(name: String, abbr: String): String {
    fun geez(text: String) = text.replace("1", "፩").replace("2", "፪").replace("3", "፫")
    if (abbr.isNotBlank() && ' ' !in abbr && '.' !in abbr) return geez(abbr)
    val words = name.split(" ").filter { it.isNotBlank() }
    val order = when (words.lastOrNull()) {
        "ቀዳማዊ" -> "፩"
        "ካልዕ", "ካልእ" -> "፪"
        "ሣልስ" -> "፫"
        else -> ""
    }
    val own = words.drop(1).let { if (order.isEmpty()) it else it.dropLast(1) }
    // ዕዝራ ሱቱኤል is told from ዕዝራ by its second name.
    val word = (if (own.size == 2 && own[0] == "ዕዝራ") own[1] else own.firstOrNull()) ?: name
    val lead = if (words.first() in setOf("ተረፈ", "ሰቆቃወ")) "${words.first().take(1)}." else ""
    return order + lead + word.take(if (order.isEmpty() && lead.isEmpty()) 4 else 3)
}

/** A book without the words every book has: ዘፍጥረት, ፩ ሳሙኤል, ማቴዎስ. */
internal fun mapBookName(name: String): String {
    var words = name.split(" ").filter { it.isNotBlank() }
    val order = when {
        words.first() == "1ኛ" || words.last() == "ቀዳማዊ" -> "፩ "
        words.first() == "2ኛ" || words.last() in setOf("ካልዕ", "ካልእ") -> "፪ "
        words.first() == "3ኛ" || words.last() == "ሣልስ" -> "፫ "
        else -> ""
    }
    words = words.filterNot { it.endsWith("ኛ") || it in setOf("ቀዳማዊ", "ካልዕ", "ካልእ", "ሣልስ", "ሰዎች", "ዘሰሎሞን") }
    if (words.size > 1 && words.first() in setOf("ኦሪት", "መጽሐፈ", "ትንቢተ", "ወደ")) words = words.drop(1)
    // ኢያሱ ወልደ ነዌ and ዮሴፍ ወልደ ኮርዮን go by their own names.
    words = words.takeWhile { it != "ወልደ" }
    if (words.last() in setOf("ወንጌል", "መልእክት")) words = listOf(words.first().removePrefix("የ"))
    return order + words.joinToString(" ")
}

/** The Church's own order of the groups, which is the order they are drawn in. */
private val SECTION_ORDER = listOf(
    "Pentateuch", "Historical", "PoetryWisdom", "MajorProphet", "MinorProphet",
    "Gospel", "Acts", "PaulineEpistle", "GeneralEpistle", "Revelation", "ChurchOrder",
)

/**
 * የመጻሕፍቱ ካርታ — the canon, filling as it is read.
 *
 * A percentage says how much; this says where. The books are grouped as the
 * Church groups them, each one a bar that fills with its chapters, so a year of
 * reading is a shape rather than a number — and the gaps are as legible as the
 * gold. Tapping a book opens its chapters.
 *
 * Nothing here is new data. The plan has always recorded chapters; this is the
 * first screen to draw them.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ReadingMapScreen(onBack: () -> Unit, onOpenRoute: (String) -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val state by ReadingPlanRepository.state(context).collectAsState(initial = ReadingPlanState())
    val booksLoad = com.sinq.app.ui.common.rememberContentLoad(state.readChapters) {
        readingMapBooks(context, state.readChapters)
    }
    val books = booksLoad.value.orEmpty()
    if (com.sinq.app.ui.common.contentLoadScreen(booksLoad, s.readingMapTitle, onBack, books.isEmpty())) return
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    // Three across so that names are whole, and fewer once the letters are large.
    val columns = mapColumns(androidx.compose.ui.platform.LocalDensity.current.fontScale)

    val read = books.sumOf { it.read }
    val total = books.sumOf { it.chapters }
    val done = books.count { it.read >= it.chapters && it.chapters > 0 }
    val line = "${s.readingChaptersOf(geezCount(read), geezNumeral(total))} · ${s.readingBooksDone(geezCount(done))}"
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.readingMapTitle,
                subtitle = line.takeIf { total > 0 },
                onBack = onBack,
                actions = {
                    com.sinq.app.ui.common.OverflowMenu(
                        listOf(
                            com.sinq.app.ui.common.MenuAction(s.shareMapPicture, Icons.Outlined.Image) {
                                scope.launch {
                                    val groups = books.groupBy { it.sectionKey }
                                    val picture = withContext(Dispatchers.Default) {
                                        mapPicture(
                                            context, s.readingMapTitle, line,
                                            SECTION_ORDER.mapNotNull { key -> groups[key]?.let { MapPictureGroup(s.canonSection(key), it) } },
                                        )
                                    }
                                    if (!shareMapPicture(context, picture, s.shareAction)) {
                                        android.widget.Toast.makeText(context, s.shareFailed, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                        ),
                    )
                },
            )
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
        ) {
            milestoneOf(books)?.let { milestone ->
                item(key = "milestone") {
                    Milestone(milestone, s)
                }
            }
            val sections = books.groupBy { it.sectionKey }
            SECTION_ORDER.forEach { key ->
                val group = sections[key].orEmpty()
                if (group.isEmpty()) return@forEach
                item(key = "sec_$key") {
                    SectionHeader(
                        s.canonSection(key),
                        Modifier.padding(top = Spacing.lg, bottom = Spacing.sm),
                        trailing = {
                            Text(
                                s.readOf(group.count { it.read >= it.chapters }, group.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                }
                item(key = "books_$key") {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        group.chunked(columns).forEach { row ->
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                row.forEach { book -> BookCell(book, Modifier.weight(1f)) { open = book.slug } }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(Spacing.huge)) }
        }
    }

    books.firstOrNull { it.slug == open }?.let { book ->
        ChapterSheet(
            count = book.chapters,
            current = (book.nextUnread ?: 0) - 1,
            onPick = { open = null; onOpenRoute(planReadingRoute(book.slug, it + 1)) },
            onDismiss = { open = null },
            marked = book.readChapterNumbers.mapTo(mutableSetOf()) { it - 1 },
            header = {
                Text(book.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    s.readingBookChapters(geezCount(book.read), geezNumeral(book.chapters)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.md))
                book.nextUnread?.let { next ->
                    SinqPrimaryButton(
                        onClick = { open = null; onOpenRoute(planReadingRoute(book.slug, next)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(s.readingOpenChapter(geezNumeral(next))) }
                    Spacer(Modifier.height(Spacing.md))
                }
            },
        )
    }
}

/**
 * The one line worth putting at the top: the book in hand, or the group
 * closest to finishing. Both are read off the chapters already recorded.
 */
private fun milestoneOf(books: List<ReadingMapBook>): Pair<ReadingMapBook?, Pair<String, Int>?>? {
    if (books.isEmpty()) return null
    books.firstOrNull { it.read in 1 until it.chapters }?.let { return it to null }
    val section = books.groupBy { it.sectionKey }
        .filterValues { g -> g.any { it.read > 0 } && g.any { it.read < it.chapters } }
        .minByOrNull { (_, g) -> g.sumOf { it.chapters - it.read } }
        ?: return null
    return null to (section.key to section.value.sumOf { it.chapters - it.read })
}

@Composable
private fun Milestone(
    milestone: Pair<ReadingMapBook?, Pair<String, Int>?>,
    s: com.sinq.app.ui.strings.Strings,
) {
    val (book, section) = milestone
    val text = when {
        book != null -> s.readingInBook(book.name, geezCount(book.chapters - book.read))
        section != null -> s.readingSectionLeft(s.canonSection(section.first), geezNumeral(section.second))
        else -> return
    }
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun mapColumns(fontScale: Float): Int = when (fontScale) {
    in 0f..1.3f -> 3
    in 1.3f..1.7f -> 2
    else -> 1
}

/** One book by its whole name: a gold line grows along its foot as it is read, and the cell is gold when all is. */
@Composable
private fun BookCell(book: ReadingMapBook, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    val fraction = if (book.chapters > 0) book.read.toFloat() / book.chapters else 0f
    val whole = fraction >= 1f
    val said = "${book.name}, ${s.readingBookChapters(geezCount(book.read), geezNumeral(book.chapters))}"
    val plain = com.sinq.app.ui.common.groupedCardColor()
    Column(
        modifier
            .fillMaxHeight()
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (whole) gold.copy(alpha = 0.22f).compositeOver(plain) else plain)
            .drawBehind {
                if (fraction > 0f && !whole) {
                    val high = 3.dp.toPx()
                    drawRect(
                        gold,
                        topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - high),
                        size = androidx.compose.ui.geometry.Size(size.width * fraction, high),
                    )
                }
            }
            .clickable(onClick = onClick)
            .clearAndSetSemantics { contentDescription = said; role = androidx.compose.ui.semantics.Role.Button; onClick { onClick(); true } }
            .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            mapBookName(book.name),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Text(
            if (book.read > 0 && !whole) "${geezNumeral(book.read)} / ${geezNumeral(book.chapters)}" else geezNumeral(book.chapters),
            style = MaterialTheme.typography.labelMedium,
            color = if (whole) gold else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The whole canon as one line, for the pages that only have room for a line. */
@Composable
internal fun BookStrip(books: List<ReadingMapBook>) {
    val gold = MaterialTheme.colorScheme.secondary
    Row(
        Modifier.fillMaxWidth().height(22.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        books.forEach { book ->
            val fraction = if (book.chapters > 0) book.read.toFloat() / book.chapters else 0f
            Box(
                Modifier
                    .weight(1f)
                    .height((6 + 16 * fraction.coerceIn(0f, 1f)).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        when {
                            fraction >= 1f -> gold
                            fraction > 0f -> gold.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
            )
        }
    }
}

/**
 * ንባብ's door in ቤተ መጻሕፍት, which is the only door it has.
 *
 * Every other card on that page is a shelf: it says what it holds and holds it
 * whether or not you come. This one is a commitment being kept, so it reports
 * itself — today's passage by name, how far through the books you are, and the
 * week behind you. Before anything is started it is an invitation, and it says
 * what a day of it actually costs.
 *
 * It is the one card cut from the hero's green, which is the whole of being
 * noticed on a page of seven.
 */
/**
 * The "continue reading" hero card at the top of the Books screen (LibraryScreen).
 *
 * Uses the redesigned [ReadingCard] with [CandleProgress] and state-driven CTA.
 */
@Composable
fun ReadingHeroCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val today = remember { java.time.LocalDate.now() }
    val content by produceState(com.sinq.app.model.ReadingPlanContent()) {
        value = ReadingPlanRepository.content(context)
    }
    val state by ReadingPlanRepository.state(context).collectAsState(initial = ReadingPlanState())
    val names by produceState(emptyMap<String, String>()) {
        value = runCatching { ScriptureRepository.bookNames(context) }.getOrDefault(emptyMap())
    }
    val kept = state.plansKept.mapNotNull { a ->
        content.plans.firstOrNull { it.id == a.planId }?.let { a to it }
    }

    val planData = if (kept.isEmpty()) {
        val offer = content.plans.firstOrNull()
        val chapterText = offer?.let { s.readingPerDay(geezNumeral(planMinutes(it))) }
            ?: (s.fifteenMinutesADay)
        ReadingCardPlan(
            planLine = s.readingTitle,
            title = s.readingIntro,
            chapterLine = chapterText,
            progress = 0f,
            state = ReadingProgressState.NOT_STARTED,
        )
    } else {
        val (active, plan) = kept.first()
        val days = ReadingPlanRepository.effectiveDays(plan, state)
        val day = ReadingPlanRepository.dayOn(active.startedOn, today, plan.days)
        val (read, total) = ReadingPlanRepository.chapterProgress(state, plan.id, days)
        val complete = ReadingPlanRepository.isComplete(state, plan.id, days)
        val line = days.firstOrNull { it.d == day }?.r.orEmpty().joinToString(" · ") { r ->
            val name = bookName(r.b, names)
            if (r.to > r.c) "$name ${geezNumeral(r.c)}–${geezNumeral(r.to)}"
            else "$name ${geezNumeral(r.c)}"
        }
        val progressVal = if (total > 0) (read.toFloat() / total).coerceIn(0f, 1f) else 0f
        val chapterText = if (complete) {
            s.readingChaptersOf(geezCount(read), geezNumeral(total))
        } else {
            "${s.readingDayLabel(geezNumeral(day))} / ${geezNumeral(plan.days)} · ${s.readingChaptersOf(geezCount(read), geezNumeral(total))}"
        }
        ReadingCardPlan(
            planLine = if (kept.size > 1) plan.title else "${s.readingTitle} · ${plan.title}",
            title = if (complete) s.readingCompleteTitle else line.ifBlank { s.readingNothingToday },
            chapterLine = chapterText,
            progress = progressVal,
            state = if (complete) ReadingProgressState.FINISHED else ReadingProgressState.IN_PROGRESS,
        )
    }

    ReadingCard(
        plan = planData,
        onContinue = onOpen,
        modifier = modifier,
    )
}
