package com.sinq.app.ui.psalter

import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.NumberedRow
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.rememberReaderBars
import com.sinq.app.ui.common.readerBars
import com.sinq.app.ui.common.ReaderTurn
import com.sinq.app.ui.common.ReaderEdition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ReadingMode
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.ScriptureRepository
import com.sinq.app.data.UserDataRepository
import com.sinq.app.model.Bookmark
import com.sinq.app.model.Section
import com.sinq.app.ui.reading.SectionView
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.rememberCurrentDate
import com.sinq.app.ui.common.StatePanel
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import com.sinq.app.data.HabitsRepository
import kotlinx.coroutines.flow.first

/** Pseudo hour id psalter bookmarks are stored under — never a real hour id. */
const val PSALTER_BOOKMARK_ID = "psalter"

/** Where the whole Psalter, and today's division of it, were left. */
private const val PSALTER_WHOLE = "psalter"
private const val PSALTER_TODAY = "psalter:today"

private val FONT_STEPS_SP = com.sinq.app.data.SettingsRepository.FONT_STEPS_SP

/** Traditional weekday division of the Psalter; Sunday is not yet defined.
 *  Public because Home's የዕለቱ መዝሙረ ዳዊት card names the same portion. */
fun dailyRange(day: DayOfWeek): IntRange? = when (day) {
    DayOfWeek.MONDAY -> 1..30
    DayOfWeek.TUESDAY -> 31..60
    DayOfWeek.WEDNESDAY -> 61..80
    DayOfWeek.THURSDAY -> 81..110
    DayOfWeek.FRIDAY -> 111..130
    DayOfWeek.SATURDAY -> 131..150
    DayOfWeek.SUNDAY -> null
}

enum class PsalterMode {
    AMHARIC,
    GEEZ,
    ENGLISH,
    PARALLEL_AMH_GEEZ;

