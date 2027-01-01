package com.sinq.app.ui.devotion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.data.DevotionRepository
import com.sinq.app.data.Language
import com.sinq.app.model.CommunionPlan
import com.sinq.app.model.CommunionPrayer
import com.sinq.app.model.CommunionStep
import com.sinq.app.ui.common.EthiopianDatePickerDialog
import com.sinq.app.ui.common.HeroButton
import com.sinq.app.ui.common.HeroCard
import com.sinq.app.ui.common.PrayerDisplay
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqStepperButton
import com.sinq.app.ui.common.SinqSwitch
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.common.rememberCurrentDate
import com.sinq.app.ui.common.rememberUndo
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.theme.sinqColors

private fun prayerName(prayer: CommunionPrayer, s: Strings): String {
    fun hour(id: String) = PrayerDisplay.hourName(
        id, mode = if (s.isAmharic) Language.AMHARIC else Language.ENGLISH,
    )
    return when (prayer) {
        CommunionPrayer.CONFESSION_PREP -> s.confessionPrepTitle
        CommunionPrayer.PSALM_50 -> s.psalmNamed(50)
        CommunionPrayer.PSALM_129 -> s.psalmNamed(129)
        CommunionPrayer.VESPERS -> hour("vespers")
        CommunionPrayer.COMPLINE -> hour("compline")
        CommunionPrayer.REVIEW -> s.reviewTitle
        CommunionPrayer.ROPE -> s.ropeTitle
        CommunionPrayer.BEFORE -> s.communionBefore
        CommunionPrayer.AFTER -> s.communionAfter
        CommunionPrayer.MELKIE -> "መልክአ ቍርባን"
        CommunionPrayer.LITURGY_TEXT -> s.kidaseOfDay
        CommunionPrayer.MORNING -> hour("morning")
        CommunionPrayer.PSALM_102 -> s.psalmNamed(102)
        CommunionPrayer.WUDASE -> s.wudaseMariam
        CommunionPrayer.JOURNAL -> s.journalTitle
    }
}

private fun CommunionPlan.whenOf(step: CommunionStep, s: Strings): String {
    val hour = hourOf(step)?.let { clockTime(it % 24 * 60, s.isAmharic) }.orEmpty()
    fun weekday(before: Long) = s.weekdayNames[date.minusDays(before).dayOfWeek.value - 1]
    return when (step) {
        CommunionStep.CONFESSION -> s.communionBeforeEve
        CommunionStep.EVE -> "${weekday(1)}፣ $hour"
        CommunionStep.FAST -> s.communionFrom(hour)
        CommunionStep.LITURGY -> "${weekday(0)}፣ $hour"
        CommunionStep.THANKS -> s.communionAfterwards
    }
}

