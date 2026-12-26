package com.sinq.app.ui.reading

import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import kotlinx.coroutines.launch
import java.time.LocalDate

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
        StartDialog(
            plan = choice,
            onDismiss = { pending = null },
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
        topBar = { SinqTopBar(title = s.readingTitle, onBack = onBack) },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (kept.isEmpty()) {
                item { ChooserIntro(s.readingIntro) }
                items(content.plans.size) { i ->
                    val p = content.plans[i]
                    PlanChoice(plan = p, keeping = false, blockedBy = null) { pending = p }
                }
            } else {
                item {
                    WeekRow(ReadingPlanRepository.daysReadInWeek(habits.records, today))
                    Spacer(Modifier.height(Spacing.sm))
                }
                // ── the Church's reading, first ─────────────────────────────
                if (kept.any { it.second.withGitsawe }) {
                    item { SectionHeader(s.readingGitsaweHeader) }
                    item {
                        if (readingsLoad.result?.isFailure == true) {
                            NavRow(s.contentUnavailable, readingsLoad.retry, subtitle = s.retryAction)
                        } else GitsaweSummary(readings, onOpenGitsawe, readingsLoad.result == null)
                        Spacer(Modifier.height(Spacing.md))
                    }
                }

                // ── then each plan's own ────────────────────────────────────
                kept.forEach { (active, plan) ->
                    val days = ReadingPlanRepository.effectiveDays(plan, state)
                    val calendarDay = ReadingPlanRepository.dayOn(active.startedOn, today, plan.days)
                    val dueDay = ReadingPlanRepository.dueDay(state, plan.id, days, active.startedOn, today, plan.days)
                    val todayDay = days.firstOrNull { it.d == dueDay }
                    val (read, total) = ReadingPlanRepository.chapterProgress(state, plan.id, days)
                    val complete = ReadingPlanRepository.isComplete(state, plan.id, days)
                    val oldest = ReadingPlanRepository.oldestUnread(state, plan.id, days, calendarDay)
                    val isBehind = !complete && oldest != null && oldest < calendarDay

                    item(key = "head_${plan.id}") {
                        PlanHeading(
                            plan = plan,
                            day = dueDay,
                            read = read,
                            total = total,
                            only = kept.size == 1,
                            calendarDay = calendarDay.takeIf { isBehind },
                        )
                    }

                    // Offered, never insisted on: missed days can be caught up sequentially or rebased forward.
                    if (isBehind) {
                        val oldestDay = days.firstOrNull { it.d == oldest }
                        item(key = "behind_${plan.id}") {
                            CatchUpBanner(
                                oldest = oldest,
                                onReadOldest = {
                                    oldestDay?.r?.firstOrNull()?.let { r ->
                                        onOpenRoute(planReadingRoute(r.b, r.c, plan.id, oldest))
                                    }
                                },
                                onCatchMeUp = {
                                    action.run {
                                        ReadingPlanRepository.rebaseTo(context, plan.id, oldest, today)
                                    }
                                },
                                onMoreOptions = { catching = active to plan },
                            )
                            Spacer(Modifier.height(Spacing.xs))
                        }
                    }

                    if (complete) {
                        item(key = "done_${plan.id}") {
                            CompletePanel(
                                plan = plan,
                                days = plan.days,
                                onRestart = {
                                    action.run { ReadingPlanRepository.restart(context, plan.id, today) }
                                },
                                onOpenMap = onOpenMap,
                            )
                        }
                    } else if (todayDay == null) {
                        // A repacked plan can run out before its last day. That
                        // is not "you have no plan"; it is a day with nothing
                        // set, and what is owed is still offered below.
                        item(key = "empty_${plan.id}") {
                            Text(
                                s.readingNothingToday,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(todayDay.r.size, key = { "${plan.id}_r_$it" }) { i ->
                            val r = todayDay.r[i]
                            val catLabel = when {
                                r.b == "psalms" -> s.psalterTitle
                                booksMeta[r.b]?.testament == "new" -> s.newTestamentLabel
                                booksMeta[r.b]?.testament in listOf("old", "deuterocanonical") -> s.oldTestamentLabel
                                else -> null
                            }
                            PassageRow(
                                reading = r,
                                names = bookNames,
                                category = catLabel,
                                read = ReadingPlanRepository.chaptersOf(PlanDay(d = 0, r = listOf(r)))
                                    .all { it in state.readFor(plan.id) },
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

                        // ── Bible study and reflection anchor ────────────────────────────
                        item(key = "study_${plan.id}_$dueDay") {
                            val firstR = todayDay.r.firstOrNull()
                            if (firstR != null) {
                                val catenaUrl = remember(firstR) {
                                    com.sinq.app.data.CatenaLink.url(firstR.b, firstR.c, 1)
                                }
                                Spacer(Modifier.height(Spacing.xs))
                                StudyCard(
                                    bookName = bookName(firstR.b, bookNames),
                                    reading = firstR,
                                    hasCatena = catenaUrl != null,
                                    onOpenCatena = {
                                        catenaUrl?.let { url ->
                                            val ref = "${bookName(firstR.b, bookNames)} ${chapterLabel(firstR.c, firstR.to)}"
                                            onOpenRoute("catena?url=${android.net.Uri.encode(url)}&ref=${android.net.Uri.encode(ref)}")
                                        }
                                    },
                                    onWriteNote = onWriteNote?.let { writer ->
                                        {
                                            writer(
                                                planReadingRoute(firstR.b, firstR.c, plan.id, dueDay),
                                                "${plan.title} · ${s.readingDayLabel(geezNumeral(dueDay))}",
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(Spacing.md))
                    MapStrip(state, onOpenMap)
                }
                item {
                    Spacer(Modifier.height(Spacing.md))
                    ContinueStrip(
                        plans = kept,
                        canAdd = content.plans.any { p ->
                            kept.none { it.second.id == p.id } &&
                                ReadingPlanRepository.conflict(content, state, p.id) == null
                        },
                        onOpenMap = onOpenMap,
                        onOpenAllDays = onOpenAllDays,
                        onAdd = { onOpenRoute(READING_CHOOSE_ROUTE) },
                        onStop = { stopping = it },
                    )
                    Spacer(Modifier.height(Spacing.huge))
                }
            }
        }
    }

    stopping?.let { plan ->
        AlertDialog(
            onDismissRequest = { stopping = null },
            title = { Text("${s.readingStop} · ${plan.title}") },
            text = { Text(s.readingStopConfirm) },
            confirmButton = {
                TextButton(onClick = {
                    stopping = null
                    action.run { ReadingPlanRepository.stop(context, plan.id) }
                }) { Text(s.readingStop) }
            },
            dismissButton = { TextButton(onClick = { stopping = null }) { Text(s.cancel) } },
        )
    }

    catching?.let { (active, plan) ->
        val days = ReadingPlanRepository.effectiveDays(plan, state)
        val day = ReadingPlanRepository.dayOn(active.startedOn, today, plan.days)
        val oldest = ReadingPlanRepository.oldestUnread(state, plan.id, days, day) ?: day
        AlertDialog(
            onDismissRequest = { catching = null },
            title = { Text(s.readingBehindTitle) },
            text = {
                // Two answers, and they are the only two: hold the daily reading
                // and let the finish date move, or hold the finish date and let
                // the days grow. Each says which it is costing.
                Column {
                    Text(
                        s.readingBehindBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    ListRow(
                        title = s.readingCatchOldest,
                        subtitle = s.readingCatchOldestDesc,
                        onClick = {
                            catching = null
                            action.run { ReadingPlanRepository.rebaseTo(context, plan.id, oldest, today) }
                        },
                    )
                    ListRow(
                        title = s.readingRedistribute,
                        subtitle = s.readingRedistributeDesc,
                        onClick = {
                            catching = null
                            action.run {
                                ReadingPlanRepository.redistributeFrom(context, plan.id, oldest, day)
                            }
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { catching = null }) { Text(s.cancel) } },
        )
    }
}

/** Where the chooser lives, so the ቀጥል strip can send someone to it. */
internal const val READING_CHOOSE_ROUTE = "reading/choose"

@Composable
private fun ChooserIntro(intro: String) {
    Text(
        intro,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Spacing.md))
}

/**
 * The plan's own heading: its name, the day it is on, and how much of it has
 * been read — which the screen never used to say at all.
 */
@Composable
private fun PlanHeading(
    plan: ReadingPlan,
    day: Int,
    read: Int,
    total: Int,
    only: Boolean,
    calendarDay: Int? = null,
) {
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth().padding(top = if (only) 0.dp else Spacing.md)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            val label = if (calendarDay != null && calendarDay > day) {
                "${s.readingDayLabel(geezNumeral(day))} (${s.calendarDay(calendarDay)})"
            } else {
                s.readingDayLabel(geezNumeral(day))
            }
            Text(
                label,
                style = if (only) MaterialTheme.typography.headlineSmall
                else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                plan.title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Rail(if (total > 0) read.toFloat() / total else 0f)
        Spacer(Modifier.height(Spacing.xxs))
        Text(
            s.readingChaptersOf(geezNumeral(read), geezNumeral(total)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))
    }
}

/** A hairline of progress. Gold on the page's own ground, never a percentage. */
@Composable
private fun Rail(fraction: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondary),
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
                .clip(MaterialTheme.shapes.small)
                .background(if (read) gold else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = if (read) gold else MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.small,
                )
                .toggleable(value = read, role = Role.Checkbox, onValueChange = { onToggle() })
                .semantics {
                    role = Role.Checkbox
                    contentDescription = if (read) s.readingDone else s.readingMarkDone
                },
            contentAlignment = Alignment.Center,
        ) {
            if (read) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = sinqColors.hero,
                    modifier = Modifier.size(IconSize.small),
                )
            }
        }
        Spacer(Modifier.width(Spacing.md))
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

/**
 * Catch-up banner for missed days:
 * Combines sequence-first (Ascension-style "pick up where left off")
 * with calendar rebase (YouVersion-style "catch me up").
 */
@Composable
private fun CatchUpBanner(
    oldest: Int,
    onReadOldest: () -> Unit,
    onCatchMeUp: () -> Unit,
    onMoreOptions: () -> Unit,
) {
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    val sinq = sinqColors
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(gold.copy(alpha = 0.08f))
            .border(1.dp, gold.copy(alpha = 0.35f), MaterialTheme.shapes.medium)
            .padding(Spacing.md),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${s.readingBehindTitle} · ${s.readingDayLabel(geezNumeral(oldest))}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = s.moreActions,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.extraSmall)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onMoreOptions)
                        .heightIn(min = 48.dp)
                        .wrapContentHeight()
                        .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = s.readingCatchOldestDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.sm))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(gold)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onReadOldest)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = s.readingCatchReadFrom(geezNumeral(oldest)),
                        style = MaterialTheme.typography.labelMedium,
                        color = sinq.hero,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .border(1.dp, gold, MaterialTheme.shapes.small)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onCatchMeUp)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = s.readingCatchMeUp,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }
    }
}

