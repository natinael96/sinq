package com.sinq.app.ui.reading

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.data.OwnPlans
import com.sinq.app.data.ReadingPlanRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.model.BookVerses
import com.sinq.app.model.OwnPlan
import com.sinq.app.model.ReadingPlanContent
import com.sinq.app.model.ReadingPlanState
import com.sinq.app.ui.common.ConfirmSheet
import com.sinq.app.ui.common.HeroCard
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqStepperButton
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.TextSheet
import com.sinq.app.ui.common.contentLoadScreen
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.common.groupedCardColor
import com.sinq.app.ui.common.rememberContentLoad
import com.sinq.app.ui.common.rememberCurrentDate
import com.sinq.app.ui.common.rememberUserAction
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import kotlinx.coroutines.flow.first

/** Where a plan is arranged: a new one, or [planId] as the reader wants it. */
internal fun ownPlanRoute(planId: String? = null): String =
    if (planId == null) "reading/own" else "reading/own?plan=$planId"

/** About ten minutes: what a new arrangement asks of a day until the reader says otherwise. */
private const val FIRST_PACE = 111f

private class OwnPlanSource(
    val content: ReadingPlanContent,
    val state: ReadingPlanState,
    val verses: List<BookVerses>,
    val books: List<ReadingMapBook>,
)

