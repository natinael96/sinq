package com.sinq.app.ui.gitsawe

import com.sinq.app.ui.theme.sinqColors
import com.sinq.app.ui.theme.inReadingFont
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.selection.selectable
import com.sinq.app.data.HighlightRepository
import com.sinq.app.ui.reading.flatSelectionRange
import com.sinq.app.ui.reading.advanceFlatSelection
import com.sinq.app.ui.reading.SelectionBar
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.readerBars
import com.sinq.app.ui.common.ReaderTurn
import com.sinq.app.ui.common.ReaderBottomBar
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ReaderEdition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import com.sinq.app.data.MisbakLanguage
import com.sinq.app.data.ScriptureRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.ui.common.LoadingPanel
import com.sinq.app.ui.common.SharePayload
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.StatePanel
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.readingBodyStyle
import com.sinq.app.ui.theme.readingVerseGap
import com.sinq.app.ui.theme.scaledReadingSp
import kotlinx.coroutines.launch

private val FONT_STEPS_SP = SettingsRepository.FONT_STEPS_SP

/** One verse of the resolved passage, ready to draw. */
private data class PassageVerse(val n: Int, val text: String, val header: String? = null)

/** The resolved passage: where it is, and the verses themselves. */
private data class Passage(
    val bookName: String,
    val refLine: String,
    val verses: List<PassageVerse>,
)

