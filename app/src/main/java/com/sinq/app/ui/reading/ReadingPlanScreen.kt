package com.sinq.app.ui.reading

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.sinq.app.ui.common.SinqPrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.data.DayReadings
import com.sinq.app.data.GitsaweRepository
import com.sinq.app.data.HabitsRepository
import com.sinq.app.data.ReadingPlanRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.model.ActivePlan
import com.sinq.app.model.HabitsState
import com.sinq.app.model.PlanDay
import com.sinq.app.model.PlanReading
import com.sinq.app.model.ReadingPlan
import com.sinq.app.model.ReadingPlanContent
import com.sinq.app.model.ReadingPlanState
import com.sinq.app.ui.common.DoorChip
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import kotlinx.coroutines.flow.first

/**
 * ንባብ — the day's reading, for every plan being kept.
 *
 * The ግጻዌ comes first on this screen, always. What the Church appoints is not
 * the app's to reorder, and the plan is explicitly the supplement: it reads the
 * Old Testament and the deuterocanon, which the lectionary never reaches.
 *
 * The lectionary block is never marked done. It is given, not achieved — making
 * it a checkbox would turn the appointed readings into a task.
 *
 * Two plans can be kept at once — a Bible plan and የዳዊት ንባብ — and each gets a
 * block of its own, named, dated and counted separately. Two plans that read
 * the same corpus at different speeds are refused in the chooser rather than
 * printed twice here.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ReadingPlanScreen(
    onBack: () -> Unit,
    onOpenRoute: (String) -> Unit,
    onOpenGitsawe: () -> Unit,
    onOpenAllDays: (String) -> Unit,
    onOpenMap: () -> Unit,
    onWriteNote: ((route: String, label: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val action = com.sinq.app.ui.common.rememberUserAction()
    val s = LocalStrings.current
    val today by com.sinq.app.ui.common.rememberCurrentDate()

    val contentLoad = com.sinq.app.ui.common.rememberContentLoad { ReadingPlanRepository.content(context) }
    val content = contentLoad.value ?: ReadingPlanContent()
    if (com.sinq.app.ui.common.contentLoadScreen(contentLoad, s.readingTitle, onBack, content.plans.isEmpty())) return
    // The plan stores slugs; every screen that shows one uses the bundle's own name.
    val bookNames by produceState(emptyMap<String, String>()) {
        value = runCatching { com.sinq.app.data.ScriptureRepository.bookNames(context) }.getOrDefault(emptyMap())
    }
    val booksMeta by produceState(emptyMap<String, com.sinq.app.model.ScriptureBookMeta>()) {
        value = runCatching {
            com.sinq.app.data.ScriptureRepository.books(context).associateBy { it.key }
        }.getOrDefault(emptyMap())
    }
    val stateLoad = com.sinq.app.ui.common.rememberFlowLoad { ReadingPlanRepository.state(context) }
    if (com.sinq.app.ui.common.contentLoadScreen(stateLoad, s.readingTitle, onBack)) return
    val state = stateLoad.value ?: return
    val habits by HabitsRepository.state(context).collectAsState(initial = HabitsState())
    val kept = state.plansKept.mapNotNull { a -> content.plans.firstOrNull { it.id == a.planId }?.let { a to it } }

    val readingsLoad = com.sinq.app.ui.common.rememberContentLoad(today) {
        GitsaweRepository.readingsFor(context, today)
    }
    val readings = readingsLoad.value

    var stopping by remember { mutableStateOf<ReadingPlan?>(null) }
    var pending by remember { mutableStateOf<ReadingPlan?>(null) }
    var catching by remember { mutableStateOf<Pair<ActivePlan, ReadingPlan>?>(null) }

    pending?.let { choice ->
        StartSheet(
            plan = choice,
            names = bookNames,
            onDismiss = { pending = null },
            onAdjust = { pending = null; onOpenRoute(ownPlanRoute(choice.id)) },
            onStart = {
                pending = null
                action.run {
                    ReadingPlanRepository.start(context, choice.id, today)
                    // The nudge has had nothing to say until now.
                    com.sinq.app.reminders.ReadingReminderScheduler.sync(
                        context,
                        SettingsRepository.readingReminder(context).first(),
                    )
                }
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.readingTitle,
                onBack = onBack,
                actions = {
                    if (kept.isNotEmpty()) {
                        com.sinq.app.ui.common.OverflowMenu(
                            buildList {
                                fun named(label: String, plan: ReadingPlan) =
                                    if (kept.size > 1) "$label · ${plan.title}" else label
                                add(MenuAction(s.readingMapTitle, Icons.Outlined.AutoStories, onOpenMap))
                                kept.forEach { (_, plan) ->
                                    add(MenuAction(named(s.readingAllDays, plan), Icons.AutoMirrored.Outlined.EventNote) { onOpenAllDays(plan.id) })
                                }
                                kept.forEach { (_, plan) ->
                                    add(MenuAction(named(s.readingAdjust, plan), Icons.Outlined.Tune) { onOpenRoute(ownPlanRoute(plan.id)) })
                                }
                                add(MenuAction(s.readingAdd, Icons.Outlined.Add) { onOpenRoute(READING_CHOOSE_ROUTE) })
                                // Last: stopping is a decision the page should not press.
                                kept.forEach { (_, plan) ->
                                    add(MenuAction(named(s.readingStop, plan), Icons.Outlined.Close) { stopping = plan })
                                }
                            },
                        )
                    }
                },
            )
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (kept.isEmpty()) {
                item {
                    Text(
                        s.readingIntro,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                planChoices(content, state, s, onMake = { onOpenRoute(ownPlanRoute()) }, onAdjust = { onOpenRoute(ownPlanRoute(it.id)) }) { pending = it }
            } else {
                // Only one plan leads the page; a second one is kept beside it.
                val lead = kept.firstOrNull { (_, plan) ->
                    !ReadingPlanRepository.isComplete(state, plan.id, ReadingPlanRepository.effectiveDays(plan, state))
                }?.second?.id
                kept.forEach { (active, plan) ->
                    val days = ReadingPlanRepository.effectiveDays(plan, state)
                    val calendarDay = ReadingPlanRepository.dayOn(active.startedOn, today, plan.days)
                    val dueDay = ReadingPlanRepository.dueDay(state, plan.id, days, active.startedOn, today, plan.days)
                    val todayDay = days.firstOrNull { it.d == dueDay }
                    val (read, total) = ReadingPlanRepository.chapterProgress(state, plan.id, days)
                    val complete = ReadingPlanRepository.isComplete(state, plan.id, days)
                    val oldest = ReadingPlanRepository.oldestUnread(state, plan.id, days, calendarDay)
                    fun isRead(r: PlanReading) = ReadingPlanRepository.chaptersOf(PlanDay(d = 0, r = listOf(r)))
                        .all { it in state.readFor(plan.id) }

                    if (complete) {
                        item(key = "done_${plan.id}") {
                            CompletePanel(
                                plan = plan,
                                days = plan.days,
                                onRestart = { action.run { ReadingPlanRepository.restart(context, plan.id, today) } },
                                onOpenMap = onOpenMap,
                            )
                        }
                        return@forEach
                    }
                    val passages = todayDay?.r.orEmpty()
                    val nextUp = passages.firstOrNull { !isRead(it) }
                    item(key = "head_${plan.id}") {
                        PlanLead(
                            plan = plan,
                            day = dueDay,
                            passages = passages.joinToString("፣ ") {
                                "${bookName(it.b, bookNames)} ${chapterLabel(it.c, it.to)}"
                            },
                            read = read,
                            total = total,
                            hero = plan.id == lead,
                            done = passages.isNotEmpty() && nextUp == null,
                            onRead = nextUp?.let { r -> { onOpenRoute(planReadingRoute(r.b, r.c, plan.id, dueDay)) } },
                        )
                    }
                    if (oldest != null && oldest < calendarDay) {
                        item(key = "behind_${plan.id}") {
                            com.sinq.app.ui.common.RowGroup(
                                listOf {
                                    NavRow(
                                        title = s.readingBehindTitle,
                                        subtitle = s.readingBehindBody,
                                        leadingIcon = Icons.Outlined.History,
                                        onClick = { catching = active to plan },
                                    )
                                },
                            )
                        }
                    }
                    if (passages.isEmpty()) {
                        // A repacked plan can run out before its last day. That
                        // is not "you have no plan"; it is a day with nothing
                        // set, and what is owed is still offered above.
                        item(key = "empty_${plan.id}") {
                            Text(
                                s.readingNothingToday,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        return@forEach
                    }
                    item(key = "passages_${plan.id}") {
                        com.sinq.app.ui.common.RowGroup(
                            passages.map { r ->
                                {
                                    PassageRow(
                                        reading = r,
                                        names = bookNames,
                                        category = when {
                                            r.b == "psalms" -> null
                                            booksMeta[r.b]?.testament == "new" -> s.newTestamentLabel
                                            booksMeta[r.b]?.testament in listOf("old", "deuterocanonical") -> s.oldTestamentLabel
                                            else -> null
                                        },
                                        read = isRead(r),
                                        onToggle = {
                                            action.run {
                                                ReadingPlanRepository.toggleReading(
                                                    context,
                                                    plan.id,
                                                    ReadingPlanRepository.chaptersOf(PlanDay(d = 0, r = listOf(r))),
                                                    today,
                                                )
                                            }
                                        },
                                        onOpen = { onOpenRoute(planReadingRoute(r.b, r.c, plan.id, dueDay)) },
                                    )
                                }
                            },
                        )
                    }
                    // What to do with a reading comes after the reading.
                    if (nextUp == null) {
                        val first = passages.first()
                        val catenaUrl = com.sinq.app.data.CatenaLink.url(first.b, first.c, 1)
                        val label = "${bookName(first.b, bookNames)} ${chapterLabel(first.c, first.to)}"
                        item(key = "study_${plan.id}") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                if (catenaUrl != null) {
                                    DoorChip(Icons.Outlined.AutoStories, s.fathersCommentary, onClick = {
                                        onOpenRoute("catena?url=${android.net.Uri.encode(catenaUrl)}&ref=${android.net.Uri.encode(label)}")
                                    })
                                }
                                onWriteNote?.let { write ->
                                    DoorChip(Icons.AutoMirrored.Outlined.EventNote, s.writeAboutThis, onClick = {
                                        write(
                                            planReadingRoute(first.b, first.c, plan.id, dueDay),
                                            "${plan.title} · ${s.readingDayLabel(geezNumeral(dueDay))}",
                                        )
                                    })
                                }
                            }
                        }
                    }
                }

                item(key = "week") {
                    WeekRow(ReadingPlanRepository.daysReadInWeek(habits.records, today))
                }
                // ── the Church's reading, beside the plan's own ─────────────
                if (kept.any { it.second.withGitsawe }) {
                    item(key = "gitsawe") {
                        com.sinq.app.ui.common.RowGroup(
                            listOf {
                                if (readingsLoad.result?.isFailure == true) {
                                    NavRow(s.contentUnavailable, readingsLoad.retry, subtitle = s.retryAction)
                                } else GitsaweSummary(readings, onOpenGitsawe, readingsLoad.result == null)
                            },
                        )
                        Spacer(Modifier.height(Spacing.huge))
                    }
                }
            }
        }
    }

    stopping?.let { plan ->
        com.sinq.app.ui.common.ConfirmSheet(
            "${s.readingStop} · ${plan.title}", s.readingStopConfirm, s.readingStop,
            onDismiss = { stopping = null },
        ) { action.run { ReadingPlanRepository.stop(context, plan.id) } }
    }

    catching?.let { (active, plan) ->
        val days = ReadingPlanRepository.effectiveDays(plan, state)
        val day = ReadingPlanRepository.dayOn(active.startedOn, today, plan.days)
        val oldest = ReadingPlanRepository.oldestUnread(state, plan.id, days, day) ?: day
        // Three answers: read the missed day now, hold the daily reading and let
        // the finish date move, or hold the finish date and let the days grow.
        // Each says which it is costing.
        com.sinq.app.ui.common.SinqSheet(s.readingBehindBody, onDismiss = { catching = null }) {
            com.sinq.app.ui.common.RowGroup(
                listOf(
                    {
                        ListRow(
                            title = s.readingCatchReadFrom(geezNumeral(oldest)),
                            onClick = {
                                catching = null
                                days.firstOrNull { it.d == oldest }?.r?.firstOrNull()?.let { r ->
                                    onOpenRoute(planReadingRoute(r.b, r.c, plan.id, oldest))
                                }
                            },
                        )
                    },
                    {
                        ListRow(
                            title = s.readingCatchOldest,
                            subtitle = s.readingCatchOldestDesc,
                            onClick = {
                                catching = null
                                action.run { ReadingPlanRepository.rebaseTo(context, plan.id, oldest, today) }
                            },
                        )
                    },
                    {
                        ListRow(
                            title = s.readingRedistribute,
                            subtitle = s.readingRedistributeDesc,
                            onClick = {
                                catching = null
                                action.run { ReadingPlanRepository.redistributeFrom(context, plan.id, oldest, day) }
                            },
                        )
                    },
                ),
            )
        }
    }
}

/** Where the chooser lives, so the ቀጥል strip can send someone to it. */
internal const val READING_CHOOSE_ROUTE = "reading/choose"

