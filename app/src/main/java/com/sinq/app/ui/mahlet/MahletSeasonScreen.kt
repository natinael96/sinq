package com.sinq.app.ui.mahlet

import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.CollapsibleHeader
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.GroupedRow
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sinq.app.data.MahletRepository
import com.sinq.app.model.MahletOrder
import com.sinq.app.model.MahletSeason
import com.sinq.app.ui.common.EthiopianDate
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * ዘመነ ጽጌ, resolved against the year.
 *
 * The season runs from መስከረም ፳፮ to ኅዳር ፮ and its services fall on its Sundays,
 * which move — so the አቋቋም books give an order for every date a Sunday can land
 * on, forty-one of them. The ግጻዌ could only ever call these "the fourth week",
 * because a printed lectionary has no way to know the year.
 *
 * This screen does know. It works out which dates are Sundays this year, shows
 * those first as the season's actual services, and keeps the rest below as what
 * they are: the orders for the years when the dates fall differently.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun MahletSeasonScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current

    val ordersLoad = com.sinq.app.ui.common.rememberContentLoad {
        // The season spans መስከረም, ጥቅምት and ኅዳር; each month is read once.
        (SEASON_MONTHS.flatMap { MahletRepository.month(context, it) })
            .filter { it.season == MahletSeason.TSIGE }
            .sortedWith(compareBy({ it.month ?: 99 }, { it.day ?: 99 }))
    }

    val orders = ordersLoad.value.orEmpty()
    if (com.sinq.app.ui.common.contentLoadScreen(ordersLoad, s.mahletTitle, onBack, orders.isEmpty())) return
    val today = EthiopianDate.from(com.sinq.app.ui.common.rememberCurrentDate().value)
    // Which of the season's dates are Sundays in the current Ethiopian year.
    val sundays = androidx.compose.runtime.remember(orders, today) {
        orders.filter { o ->
            val month = o.month ?: return@filter false
            val day = o.day ?: return@filter false
            gregorianOf(today.year, month, day)?.dayOfWeek == DayOfWeek.SUNDAY
        }
    }
    // An order with no day cannot be tested against a Sunday, so it belongs in
    // neither the appointed list nor the other-years list.
    val undated = androidx.compose.runtime.remember(orders) { orders.filter { it.day == null } }
    val rest = androidx.compose.runtime.remember(orders, sundays, undated) {
        orders - sundays.toSet() - undated.toSet()
    }

    val now = EthiopianDate.from(LocalDate.now()).let { it.month * 100 + it.day }
    fun MahletOrder.at() = (month ?: 0) * 100 + (day ?: 0)
    val nextId = sundays.firstOrNull { it.at() >= now }?.id
    var restOpen by rememberSaveable { mutableStateOf(false) }
    // From ኅዳር ፯ the season is over, and the next is the coming year's.
    val begins = when {
        now < 126 -> today.year
        now > 306 -> today.year + 1
        else -> null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = s.mahletTsige, subtitle = s.numeral(today.year), onBack = onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            begins?.let { year ->
                item(key = "begins") {
                    Text(
                        s.seasonBegins("${s.ethMonths[0]} ${s.numeral(26)} ${s.numeral(year)}"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Spacing.md),
                    )
                }
            }
            if (sundays.isNotEmpty()) {
                item(key = "hs") {
                    SectionHeader(s.mahletTsigeThisYear(today.year), Modifier.padding(top = Spacing.sm, bottom = Spacing.sm))
                }
                items(sundays.size, key = { sundays[it].id }) { i ->
                    val order = sundays[i]
                    GroupedRow(first = i == 0, last = i == sundays.lastIndex) {
                        ListRow(
                            title = order.date(s),
                            subtitle = when {
                                order.id == nextId -> s.nextOne
                                order.at() < now -> s.passedOne
                                else -> null
                            },
                            leadingIcon = if (order.at() < now) Icons.Outlined.CheckCircle else Icons.Outlined.LocalFlorist,
                            leadingTint = if (order.id == nextId) null else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = { onOpen(order.id) },
                        )
                    }
                }
            }
            if (undated.isNotEmpty()) {
                item(key = "hu") {
                    SectionHeader(s.mahletUndated, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                    RowGroup(undated.map { order -> { NavRow(order.feast, { onOpen(order.id) }) } })
                }
            }
            if (rest.isNotEmpty()) {
                item(key = "hr") {
                    CollapsibleHeader(
                        s.seasonOtherDays, restOpen, { restOpen = !restOpen },
                        Modifier.padding(top = Spacing.lg), badge = s.numeral(rest.size),
                    )
                    if (restOpen) Text(
                        s.mahletTsigeOtherYearsBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = Spacing.sm),
                    )
                }
                if (restOpen) items(rest.size, key = { rest[it].id }) { i ->
                    GroupedRow(first = i == 0, last = i == rest.lastIndex) { NavRow(rest[i].date(s), { onOpen(rest[i].id) }) }
                }
            }
        }
    }
}

/**
 * The day, said once. The books title these "አመ ፰ ለጥቅምት (ጥቅምት ፰ እሑድ ሲውል)";
 * what follows a dash is the feast kept that day, and it stays.
 */
private fun MahletOrder.date(s: com.sinq.app.ui.strings.Strings): String {
    val month = month?.let { s.ethMonths.getOrNull(it - 1) } ?: return feast
    val named = feast.substringAfter(" - ", "").trim()
    return listOf("$month ${s.numeral(day ?: return feast)}", named).filter { it.isNotEmpty() }.joinToString(" · ")
}

/**
 * መስከረም, ጥቅምት, ኅዳር — the three the season touches — and 0.
 *
 * Month 0 is the bucket for orders no book dates, and three ጽጌ orders sit in it:
 * the seven-year አቋቋም and the ጥቅምት and ኅዳር ones. The list screen filters every
 * ጽጌ order out of its own pages on the reasoning that the season has a door of
 * its own, and this was that door reading only 1, 2 and 3 — so those three were
 * reachable from nowhere in the app, forty-seven parts with no route in. It is
 * also why the door said ፵፩ and the page behind it said ፴፰.
 */
private val SEASON_MONTHS = listOf(1, 2, 3, 0)


/** The Gregorian date an Ethiopian day falls on, or null if the year has no such day. */
private fun gregorianOf(year: Int, month: Int, day: Int): LocalDate? =
    runCatching { EthiopianDate(year, month, day).toGregorian() }.getOrNull()