/**
 * The page a ግጻዌ section opens on: only the cited passage, in the reading
 * face — no full reader, no chapter strip, no highlight to hunt for. The role
 * (ምስባክ, ወንጌል …) sits in the top bar as the page's liturgical context, and
 * two rows at the foot lead out: the book, and the chapter that holds the
 * passage. Psalms resolve from the bundled Psalter, everything else from the
 * unified Bible bundle — the same source the full reader uses.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GitsawePassageScreen(
    /** This page's own route, by which it finds its place among the service's readings. */
    route: String,
    onTurnTo: (route: String) -> Unit,
    psalm: Int,
    bookKey: String?,
    chapter: Int,
    start: Int,
    end: Int,
    role: String?,
    /**
     * The ምስባክ exactly as the ግጻዌ prints it, and its Amharic where the book
     * gives one. When this is present it *is* the passage: see [resolvePassage]
     * for why the cited range is not.
     */
    chant: String? = null,
    chantAmharic: String? = null,
    onBack: () -> Unit,
    /** Opens Catena's page for the cited verse, inside the app. */
    onOpenCatena: (route: String) -> Unit = {},
    onWriteNote: (route: String, label: String) -> Unit,
    onOpenBook: () -> Unit,
    onOpenChapter: (Boolean) -> Unit,
) {
    com.sinq.app.ui.common.ReaderAwake()
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val fontStep by SettingsRepository.fontStep(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val bodyFontSp = FONT_STEPS_SP[fontStep.coerceIn(0, FONT_STEPS_SP.lastIndex)]
    val misbakLanguage by SettingsRepository.misbakLanguage(context)
        .collectAsState(initial = MisbakLanguage.GEEZ)
    val run = remember(route) { com.sinq.app.data.GitsaweLinks.readingRun }
    val at = remember(run, route) { run.indexOfFirst { it.second == route } }

    // `loaded` distinguishes "still resolving" from "genuinely not bundled":
    // the first shows the spinner, the second an honest empty state.
    val state by produceState<Pair<Boolean, Passage?>>(
        false to null, psalm, bookKey, chapter, start, end, misbakLanguage, chant, chantAmharic,
    ) {
        // The ምስባክ the ግጻዌ prints wins over the verses it cites.
        //
        // A ምስባክ is three lines of chant. It begins part-way through a verse,
        // ends part-way through another, drops the clauses between, and follows
        // its own recension — መዓልተ where the Psalter has መዐልተ, and elsewhere a
        // different word order altogether. Slicing whole verses out of the
        // Psalter for it therefore gives the wrong text and too much of it: over
        // the year's 1,312 citable ምስባክ the sliced range is half again as long
        // as the chant, more than twice as long in one of every six, and at
        // መዝሙር ፶ it runs 592 characters where the chant is 68.
        //
        // The citation is still right, and still worth keeping — it is what the
        // doors at the foot of this page and the Catena link are built from. It
        // just is not the text.
        // Only the ምስባክ. The ወንጌል and the deacons' readings print an incipit —
        // one opening phrase — and for those the cited range really is the text.
        val printed = if (role == MSBAK_ROLE) {
            if (misbakLanguage == MisbakLanguage.GEEZ) chant else chantAmharic
        } else null
        value = true to (
            printed?.takeIf { it.isNotBlank() }?.let { text ->
                Passage(
                    bookName = "መዝሙረ ዳዊት".takeIf { psalm >= 1 } ?: "",
                    refLine = refLine(psalm, start.takeIf { it >= 1 }, end.takeIf { it >= 1 }),
                    // n = 0 draws no number: the ምስባክ is sung as three lines,
                    // and the lines are not whole verses to number.
                    verses = text.split("።").map { it.trim() }.filter { it.isNotEmpty() }
                        .map { PassageVerse(n = 0, text = "$it ።") },
                )
            } ?: resolvePassage(
                context, psalm, bookKey, chapter, start, end,
                psalmGeez = misbakLanguage == MisbakLanguage.GEEZ,
            )
            )
    }
    val (loaded, passage) = state
    val isPsalm = psalm >= 1
    val isMisbakOrPsalm = isPsalm || role == MSBAK_ROLE

    val bars = com.sinq.app.ui.common.rememberReaderBars()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val atEnd by remember(listState) { derivedStateOf { !listState.canScrollForward && listState.canScrollBackward } }
    var selA by rememberSaveable(route) { mutableIntStateOf(-1) }
    var selB by rememberSaveable(route) { mutableIntStateOf(-1) }
    val selected = flatSelectionRange(selA, selB)
    val highlights by HighlightRepository.highlights(context).collectAsState(initial = emptyMap())
    // Colours are kept under the Bible's own verses; the Psalter has none.
    val highlightSection = "scripture:${ScriptureRepository.BIBLE_EDITION}:$bookKey:$chapter".takeIf { !isPsalm && bookKey != null }

    Scaffold(
        modifier = Modifier.readerBars(bars),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                // The lectionary role is the page's liturgical context; the
                // reading's own name stands over its text.
                title = role?.takeIf { it.isNotBlank() } ?: passage?.bookName.orEmpty(),
                subtitle = passage?.let { "${it.bookName} ${it.refLine}" }?.takeIf { !role.isNullOrBlank() },
                scrollBehavior = bars.top,
                onBack = onBack,
                actions = {
                    com.sinq.app.ui.common.ReaderToolsMenu(
                        editions = if (!isMisbakOrPsalm) emptyList() else listOf(
                            MisbakLanguage.AMHARIC to s.wudaseLangAmharic,
                            MisbakLanguage.GEEZ to s.wudaseLangGeez,
                        ).map { (language, label) ->
                            ReaderEdition(label, language == misbakLanguage) {
                                scope.launch { SettingsRepository.setMisbakLanguage(context, language) }
                            }
                        },
                        actions = if (isPsalm) emptyList()
                        else listOf(MenuAction(s.goToBook, Icons.AutoMirrored.Outlined.MenuBook, onOpenBook)),
                        // The passage is named in the note so it still reads
                        // as being about something years later, and the route
                        // takes the person straight back to it.
                        onWriteNote = passage?.let { p ->
                            {
                                onWriteNote(
                                    "gitsawePassage?psalm=$psalm&book=${bookKey.orEmpty()}" +
                                        "&chapter=$chapter&start=$start&end=$end&role=${role.orEmpty()}",
                                    listOfNotNull(p.bookName, p.refLine).joinToString(" · "),
                                )
                            }
                        },
                        shareEnabled = passage != null,
                        sharePayload = {
                            passage?.let { p ->
                                SharePayload(
                                    body = p.verses.joinToString("\n") {
                                        if (it.n > 0) "${geezNumeral(it.n)}  ${it.text}" else it.text
                                    },
                                    kicker = role?.takeIf { it.isNotBlank() } ?: s.gitsaweKicker,
                                    title = "${p.bookName} ${p.refLine}",
                                )
                            }
                        },
                    )
                },
            )
        },
        bottomBar = {
            val chosen = passage?.verses.orEmpty().filterIndexed { i, _ -> i in selected }
            SelectionBar(
                visible = selA >= 0,
                onDismiss = { selA = -1; selB = -1 },
                passage = chosen.takeIf { it.isNotEmpty() }?.let { verses ->
                    com.sinq.app.ui.common.Passage(
                        verses = verses.map { it.n.takeIf { n -> n > 0 } to it.text },
                        citation = passage?.let { p ->
                            val lo = verses.first().n
                            if (lo > 0) com.sinq.app.data.Citation.of(p.bookName, if (isPsalm) psalm else chapter, lo, verses.last().n)
                            else "${p.bookName} ${p.refLine}"
                        },
                    )
                },
                currentColor = chosen.firstOrNull()?.let { v -> highlightSection?.let { highlights[HighlightRepository.verseKey(it, v.n)] } },
                onPick = highlightSection?.let { section ->
                    { color: String? ->
                        selA = -1; selB = -1
                        scope.launch { HighlightRepository.setHighlights(context, chosen.map { HighlightRepository.verseKey(section, it.n) }, color) }
                        Unit
                    }
                },
                imageKicker = role?.takeIf { it.isNotBlank() } ?: s.gitsaweKicker,
            )
        },
    ) { innerPadding ->
        when {
            !loaded -> LoadingPanel(Modifier.padding(innerPadding))
            passage == null -> Column(Modifier.padding(innerPadding)) {
                StatePanel(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    title = s.gitsaweOpenNotAvailable,
                )
            }
            else -> {
                val verseGap = readingVerseGap(bodyFontSp)
                Box(Modifier.fillMaxSize()) {
                    ReadingColumn(state = listState, innerPadding = innerPadding) {
                        item(key = "top") {
                            Column(
                                Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.lg),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    passage.bookName,
                                    style = MaterialTheme.typography.titleLarge.inReadingFont(),
                                    color = MaterialTheme.colorScheme.secondary,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    passage.refLine,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    items(
                        passage.verses.size,
                        key = { i ->
                            val n = passage.verses[i].n
                            if (n > 0) "v_${n}_$i" else "line_$i"
                        },
                    ) { i ->
                        val verse = passage.verses[i]
                        verse.header?.let { header ->
                            // A stanza heading (Psalm 118's acrostic letters),
                            // kept when its verse falls inside the citation.
                            Text(
                                header,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.xxs),
                            )
                        }
                        val annotated = buildAnnotatedString {
                            // A ምስባክ line carries no number — see resolvePassage.
                            if (verse.n > 0) {
                                withStyle(
                                    SpanStyle(
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontSize = scaledReadingSp(bodyFontSp) * 0.58f,
                                        baselineShift = BaselineShift.Superscript,
                                    ),
                                ) { append(geezNumeral(verse.n)) }
                                append("  ")
                            }
                            append(verse.text)
                        }
                        val color = highlightSection?.let { sinqColors.highlight(highlights[HighlightRepository.verseKey(it, verse.n)]) }
                        Text(
                            text = annotated,
                            style = readingBodyStyle(bodyFontSp),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (i in selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                                    else color ?: Color.Transparent,
                                )
                                .selectable(selected = i in selected) {
                                    val (a, b) = advanceFlatSelection(selA, i)
                                    selA = a
                                    selB = b
                                }
                                .padding(horizontal = Spacing.xs, vertical = verseGap / 2),
                        )
                    }
                    // Two ways on from here: the chapter around the passage, and
                    // what the Fathers say of it. The Psalter is numbered as the
                    // Church numbers it and Catena as the Masoretic text does, so
                    // the psalm carries a translation that CatenaLink holds; a
                    // book Catena does not reach simply has no row.
                    item(key = "doors") {
                        val catena = if (isPsalm) {
                            com.sinq.app.data.CatenaLink.url("psalms", psalm, start.coerceAtLeast(1))
                        } else {
                            bookKey?.let { com.sinq.app.data.CatenaLink.url(it, chapter, start.coerceAtLeast(1)) }
                        }
                        SectionHeader(s.continueReading, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                        RowGroup(
                            listOfNotNull(
                                {
                                    NavRow(
                                        title = if (isPsalm) s.openPsalm else s.goToChapter,
                                        subtitle = "${passage.bookName} ${geezNumeral(if (isPsalm) psalm else chapter)}",
                                        leadingIcon = Icons.Outlined.AutoStories,
                                        onClick = { onOpenChapter(isPsalm && misbakLanguage == MisbakLanguage.GEEZ) },
                                    )
                                },
                                catena?.let { url ->
                                    {
                                        NavRow(
                                            title = s.commentaryAction,
                                            subtitle = s.needsInternet,
                                            leadingIcon = Icons.Outlined.HistoryEdu,
                                            onClick = {
                                                onOpenCatena(
                                                    com.sinq.app.data.CatenaLink.route(url, "${passage.bookName} ${passage.refLine}"),
                                                )
                                            },
                                        )
                                    }
                                },
                            ),
                        )
                    }
                }
                com.sinq.app.ui.common.ReadingProgressBar(
                    progress = com.sinq.app.ui.common.rememberLazyListProgress(listState),
                    topPadding = innerPadding.calculateTopPadding(),
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                if (at >= 0 && run.size > 1) ReaderBottomBar(
                    visible = selA < 0 && (bars.visible || atEnd),
                    middle = "${geezNumeral(at + 1)} / ${geezNumeral(run.size)}",
                    previous = run.getOrNull(at - 1)?.let { (name, to) -> ReaderTurn(name) { onTurnTo(to) } },
                    next = run.getOrNull(at + 1)?.let { (name, to) -> ReaderTurn(name) { onTurnTo(to) } }
                        ?: ReaderTurn(s.finishReadings, onBack),
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
}

/**
 * Resolve the cited verses from the bundled content. Ranges are clamped the
 * way [ScriptureRepository.passage] clamps them — a citation past the real end
 * shows what exists rather than an empty page.
 */
/** The lectionary's own label for the chant, as the ግጻዌ tables spell it. */
private const val MSBAK_ROLE = "ምስባክ"

private suspend fun resolvePassage(
    context: android.content.Context,
    psalm: Int,
    bookKey: String?,
    chapter: Int,
    start: Int,
    end: Int,
    psalmGeez: Boolean,
): Passage? {
    if (psalm >= 1) {
        val section = ScriptureRepository.psalms(context, geez = psalmGeez)
            .find { it.number == psalm } ?: return null
        val total = section.verses.size
        if (total == 0) return null
        val lo: Int
        val hi: Int
        if (start >= 1) {
            lo = start.coerceAtMost(total)
            // No explicit end = through the psalm's last verse, same as the
            // NT rule in ScriptureRepository.passage — never a single verse
            // unless the citation itself says so.
            hi = (if (end >= 1) end else total).coerceIn(lo, total)
        } else {
            lo = 1; hi = total
        }
        val verses = (lo..hi).map { n ->
            PassageVerse(n = n, text = section.verses[n - 1], header = section.verseHeaders[n])
        }
        return Passage(
            bookName = "መዝሙረ ዳዊት",
            refLine = refLine(psalm, if (start >= 1) lo else null, if (start >= 1) hi else null),
            verses = verses,
        )
    }
    bookKey ?: return null
    val book = ScriptureRepository.book(context, bookKey) ?: return null
    val cited = ScriptureRepository.passage(
        context, bookKey, chapter,
        start.takeIf { it >= 1 }, end.takeIf { it >= 1 },
    ) ?: return null
    if (cited.isEmpty()) return null
    return Passage(
        bookName = book.nameAm,
        refLine = refLine(
            chapter,
            cited.first().n.takeIf { start >= 1 },
            cited.last().n.takeIf { start >= 1 && cited.size > 1 },
        ),
        verses = cited.map { PassageVerse(it.n, it.text) },
    )
}

/** "፷፬፥፲፩–፲፪" — Ge'ez chapter፥verse(–verse), verses omitted for a whole chapter. */
private fun refLine(chapter: Int, lo: Int?, hi: Int?): String = buildString {
    append(geezNumeral(chapter))
    if (lo != null) {
        append("፥"); append(geezNumeral(lo))
        if (hi != null && hi != lo) { append("–"); append(geezNumeral(hi)) }
    }
}

