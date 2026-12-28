package com.sinq.app.ui.reading

import androidx.compose.foundation.layout.Arrangement
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.settings.prayerLevelLabel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.sinq.app.ui.common.ChapterSheet
import com.sinq.app.ui.common.rememberReaderBars
import com.sinq.app.ui.common.readerBars
import com.sinq.app.ui.common.ReaderTurn
import com.sinq.app.ui.common.ReaderEnding
import com.sinq.app.ui.common.ReaderBottomBar
import com.sinq.app.ui.common.ReaderBarRoom
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ContentRepository
import com.sinq.app.data.HoursRepository
import com.sinq.app.data.LayoutRepository
import com.sinq.app.data.PrayerLayout
import com.sinq.app.data.PrayerLevelRepository
import com.sinq.app.data.PrayerLevel
import com.sinq.app.data.ReadingMode
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.UserDataRepository
import com.sinq.app.model.Bookmark
import com.sinq.app.model.Hour
import com.sinq.app.model.HourLayout
import com.sinq.app.model.Section
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.LocalMotion
import com.sinq.app.ui.theme.ReadingMaxWidth
import com.sinq.app.ui.theme.Spacing
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import com.sinq.app.ui.theme.inReadingFont
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.compose.runtime.snapshotFlow

private val FONT_STEPS_SP = com.sinq.app.data.SettingsRepository.FONT_STEPS_SP

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingScreen(
    hourId: String,
    initialSectionIndex: Int = -1,
    /** Preferred over [initialSectionIndex]: section ids are permanent, while an
     *  index shifts as soon as the user reorders or hides sections. */
    initialSectionId: String? = null,
    onBack: () -> Unit,
    onSwitchHour: (String) -> Unit = {},
    /** Opens a journal entry anchored to the section in view. */
    onWriteNote: (route: String, label: String) -> Unit,
) {
    val context = LocalContext.current
    val hourLoad = com.sinq.app.ui.common.rememberContentLoad(hourId) {
        com.sinq.app.data.HoursRepository.hourById(context, hourId)
    }
    val hour = hourLoad.value
    if (com.sinq.app.ui.common.contentLoadScreen(hourLoad, com.sinq.app.ui.strings.LocalStrings.current.hoursHeader, onBack, hour == null)) return
    // All hours for the title dropdown (switch prayer without going back).
    val allHours by produceState<List<Hour>>(initialValue = emptyList()) {
        value = com.sinq.app.data.HoursRepository.visibleHours(context)
    }
    var hourMenu by remember { mutableStateOf(false) }
    val fontStep by SettingsRepository.fontStep(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val readingMode by SettingsRepository.readingMode(context)
        .collectAsState(initial = ReadingMode.VERTICAL)
    val keepScreenOn by SettingsRepository.keepScreenOn(context).collectAsState(initial = true)
    val prayerLevel by SettingsRepository.prayerLevel(context).collectAsState(initial = PrayerLevel.FULL)
    // A reader can pray more or less of this hour without changing the saved setting.
    var levelHere by rememberSaveable(hourId) { mutableStateOf<PrayerLevel?>(null) }
    val effectivePrayerLevel = levelHere ?: prayerLevel
    val bookmarks by UserDataRepository.bookmarks(context).collectAsState(initial = emptyList())
    // Scope to this hour: the same section id can be bookmarked from elsewhere
    // (a psalm added into an hour shares its id with the Psalter's copy).
    val bookmarkedIds = remember(bookmarks, hourId) {
        bookmarks.filter { it.hourId == hourId }.map { it.sectionId }.toSet()
    }
    val layout by LayoutRepository.layout(context, hourId).collectAsState(initial = HourLayout())
    var showContents by remember { mutableStateOf(false) }
    val today by com.sinq.app.ui.common.rememberCurrentDate()
    // Apply the user's per-hour customization (show/hide, reorder, added psalms) and the day's Gospel.
    val sectionLoad = com.sinq.app.ui.common.rememberContentLoad(hour, layout, effectivePrayerLevel, today) {
        val h = hour
        if (h == null) emptyList()
        else {
            val extras = layout.added.mapNotNull { ContentRepository.psalm(context, it) }
            val base = PrayerLevelRepository.apply(
                context,
                hourId,
                PrayerLayout.ordered(h.sections, extras, layout)
                    .filter { it.type == "gospel" || it.id !in layout.hidden },
                effectivePrayerLevel,
            )
            ContentRepository.withDynamicGospel(context, hourId, base, today)
        }
    }
    val sections = sectionLoad.value.orEmpty()

    // The two readers are declared above the loading screen, not below it.
    //
    // This load re-runs without leaving the hour — ቀጥል opens the full office,
    // and editing the hour's layout changes it too — and a `return` above these
    // disposes them, so the reader came back at the top of the office. The saved
    // position put it right again a moment later, which made it a flash and a
    // jump rather than a loss, but the jump was the reader's own place being
    // thrown away and then fetched back off the disk.
    //
    // The section list reaches pageCount through [rememberUpdatedState]: the
    // lambda is remembered once, and while the reload is in flight the captured
    // list is empty.
    val currentSections by androidx.compose.runtime.rememberUpdatedState(sections)
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { currentSections.size })

    // Everything below here is about text that has arrived. `anchor` and the
    // effects that restore a place deliberately stay below: they are rebuilt
    // from the position saved on disk, which is where the reader actually is,
    // where a preserved `anchor` would still hold the section they landed on.
    if (com.sinq.app.ui.common.contentLoadScreen(sectionLoad, hour?.name.orEmpty(), onBack)) return
    val contentsIndex by remember(readingMode, listState, pagerState) {
        derivedStateOf {
            if (readingMode == ReadingMode.VERTICAL) listState.firstVisibleItemIndex
            else pagerState.currentPage
        }
    }
    val progressKey = "prayer:$hourId:$today:${sections.map { it.id }}"
    val weights = remember(sections) { sections.map { section -> section.verses.sumOf { it.length } } }
    val recordRead = com.sinq.app.ui.common.rememberHalfwayRead(progressKey) {
        com.sinq.app.data.HabitsRepository.markDone(context, today.toString(),
            com.sinq.app.data.HabitsRepository.hourHabitId(hourId))
    }
    if (readingMode == ReadingMode.VERTICAL) {
        com.sinq.app.ui.common.ObserveReadingProgress(listState, progressKey, weights, onProgress = recordRead)
    }
    val pageWasSwiped = com.sinq.app.ui.common.rememberReadingGesture(pagerState.interactionSource, progressKey)
    val scope = rememberCoroutineScope()
    val bars = rememberReaderBars()
    val bodyFontSp = FONT_STEPS_SP[fontStep.coerceIn(0, FONT_STEPS_SP.lastIndex)]
    val s = com.sinq.app.ui.strings.LocalStrings.current
    val motion = LocalMotion.current
    val distractionFree = com.sinq.app.ui.common.rememberDistractionFreeState()
    val isImmersive = distractionFree.isImmersive

    val readingProgress by remember(sections.size, listState, pagerState, readingMode) {
        derivedStateOf {
            if (sections.size <= 1) 0f
            else {
                val idx = if (readingMode == ReadingMode.VERTICAL) listState.firstVisibleItemIndex else pagerState.currentPage
                (idx.toFloat() / (sections.size - 1)).coerceIn(0f, 1f)
            }
        }
    }

    val atEnd by remember(listState) { derivedStateOf { !listState.canScrollForward && listState.canScrollBackward } }

    // The section we want kept in view; shared across both readers so the
    // position survives a mode switch.
    var anchor by remember(hourId) { mutableIntStateOf(-1) }
    var anchorOffset by remember(hourId) { mutableIntStateOf(0) }
    // Neighbours in the user's own order, so hiding an hour doesn't leave a gap.
    val nextHour = remember(allHours, hourId) { com.sinq.app.data.PrayerSchedule.next(allHours, hourId) }

    val dayKey = "prayer-day:$hourId"
    // Record recent + decide the initial anchor once content is ready.
    LaunchedEffect(hour, sections.map { it.id }) {
        val h = hour ?: return@LaunchedEffect
        if (sections.isEmpty()) return@LaunchedEffect
        UserDataRepository.recordRecent(context, h.id)
        // Resolve the target to the displayed (customized) list. A section id is
        // exact; the legacy index is a fallback for bookmarks saved before ids
        // were passed, and only means anything against the full section list.
        anchor = when {
            initialSectionId != null ->
                sections.indexOfFirst { it.id == initialSectionId }.takeIf { it >= 0 } ?: 0
            initialSectionIndex >= 0 -> {
                val targetId = h.sections.getOrNull(initialSectionIndex)?.id
                sections.indexOfFirst { it.id == targetId }.takeIf { it >= 0 } ?: 0
            }
            else -> {
                // The place is kept for the day it was left on: tomorrow's prayer
                // of this hour is a new prayer, and starts from its beginning.
                val saved = UserDataRepository.readerPosition(context, h.id)
                    ?.takeIf { UserDataRepository.readerPosition(context, dayKey)?.index == today.toEpochDay().toInt() }
                val target = UserDataRepository.resolvePosition(saved, sections.map { it.id }, 0)
                anchorOffset = if (saved?.sectionId == sections.getOrNull(target)?.id) saved?.offset ?: 0 else 0
                target
            }
        }
    }

    // Restore before subscribing, otherwise the initial zero overwrites the saved place.
    // A mode change captures the current section before moving the other reader.
    var previousMode by remember(hourId) { mutableStateOf(readingMode) }
    LaunchedEffect(readingMode, anchor, sections.map { it.id }) {
        if (anchor < 0 || sections.isEmpty()) return@LaunchedEffect
        val changedMode = previousMode != readingMode
        val target = if (changedMode) {
            if (previousMode == ReadingMode.VERTICAL) listState.firstVisibleItemIndex else pagerState.currentPage
        } else anchor
        previousMode = readingMode
        if (readingMode == ReadingMode.VERTICAL) listState.scrollToItem(target.coerceIn(0, sections.lastIndex), if (changedMode) 0 else anchorOffset)
        else pagerState.scrollToPage(target.coerceIn(0, sections.lastIndex))
        snapshotFlow {
            if (readingMode == ReadingMode.VERTICAL) listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            else pagerState.currentPage to 0
        }.collectLatest { (index, offset) ->
            kotlinx.coroutines.delay(200)
            sections.getOrNull(index)?.let { section ->
                UserDataRepository.savePosition(context, hourId, index, section.id, offset)
                // Prayed to its end, it starts again from the top if it is opened again.
                val left = if (atEnd) 0 else today.toEpochDay().toInt()
                UserDataRepository.savePosition(context, dayKey, left)
            }
        }
    }
    com.sinq.app.ui.common.ReaderAwake()

    fun toggleBookmark(section: Section, index: Int) {
        val h = hour ?: return
        scope.launch {
            UserDataRepository.toggleBookmark(
                context,
                Bookmark(
                    hourId = h.id,
                    hourName = h.name,
                    sectionId = section.id,
                    sectionIndex = index,
                    title = section.title,
                    subtitle = section.subtitle,
                ),
            )
        }
    }

    Scaffold(
        // Collapsing app bar only makes sense for vertical reading; in paged mode the
        // nested-scroll connection can swallow the pager's swipes, so leave it off.
        modifier = if (readingMode == ReadingMode.VERTICAL && !isImmersive) {
            Modifier.readerBars(bars)
        } else {
            Modifier
        },
        topBar = {
            AnimatedVisibility(
                visible = !isImmersive,
                enter = slideInVertically(motion.spec(com.sinq.app.ui.theme.Motion.standard)) { -it } + fadeIn(motion.spec(com.sinq.app.ui.theme.Motion.fast)),
                exit = slideOutVertically(motion.spec(com.sinq.app.ui.theme.Motion.standard)) { -it } + fadeOut(motion.spec(com.sinq.app.ui.theme.Motion.fast)),
            ) {
                SinqTopBar(
                    title = hour?.name ?: "",
                    onBack = onBack,
                    scrollBehavior = bars.top,
                    titleContent = {
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(role = Role.DropdownList) { hourMenu = true }
                                    .padding(horizontal = Spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = hour?.name ?: "",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    Icons.Filled.ArrowDropDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DropdownMenu(expanded = hourMenu, onDismissRequest = { hourMenu = false }) {
                                allHours.forEach { h ->
                                    val isCurrent = h.id == hourId
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                h.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (isCurrent) MaterialTheme.colorScheme.secondary
                                                else MaterialTheme.colorScheme.onSurface,
                                            )
                                        },
                                        onClick = {
                                            hourMenu = false
                                            if (!isCurrent) onSwitchHour(h.id)
                                        },
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        com.sinq.app.ui.common.ReaderToolsMenu(
                            onWriteNote = {
                                val section = sections.getOrNull(contentsIndex)
                                val h = hour
                                if (section != null && h != null) {
                                    onWriteNote(
                                        "reading/${h.id}?sectionId=${android.net.Uri.encode(section.id)}",
                                        "${h.name} · ${section.title}",
                                    )
                                }
                            },
                            readingMode = readingMode,
                            onToggleReadingMode = {
                                // Preserve the visible passage when changing layout.
                                anchor = if (readingMode == ReadingMode.VERTICAL) {
                                    listState.firstVisibleItemIndex
                                } else {
                                    pagerState.currentPage
                                }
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
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        val contentPadding = if (isImmersive) PaddingValues(0.dp) else innerPadding
        Box(Modifier.fillMaxSize()) {
            if (sections.isEmpty()) com.sinq.app.ui.common.StatePanel(
                title = s.contentUnavailable, body = s.customizeIntro,
                modifier = Modifier.padding(contentPadding),
            )
            val ending = @Composable {
                ReaderEnding(
                    title = s.prayedTodayTitle,
                    body = nextHour?.let {
                        s.nextHourAt(com.sinq.app.ui.common.PrayerDisplay.hourName(it.id, it.name, it.transliteration, s.languageMode), it.timeHint)
                    },
                    actionLabel = s.backHome,
                    onAction = onBack,
                )
            }
            AnimatedVisibility(
                visible = sections.isNotEmpty(),
                enter = fadeIn(tween(motion.millis(300))),
            ) {
                when (readingMode) {
                    ReadingMode.VERTICAL -> VerticalReader(
                        sections, listState, bodyFontSp, contentPadding, bookmarkedIds,
                        ::toggleBookmark,
                        ending = ending,
                        onToggleImmersive = { distractionFree.toggle() },
                        onTap = bars::show,
                    )
                    ReadingMode.HORIZONTAL -> PagedReader(
                        sections, pagerState, bodyFontSp, contentPadding, bookmarkedIds,
                        ::toggleBookmark, progressKey, weights, pageWasSwiped, recordRead, ending,
                        onToggleImmersive = { distractionFree.toggle() },
                    )
                }
            }
            if (sections.size > 1) {
                com.sinq.app.ui.common.ReadingProgressBar(
                    progress = readingProgress,
                    topPadding = if (!isImmersive) innerPadding.calculateTopPadding() else 0.dp,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
            fun goTo(index: Int) {
                scope.launch {
                    if (readingMode == ReadingMode.VERTICAL) listState.scrollToItem(index)
                    else pagerState.animateScrollToPage(index)
                }
            }
            if (sections.isNotEmpty()) ReaderBottomBar(
                visible = !isImmersive && (readingMode == ReadingMode.HORIZONTAL || bars.visible || atEnd),
                middle = s.contentsAt(contentsIndex + 1, sections.size),
                onMiddle = { showContents = true },
                previous = sections.getOrNull(contentsIndex - 1)?.let { ReaderTurn(it.title) { goTo(contentsIndex - 1) } },
                next = sections.getOrNull(contentsIndex + 1)?.let { ReaderTurn(it.title) { goTo(contentsIndex + 1) } },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showContents) {
        val groups = remember(sections, s) { hourGroups(sections, s) }
        ChapterSheet(
            count = sections.size,
            current = contentsIndex,
            onPick = { index ->
                showContents = false
                scope.launch {
                    if (readingMode == ReadingMode.VERTICAL) listState.scrollToItem(index)
                    else pagerState.scrollToPage(index)
                }
            },
            onDismiss = { showContents = false },
            marked = (0 until contentsIndex).toSet(),
            groupFor = { groups.getOrNull(it) },
            header = {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    PrayerLevel.entries.forEach { level ->
                        SelectPill(prayerLevelLabel(level, s), level == effectivePrayerLevel, { levelHere = level })
                    }
                }
                Text(
                    "${s.levelForThisPrayer} · ${s.sectionsCount(sections.size)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.md),
                )
            },
            labelFor = { i ->
                sections.getOrNull(i)?.let { listOfNotNull(it.title, it.subtitle?.takeIf { sub -> sub.isNotBlank() }).joinToString(" · ") }
            },
        )
    }
}

@Composable
private fun VerticalReader(
    sections: List<Section>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    bodyFontSp: Int,
    innerPadding: PaddingValues,
    bookmarkedIds: Set<String>,
    onToggleBookmark: (Section, Int) -> Unit,
    ending: @Composable () -> Unit,
    onToggleImmersive: () -> Unit = {},
    onTap: () -> Unit = {},
) {
    ReadingColumn(
        state = listState,
        innerPadding = innerPadding,
        onDoubleTap = onToggleImmersive,
        onTap = onTap,
    ) {
        items(sections.size, key = { sections[it].id }) { index ->
            val section = sections[index]
            if (section.part != null && sections.getOrNull(index - 1)?.part != section.part) {
                PartHeader(section.part)
            }
            SectionView(
                section = section,
                bodyFontSp = bodyFontSp,
                isBookmarked = section.id in bookmarkedIds,
                onToggleBookmark = { onToggleBookmark(section, index) },
            )
        }
        if (sections.isNotEmpty()) item(key = "ending") { ending() }
    }
}

@Composable
private fun PagedReader(
    sections: List<Section>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    bodyFontSp: Int,
    innerPadding: PaddingValues,
    bookmarkedIds: Set<String>,
    onToggleBookmark: (Section, Int) -> Unit,
    progressKey: String,
    weights: List<Int>,
    pageWasSwiped: Boolean,
    onProgress: (Double) -> Unit,
    ending: @Composable () -> Unit,
    onToggleImmersive: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            key = { sections.getOrNull(it)?.id ?: it },
        ) { page ->
            val section = sections.getOrNull(page) ?: return@HorizontalPager
            val pageList = rememberLazyListState()
            com.sinq.app.ui.common.ObserveReadingProgress(
                pageList, "$progressKey:$page", listOf(weights.getOrElse(page) { 0 }),
                enabled = pagerState.settledPage == page,
                pageWasSwiped = pageWasSwiped,
            ) { fraction -> onProgress(com.sinq.app.ui.common.pageReadingFraction(weights, page, fraction)) }
            ReadingColumn(
                state = pageList,
                innerPadding = PaddingValues(0.dp),
                onDoubleTap = onToggleImmersive,
            ) {
                item {
                    section.part?.let { part ->
                        Spacer(Modifier.height(Spacing.md))
                        Text(
                            text = part,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                    SectionView(
                        section = section,
                        bodyFontSp = bodyFontSp,
                        isBookmarked = section.id in bookmarkedIds,
                        onToggleBookmark = { onToggleBookmark(section, page) },
                    )
                    if (page == sections.lastIndex) ending()
                }
            }
        }
    }
}

/**
 * The reading list every reader is built on: page margins, a ceiling on how
 * wide a line of text may get, and the mark saying where in it you are. On a
 * phone the ceiling never binds; on a tablet it is the difference between a
 * book and a spreadsheet.
 *
 * The mark is inside the width ceiling rather than at the screen edge, so on a
 * tablet it hugs the column it belongs to instead of floating in the margin.
 */
@Composable
internal fun ReadingColumn(
    innerPadding: PaddingValues,
    state: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    onDoubleTap: (() -> Unit)? = null,
    onTap: () -> Unit = {},
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .widthIn(max = ReadingMaxWidth)
                .then(
                    if (onDoubleTap != null) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { onTap() },
                                onDoubleTap = { onDoubleTap() },
                            )
                        }
                    } else Modifier
                ),
        ) {
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Spacing.screen, end = Spacing.screen, top = Spacing.sm,
                    // The bottom bar floats over the text; its last line stops above it.
                    bottom = ReaderBarRoom,
                ),
                content = content,
            )
            com.sinq.app.ui.common.ScrollIndicator(
                state = state,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

/**
 * The divider between two parts of an hour. Deliberately the loudest thing in
 * the reader after the text itself — it is the only structural signal that a new
 * movement of the office has begun.
 */
@Composable
private fun PartHeader(part: String) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(Spacing.huge + Spacing.sm))
        Text(
            text = part,
            style = MaterialTheme.typography.titleLarge.inReadingFont(),
            color = MaterialTheme.colorScheme.secondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.sm))
        HorizontalDivider(
            modifier = Modifier.width(56.dp),
            thickness = 2.dp,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

// SectionView, VerseText, and HighlightBar live in SectionUi.kt — shared with
// the Psalter screen.

