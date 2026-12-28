package com.sinq.app.ui.library

import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.groupedCardColor
import com.sinq.app.ui.common.formatGregorianShort
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SinqStepperButton
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.CollapsibleHeader
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.data.BahreHasab
import com.sinq.app.ui.common.*
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.*
import java.time.LocalDate
import com.sinq.app.ui.theme.Spacing

internal data class BahreHasabYear(
    val year: Int,
    val ameteAlem: Int,
    val evangelist: String,
    val medeb: Int,
    val wenber: Int,
    val abekte: Int,
    val metqi: Int,
    val metqiDate: EthiopianDate,
    val mebajaHamer: Int,
    val observances: List<Pair<String, LocalDate>>,
)

internal fun calculateBahreHasabYear(year: Int) = BahreHasabYear(
    year = year,
    ameteAlem = BahreHasab.ameteAlem(year),
    evangelist = when (BahreHasab.evangelist(year)) {
        1 -> "ማቴዎስ"; 2 -> "ማርቆስ"; 3 -> "ሉቃስ"; else -> "ዮሐንስ"
    },
    medeb = BahreHasab.medeb(year),
    wenber = BahreHasab.wenber(year),
    abekte = BahreHasab.abekte(year),
    metqi = BahreHasab.metqi(year),
    metqiDate = BahreHasab.metqiDate(year),
    mebajaHamer = BahreHasab.mebajaHamer(year),
    observances = listOf(
        "ጾመ ነነዌ" to BahreHasab.nineveh(year),
        "ዐቢይ ጾም" to BahreHasab.greatLentStart(year),
        "ደብረ ዘይት" to BahreHasab.debreZeit(year),
        "ሆሣዕና" to BahreHasab.hosanna(year),
        "ስቅለት" to BahreHasab.siklet(year),
        "ትንሣኤ" to BahreHasab.fasika(year),
        "ርክበ ካህናት" to BahreHasab.rikbeKahnat(year),
        "ዕርገት" to BahreHasab.ascension(year),
        "ጰራቅሊጦስ" to BahreHasab.pentecost(year),
        "ጾመ ሐዋርያት" to BahreHasab.apostlesFast(year),
    ),
)

