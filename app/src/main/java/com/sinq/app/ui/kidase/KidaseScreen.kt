package com.sinq.app.ui.kidase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sinq.app.data.Anaphora
import com.sinq.app.data.GitsaweRepository
import com.sinq.app.data.KidaseRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.ui.common.HeroButton
import com.sinq.app.ui.common.HeroCard
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.contentLoadScreen
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.common.rememberContentLoad
import com.sinq.app.ui.common.rememberCurrentDate
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.theme.sinqColors
import java.time.LocalDate

/**
 * The ቅዳሴ the ግጻዌ appoints for [date], from the first of its readings that names
 * one. A Sunday has a book of its own, and it is asked first.
 */
internal suspend fun anaphorasFor(context: android.content.Context, date: LocalDate): List<Anaphora.Named> {
    val day = GitsaweRepository.readingsFor(context, date)
    return (day.sundayCycle + listOfNotNull(day.daily) + day.seasonal + day.monthly)
        .map { Anaphora.ofDay(it).filter { named -> named.textId != null } }
        .firstOrNull { it.isNotEmpty() }.orEmpty()
}

/**
 * መጽሐፈ ቅዳሴ: today's ቅዳሴ first, then the book in the order the liturgy is said —
 * the order of service, the anaphoras, the prayers around them.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun KidaseScreen(onBack: () -> Unit, onOpen: (textId: String) -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val load = rememberContentLoad { KidaseRepository.index(context) }
    val index = load.value
    if (contentLoadScreen(load, s.kidaseTitle, onBack) || index == null) return
    val stored by SettingsRepository.readerEdition(context, "kidase").collectAsState(initial = "")
    val edition = stored.ifEmpty { KidaseRepository.AMHARIC }
    val today by rememberCurrentDate()
    val chants by produceState(emptyList<Anaphora.Named>(), today) { value = anaphorasFor(context, today) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = s.kidaseTitle, onBack = onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            if (chants.isNotEmpty()) {
                item(key = "today") {
                    HeroCard {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(
                                "${s.kidaseToday}  ·  ${formatEthiopian(today, s)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = sinqColors.onHeroMuted,
                            )
                            chants.forEach { chant ->
                                Text(
                                    chant.label,
                                    style = MaterialTheme.typography.titleLarge.inReadingFont(),
                                    color = sinqColors.onHero,
                                )
                            }
                            Spacer(Modifier.height(Spacing.sm))
                            chants.forEach { chant ->
                                HeroButton(if (chants.size == 1) s.kidaseRead else chant.name) {
                                    chant.textId?.let(onOpen)
                                }
                            }
                        }
                    }
                }
            }
            index.groups.forEach { group ->
                item(key = group.id) {
                    SectionHeader(
                        group.title[edition].orEmpty(),
                        Modifier.padding(top = Spacing.xl, bottom = Spacing.sm),
                    )
                    RowGroup(
                        group.texts.map { text ->
                            {
                                NavRow(
                                    title = text.titleIn(edition),
                                    subtitle = s.wudaseLangGeez.takeIf { text.editionFor(edition) != edition },
                                    onClick = { onOpen(text.id) },
                                )
                            }
                        },
                    )
                }
            }
            item { Spacer(Modifier.height(Spacing.huge)) }
        }
    }
}
