package com.sinq.app.ui.intro

import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.selection.selectable
import com.sinq.app.ui.theme.sinqColors
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import com.sinq.app.data.HoursRepository
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sinq.app.data.Language
import com.sinq.app.data.ModesRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.reminders.ReminderScheduler
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.settings.SettingsRadioRow
import com.sinq.app.ui.settings.rememberReminderSetup
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.readingBodyStyle
import com.sinq.app.widget.PrayerClock
import java.time.LocalTime
import kotlinx.coroutines.launch

private const val STEPS = 3

/** The hours offered at first start: the four a day turns on. */
private val OFFERED = listOf("morning", "sext", "vespers", "compline")

/** The text sizes offered at first start, as steps of [SettingsRepository.FONT_STEPS_SP]. */
private val SIZES = listOf(1, 3, 5)

/**
 * First start, in three steps: language and text size, when one prays, and the
 * first prayer. Every step can be skipped and gone back from, and the step is
 * kept, so an interrupted start goes on where it was.
 *
 * [onDone] carries the prayer to open, or null for Home.
 */
@Composable
fun IntroScreen(onDone: (String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val stored by SettingsRepository.onboardingStep(context).collectAsState(initial = 0)
    var step by remember(stored) { mutableStateOf(stored) }
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    fun go(to: Int) {
        step = to
        scope.launch { SettingsRepository.setOnboardingStep(context, to) }
    }
    BackHandler(step > 0) { go(step - 1) }
    val now = remember { PrayerClock.current(LocalTime.now()) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.statusBars).heightIn(min = 56.dp).padding(horizontal = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (step > 0) IconButton(onClick = { go(step - 1) }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, s.back, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                } else Text("")
                TextButton(onClick = { onDone(null) }) { Text(s.skip, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        bottomBar = {
            PageActions {
                when (step) {
                    0 -> SinqPrimaryButton({ go(1) }, Modifier.weight(1f)) { Text(s.next) }
                    1 -> SinqPrimaryButton(
                        {
                            if (chosen.isNotEmpty()) scope.launch {
                                ModesRepository.setBuiltInHours(context, chosen.toSet())
                                ReminderScheduler.rescheduleAll(context, HoursRepository.visibleHours(context).associate { it.id to it.name })
                            }
                            go(2)
                        },
                        Modifier.weight(1f),
                    ) { Text(s.next) }
                    else -> {
                        SinqSoftButton({ onDone(null) }, Modifier.weight(1f)) { Text(s.introGoHome) }
                        SinqPrimaryButton({ onDone(now.id) }, Modifier.weight(1f)) { Text(s.openPrayer) }
                    }
                }
            }
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item(key = "title$step") {
                Column(Modifier.padding(top = Spacing.md, bottom = Spacing.lg)) {
                    Text(
                        s.stepOf(s.numeral(step + 1), s.numeral(STEPS)),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        when (step) { 0 -> s.introWelcome; 1 -> s.introWhenTitle; else -> s.introFirstTitle },
                        style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (step == 1) Text(
                        s.introWhenBody, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.xs),
                    )
                }
            }
            item(key = "step$step") {
                when (step) {
                    0 -> LanguageAndSize()
                    1 -> Hours(chosen) { chosen = it }
                    else -> LeadCard(
                        kicker = clockTime(now.hour * 60, s.isAmharic),
                        title = if (s.isAmharic) now.amharic else now.english,
                        body = s.introFirstBody,
                        onClick = { onDone(now.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageAndSize() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val language by SettingsRepository.language(context).collectAsState(initial = Language.AMHARIC)
    val size by SettingsRepository.fontStep(context).collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    RowGroup(
        listOf(Language.AMHARIC to "አማርኛ", Language.ENGLISH to "English").map { (lang, name) ->
            { SettingsRadioRow(name, language == lang) { scope.launch { SettingsRepository.setLanguage(context, lang) } } }
        },
    )
    SectionHeader(s.fontSizeLabel, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
    SinqCard {
        Text(
            "አቡነ ዘበሰማያት ይትቀደስ ስምከ፤ ትምጻእ መንግሥትከ።",
            style = readingBodyStyle(SettingsRepository.FONT_STEPS_SP[size.coerceIn(SettingsRepository.FONT_STEPS_SP.indices)]),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        // The nearest of the three stays marked when a size between them was chosen elsewhere.
        val nearest = SIZES.minBy { kotlin.math.abs(it - size) }
        SIZES.forEachIndexed { i, step ->
            val on = nearest == step
            Box(
                Modifier.weight(1f).heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium)
                    .background(if (on) sinqColors.hero else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                    .selectable(on, role = Role.RadioButton) { scope.launch { SettingsRepository.setFontStep(context, step) } }
                    .semantics { contentDescription = "${s.fontSizeLabel} ${s.numeral(SettingsRepository.FONT_STEPS_SP[step])}" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "ሀ", Modifier.clearAndSetSemantics {}, fontSize = listOf(17, 23, 30)[i].sp,
                    color = if (on) sinqColors.onHero else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Four times to pray. The phone is asked for its permission only once one is chosen. */
@Composable
private fun Hours(chosen: List<String>, onChosen: (List<String>) -> Unit) {
    val s = LocalStrings.current
    val setup = rememberReminderSetup(exact = true)
    RowGroup(
        OFFERED.mapNotNull { id -> PrayerClock.hours.firstOrNull { it.id == id } }.map { hour ->
            {
                val on = hour.id in chosen
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 72.dp).toggleable(on, role = Role.Checkbox) {
                        onChosen(if (on) chosen - hour.id else chosen + hour.id)
                        if (!on) setup()
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    Icon(
                        if (on) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        if (s.isAmharic) hour.amharic else hour.english,
                        Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        clockTime(hour.hour * 60, s.isAmharic),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}