    companion object {
        /** The stored edition, or Amharic when nothing usable is stored. */
        fun of(stored: String): PsalterMode = entries.firstOrNull { it.name == stored } ?: AMHARIC
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PsalterScreen(
    initialPsalmIndex: Int = -1,
    initialStartVerse: Int = -1,
    initialEndVerse: Int = -1,
    /** Null reads in the edition last chosen here. */
    initialGeez: Boolean? = null,
    /** Open the whole book where it was left, rather than today's division. */
    whole: Boolean = false,
    onBack: () -> Unit,
    onWriteNote: (route: String, label: String) -> Unit,
    /** Opens a chapter of a shelf book — Sunday's reading lives there, not here. */
    onOpenBook: (bookId: String, chapter: Int) -> Unit = { _, _ -> },
    /** Follows a route out of the selection bar — the Catena page. */
    onOpenRoute: (route: String) -> Unit = {},
) {
    com.sinq.app.ui.common.ReaderAwake()
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    var chosenMode by rememberSaveable {
        mutableStateOf(initialGeez?.let { if (it) PsalterMode.GEEZ else PsalterMode.AMHARIC })
    }
    val storedMode by SettingsRepository.readerEdition(context, "psalter")
        .collectAsState(initial = null)
    val psalterMode = chosenMode ?: storedMode?.let(PsalterMode::of)
    if (psalterMode == null) {
        com.sinq.app.ui.common.contentLoadScreen(
            com.sinq.app.ui.common.ContentLoad<Unit>(null) {}, s.psalterTitle, onBack,
        )
        return
    }
    val isParallel = psalterMode == PsalterMode.PARALLEL_AMH_GEEZ
    val geez = psalterMode == PsalterMode.GEEZ
    val activeEdition = when (psalterMode) {
        PsalterMode.AMHARIC -> ScriptureRepository.PSALMS_AMHARIC_EDITION
        PsalterMode.GEEZ -> ScriptureRepository.PSALMS_GEEZ_EDITION
        PsalterMode.ENGLISH -> ScriptureRepository.PSALMS_ENGLISH_EDITION
        PsalterMode.PARALLEL_AMH_GEEZ -> ScriptureRepository.PSALMS_AMHARIC_EDITION
    }
    val psalmsLoad = com.sinq.app.ui.common.rememberContentLoad(activeEdition) {
        ScriptureRepository.psalms(context, activeEdition)
    }
    val parallelPsalms by produceState<List<Section>>(emptyList(), isParallel) {
        value = if (isParallel) ScriptureRepository.psalms(context, ScriptureRepository.PSALMS_GEEZ_EDITION) else emptyList()
    }
    val parallelMap = remember(parallelPsalms) { parallelPsalms.associateBy { it.number } }

    // The edition on screen while another one loads.
    //
    // Switching edition is the one thing that makes this screen load again, and
    // emptying the reader for it took the ግእዝ/አማርኛ control off the bar along
    // with everything else: contentLoadScreen draws a top bar of its own, and it
    // carries no actions. Parsing either Psalter is half a megabyte of JSON —
    // 40ms on a desktop JVM, several hundred on a phone — so the control was
    // simply absent for as long as the switch took, and a second tap in that
    // window landed on nothing at all. That is what "it stops after a couple of
    // toggles" was: not a toggle that failed, a toggle that was not there.
    //
    // So the reader keeps the text it has, control included, and swaps when the
    // other edition arrives. Held in a LaunchedEffect rather than assigned
    // during composition, which would be a write to state from inside a
    // composition pass.
    val fresh = psalmsLoad.value
    var held by remember { mutableStateOf(emptyList<Section>()) }
    androidx.compose.runtime.LaunchedEffect(fresh) { if (!fresh.isNullOrEmpty()) held = fresh }
    val psalms = fresh ?: held
    // Showing the previous edition while the next one parses is only honest if
    // the page says so, because the control has already changed its label.
    val reloading = psalmsLoad.result == null && psalms.isNotEmpty()
    val fontStep by SettingsRepository.fontStep(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val readingMode by SettingsRepository.readingMode(context)
        .collectAsState(initial = ReadingMode.VERTICAL)
    val bookmarks by UserDataRepository.bookmarks(context).collectAsState(initial = emptyList())
    // Scope to the Psalter's own group — an hour may bookmark the same "ps_N" id.
    val bookmarkedIds = remember(bookmarks) {
        bookmarks.filter { it.hourId == PSALTER_BOOKMARK_ID }.map { it.sectionId }.toSet()
    }
    val bodyFontSp = FONT_STEPS_SP[fontStep.coerceIn(0, FONT_STEPS_SP.lastIndex)]

    // A ግጻዌ psalm link carries the cited verse range; tint just that psalm's verses.
    // Opened from a bookmark: show the whole psalter so the target psalm exists.
    var daily by rememberSaveable { mutableStateOf(initialPsalmIndex < 0 && !whole) }
    val today by rememberCurrentDate()
    val range = remember(today) { dailyRange(today.dayOfWeek) }
    // derivedStateOf (not a plain remember) so the pager/list lambdas below read
    // the current list at call time — a recomputed local would leave pageCount and
    // key lambdas holding different generations of the list while psalms load.
    //
    // The list itself arrives through [rememberUpdatedState] rather than being
    // captured, and this is remembered on [range] alone. Re-keying it on the
    // list would build a new derivedStateOf whenever the edition changed, and
    // pageCount and the key lambdas — remembered once — would go on reading the
    // old one.
    val currentPsalms by androidx.compose.runtime.rememberUpdatedState(psalms)
    val shown by remember(range) {
        derivedStateOf {
            if (!daily) currentPsalms
            else range?.let { r -> currentPsalms.filter { it.number in r } } ?: emptyList()
        }
    }
    // The vertical list has the today/whole switch before the psalms.
    fun headerCount() = 1

    var showContents by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { shown.size })
    val bars = rememberReaderBars()
    val atEnd by remember(listState) { derivedStateOf { !listState.canScrollForward && listState.canScrollBackward } }
    val planState by com.sinq.app.data.ReadingPlanRepository.state(context)
        .collectAsState(initial = com.sinq.app.model.ReadingPlanState())
    val motion = com.sinq.app.ui.theme.LocalMotion.current
    val distractionFree = com.sinq.app.ui.common.rememberDistractionFreeState()
    val isImmersive = distractionFree.isImmersive

    // Psalm index (into `shown`) to land on; -1 = none. Set from a bookmark and
    // when switching reading mode, so the position carries over.
    var anchor by remember { mutableIntStateOf(initialPsalmIndex) }
    LaunchedEffect(readingMode, anchor, shown.size) {
        if (anchor < 0 || shown.isEmpty()) return@LaunchedEffect
        val target = anchor.coerceIn(0, shown.size - 1)
        when (readingMode) {
            ReadingMode.VERTICAL -> listState.scrollToItem(target + headerCount())
            ReadingMode.HORIZONTAL -> pagerState.scrollToPage(target)
        }
    }

    // Carry on where the reader stopped. Today's division only does so within
    // the day: next week it is a new reading and starts from its first psalm.
    var placed by rememberSaveable { mutableStateOf(initialPsalmIndex >= 0) }
    LaunchedEffect(placed, shown.isEmpty()) {
        if (placed || shown.isEmpty()) return@LaunchedEffect
        val place = UserDataRepository.readerPosition(context, if (daily) PSALTER_TODAY else PSALTER_WHOLE)
            ?.takeIf { !daily || it.index == today.toEpochDay().toInt() }
        val target = shown.indexOfFirst { it.id == place?.sectionId }
        when (readingMode) {
            ReadingMode.VERTICAL ->
                if (target >= 0) listState.scrollToItem(target + headerCount(), place?.offset ?: 0)
                else listState.scrollToItem(0)
            ReadingMode.HORIZONTAL -> pagerState.scrollToPage(target.coerceAtLeast(0))
        }
        placed = true
    }
    com.sinq.app.ui.common.KeepPlace(
        // A cited verse is a visit, not the reader's own place in the book.
        enabled = placed && initialStartVerse <= 0 && shown.isNotEmpty(),
        key = daily to readingMode,
        place = {
            val vertical = readingMode == ReadingMode.VERTICAL
            val index = if (vertical) listState.firstVisibleItemIndex - headerCount() else pagerState.currentPage
            shown.getOrNull(index.coerceAtLeast(0))?.let {
                UserDataRepository.ReaderPosition(
                    sectionId = it.id,
                    index = if (daily) today.toEpochDay().toInt() else it.number ?: 1,
                    offset = if (vertical && index >= 0) listState.firstVisibleItemScrollOffset else 0,
                )
            }
        },
        save = {
            UserDataRepository.savePosition(
                context, if (daily) PSALTER_TODAY else PSALTER_WHOLE, it.index, it.sectionId, it.offset,
            )
            if (!daily) {
                UserDataRepository.saveLastScripture(context, "psalms", it.index)
            }
        },
    )

    val readingProgress by remember(shown.size, listState, pagerState, readingMode) {
        derivedStateOf {
            if (shown.size <= 1) 0f
            else {
                if (readingMode == ReadingMode.VERTICAL) {
                    val idx = (listState.firstVisibleItemIndex - headerCount()).coerceAtLeast(0)
                    val maxIdx = (shown.size - 1).coerceAtLeast(1)
                    val firstVisible = listState.layoutInfo.visibleItemsInfo.firstOrNull()
                    val offset = if (firstVisible != null && firstVisible.size > 0) {
                        (listState.firstVisibleItemScrollOffset.toFloat() / firstVisible.size) / maxIdx
                    } else 0f
                    ((idx.toFloat() / maxIdx) + offset).coerceIn(0f, 1f)
                } else {
                    val page = pagerState.currentPage
                    val offset = pagerState.currentPageOffsetFraction
                    ((page + offset) / (shown.size - 1)).coerceIn(0f, 1f)
                }
            }
        }
    }

    val atPsalm by remember(readingMode, listState, pagerState) {
        derivedStateOf {
            val index = if (readingMode == ReadingMode.VERTICAL) listState.firstVisibleItemIndex - headerCount() else pagerState.currentPage
            index.coerceIn(0, (shown.size - 1).coerceAtLeast(0))
        }
    }
    // Reaching the last of the day's psalms is having read them.
    val dayRead = daily && placed && shown.isNotEmpty() &&
        if (readingMode == ReadingMode.VERTICAL) atEnd else pagerState.settledPage == shown.lastIndex
    LaunchedEffect(dayRead, today) {
        if (dayRead) com.sinq.app.data.HabitsRepository.markDone(context, today.toString(), "bible")
    }

    // Taking the screen over is for having nothing to show — the first open,
    // or content that is genuinely missing. Never for a switch of edition.
    //
    // This used to sit directly under the load, which meant that switching
    // edition returned from the composable for as long as it took, disposing
    // everything below: the scroll position, the pager, and `daily`. Tapping
    // ግእዝ while reading the whole Psalter threw the reader back to the top of
    // today's division.
    if (psalms.isEmpty()) {
        com.sinq.app.ui.common.contentLoadScreen(psalmsLoad, s.psalterTitle, onBack, missing = true)
        return
    }

    fun toggleBookmark(section: Section) {
        scope.launch {
            UserDataRepository.toggleBookmark(
                context,
                Bookmark(
                    hourId = PSALTER_BOOKMARK_ID,
                    hourName = s.psalterTitle,
                    sectionId = section.id,
                    // Index into the whole psalter, so opening the bookmark can
                    // scroll there regardless of the daily filter.
                    sectionIndex = (section.number ?: 1) - 1,
                    title = section.title,
                    subtitle = section.subtitle,
                ),
            )
        }
    }

    fun show(today: Boolean) {
        if (daily == today) return
        daily = today
        // The other list has a place of its own to land on.
        placed = false
        anchor = -1
    }
    fun goTo(index: Int) {
        scope.launch {
            if (readingMode == ReadingMode.VERTICAL) listState.scrollToItem(index + headerCount())
            else pagerState.scrollToPage(index)
        }
    }
    val portion = @Composable {
        com.sinq.app.ui.common.SwitchBar(
            options = listOf(true to s.dailyPsalms, false to s.wholePsalter),
            selected = daily,
            onSelect = ::show,
        )
    }

    Scaffold(
        modifier = if (readingMode == ReadingMode.VERTICAL && !isImmersive) Modifier.readerBars(bars) else Modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AnimatedVisibility(
                visible = !isImmersive,
                enter = slideInVertically(motion.spec(com.sinq.app.ui.theme.Motion.standard)) { -it } + fadeIn(motion.spec(com.sinq.app.ui.theme.Motion.fast)),
                exit = slideOutVertically(motion.spec(com.sinq.app.ui.theme.Motion.standard)) { -it } + fadeOut(motion.spec(com.sinq.app.ui.theme.Motion.fast)),
            ) {
                SinqTopBar(
                    title = s.psalterTitle,
                    // The division being read, so the title bar answers "which
                    // psalms am I looking at" without a second glance.
                    subtitle = if (daily && range != null) s.psalmRange(range.first, range.last) else null,
                    onBack = onBack,
                    scrollBehavior = bars.top,
                    actions = {
                        fun edition(mode: PsalterMode, label: String) = ReaderEdition(label, mode == psalterMode) {
                            chosenMode = mode
                            scope.launch { SettingsRepository.setReaderEdition(context, "psalter", mode.name) }
                        }
                        com.sinq.app.ui.common.ReaderToolsMenu(
                            editions = listOf(
                                edition(PsalterMode.AMHARIC, s.wudaseLangAmharic),
                                edition(PsalterMode.GEEZ, s.wudaseLangGeez),
                                edition(PsalterMode.ENGLISH, "English"),
                                edition(PsalterMode.PARALLEL_AMH_GEEZ, "${s.wudaseLangAmharic} + ${s.wudaseLangGeez}"),
                            ),
                            onWriteNote = {
                                val langCode = when (psalterMode) {
                                    PsalterMode.GEEZ -> "gez"
                                    PsalterMode.ENGLISH -> "en"
                                    else -> "am"
                                }
                                onWriteNote(
                                    "psalter?section=${((shown.getOrNull(atPsalm)?.number ?: 1) - 1)}&lang=$langCode",
                                    shown.getOrNull(atPsalm)?.title ?: s.psalterTitle,
                                )
                            },
                            readingMode = readingMode,
                            onToggleReadingMode = {
                                // Preserve the visible Psalm when changing layout.
                                anchor = atPsalm
                                scope.launch {
                                    SettingsRepository.setReadingMode(
                                        context,
                                        if (readingMode == ReadingMode.VERTICAL) ReadingMode.HORIZONTAL
                                        else ReadingMode.VERTICAL,
                                    )
                                }
                            },
                        )
                    },
                )
            }
        },
    ) { innerPadding ->
        val contentPadding = if (isImmersive) PaddingValues(0.dp) else innerPadding
        Box(Modifier.fillMaxSize()) {
            if (shown.size > 1 && !reloading) {
                com.sinq.app.ui.common.ReadingProgressBar(
                    progress = readingProgress,
                    topPadding = if (!isImmersive) innerPadding.calculateTopPadding() else 0.dp,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
            if (reloading) {
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (!isImmersive) innerPadding.calculateTopPadding() else 0.dp)
                        .height(2.dp)
                        .align(Alignment.TopCenter),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = androidx.compose.ui.graphics.Color.Transparent,
                )
            }
            if (daily && range == null) {
                // No division of the Psalter is appointed for Sunday, and this
                // used to say so and stop. But the printed ዳዊት does not stop:
                // after the hundred and fifty psalms it carries the fifteen
                // canticles and መኃልየ መኃልይ, and those are Sunday's reading. The
                // book on the shelf follows the edition being read here.
                SundayCanticles(
                    geez = geez,
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                    onOpen = onOpenBook,
                    portion = portion,
                    onWholePsalter = { show(false) },
                )
            } else when (readingMode) {
                ReadingMode.VERTICAL -> {
                    ReadingColumn(
                        state = listState,
                        innerPadding = contentPadding,
                        onDoubleTap = { distractionFree.toggle() },
                        onTap = bars::show,
                    ) {
                        item(key = "portion") {
                            Column(Modifier.padding(vertical = Spacing.sm)) {
                                portion()
                                if (daily && range != null) {
                                    Text(
                                        s.psalmRange(range.first, range.last),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                                    )
                                }
                            }
                        }
                        items(shown.size, key = { shown[it].id }) { i ->
                            val section = shown[i]
                            SectionView(
                                section = section,
                                bodyFontSp = bodyFontSp,
                                isBookmarked = section.id in bookmarkedIds,
                                onToggleBookmark = { toggleBookmark(section) },
                                parallelSection = if (isParallel) parallelMap[section.number] else null,
                            )
                        }
                        if (daily) item(key = "ending") { DayEnding(onBack) }
                    }
                }
                ReadingMode.HORIZONTAL -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding),
                    ) {
                        Box(Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.xs)) { portion() }
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f),
                            key = { shown.getOrNull(it)?.id ?: it },
                        ) { page ->
                            // getOrNull: a composed page can outlive the list for a frame
                            // when the daily/all toggle shrinks it under the pager.
                            val section = shown.getOrNull(page) ?: return@HorizontalPager
                            ReadingColumn(
                                innerPadding = PaddingValues(0.dp),
                                onDoubleTap = { distractionFree.toggle() },
                            ) {
                                item {
                                    SectionView(
                                        section = section,
                                        bodyFontSp = bodyFontSp,
                                        isBookmarked = section.id in bookmarkedIds,
                                        onToggleBookmark = { toggleBookmark(section) },
                                        parallelSection = if (isParallel) parallelMap[section.number] else null,
                                    )
                                    if (daily && page == shown.lastIndex) DayEnding(onBack)
                                }
                            }
                        }
                    }
                }
            }
            if (shown.isNotEmpty()) com.sinq.app.ui.common.ReaderBottomBar(
                visible = !isImmersive && (readingMode == ReadingMode.HORIZONTAL || bars.visible || atEnd),
                middle = "${s.contents} · ${s.numeral(shown.getOrNull(atPsalm)?.number ?: 1)}",
                onMiddle = { showContents = true },
                previous = shown.getOrNull(atPsalm - 1)?.let { p -> ReaderTurn(s.psalmTag(p.number ?: 1)) { goTo(atPsalm - 1) } },
                next = shown.getOrNull(atPsalm + 1)?.let { p -> ReaderTurn(s.psalmTag(p.number ?: 1)) { goTo(atPsalm + 1) } },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showContents) {
        val read = remember(planState) { planState.readChapters }
        com.sinq.app.ui.common.ChapterSheet(
            count = shown.size,
            current = atPsalm,
            onPick = { showContents = false; goTo(it) },
            onDismiss = { showContents = false },
            marked = remember(shown, read) {
                shown.indices.filter {
                    com.sinq.app.data.ReadingPlanRepository.chapterKey("psalms", shown[it].number ?: 0) in read
                }.toSet()
            },
            numberFor = { shown.getOrNull(it)?.number ?: 1 },
            header = {
                portion()
                Spacer(Modifier.height(Spacing.md))
            },
        )
    }
}

