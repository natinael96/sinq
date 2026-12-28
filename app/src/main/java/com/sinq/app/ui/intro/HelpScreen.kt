package com.sinq.app.ui.intro

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.sinq.app.search.AmharicSearch
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SearchTopBar
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.Tab
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing

/** One question, its answer in two or three lines, and the page it is about. */
private class Help(val question: String, val answer: String, val route: String)

private fun helpGroups(s: Strings): List<Pair<String, List<Help>>> = listOf(
    s.helpStart to listOf(
        Help(s.helpBellQ, s.helpBellA, "settings/reminders"),
        Help(s.helpSilentQ, s.helpSilentA, "battery"),
        Help(s.helpSizeQ, s.helpSizeA, "settings/reading"),
        Help(s.helpPlanQ, s.helpPlanA, "reading/choose"),
    ),
    s.helpReading to listOf(
        Help(s.helpMarkQ, s.helpMarkA, "bookmarks"),
        Help(s.helpBothQ, s.helpBothA, "psalter?whole=true"),
    ),
    s.helpYours to listOf(
        Help(s.helpMoveQ, s.helpMoveA, Tab.SETTINGS.route),
        Help(s.helpLockQ, s.helpLockA, "journal"),
    ),
)

/** መመሪያ — short questions that open in place, each leading to its page. The slides are the last row. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit, onOpenRoute: (String) -> Unit, onOpenSlides: () -> Unit) {
    val s = LocalStrings.current
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val wanted = AmharicSearch.fold(query.trim())
    val groups = helpGroups(s).map { (title, all) ->
        title to all.filter { wanted.isEmpty() || wanted in AmharicSearch.fold(it.question + " " + it.answer) }
    }.filter { it.second.isNotEmpty() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (searching) SearchTopBar(query, { query = it }, s.helpSearch) { searching = false; query = "" }
            else SinqTopBar(title = s.helpTitle, onBack = onBack) {
                IconButton(onClick = { searching = true }) { Icon(Icons.Outlined.Search, s.helpSearch, Modifier.size(IconSize.medium)) }
            }
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            groups.forEach { (title, all) ->
                item(key = title) {
                    SectionHeader(title, Modifier.padding(top = Spacing.lg, bottom = Spacing.sm))
                    RowGroup(
                        all.map { help ->
                            {
                                val open = opened == help.question
                                Column {
                                    ListRow(
                                        help.question,
                                        Modifier.heightIn(min = 56.dp).semantics { stateDescription = if (open) s.expandedLabel else s.collapsedLabel },
                                        onClick = { opened = if (open) null else help.question },
                                    ) {
                                        Icon(
                                            if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(IconSize.medium),
                                        )
                                    }
                                    if (open) {
                                        Text(help.answer, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        SinqSoftButton({ onOpenRoute(help.route) }, Modifier.padding(vertical = Spacing.md)) { Text(s.helpGoThere) }
                                    }
                                }
                            }
                        },
                    )
                }
            }
            if (groups.isEmpty()) item(key = "none") {
                Text(
                    s.helpNone, Modifier.padding(vertical = Spacing.xl),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (wanted.isEmpty()) item(key = "slides") {
                RowGroup(listOf { NavRow(s.helpSlides, onOpenSlides, Modifier.heightIn(min = 56.dp)) }, Modifier.padding(vertical = Spacing.xl))
            }
        }
    }
}

/** The full walk-through, for anyone who wants it. */
@Composable
fun TutorialSlides(onBack: () -> Unit) {
    val s = LocalStrings.current
    Slides(
        s.tutorial,
        listOf(
            Slide(s.introGitsaweTitle, s.introGitsaweBody, Icons.AutoMirrored.Outlined.MenuBook),
            Slide(s.introHoursTitle, s.introHoursBody, Icons.Outlined.Schedule),
            Slide(s.introRemindersTitle, s.introRemindersBody, Icons.Outlined.NotificationsActive),
            Slide(s.introPsalterTitle, s.introPsalterBody, Icons.AutoMirrored.Outlined.MenuBook),
            Slide(s.introReadingTitle, s.introReadingBody, Icons.AutoMirrored.Outlined.MenuBook),
            Slide(s.introJourneyTitle, s.introJourneyBody, Icons.Outlined.Route),
            Slide(s.introJournalTitle, s.introJournalBody, Icons.Outlined.EditNote),
            Slide(s.introOfferingsTitle, s.introOfferingsBody, Icons.Outlined.VolunteerActivism),
            Slide(s.introSearchTitle, s.introSearchBody, Icons.Outlined.Search),
        ),
        onBack,
    )
}
