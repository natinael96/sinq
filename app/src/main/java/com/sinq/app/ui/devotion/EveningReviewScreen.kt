package com.sinq.app.ui.devotion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sinq.app.data.DevotionRepository
import com.sinq.app.data.ScriptureRepository
import com.sinq.app.model.EveningReview
import com.sinq.app.model.Section
import com.sinq.app.ui.books.Rubrication
import com.sinq.app.ui.common.Candle
import com.sinq.app.ui.common.HeroCard
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqDivider
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.rememberCurrentDate
import com.sinq.app.ui.common.rubricated
import com.sinq.app.ui.journal.JournalAccess
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.theme.sinqColors
import java.time.LocalDate
import java.time.LocalDateTime

/** The psalm of each part, and the verses shown on the page. */
private val PSALMS = listOf(102 to 1..2, 138 to 1..2, 50 to 1..2, 142 to 8..8)
private val BLESSING = 133 to 3..3

/** Weekday and day of the month, as Home says it. */
internal fun dayName(date: LocalDate, s: Strings): String =
    "${s.weekdayNames[date.dayOfWeek.value - 1]}፣ ${formatEthiopianShort(date, s)}"

private fun Map<Int, Section>.verses(passage: Pair<Int, IntRange>): List<Pair<Int, String>> {
    val psalm = this[passage.first] ?: return emptyList()
    return passage.second.mapNotNull { n -> psalm.verses.getOrNull(n - psalm.firstVerse)?.let { n to it } }
}

/**
 * የዕለቱ ምርመራ — the day looked back on before sleep, in four parts, each with a
 * psalm. A note can be written beside a part; it is private, so the page stands
 * behind the journal's own lock where there is one.
 */