/**
 * የራስዎ ንባብ: the reader's own plan. The books first, then how long a day of it is.
 *
 * Opened on a bundled plan it begins from that plan's books and days. The bundled
 * plan itself never changes: the reader keeps their arrangement in its place, with
 * what they had read of it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnPlanScreen(planId: String?, onBack: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val load = rememberContentLoad(planId) {
        OwnPlanSource(
            ReadingPlanRepository.content(context),
            ReadingPlanRepository.current(context),
            ReadingPlanRepository.verses(context),
            readingMapBooks(context, emptySet()),
        )
    }
    if (contentLoadScreen(load, s.readingOwnTitle, onBack, load.value?.let { it.verses.isEmpty() || it.books.isEmpty() } == true)) return
    val source = load.value ?: return
    Arrange(source, planId, onBack, onSaved)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Arrange(source: OwnPlanSource, planId: String?, onBack: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val today by rememberCurrentDate()
    val action = rememberUserAction()
    val state = source.state

    val origin = remember(source) { source.content.plans.firstOrNull { it.id == planId } }
    val earlier = remember(source) { state.own.firstOrNull { it.id == planId } }
    val replaces = planId?.takeIf { earlier == null && state.kept(it) != null }
    val id = rememberSaveable { earlier?.id ?: OwnPlans.newId() }

    var title by rememberSaveable { mutableStateOf(earlier?.title.orEmpty()) }
    var books by rememberSaveable {
        mutableStateOf(ArrayList(origin?.readings.orEmpty().flatMap { d -> d.r.map { it.b } }.distinct()))
    }
    var days by rememberSaveable { mutableIntStateOf(origin?.days ?: 0) }
    var choosing by rememberSaveable { mutableStateOf(origin == null) }
    var naming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    val chosen = books.toSet()
    fun versesOf(of: Set<String>) = source.verses.sumOf { if (it.b in of) it.v.sum() else 0 }

    if (choosing) {
        BookChoice(
            source, chosen,
            onBack = { if (days > 0) choosing = false else onBack() },
        ) { next ->
            // Another book makes the plan longer, not the day.
            if (next != chosen || days == 0) {
                val pace = if (days > 0) versesOf(chosen).toFloat() / days else FIRST_PACE
                days = Math.round(versesOf(next) / pace).coerceIn(1, OwnPlans.chaptersIn(next, source.verses))
                books = ArrayList(next)
            }
            choosing = false
        }
        return
    }

    BackHandler(enabled = origin == null) { choosing = true }

    val own = OwnPlan(id, title.ifBlank { s.readingOwnTitle }, chosen, days)
    val plan = remember(own) { OwnPlans.build(own, source.verses) }
    val read = state.readFor(replaces ?: id)
    val from = remember(plan, read) { OwnPlans.firstUnread(plan, read) }
    val conflict = remember(plan) {
        val others = source.content.plans.filterNot { it.id == id } + plan
        val beside = state.copy(active = state.plansKept.filterNot { it.planId == replaces }, activePlanId = "")
        ReadingPlanRepository.conflict(ReadingPlanContent(plans = others), beside, id)
            ?.let { by -> others.firstOrNull { it.id == by }?.title }
    }
    val verses = versesOf(chosen)
    val chapters = plan.totalChapters
    val names = source.books.associate { it.slug to it.name }
    val keeping = replaces != null || state.kept(id) != null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = if (origin == null) s.readingOwnTitle else s.readingAdjust,
                onBack = { if (origin == null) choosing = true else onBack() },
                actions = {
                    if (earlier != null) {
                        OverflowMenu(listOf(MenuAction(s.delete, Icons.Outlined.Delete) { deleting = true }))
                    }
                },
            )
        },
        bottomBar = {
            PageActions {
                SinqPrimaryButton(
                    onClick = {
                        action.run {
                            ReadingPlanRepository.saveOwn(context, own, replaces, today)
                            com.sinq.app.reminders.ReadingReminderScheduler.sync(
                                context, SettingsRepository.readingReminder(context).first(),
                            )
                            onSaved()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = conflict == null && !action.busy,
                ) { Text(if (keeping) s.save else s.readingStart) }
            }
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            item {
                HeroCard {
                    Column(Modifier.fillMaxWidth()) {
                        Text(own.title, style = MaterialTheme.typography.labelMedium, color = sinqColors.onHeroGold)
                        Text(
                            s.readingPlanLine(geezNumeral(planMinutes(plan)), geezNumeral(plan.days)),
                            style = MaterialTheme.typography.titleLarge, color = sinqColors.onHero,
                        )
                        Text(
                            "${s.readingEnds} ${formatEthiopian(today.plusDays((plan.days - from).toLong()), s)}",
                            style = MaterialTheme.typography.bodyMedium, color = sinqColors.onHeroMuted,
                        )
                    }
                }
            }
            item {
                val shorter = OwnPlans.daysForMinutes(plan.days, verses, chapters, up = false)
                val longer = OwnPlans.daysForMinutes(plan.days, verses, chapters, up = true)
                val fewer = OwnPlans.stepDays(plan.days, chapters, up = false)
                val more = OwnPlans.stepDays(plan.days, chapters, up = true)
                RowGroup(
                    listOf(
                        {
                            NavRow(
                                s.readingOwnCount(geezNumeral(chosen.size), geezNumeral(chapters)),
                                onClick = { choosing = true },
                                subtitle = source.verses.filter { it.b in chosen }.take(4)
                                    .joinToString("፣ ") { mapBookName(names[it.b] ?: it.b) } + if (chosen.size > 4) " …" else "",
                            )
                        },
                        {
                            StepRow(
                                s.readingOwnPerDay, s.readingOwnMinutes(geezNumeral(planMinutes(plan))),
                                s.readingOwnShorterDay, s.readingOwnLongerDay, shorter, longer,
                            ) { days = it }
                        },
                        {
                            StepRow(
                                s.readingOwnLength, s.readingOwnDays(geezNumeral(plan.days)),
                                s.readingOwnFewerDays, s.readingOwnMoreDays, fewer, more,
                            ) { days = it }
                        },
                        { NavRow(own.title, onClick = { naming = true }, subtitle = s.readingOwnName) },
                    ),
                )
            }
            plan.day(from)?.r?.firstOrNull()?.let { r ->
                item { RowGroup(listOf { ListRow("${bookName(r.b, names)} ${chapterLabel(r.c, r.to)}", subtitle = s.readingFirst) }) }
            }
            item {
                Text(
                    when {
                        conflict != null -> s.readingConflict(conflict)
                        keeping -> s.readingOwnKeeps
                        else -> s.readingStartBody
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (conflict != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (naming) {
        TextSheet(s.readingOwnName, title, s.readingOwnTitle, onDismiss = { naming = false }) {
            title = it
            naming = false
        }
    }
    if (deleting) {
        ConfirmSheet("${s.delete} · ${own.title}", s.readingOwnDelete, s.delete, onDismiss = { deleting = false }) {
            action.run {
                ReadingPlanRepository.deleteOwn(context, id)
                onSaved()
            }
        }
    }
}

/** One measure of the plan with less and more beside it; a side with no step left is off. */
@Composable
private fun StepRow(
    label: String, value: String, lessLabel: String, moreLabel: String,
    less: Int?, more: Int?, onStep: (Int) -> Unit,
) {
    ListRow(value, subtitle = label) {
        SinqStepperButton(Icons.Outlined.Remove, lessLabel, { less?.let(onStep) }, enabled = less != null)
        SinqStepperButton(Icons.Outlined.Add, moreLabel, { more?.let(onStep) }, enabled = more != null)
    }
}