/** The plan's day: what is set, how far along it is, and the one button. */
@Composable
private fun PlanLead(
    plan: ReadingPlan,
    day: Int,
    passages: String,
    read: Int,
    total: Int,
    hero: Boolean,
    done: Boolean,
    onRead: (() -> Unit)?,
) {
    val s = LocalStrings.current
    val body: @Composable (Color, Color, Color) -> Unit = { ink, muted, gold ->
        Column(Modifier.fillMaxWidth()) {
            Text(
                "${plan.title}  ·  ${s.readingDayLabel(geezNumeral(day))}",
                style = MaterialTheme.typography.labelMedium,
                color = gold,
            )
            Text(
                if (done) "${s.readingTodayHeader} · ${s.readingDone}" else passages,
                style = MaterialTheme.typography.titleLarge,
                color = ink,
            )
            Spacer(Modifier.height(Spacing.md))
            Rail(if (total > 0) read.toFloat() / total else 0f, gold, ink.copy(alpha = 0.16f))
            Spacer(Modifier.height(Spacing.xs))
            Text(
                s.readingChaptersOf(geezCount(read), geezNumeral(total)),
                style = MaterialTheme.typography.labelMedium,
                color = muted,
            )
            if (onRead != null) {
                Spacer(Modifier.height(Spacing.md))
                if (hero) com.sinq.app.ui.common.HeroButton(s.readingBegin, onClick = onRead)
                else com.sinq.app.ui.common.SinqSoftButton(onRead, Modifier.fillMaxWidth()) { Text(s.readingBegin) }
            }
        }
    }
    val scheme = MaterialTheme.colorScheme
    if (hero) {
        com.sinq.app.ui.common.HeroCard { body(sinqColors.onHero, sinqColors.onHeroMuted, sinqColors.onHeroGold) }
    } else {
        SinqCard { body(scheme.onSurface, scheme.onSurfaceVariant, scheme.secondary) }
    }
}