/** Live computus explorer and calculator for any Ethiopian year. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun BahreHasabReferenceScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val today by rememberCurrentDate()
    val currentYear = remember(today) { EthiopianDate.from(today).year }
    var shownYear by rememberSaveable(currentYear) { mutableIntStateOf(currentYear) }
    val year = remember(shownYear) { calculateBahreHasabYear(shownYear) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var explained by rememberSaveable { mutableStateOf<Int?>(null) }
    var methodOpen by rememberSaveable { mutableStateOf(false) }
    // The next of the year's days, only in the year we are in.
    val next = year.observances.map { it.second }.filter { !it.isBefore(today) }.minOrNull()
        .takeIf { shownYear == currentYear }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.bahreHasabTitle,
                onBack = onBack,
                actions = {
                    if (shownYear != currentYear) TextButton(onClick = { shownYear = currentYear }) { Text(s.bahreHasabCurrentYear) }
                },
            )
        },
    ) { padding ->
        ReadingColumn(innerPadding = padding) {
            item(key = "lead") {
                val fasika = year.observances.first { it.first == "ትንሣኤ" }.second
                LeadCard(
                    kicker = "${s.numeral(year.year)} ${s.eraSuffix} · ${year.evangelist}",
                    title = "${s.bahreHasabFasika} · ${formatEthiopianShort(fasika, s)}",
                    body = formatGregorianShort(fasika, s),
                    modifier = Modifier.padding(top = Spacing.xs),
                )
                Row(
                    Modifier.fillMaxWidth().padding(vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SinqStepperButton(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, s.numeral(shownYear - 1), { shownYear-- }, enabled = shownYear > 1)
                    TextButton(onClick = { choosing = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("${s.numeral(shownYear)} · ${s.pickYear}")
                    }
                    SinqStepperButton(Icons.AutoMirrored.Outlined.KeyboardArrowRight, s.numeral(shownYear + 1), { shownYear++ }, enabled = shownYear < 9999)
                }
            }
            item(key = "dates") {
                SectionHeader(s.feastsAndFasts, Modifier.padding(bottom = Spacing.sm))
                RowGroup(
                    year.observances.sortedBy { it.second }.map { (name, date) ->
                        {
                            val coming = date == next
                            val away = (date.toEpochDay() - today.toEpochDay()).toInt()
                            ListRow(
                                title = name,
                                subtitle = listOfNotNull(
                                    formatGregorianShort(date, s),
                                    (if (away == 0) s.todayLabel else s.inDays(away)).takeIf { coming },
                                ).joinToString(" · "),
                                modifier = Modifier.heightIn(min = 56.dp).then(
                                    if (coming) Modifier.background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f), MaterialTheme.shapes.small)
                                        .padding(horizontal = Spacing.sm)
                                    else Modifier,
                                ),
                            ) {
                                Text(
                                    formatEthiopianShort(date, s),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    },
                )
            }
            item(key = "numbers") {
                SectionHeader(s.bahreHasabCycleValues, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                val values = cycleValues(year, s)
                val columns = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) 2 else 3
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    values.chunked(columns).forEach { row ->
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            row.forEach { value ->
                                val at = values.indexOf(value)
                                Column(
                                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 72.dp)
                                        .clip(MaterialTheme.shapes.large)
                                        .background(
                                            if (explained == at) MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f) else groupedCardColor(),
                                        )
                                        .clickable(role = Role.Button) { explained = at.takeIf { explained != at } }
                                        .padding(Spacing.sm),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(value.shown, style = MaterialTheme.typography.titleMedium.inReadingFont(), textAlign = TextAlign.Center)
                                    Text(
                                        value.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        // How the tapped number comes about, under its own row.
                        explained?.let { values.getOrNull(it) }?.takeIf { it in row }?.let {
                            Text(
                                "${it.name}፦ ${it.how}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.xs),
                            )
                        }
                    }
                }
            }
            item(key = "method") {
                CollapsibleHeader(s.howCalculated, methodOpen, { methodOpen = !methodOpen }, Modifier.padding(top = Spacing.lg))
                if (methodOpen) Text(
                    s.computusFormulae,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (choosing) SinqSheet(s.pickYear, onDismiss = { choosing = false }) {
        var typed by rememberSaveable { mutableStateOf("") }
        val wanted = typed.toIntOrNull()?.takeIf { it in 1..9999 }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        fun go() { wanted?.let { shownYear = it; choosing = false } }
        SoftField(
            typed, { typed = it.filter(Char::isDigit).take(4) }, s.yearHint,
            Modifier.fillMaxWidth().focusRequester(focus),
            leadingIcon = null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { go() }),
        )
        Spacer(Modifier.height(Spacing.md))
        SinqPrimaryButton(onClick = ::go, enabled = wanted != null, modifier = Modifier.fillMaxWidth()) { Text(s.computusCalculate) }
    }
}

/** One number of the year's reckoning, and how it was come by for this year. */
private class CycleValue(val name: String, val shown: String, val how: String)

private fun cycleValues(year: BahreHasabYear, s: com.sinq.app.ui.strings.Strings): List<CycleValue> {
    fun n(value: Int) = if (value == 0) "0" else s.numeral(value)
    val alem = year.ameteAlem
    return listOf(
        CycleValue(s.ameteAlemLabel, n(alem), s.ameteAlemHow(year.year, alem)),
        CycleValue(s.evangelistLabel, year.evangelist, s.remainderHow(alem, 4, alem % 4)),
        CycleValue(s.medebLabel, n(year.medeb), s.remainderHow(alem, 19, year.medeb)),
        CycleValue(s.wenberLabel, n(year.wenber), s.wenberHow(year.medeb, year.wenber)),
        CycleValue(s.abekteLabel, n(year.abekte), s.cycleHow(year.wenber, 11, year.abekte)),
        CycleValue(s.metqiLabel, n(year.metqi), s.cycleHow(year.wenber, 19, year.metqi)),
        CycleValue(s.metqiDateLabel, "${s.ethMonths[year.metqiDate.month - 1]} ${n(year.metqiDate.day)}", s.metqiDateHow),
        CycleValue(s.mebajaHamerLabel, n(year.mebajaHamer), s.mebajaHow),
    )
}