/** The canon to choose from, laid out as the map of the books is. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookChoice(
    source: OwnPlanSource, chosen: Set<String>, onBack: () -> Unit, onDone: (Set<String>) -> Unit,
) {
    val s = LocalStrings.current
    var picked by rememberSaveable { mutableStateOf(ArrayList(chosen)) }
    val columns = mapColumns(LocalDensity.current.fontScale)
    val known = source.verses.mapTo(mutableSetOf()) { it.b }
    val sections = source.books.filter { it.slug in known }.groupBy { it.sectionKey }
    BackHandler(onBack = onBack)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.readingOwnBooks,
                subtitle = s.readingOwnCount(
                    geezCount(picked.size), geezCount(OwnPlans.chaptersIn(picked.toSet(), source.verses)),
                ).takeIf { picked.isNotEmpty() },
                onBack = onBack,
            )
        },
        bottomBar = {
            PageActions {
                SinqPrimaryButton(
                    onClick = { onDone(picked.toSet()) }, modifier = Modifier.weight(1f), enabled = picked.isNotEmpty(),
                ) { Text(s.readingContinue) }
            }
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.sm),
        ) {
            sections.forEach { (key, group) ->
                val slugs = group.map { it.slug }
                val whole = picked.containsAll(slugs)
                item(key = "sec_$key") {
                    SectionHeader(s.canonSection(key), Modifier.padding(top = Spacing.md), trailing = {
                        if (group.size > 1) {
                            TextButton(onClick = {
                                picked = ArrayList(if (whole) picked - slugs.toSet() else (picked + slugs).distinct())
                            }) {
                                Text(
                                    if (whole) s.readingOwnNone else s.readingOwnAll,
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    })
                }
                item(key = "books_$key") {
                    Column(
                        Modifier.padding(top = Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        group.chunked(columns).forEach { row ->
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                row.forEach { book ->
                                    ChoiceCell(book, book.slug in picked, Modifier.weight(1f)) { on ->
                                        picked = ArrayList(if (on) picked + book.slug else picked - book.slug)
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(Spacing.lg)) }
        }
    }
}

@Composable
private fun ChoiceCell(book: ReadingMapBook, on: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxHeight()
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (on) scheme.primary else groupedCardColor())
            .toggleable(on, role = Role.Checkbox, onValueChange = onChange)
            .padding(Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            mapBookName(book.name), style = MaterialTheme.typography.titleSmall,
            color = if (on) scheme.onPrimary else scheme.onBackground, textAlign = TextAlign.Center,
        )
        Text(
            geezNumeral(book.chapters), style = MaterialTheme.typography.labelMedium,
            color = if (on) scheme.onPrimary else scheme.onSurfaceVariant,
        )
    }
}
