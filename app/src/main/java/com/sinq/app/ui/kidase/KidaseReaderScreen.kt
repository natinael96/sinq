package com.sinq.app.ui.kidase

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.sinq.app.data.KidaseRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.UserDataRepository
import com.sinq.app.model.KidaseIndex
import com.sinq.app.model.KidaseLine
import com.sinq.app.model.KidaseReference
import com.sinq.app.model.KidaseText
import com.sinq.app.ui.books.Rubrication
import com.sinq.app.ui.common.ChapterSheet
import com.sinq.app.ui.common.ChapterStepper
import com.sinq.app.ui.common.EditionMenu
import com.sinq.app.ui.common.EditionOption
import com.sinq.app.ui.common.KeepPlace
import com.sinq.app.ui.common.Passage
import com.sinq.app.ui.common.ReaderTitleBar
import com.sinq.app.ui.common.ReaderToolsMenu
import com.sinq.app.ui.common.SharePayload
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.appendRubricated
import com.sinq.app.ui.common.contentLoadScreen
import com.sinq.app.ui.common.rememberContentLoad
import com.sinq.app.ui.common.rememberCurrentDate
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
import com.sinq.app.ui.theme.sinqColors
import kotlinx.coroutines.launch

/** One row of the page: a section's heading, or a line under it. */
internal data class KidaseRow(val section: Int, val line: KidaseLine? = null)

internal fun kidaseRows(text: KidaseText): List<KidaseRow> =
    text.sections.flatMapIndexed { i, section ->
        listOf(KidaseRow(i)) + section.lines.map { KidaseRow(i, it) }
    }

/**
 * The row holding the passage numbered [n]. Some books start their numbers again
 * under a new heading, so of several the one nearest [near], a fraction of the
 * way down, is meant. -1 when nothing carries the number.
 */
internal fun rowNumbered(rows: List<KidaseRow>, n: Int, near: Float = 0f): Int =
    rows.indices.filter { n > 0 && rows[it].line?.n == n }
        .minByOrNull { kotlin.math.abs(it.toFloat() / rows.size - near) } ?: -1