/** A hairline of progress. Gold on the page's own ground, never a percentage. */
@Composable
private fun Rail(fraction: Float, color: Color, track: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(5.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

/**
 * One passage of the day, with a box of its own.
 *
 * The day was always recorded chapter by chapter; only the marking was
 * all-or-nothing, so a day of three passages could not be half kept. The box
 * keeps the passage, the rest of the row opens it.
 */
@Composable
private fun PassageRow(
    reading: PlanReading,
    names: Map<String, String>,
    category: String? = null,
    read: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .toggleable(value = read, role = Role.Checkbox, onValueChange = { onToggle() })
                .semantics { contentDescription = if (read) s.readingDone else s.readingMarkDone },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (read) gold else Color.Transparent)
                    .border(1.5.dp, if (read) gold else MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (read) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(IconSize.small),
                    )
                }
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        Column(
            Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.small)
                .clickable(onClick = onOpen)
                .padding(vertical = Spacing.xs),
        ) {
            if (!category.isNullOrBlank()) {
                Text(
                    category,
                    style = MaterialTheme.typography.labelSmall,
                    color = gold,
                )
            }
            Text(
                bookName(reading.b, names),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${s.chapterUnit} ${chapterLabel(reading.c, reading.to)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The last seven days, as ጉዞ draws them: a record, never a streak to lose. */
@Composable
private fun WeekRow(days: Int) {
    val s = LocalStrings.current
    val said = s.readingWeekDays(geezCount(days))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm)
            .clearAndSetSemantics { contentDescription = said },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(7) { i ->
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        if (i < days) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
            )
            if (i < 6) Spacer(Modifier.width(Spacing.sm))
        }
    }
}