@Composable
fun EveningReviewScreen(onBack: () -> Unit, onOpenRoute: (String) -> Unit) =
    JournalAccess(onBack) { EveningReviewContent(onBack, onOpenRoute) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EveningReviewContent(onBack: () -> Unit, onOpenRoute: (String) -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val now by rememberCurrentDate()
    var today by remember { mutableStateOf(EveningReview.dayAt(LocalDateTime.now())) }
    // The review's day turns at four, not at midnight, so coming back asks the clock again.
    LifecycleResumeEffect(now) {
        today = EveningReview.dayAt(LocalDateTime.now())
        onPauseOrDispose { }
    }
    val stored by produceState<EveningReview?>(null) { DevotionRepository.review(context).collect { value = it } }
    val psalms by produceState(emptyMap<Int, Section>()) {
        value = ScriptureRepository.psalms(context, geez = false).associateBy { it.number ?: 0 }
    }
    val kept = stored ?: return
    val review = kept.forDay(today)
    // Yesterday's notes are not left lying in the store until something is written over them.
    LaunchedEffect(kept.day, today) {
        if (kept.notes.isNotEmpty() && kept.day != today.toString()) DevotionRepository.updateReview(context) { it.forDay(today) }
    }
    fun change(edit: (EveningReview) -> EveningReview) = DevotionRepository.updateReview(context) { edit(it.forDay(today)) }

    // The part that is open; -1 is none.
    var open by rememberSaveable(today.toString()) { mutableIntStateOf(if (review.done < EveningReview.PARTS) review.done else -1) }
    val finished = review.done == EveningReview.PARTS && open < 0

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(s.reviewTitle, onBack, subtitle = s.reviewPrivate) },
        bottomBar = {
            PageActions {
                SinqPrimaryButton(
                    onClick = {
                        when {
                            finished -> onBack()
                            open < 0 -> open = review.done
                            else -> {
                                val at = open
                                change { it.copy(done = maxOf(it.done, at + 1)) }
                                open = if (at + 1 < EveningReview.PARTS) at + 1 else -1
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(if (finished) s.amen else s.next) }
            }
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
                HeroCard {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(dayName(today, s), style = MaterialTheme.typography.labelMedium, color = sinqColors.onHeroMuted)
                        Text(s.reviewLead, style = MaterialTheme.typography.headlineSmall, color = sinqColors.onHero)
                    }
                    Row(
                        Modifier.clearAndSetSemantics { contentDescription = s.reviewLit(review.done) },
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        repeat(EveningReview.PARTS) { i ->
                            Candle(
                                lit = i < review.done,
                                contentDescription = "",
                                bodyColor = if (i < review.done) sinqColors.onHeroGold else sinqColors.onHeroMuted.copy(alpha = 0.6f),
                                flameColor = sinqColors.onHeroGold,
                                modifier = Modifier.size(width = 24.dp, height = 76.dp),
                            )
                        }
                    }
                }
                SinqCard(contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                    PSALMS.forEachIndexed { i, passage ->
                        if (i > 0) SinqDivider()
                        // By day, so that a page restored tomorrow does not bring back today's words.
                        key(today) { Part(
                            at = i,
                            open = open == i,
                            done = i < review.done,
                            psalm = passage.first,
                            verses = psalms.verses(passage),
                            note = review.notes[i].orEmpty(),
                            day = today.toString(),
                            onToggle = { open = if (open == i) -1 else i },
                            onNote = { text ->
                                change { it.copy(notes = if (text.isBlank()) it.notes - i else it.notes + (i to text)) }
                            },
                            onOpenPsalm = { onOpenRoute("psalter?section=${passage.first - 1}") },
                        ) }
                    }
                }
                if (finished) Blessing(psalms.verses(BLESSING).firstOrNull()?.second)
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }
}

@Composable
private fun Part(
    at: Int,
    open: Boolean,
    done: Boolean,
    psalm: Int,
    verses: List<Pair<Int, String>>,
    note: String,
    day: String,
    onToggle: () -> Unit,
    onNote: (String) -> Unit,
    onOpenPsalm: () -> Unit,
) {
    val s = LocalStrings.current
    val scheme = MaterialTheme.colorScheme
    var text by rememberSaveable(day) { mutableStateOf(note) }
    var writing by rememberSaveable(day) { mutableStateOf(note.isNotEmpty()) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 64.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClick = onToggle)
                    .semantics { stateDescription = if (open) s.expandedLabel else s.collapsedLabel }
                    .padding(vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .then(
                            when {
                                open -> Modifier.background(sinqColors.hero)
                                done -> Modifier.background(scheme.secondary.copy(alpha = 0.16f))
                                else -> Modifier.border(1.dp, scheme.outlineVariant, CircleShape)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done && !open) Icon(Icons.Outlined.Check, s.doneLabel, Modifier.size(IconSize.small), tint = scheme.secondary)
                    else Text(
                        s.numeral(at + 1),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (open) sinqColors.onHeroGold else scheme.secondary,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        s.reviewParts[at],
                        style = MaterialTheme.typography.titleMedium,
                        color = if (open) sinqColors.arke else scheme.onBackground,
                    )
                    if (!open) Text(s.psalmNamed(psalm), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                if (!open) Icon(Icons.Outlined.ExpandMore, null, Modifier.size(IconSize.medium), tint = scheme.onSurfaceVariant)
            }
            if (open) {
                IconButton(onClick = { writing = !writing }) {
                    Icon(Icons.Outlined.Edit, s.reviewNote, Modifier.size(IconSize.medium), tint = scheme.secondary)
                }
                Icon(Icons.Outlined.ExpandLess, null, Modifier.size(IconSize.medium), tint = scheme.onSurfaceVariant)
            }
        }
        AnimatedVisibility(open) {
            Column(
                Modifier.padding(start = 44.dp, bottom = Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Text(s.reviewPrompts[at], style = MaterialTheme.typography.bodyLarge, color = scheme.onBackground)
                if (writing) OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; onNote(it) },
                    placeholder = { Text(s.reviewNoteHint) },
                    minLines = 2,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(scheme.secondary.copy(alpha = 0.10f))
                        .padding(start = Spacing.md, end = Spacing.md, top = Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    verses.forEach { (n, verse) ->
                        Row {
                            Text(
                                geezNumeral(n),
                                style = MaterialTheme.typography.labelMedium.inReadingFont(),
                                color = scheme.secondary,
                                modifier = Modifier.widthIn(min = 20.dp),
                            )
                            Text(rubricated(verse, Rubrication.Scope.GENERAL), style = MaterialTheme.typography.bodyLarge.inReadingFont(1.6f), color = scheme.onBackground)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onOpenPsalm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            s.reviewReadPsalm(psalm), Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge, color = scheme.secondary,
                        )
                        Spacer(Modifier.width(Spacing.sm))
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(IconSize.small), tint = scheme.secondary)
                    }
                }
            }
        }
    }
}

/** What closes the day once its four parts are finished. */
@Composable
private fun Blessing(verse: String?) {
    val s = LocalStrings.current
    if (verse == null) return
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            rubricated(verse, Rubrication.Scope.GENERAL),
            style = MaterialTheme.typography.titleLarge.inReadingFont(1.7f),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            s.psalmNamed(BLESSING.first),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(top = Spacing.sm),
        )
    }
}