/**
 * Bible study and reflection anchor for today's reading.
 */
@Composable
private fun StudyCard(
    bookName: String,
    reading: PlanReading,
    hasCatena: Boolean,
    onOpenCatena: () -> Unit,
    onWriteNote: (() -> Unit)?,
) {
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(gold.copy(alpha = 0.05f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(Spacing.md),
    ) {
        Column {
            Text(
                text = s.readingStudyReflection,
                style = MaterialTheme.typography.labelMedium,
                color = gold,
            )
            Spacer(Modifier.height(Spacing.xxs))
            Text(
                text = "$bookName ${s.chapterUnit} ${chapterLabel(reading.c, reading.to)}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(Spacing.sm))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                if (hasCatena) {
                    DoorChip(
                        icon = Icons.Outlined.AutoStories,
                        label = s.fathersCommentary,
                        onClick = onOpenCatena,
                    )
                }
                if (onWriteNote != null) {
                    DoorChip(
                        icon = Icons.AutoMirrored.Outlined.EventNote,
                        label = s.writeAboutThis,
                        onClick = onWriteNote,
                    )
                }
            }
        }
    }
}

/** The last seven days, as ጉዞ draws them: a record, never a streak to lose. */
@Composable
private fun WeekRow(days: Int) {
    val s = LocalStrings.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(7) { i ->
            Box(
                Modifier
                    .size(15.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(
                        if (i < days) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
            )
            if (i < 6) Spacer(Modifier.width(Spacing.xs))
        }
        Spacer(Modifier.width(Spacing.sm))
        Text(
            s.readingWeekDays(geezNumeral(days)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The whole canon in one line, as a door to the map. */
@Composable
private fun MapStrip(state: ReadingPlanState, onOpenMap: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val booksLoad = com.sinq.app.ui.common.rememberContentLoad(state.readChapters) {
        readingMapBooks(context, state.readChapters)
    }
    val books = booksLoad.value.orEmpty()
    if (books.isEmpty()) {
        NavRow(s.readingMapTitle, onOpenMap)
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onOpenMap)
            .semantics { role = Role.Button }
            .padding(vertical = Spacing.xs),
    ) {
        Text(
            s.readingMapTitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(Spacing.xs))
        BookStrip(books)
        Spacer(Modifier.height(Spacing.xs))
        Text(
            s.readingBooksDone(geezNumeral(books.count { it.read >= it.chapters })),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Where to go on from here — the same chips the ግጻዌ passage sends you on with. */
@Composable
private fun ContinueStrip(
    plans: List<Pair<ActivePlan, ReadingPlan>>,
    canAdd: Boolean,
    onOpenMap: () -> Unit,
    onOpenAllDays: (String) -> Unit,
    onAdd: () -> Unit,
    onStop: (ReadingPlan) -> Unit,
) {
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth()) {
        Text(
            s.continueReading,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(Spacing.sm))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            DoorChip(Icons.Outlined.AutoStories, s.readingMap, onClick = onOpenMap)
            plans.forEach { (_, plan) ->
                DoorChip(
                    icon = Icons.AutoMirrored.Outlined.EventNote,
                    label = if (plans.size > 1) "${s.readingAllDays} · ${plan.title}" else s.readingAllDays,
                    onClick = { onOpenAllDays(plan.id) },
                )
            }
            if (canAdd) DoorChip(Icons.Outlined.Add, s.readingAdd, onClick = onAdd)
            // Quiet, and last: stopping is a decision the page should not press.
            plans.forEach { (_, plan) ->
                DoorChip(
                    icon = Icons.Outlined.Close,
                    label = if (plans.size > 1) "${s.readingStop} · ${plan.title}" else s.readingStop,
                    onClick = { onStop(plan) },
                    quiet = true,
                )
            }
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
internal fun StartDialog(plan: ReadingPlan, onDismiss: () -> Unit, onStart: () -> Unit) {
    val s = LocalStrings.current
    val today by com.sinq.app.ui.common.rememberCurrentDate()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(plan.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (plan.subtitle.isNotBlank()) {
                    Text(plan.subtitle, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(Spacing.sm))
                }
                Text(
                    s.readingPerDay(geezNumeral(planMinutes(plan))),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    s.readingCost(geezNumeral(planVersesADay(plan)), geezNumeral(plan.days)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    "${com.sinq.app.ui.common.formatEthiopian(today, s)} – ${com.sinq.app.ui.common.formatEthiopian(today.plusDays((plan.days - 1).coerceAtLeast(0).toLong()), s)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    "${s.readingStartBody}\n\n${s.settingsReadingReminderDesc}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { SinqPrimaryButton(onClick = onStart) { Text(s.readingStart) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}

/**
 * One plan, offered.
 *
 * The cost is given in the unit that is true. The plans are packed by verses,
 * not chapters, so "five chapters a day" was an average of a figure that runs
 * from one to sixteen — five chapters of Psalms is not five of Isaiah.
 */
@Composable
internal fun PlanChoice(
    plan: ReadingPlan,
    keeping: Boolean,
    blockedBy: String?,
    onStart: () -> Unit,
) {
    val s = LocalStrings.current
    SinqCard(onClick = onStart.takeIf { !keeping && blockedBy == null }, enabled = blockedBy == null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                plan.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (keeping) {
                Text(
                    s.readingKeeping,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        if (plan.subtitle.isNotBlank()) {
            Text(
                plan.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(
            s.readingPerDay(geezNumeral(planMinutes(plan))),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Text(
            s.readingCost(geezNumeral(planVersesADay(plan)), geezNumeral(plan.days)),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        blockedBy?.let {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                s.readingConflict(it),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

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
    // The header above already says የዕለቱ ግጻዌ; a row that falls back to the same
    // words says it twice, which is what it did while the lectionary loaded.
    NavRow(
        title = entry?.title?.takeIf { it.isNotBlank() } ?: if (loading) s.loadingLabel else s.readingGitsaweHeader,
        onClick = onOpen,
        subtitle = parts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
    )
}

private fun chapterLabel(from: Int, to: Int): String =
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
    if (plan.versesADay <= 0) 0 else maxOf(1, Math.round(plan.versesADay * 18f / 200f))