/**
 * የቅዱስ ቍርባን ዝግጅት — the way to Holy Communion as one path: confession, the
 * prayer of the eve, the fast, the liturgy, thanksgiving. Each step opens its
 * prayers, and the whole can be arranged as one's own father confessor advises.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunionScreen(onBack: () -> Unit, onOpenRoute: (String) -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val today by rememberCurrentDate()
    val stored by produceState<CommunionPlan?>(null) { DevotionRepository.communion(context).collect { value = it } }
    val plan = stored?.forDay(today) ?: return
    val undo = rememberUndo()
    var editing by rememberSaveable { mutableStateOf(false) }
    // Before the first touch, the step that comes next stands open.
    var open by rememberSaveable { mutableStateOf<CommunionStep?>(plan.next) }
    var pickingDay by rememberSaveable { mutableStateOf(false) }
    fun change(edit: (CommunionPlan) -> CommunionPlan) = DevotionRepository.updateCommunion(context) { edit(it.forDay(today)) }
    BackHandler(editing) { editing = false }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = {
            SinqTopBar(
                if (editing) s.communionEdit else s.communionTitle,
                onBack = { if (editing) editing = false else onBack() },
                actions = {
                    TextButton(onClick = { editing = !editing }) {
                        Text(if (editing) s.communionFinishEdit else s.communionArrange, color = MaterialTheme.colorScheme.secondary)
                    }
                },
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen, vertical = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                if (editing) DayCard(
                    label = dayName(plan.date, s),
                    canGoBack = plan.date.isAfter(today),
                    onMove = { by -> change { it.copy(day = maxOf(it.date.plusDays(by), today).toString()) } },
                    onPick = { pickingDay = true },
                ) else Lead(plan, "${dayName(plan.date, s)}  ·  ${s.communionDaysLeft(plan.daysLeft(today))}", onOpenRoute) { open = it }

                val steps = if (editing) CommunionStep.entries else plan.steps
                if (steps.isNotEmpty()) SinqCard(contentPadding = PaddingValues(start = Spacing.sm, end = Spacing.md, top = Spacing.sm, bottom = Spacing.sm)) {
                    steps.forEachIndexed { i, step ->
                        PathStep(
                            plan = plan,
                            step = step,
                            last = i == steps.lastIndex,
                            editing = editing,
                            open = open == step,
                            onToggle = { open = if (open == step) null else step },
                            onChange = ::change,
                            onOpenRoute = onOpenRoute,
                        )
                    }
                }
                if (editing) TextButton(
                    onClick = {
                        undo.run(s.communionResetDone, undo = { change { it.copy(off = plan.off, hours = plan.hours, prayers = plan.prayers) } }) {
                            change { CommunionPlan(day = it.day, done = it.done) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(s.communionReset, color = MaterialTheme.colorScheme.secondary) }
                else Text(
                    "እግዚአብሔር ቸር እንደ ሆነ ቅመሱ እዩም።\nመዝ ፴፫፥፰",
                    style = MaterialTheme.typography.bodyLarge.inReadingFont(1.6f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.xxl))
            }
        }
    }
    if (pickingDay) EthiopianDatePickerDialog(
        initial = plan.date,
        onDismiss = { pickingDay = false },
        onSelect = { day ->
            pickingDay = false
            if (!day.isBefore(today)) change { it.copy(day = day.toString()) }
        },
    )
}

/** The day, what comes next, and the one button that opens it. */
@Composable
private fun Lead(plan: CommunionPlan, day: String, onOpenRoute: (String) -> Unit, onShow: (CommunionStep) -> Unit) {
    val s = LocalStrings.current
    val next = plan.next
    HeroCard {
        Column(Modifier.weight(1f)) {
            Text(day, style = MaterialTheme.typography.labelMedium, color = sinqColors.onHeroMuted)
            Text(
                if (next == null) s.communionReady else s.communionNext(s.communionSteps[next.ordinal]),
                style = MaterialTheme.typography.headlineSmall,
                color = sinqColors.onHero,
                modifier = Modifier.padding(vertical = Spacing.xs),
            )
            if (next != null) {
                val prayer = plan.prayersOf(next).firstOrNull()
                when {
                    prayer != null -> HeroButton(s.communionOpen(prayerName(prayer, s)), Modifier.padding(top = Spacing.sm)) { onOpenRoute(prayer.route) }
                    next == CommunionStep.FAST -> HeroButton(s.communionSeeHour, Modifier.padding(top = Spacing.sm)) { onShow(next) }
                }
            }
        }
    }
}