/**
 * The end of a plan.
 *
 * Reading the whole Bible is the largest thing the app asks of anyone, and
 * until now it simply stopped answering on the last day. What was read is kept
 * whatever happens next, which is why beginning again costs nothing.
 */
@Composable
private fun CompletePanel(
    plan: ReadingPlan,
    days: Int,
    onRestart: () -> Unit,
    onOpenMap: () -> Unit,
) {
    val s = LocalStrings.current
    val sinq = sinqColors
    SinqCard(contentPadding = PaddingValues(Spacing.lg)) {
        Text(
            s.readingCompleteTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            s.readingCompleteBody(geezNumeral(days)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.md))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            DoorChip(Icons.Outlined.AutoStories, s.readingMap, onClick = onOpenMap)
            DoorChip(Icons.Outlined.History, s.readingRestart, onClick = onRestart)
        }
    }
}

/** Starting a plan: what it asks of a day, before it is asked for. */
@Composable
internal fun StartSheet(
    plan: ReadingPlan,
    names: Map<String, String>,
    onDismiss: () -> Unit,
    onAdjust: () -> Unit,
    onStart: () -> Unit,
) {
    val s = LocalStrings.current
    val today by com.sinq.app.ui.common.rememberCurrentDate()
    val first = plan.readings.firstOrNull()?.r?.firstOrNull()
    val last = today.plusDays((plan.days - 1).coerceAtLeast(0).toLong())
    com.sinq.app.ui.common.SinqSheet(plan.title, onDismiss) {
        if (plan.subtitle.isNotBlank()) {
            Text(plan.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.md))
        }
        com.sinq.app.ui.common.RowGroup(
            buildList {
                add { ListRow(s.readingPerDay(geezNumeral(planMinutes(plan))), subtitle = s.readingCost(geezNumeral(planVersesADay(plan)), geezNumeral(plan.days))) }
                first?.let { r ->
                    add { ListRow("${bookName(r.b, names)} ${chapterLabel(r.c, r.to)}", subtitle = s.readingFirst) }
                }
                add { ListRow(com.sinq.app.ui.common.formatEthiopian(last, s), subtitle = s.readingEnds) }
            },
        )
        Spacer(Modifier.height(Spacing.md))
        Text(
            "${s.readingStartBody} ${s.settingsReadingReminderDesc}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.lg))
        SinqPrimaryButton(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text(s.readingStart) }
        Spacer(Modifier.height(Spacing.sm))
        com.sinq.app.ui.common.SinqSoftButton(onAdjust, Modifier.fillMaxWidth()) { Text(s.readingAdjust) }
    }
}