/** The last of the day's psalms: the portion is finished. */
@Composable
private fun DayEnding(onHome: () -> Unit) {
    val s = LocalStrings.current
    com.sinq.app.ui.common.ReaderEnding(s.psalterDayDone, null, s.backHome, onHome)
}

/**
 * Sunday's reading: the twenty chapters of ጸሎት ነቢያት, in the edition the Psalter
 * is being read in. The chapters open in the book reader rather than inline,
 * so a canticle uses the same quiet prayer layout and bookmark controls.
 */
@Composable
private fun SundayCanticles(
    geez: Boolean,
    modifier: Modifier,
    portion: @Composable () -> Unit,
    onOpen: (bookId: String, chapter: Int) -> Unit,
    onWholePsalter: () -> Unit,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val title = if (geez) SUNDAY_BOOK_GEEZ else SUNDAY_BOOK_AMHARIC
    val book by produceState<Result<com.sinq.app.model.Book?>?>(null, title) {
        value = runCatching {
            com.sinq.app.data.BookRepository.all(context).find { it.title == title }
                ?.let { com.sinq.app.data.BookRepository.book(context, it.id) }
        }
    }
    // "Nothing is set for Sunday" used to flash up here every week while the
    // book that is set for Sunday was still being read.
    val loaded = book ?: return com.sinq.app.ui.common.LoadingPanel(modifier)
    val found = loaded.getOrNull()
    if (found == null) {
        // The shelf is missing the book — say the old thing rather than nothing.
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            StatePanel(
                icon = Icons.Outlined.LibraryMusic,
                title = s.noSundayDivision,
                actionLabel = s.wholePsalter,
                onAction = onWholePsalter,
            )
        }
        return
    }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
    ) {
        item(key = "head") {
            portion()
            Spacer(Modifier.height(Spacing.lg))
            com.sinq.app.ui.common.SectionHeader(s.sundayCanticlesTitle)
            Text(
                text = s.sundayCanticlesBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.xxs, bottom = Spacing.md),
            )
        }
        itemsIndexed(found.chapters, key = { _, ch -> ch.number }) { index, chapter ->
            GroupedRow(first = index == 0, last = index == found.chapters.lastIndex) {
                NumberedRow(
                    number = geezNumeral(chapter.number),
                    title = chapter.title.substringBefore("(").trim(),
                    subtitle = chapter.title.substringAfter("(", "").removeSuffix(")").trim().ifBlank { null },
                    onClick = { onOpen(found.id, chapter.number) },
                )
            }
        }
    }
}

/** The two editions of the book on the shelf, matched by title. */
private const val SUNDAY_BOOK_AMHARIC = "ጸሎት ነቢያት በአማርኛ"
private const val SUNDAY_BOOK_GEEZ = "ጸሎት ነቢያት በግእዝ"