@Composable
private fun DayCard(label: String, canGoBack: Boolean, onMove: (Long) -> Unit, onPick: () -> Unit) {
    val s = LocalStrings.current
    SinqCard(contentPadding = PaddingValues(start = Spacing.xl, end = Spacing.sm, top = Spacing.md, bottom = Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onPick)) {
                Text(s.communionDay, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            }
            SinqStepperButton(Icons.Outlined.Remove, s.communionDayEarlier, { onMove(-1) }, enabled = canGoBack)
            SinqStepperButton(Icons.Outlined.Add, s.communionDayLater, { onMove(1) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PathStep(
    plan: CommunionPlan,
    step: CommunionStep,
    last: Boolean,
    editing: Boolean,
    open: Boolean,
    onToggle: () -> Unit,
    onChange: ((CommunionPlan) -> CommunionPlan) -> Unit,
    onOpenRoute: (String) -> Unit,
) {
    val s = LocalStrings.current
    val scheme = MaterialTheme.colorScheme
    val name = s.communionSteps[step.ordinal]
    val on = step !in plan.off
    val done = !editing && step in plan.done
    val fast = step == CommunionStep.FAST && on
    val rail = if (fast) sinqColors.onHeroGold else scheme.outlineVariant
    Row(
        // From the middle of this step's mark to the middle of the next one's,
        // which is drawn after it and so stands over the line's end.
        Modifier.drawBehind {
            if (!last) drawLine(
                rail,
                Offset(24.dp.toPx(), 30.dp.toPx()),
                Offset(24.dp.toPx(), size.height + 30.dp.toPx()),
                strokeWidth = (if (fast) 6.dp else 2.dp).toPx(),
            )
        },
    ) {
        Box(
            Modifier
                .size(48.dp, 60.dp)
                .then(
                    if (editing) Modifier
                    else Modifier
                        .toggleable(done, role = Role.Checkbox) { now ->
                            onChange { it.copy(done = if (now) it.done + step else it.done - step) }
                        }
                        .semantics { contentDescription = s.communionStepDone(name) },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (done) sinqColors.hero else com.sinq.app.ui.common.groupedCardColor())
                    .then(
                        when {
                            done -> Modifier
                            fast || (!editing && step == plan.next) -> Modifier
                                .background(if (fast) sinqColors.onHeroGold.copy(alpha = 0.55f) else Color.Transparent)
                                .border(3.dp, scheme.secondary, CircleShape)
                            else -> Modifier.border(2.dp, scheme.outline.copy(alpha = if (on) 0.7f else 0.3f), CircleShape)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = sinqColors.onHero)
            }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 60.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable(enabled = on, onClick = onToggle)
                        .semantics { stateDescription = if (open) s.expandedLabel else s.collapsedLabel }
                        .padding(horizontal = Spacing.xs, vertical = Spacing.xs),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        color = when {
                            !on -> scheme.onSurfaceVariant
                            open -> sinqColors.arke
                            else -> scheme.onBackground
                        },
                    )
                    Text(plan.whenOf(step, s), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                if (editing) SinqSwitch(on, { now -> onChange { it.copy(off = if (now) it.off - step else it.off + step) } }, name)
            }
            if (open && on) Column(
                Modifier.padding(start = Spacing.xs, bottom = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (editing) {
                    plan.hourOf(step)?.let { hour ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SinqStepperButton(
                                Icons.Outlined.Remove, s.communionHourEarlier, { onChange { it.moveHour(step, -1) } },
                                enabled = plan.canMoveHour(step, -1),
                            )
                            Text(
                                clockTime(hour % 24 * 60, s.isAmharic), Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                            )
                            SinqStepperButton(
                                Icons.Outlined.Add, s.communionHourLater, { onChange { it.moveHour(step, 1) } },
                                enabled = plan.canMoveHour(step, 1),
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        CommunionPrayer.entries.filter { it.step == step }.forEach { prayer ->
                            SelectPill(prayerName(prayer, s), prayer in plan.prayers, {
                                onChange { it.copy(prayers = if (prayer in it.prayers) it.prayers - prayer else it.prayers + prayer) }
                            })
                        }
                    }
                } else plan.prayersOf(step).forEach { prayer ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(scheme.secondary.copy(alpha = 0.10f))
                            .clickable(role = Role.Button) { onOpenRoute(prayer.route) }
                            .padding(start = Spacing.lg, end = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(prayerName(prayer, s), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = scheme.onBackground)
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(IconSize.small), tint = scheme.secondary)
                    }
                }
                if (step == CommunionStep.FAST) Text(
                    s.communionAskFather, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}
