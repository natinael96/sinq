package com.sinq.app.ui.home

import com.sinq.app.ui.common.numeral
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.data.BahreHasab
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class SeasonProgress(
    val name: String,
    val detail: String,
    val progress: Float,
    val day: Int,
)

fun computeSeasonProgress(date: LocalDate, s: Strings): SeasonProgress {
    val eth = EthiopianDate.from(date)
    val year = eth.year
    val nineveh = BahreHasab.nineveh(year)
    val daysFromNineveh = ChronoUnit.DAYS.between(nineveh, date).toInt()

    return when {
        // Fast of Nineveh (3 days)
        daysFromNineveh in 0..2 -> {
            val day = daysFromNineveh + 1
            val title = s.seasonNineveh
            val detail = s.seasonDay(day, 3)
            SeasonProgress(title, detail, day / 3f, day)
        }
        // Great Lent (55 days): Nineveh + 14 to Nineveh + 68
        daysFromNineveh in 14..68 -> {
            val day = daysFromNineveh - 14 + 1
            val week = ((day - 1) / 7) + 1
            val title = s.seasonLent
            val detail = s.seasonWeekDay(week, day, 55)
            SeasonProgress(title, detail, (day / 55f).coerceIn(0f, 1f), day)
        }
        // 50 Days of Joy (በዓለ ሃምሳ): Nineveh + 69 to Nineveh + 118
        daysFromNineveh in 69..118 -> {
            val day = daysFromNineveh - 69 + 1
            val title = s.seasonFifty
            val detail = s.seasonDay(day, 50)
            SeasonProgress(title, detail, (day / 50f).coerceIn(0f, 1f), day)
        }
        // Season of Tsige (መስከረም 26 - ኅዳር 5 = 40 days)
        (eth.month == 1 && eth.day >= 26) || (eth.month == 2) || (eth.month == 3 && eth.day <= 5) -> {
            val day = when (eth.month) {
                1 -> eth.day - 25
                2 -> 5 + eth.day
                else -> 35 + eth.day
            }
            val title = s.seasonTsige
            val detail = s.seasonDay(day, 40)
            SeasonProgress(title, detail, (day / 40f).coerceIn(0f, 1f), day)
        }
        // Fast of the Prophets / Advent (ኅዳር 15 - ታኅሣሥ 28 = 44 days)
        (eth.month == 3 && eth.day >= 15) || (eth.month == 4 && eth.day <= 28) -> {
            val day = if (eth.month == 3) eth.day - 14 else 16 + eth.day
            val title = s.seasonProphets
            val detail = s.seasonDay(day, 44)
            SeasonProgress(title, detail, (day / 44f).coerceIn(0f, 1f), day)
        }
        // Fast of the Assumption / Filseta (ነሐሴ 1 - ነሐሴ 16 = 16 days)
        eth.month == 12 && eth.day in 1..16 -> {
            val title = s.seasonFilseta
            val detail = s.seasonDay(eth.day, 16)
            SeasonProgress(title, detail, (eth.day / 16f).coerceIn(0f, 1f), eth.day)
        }
        // Pagumen (5 or 6 days)
        eth.month == 13 -> {
            val title = s.ethMonths.last()
            val detail = s.seasonDay(eth.day, EthiopianDate.pagumeLength(year))
            SeasonProgress(title, detail, (eth.day.toFloat() / EthiopianDate.pagumeLength(year)).coerceIn(0f, 1f), eth.day)
        }
        // Ordinary Season / Month Progress
        else -> {
            val title = s.ethMonths.getOrElse(eth.month - 1) { "ዘመን" }
            val detail = s.seasonDay(eth.day, 30)
            SeasonProgress(title, detail, (eth.day / 30f).coerceIn(0f, 1f), eth.day)
        }
    }
}

@Composable
fun LiturgicalSeasonArc(
    today: LocalDate,
    scale: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val progress = remember(today, s) { computeSeasonProgress(today, s) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(end = Spacing.sm),
        ) {
            Text(
                text = progress.name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = progress.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size((36 * scale.coerceIn(1f, 1.4f)).dp),
        ) {
            CircularProgressIndicator(
                progress = { progress.progress },
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                strokeWidth = 3.dp,
            )
            Text(
                text = s.numeral(progress.day),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