/** The part of Scripture a plan reads, for the headings of the chooser. */
private val PLAN_GROUPS: List<Pair<(Strings) -> String, List<String>>> = listOf(
    Pair({ it.readingWholeBible }, listOf("annual", "half", "two-year")),
    Pair({ it.newTestamentLabel }, listOf("gospels", "new-testament", "acts", "epistles")),
    Pair({ it.oldTestamentLabel }, listOf("torah", "wisdom", "prophets", "tobit-ezra", "kufale-enoch")),
    Pair({ it.psalterTitle }, listOf("psalter", "psalter-month")),
)

/**
 * Every plan on offer: one to start with, then the rest by what they read, and
 * last those that repeat a plan already kept, with the reason.
 */
internal fun LazyListScope.planChoices(
    content: ReadingPlanContent,
    state: ReadingPlanState,
    s: Strings,
    onMake: () -> Unit,
    onAdjust: (ReadingPlan) -> Unit,
    onChoose: (ReadingPlan) -> Unit,
) {
    val blocked = content.plans.mapNotNull { plan ->
        ReadingPlanRepository.conflict(content, state, plan.id)?.let { by ->
            plan.id to content.plans.firstOrNull { it.id == by }?.title.orEmpty()
        }
    }.toMap()
    val suggested = content.plans.firstOrNull { it.id == "gospels" }
        ?.takeIf { it.id !in blocked && state.plansKept.isEmpty() }
    if (suggested != null) {
        item(key = "suggested") {
            com.sinq.app.ui.common.HeroCard {
                Column(Modifier.fillMaxWidth()) {
                    Text(s.readingSuggested, style = MaterialTheme.typography.labelMedium, color = sinqColors.onHeroGold)
                    Text(suggested.title, style = MaterialTheme.typography.titleLarge, color = sinqColors.onHero)
                    Text(planLine(suggested, s), style = MaterialTheme.typography.bodyMedium, color = sinqColors.onHeroMuted)
                    Spacer(Modifier.height(Spacing.md))
                    com.sinq.app.ui.common.HeroButton(s.readingStart) { onChoose(suggested) }
                }
            }
        }
    }
    item(key = "make") {
        com.sinq.app.ui.common.RowGroup(
            listOf { NavRow(s.readingOwnMake, onMake, subtitle = s.readingOwnMakeDesc, leadingIcon = Icons.Outlined.Tune) },
        )
    }
    val placed = PLAN_GROUPS.flatMap { it.second }.toSet()
    val (own, bundled) = content.plans.partition { com.sinq.app.data.OwnPlans.isOwn(it.id) }
    val groups = listOf(s.readingOwnGroup to own) + PLAN_GROUPS.map { (title, ids) -> title(s) to ids.mapNotNull { id -> content.plans.firstOrNull { it.id == id } } } +
        (s.readingOtherPlans to bundled.filter { it.id !in placed })
    groups.forEach { (title, all) ->
        val plans = all.filter { it.id !in blocked && it.id != suggested?.id }
        if (plans.isEmpty()) return@forEach
        item(key = "group_$title") {
            SectionHeader(title, Modifier.padding(top = Spacing.md, bottom = Spacing.sm))
            com.sinq.app.ui.common.RowGroup(
                plans.map { plan ->
                    {
                        val keeping = state.plansKept.any { it.planId == plan.id }
                        ListRow(
                            title = plan.title,
                            subtitle = "${planLine(plan, s)}\n${plan.subtitle}".trim(),
                            onClick = if (keeping) null else ({ onChoose(plan) }),
                        ) {
                            if (keeping) {
                                Text(s.readingKeeping, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                },
            )
        }
    }
    if (blocked.isNotEmpty()) {
        item(key = "blocked") {
            Spacer(Modifier.height(Spacing.md))
            com.sinq.app.ui.common.RowGroup(
                content.plans.filter { it.id in blocked }.map { plan ->
                    {
                        val why = s.readingConflict(blocked.getValue(plan.id))
                        // It cannot be started, but the reader's own can still be changed or deleted.
                        if (com.sinq.app.data.OwnPlans.isOwn(plan.id)) NavRow(plan.title, { onAdjust(plan) }, subtitle = why)
                        else ListRow(title = plan.title, subtitle = why, enabled = false)
                    }
                },
            )
        }
    }
    item(key = "plans_foot") { Spacer(Modifier.height(Spacing.huge)) }
}

/** "በቀን ፲፩ ደቂቃ · ፴ ቀን" — what people decide by, in one line. */
private fun planLine(plan: ReadingPlan, s: Strings): String =
    s.readingPlanLine(geezNumeral(planMinutes(plan)), geezNumeral(plan.days))

/**
 * The day's appointed readings, in one line each rather than all nine rows —
 * a typical ግጻዌ day carries a median of nine passages, and a wall of them
 * would bury the plan reading underneath it.
 */
@Composable
private fun GitsaweSummary(readings: DayReadings?, onOpen: () -> Unit, loading: Boolean) {
    val s = LocalStrings.current
    val entry = readings?.daily
    // Liturgical names, not translated — the same literals GitsaweScreen uses.
    val parts = buildList {
        entry?.kidassie?.let { k ->
            if (k.msbak.isNotEmpty()) add("ምስባክ")
            if (k.wengel.isNotEmpty()) add("ወንጌል")
            if (k.firstDeacon.isNotEmpty() || k.secondDeacon.isNotEmpty()) add("ሐዋርያት")
        }
    }
    NavRow(
        title = s.readingGitsaweHeader,
        onClick = onOpen,
        subtitle = parts.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: s.loadingLabel.takeIf { loading },
    )
}

internal fun chapterLabel(from: Int, to: Int): String =
    if (to > from) "${geezNumeral(from)}–${geezNumeral(to)}" else geezNumeral(from)

/** The Psalter's slug in the plans; it is not in the Bible reader's catalogue. */
internal const val PSALMS_SLUG = "psalms"

/**
 * The plan stores slugs. The bundle names every book in Amharic, so a slug is
 * only ever a fallback for a book that failed to load — never "2 Kings" on an
 * Amharic page.
 */
internal fun bookName(slug: String, names: Map<String, String>): String =
    names[slug] ?: slug.split('-').joinToString(" ") { part ->
        part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

/**
 * Where a day's reading opens.
 *
 * The Psalter has its own reader and its own two editions, and
 * [com.sinq.app.data.ScriptureRepository.books] leaves it out of the Bible
 * catalogue for exactly that reason — so a ዳዊት day routed at the Bible reader
 * would land on a book it cannot find.
 */
internal fun planReadingRoute(slug: String, chapter: Int, planId: String? = null, day: Int? = null): String {
    val route = if (slug == PSALMS_SLUG) "psalter?section=${chapter - 1}" else "scripture/$slug/$chapter"
    // Psalter completion is available in the day list. Scripture carries the
    // selected assignment so an older chapter never picks up today's controls.
    if (slug == PSALMS_SLUG || planId == null || day == null) return route
    val encoded = java.net.URLEncoder.encode(planId, "UTF-8")
    return "$route?plan=$encoded&day=$day"
}

/**
 * What a day of the plan asks for, in the two units that are true.
 *
 * Verses come from the bundle, measured when the plans are built. The minutes
 * are arithmetic on them, not a promise: about eighteen words to a verse and
 * two hundred words a minute, which puts the year at eleven minutes and the
 * six months at twenty-two.
 */
internal fun planVersesADay(plan: ReadingPlan): Int = plan.versesADay

internal fun planMinutes(plan: ReadingPlan): Int =
    com.sinq.app.data.OwnPlans.minutes(plan.versesADay)