/**
 * One text of መጽሐፈ ቅዳሴ.
 *
 * The page is set as the printed book is: in black what is said, in red who
 * says it and what is done meanwhile. The people's lines are tinted besides,
 * because they are the ones most readers of this page are waiting for.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun KidaseReaderScreen(
    textId: String,
    openAtSection: String = "",
    openAtNumber: Int = 0,
    openInEdition: String = "",
    onBack: () -> Unit,
    onOpenRoute: (String) -> Unit,
    onTurnTo: (textId: String) -> Unit,
    onWriteNote: (route: String, label: String) -> Unit,
) {
    com.sinq.app.ui.common.ReaderAwake()
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val fontStep by SettingsRepository.fontStep(context).collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val bodyFontSp = SettingsRepository.FONT_STEPS_SP[fontStep.coerceIn(0, SettingsRepository.FONT_STEPS_SP.lastIndex)]
    val stored by SettingsRepository.readerEdition(context, "kidase").collectAsState(initial = null)
    var chosen by rememberSaveable { mutableStateOf(openInEdition) }
    val wanted = chosen.ifEmpty { stored?.ifEmpty { KidaseRepository.AMHARIC } }

    val load = rememberContentLoad(textId, wanted) {
        if (wanted == null) null
        else {
            val index = KidaseRepository.index(context)
            val edition = index.text(textId)?.editionFor(wanted) ?: wanted
            index to KidaseRepository.text(context, textId, edition)
        }
    }
    // The page keeps the edition it has while the other one loads.
    var held by remember { mutableStateOf<Pair<KidaseIndex, KidaseText>?>(null) }
    LaunchedEffect(load.value) { load.value?.let { held = it } }
    val shown = load.value ?: held
    if (shown == null) {
        contentLoadScreen(load, s.kidaseTitle, onBack, missing = load.result?.isFailure == true || wanted == null)
        return
    }
    val (index, text) = shown
    val meta = index.text(textId)
    val rows = remember(text) { kidaseRows(text) }

    val listState = rememberLazyListState()
    val notice = meta != null && meta.title.size == 1
    val leading = if (notice) 1 else 0
    val atRow by remember(rows, leading) {
        derivedStateOf { (listState.firstVisibleItemIndex - leading).coerceIn(0, rows.lastIndex.coerceAtLeast(0)) }
    }
    val current = rows.getOrNull(atRow)?.section ?: 0
    fun numberAt(row: Int) = rows.take(row + 1).lastOrNull { (it.line?.n ?: 0) > 0 }?.line?.n ?: 0

    var landed by rememberSaveable(textId) { mutableStateOf(false) }
    // Set when the edition changes: the passage to find again in the other one.
    var follow by remember { mutableStateOf<Pair<Int, Float>?>(null) }
    LaunchedEffect(text) {
        val target = when {
            follow != null -> follow!!.let { (n, near) ->
                rowNumbered(rows, n, near).takeIf { it >= 0 } ?: (near * rows.size).toInt()
            }
            landed -> return@LaunchedEffect
            openAtNumber > 0 -> rowNumbered(rows, openAtNumber)
            openAtSection.isNotEmpty() -> {
                val section = text.sections.indexOfFirst { it.id == openAtSection }
                rows.indexOfFirst { it.section == section }
            }
            else -> UserDataRepository.readerPosition(context, "kidase:$textId")
                ?.let { rowNumbered(rows, it.index, it.offset / 1000f) } ?: -1
        }
        if (target >= 0) listState.scrollToItem(if (target == 0) 0 else target + leading)
        follow = null
        landed = true
    }
    KeepPlace(
        // Following a reference is a visit, not the reader's own place.
        enabled = landed && openAtNumber == 0 && openAtSection.isEmpty(),
        key = text,
        place = {
            // Read to the end, it starts again from the top the next time.
            val finished = !listState.canScrollForward && listState.canScrollBackward
            // The number and how far down it is, which hold in both editions.
            if (finished) UserDataRepository.ReaderPosition("", 0)
            else UserDataRepository.ReaderPosition("", numberAt(atRow), atRow * 1000 / rows.size.coerceAtLeast(1))
        },
        save = { UserDataRepository.savePosition(context, "kidase:$textId", it.index, it.sectionId, it.offset) },
    )

    var selA by rememberSaveable(text) { mutableIntStateOf(-1) }
    var selB by rememberSaveable(text) { mutableIntStateOf(-1) }
    val selected = flatSelectionRange(selA, selB)
    var contentsOpen by remember { mutableStateOf(false) }
    fun goTo(row: Int) = scope.launch { listState.scrollToItem(if (row <= 0) 0 else row + leading) }

    val order = index.groups.find { it.id == KidaseRepository.ORDER }?.texts.orEmpty()
    val place = order.indexOfFirst { it.id == textId }
    val today by rememberCurrentDate()
    // The order of service runs on into the anaphora, and the day says which.
    val next by produceState<Pair<String, String>?>(null, textId, today, text.edition) {
        value = when {
            place < 0 -> null
            place < order.lastIndex -> order[place + 1].let { it.id to it.titleIn(text.edition) }
            else -> anaphorasFor(context, today).firstNotNullOfOrNull { index.text(it.textId.orEmpty()) }
                ?.let { it.id to it.titleIn(text.edition) }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = text.title,
                onBack = onBack,
                titleContent = {
                    ReaderTitleBar(
                        title = text.title,
                        chapterLabel = text.sections.getOrNull(current)?.title?.takeIf { text.sections.size > 1 },
                        pickable = text.sections.size > 1,
                        onPick = { contentsOpen = true },
                    )
                },
                actions = {
                    if (!notice) {
                        EditionMenu(
                            options = listOf(
                                EditionOption(KidaseRepository.AMHARIC, s.wudaseLangAmharic),
                                EditionOption(KidaseRepository.GEEZ, s.wudaseLangGeez),
                            ),
                            selected = wanted ?: text.edition,
                            onSelect = { edition ->
                                follow = numberAt(atRow) to atRow.toFloat() / rows.size.coerceAtLeast(1)
                                chosen = edition
                                scope.launch { SettingsRepository.setReaderEdition(context, "kidase", edition) }
                            },
                        )
                    }
                    ReaderToolsMenu(
                        fontStep = fontStep,
                        maxFontStep = SettingsRepository.FONT_STEPS_SP.lastIndex,
                        onFontChange = { step -> scope.launch { SettingsRepository.setFontStep(context, step) } },
                        sharePayload = {
                            text.sections.getOrNull(current)?.let { section ->
                                SharePayload(
                                    body = section.lines.joinToString("\n") { spoken(it, s) },
                                    title = section.title,
                                    kicker = text.title,
                                )
                            }
                        },
                        onWriteNote = {
                            onWriteNote(
                                "kidase/$textId?section=${text.sections.getOrNull(current)?.id.orEmpty()}" +
                                    "&n=${numberAt(atRow)}&edition=${text.edition}",
                                text.title,
                            )
                        },
                    )
                },
            )
        },
        bottomBar = {
            val lines = selected.mapNotNull { rows.getOrNull(it)?.line }
            SelectionBar(
                visible = selA >= 0,
                onDismiss = { selA = -1; selB = -1 },
                passage = lines.takeIf { it.isNotEmpty() }?.let {
                    Passage(
                        verses = listOf(null to it.joinToString("\n") { line -> spoken(line, s) }),
                        citation = listOfNotNull(
                            text.title,
                            it.first().n.takeIf { n -> n > 0 }?.let(::geezNumeral),
                        ).joinToString("  ·  "),
                    )
                },
                imageKicker = s.kidaseTitle,
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize()) {
            ReadingColumn(innerPadding = inner, state = listState) {
                if (notice) {
                    item(key = "notice") {
                        // Only worth saying to someone who asked for the other edition.
                        if (wanted != text.edition) {
                            Text(
                                s.kidaseGeezOnly,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = Spacing.sm),
                            )
                        }
                    }
                }
                items(rows.size, key = { "${text.edition}:$it" }) { i ->
                    val line = rows[i].line
                    if (line == null) {
                        SectionTitle(text.sections[rows[i].section].title, first = i == 0)
                    } else {
                        LineRow(
                            line = line,
                            bodyFontSp = bodyFontSp,
                            selected = i in selected,
                            onTap = {
                                val (a, b) = advanceFlatSelection(selA, i)
                                selA = a
                                selB = b
                            },
                            seeTitle = line.see?.let { index.text(it.text)?.titleIn(text.edition) },
                            onSee = { see -> onOpenRoute("kidase/${see.text}?n=${see.from}&edition=${text.edition}") },
                        )
                    }
                }
                item(key = "stepper") {
                    val previous = order.getOrNull(place - 1)
                    ChapterStepper(
                        previousLabel = previous?.titleIn(text.edition),
                        nextLabel = next?.second,
                        onPrevious = previous?.let { { onTurnTo(it.id) } },
                        onNext = next?.let { { onTurnTo(it.first) } },
                    )
                }
                item { Spacer(Modifier.height(Spacing.huge)) }
            }
            com.sinq.app.ui.common.ReadingProgressBar(
                progress = com.sinq.app.ui.common.rememberLazyListProgress(listState),
                topPadding = inner.calculateTopPadding(),
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
    if (contentsOpen) {
        ChapterSheet(
            count = text.sections.size,
            current = current,
            onPick = { picked ->
                contentsOpen = false
                goTo(rows.indexOfFirst { it.section == picked })
            },
            onDismiss = { contentsOpen = false },
            labelFor = { text.sections[it].title },
        )
    }
}

private fun office(line: KidaseLine, s: Strings): String? {
    val name = when (line.who) {
        KidaseLine.PRIEST -> s.kidasePriest
        KidaseLine.DEACON -> s.kidaseDeacon
        KidaseLine.PEOPLE -> s.kidasePeople
        else -> return null
    }
    return if (line.assist) s.kidaseAssisting(name) else name
}

/** A line as it is copied and shared: who says it, what, how often. */
private fun spoken(line: KidaseLine, s: Strings): String = buildString {
    office(line, s)?.let { append(it).append("፦ ") }
    append(line.text)
    if (line.times > 1) append(" (").append(s.kidaseTimes(line.times)).append(")")
}

@Composable
private fun SectionTitle(title: String, first: Boolean) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium.inReadingFont(),
        color = sinqColors.arke,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (first) Spacing.sm else Spacing.xxl, bottom = Spacing.md)
            .semantics { heading() },
    )
}

@Composable
private fun LineRow(
    line: KidaseLine,
    bodyFontSp: Int,
    selected: Boolean,
    onTap: () -> Unit,
    seeTitle: String?,
    onSee: (KidaseReference) -> Unit,
) {
    val s = LocalStrings.current
    val red = sinqColors.arke
    val gold = MaterialTheme.colorScheme.secondary
    val style = readingBodyStyle(bodyFontSp)
    val small = style.fontSize * 0.8f
    val office = office(line, s)
    val body = remember(line, office, red, gold, small, s) {
        buildAnnotatedString {
            if (line.n > 0) {
                withStyle(SpanStyle(color = gold, fontSize = small)) { append(geezNumeral(line.n)) }
                append("  ")
            }
            if (office != null) withStyle(SpanStyle(color = red)) { append(office); append("፦ ") }
            val start = length
            appendRubricated(line.text, red, Rubrication.Scope.GENERAL)
            line.red.forEach { (a, b) -> addStyle(SpanStyle(color = red), start + a, start + b) }
            if (line.times > 1) withStyle(SpanStyle(color = red)) { append("  "); append(s.kidaseTimes(line.times)) }
        }
    }
    val tint = when {
        selected -> gold.copy(alpha = 0.20f)
        line.who == KidaseLine.PEOPLE -> gold.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(tint)
            .selectable(selected = selected, onClick = onTap)
            .padding(horizontal = Spacing.sm, vertical = 6.dp),
    ) {
        Text(body, style = style, color = MaterialTheme.colorScheme.onBackground)
        line.see?.let { see ->
            val range = when {
                see.from == 0 -> ""
                see.to > see.from -> " ${geezNumeral(see.from)}–${geezNumeral(see.to)}"
                else -> " ${geezNumeral(see.from)}"
            }
            Text(
                "${seeTitle.orEmpty()}$range  ›",
                style = MaterialTheme.typography.labelLarge.inReadingFont(),
                color = gold,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onSee(see) }
                    .heightIn(min = 48.dp)
                    .wrapContentHeight(),
            )
        }
    }
}
