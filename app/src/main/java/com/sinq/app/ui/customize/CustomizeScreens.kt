package com.sinq.app.ui.customize

import com.sinq.app.ui.theme.sinqColors
import com.sinq.app.ui.common.NumberCell
import androidx.compose.material.icons.outlined.RestartAlt
import com.sinq.app.ui.common.reorderable
import com.sinq.app.ui.common.rememberUndo
import com.sinq.app.ui.common.rememberReorder
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.movedTo
import com.sinq.app.ui.common.SwipeToRemove
import com.sinq.app.ui.common.SinqSwitch
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.DragHandle
import com.sinq.app.ui.strings.LocalStrings
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.sinq.app.ui.common.SinqTopBar
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ContentRepository
import com.sinq.app.data.LayoutRepository
import com.sinq.app.data.PrayerLayout
import com.sinq.app.model.Hour
import com.sinq.app.model.HourLayout
import com.sinq.app.model.Section
import kotlinx.coroutines.launch
import com.sinq.app.ui.theme.Spacing
/** The parts of one hour: dragged into order, switched off, or joined by a psalm. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeHourScreen(hourId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val undo = rememberUndo()
    val hour by produceState<Hour?>(initialValue = null, hourId) {
        value = com.sinq.app.data.HoursRepository.hourById(context, hourId)
    }
    val layout by LayoutRepository.layout(context, hourId).collectAsState(initial = HourLayout())
    val stored by produceState(emptyList<Section>(), hour, layout) {
        val h = hour
        value = if (h == null) emptyList()
        else {
            val extras = layout.added.mapNotNull { ContentRepository.psalm(context, it) }
            PrayerLayout.ordered(h.sections, extras, layout)
        }
    }
    // Held here so a row follows the finger; written down when it is let go.
    var sections by remember(stored) { mutableStateOf(stored) }
    var adding by rememberSaveable { mutableStateOf(false) }

    fun List<Section>.moved(from: String, to: String): List<Section> {
        val byId = associateBy { it.id }
        return map { it.id }.movedTo(from, to).mapNotNull(byId::get)
    }
    fun keep(next: List<Section>) { sections = next; scope.launch { LayoutRepository.setOrder(context, hourId, next.map { it.id }) } }
    val list = rememberLazyListState()
    val order = rememberReorder(list, move = { from, to -> sections = sections.moved(from as String, to as String) }) { keep(sections) }
    val groups = remember(sections, s) { com.sinq.app.ui.reading.hourGroups(sections, s) }
    val kept = sections.filter { it.id !in layout.hidden }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = {
            SinqTopBar(
                title = hour?.name ?: "", onBack = onBack,
                subtitle = kept.takeIf { it.isNotEmpty() }?.let { s.partsAndMinutes(s.numeral(it.size), s.numeral(prayingMinutes(it))) },
                actions = {
                    if (layout != HourLayout()) OverflowMenu(
                        listOf(
                            MenuAction(s.resetLayout, Icons.Outlined.RestartAlt) {
                                val before = layout
                                undo.run(s.layoutReset, undo = { LayoutRepository.restore(context, hourId, before) }) { LayoutRepository.reset(context, hourId) }
                            },
                        ),
                    )
                },
            )
        },
        bottomBar = { PageActions { SinqPrimaryButton(onClick = { adding = true }, modifier = Modifier.weight(1f)) { Text(s.addPsalm) } } },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner), state = list,
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.sm),
        ) {
            sections.forEachIndexed { i, section ->
                val opens = i == 0 || groups[i] != groups[i - 1]
                if (opens) item(key = "group_$i") {
                    SectionHeader(groups[i], Modifier.padding(top = if (i == 0) 0.dp else Spacing.lg, bottom = Spacing.sm))
                }
                item(key = section.id) {
                    Box(
                        Modifier.reorderable(
                            order, section.id,
                            onUp = if (i > 0) { { keep(sections.moved(section.id, sections[i - 1].id)) } } else null,
                            onDown = if (i < sections.lastIndex) { { keep(sections.moved(section.id, sections[i + 1].id)) } } else null,
                        ),
                    ) {
                        GroupedRow(first = opens, last = i == sections.lastIndex || groups[i + 1] != groups[i]) {
                            val number = section.number?.takeIf { it in layout.added }
                            SwipeToRemove(enabled = number != null, onRemove = {
                                val before = layout
                                if (number != null) undo.run(s.removedNotice(section.title), undo = { LayoutRepository.restore(context, hourId, before) }) {
                                    LayoutRepository.removePsalm(context, hourId, number)
                                }
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    DragHandle(order, section.id)
                                    ListRow(section.title, Modifier.weight(1f).heightIn(min = 56.dp), subtitle = section.subtitle) {
                                        SinqSwitch(
                                            section.id !in layout.hidden,
                                            { scope.launch { LayoutRepository.toggleHidden(context, hourId, section.id) } }, section.title,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (adding) PsalmPicker(sections.mapNotNull { it.number }.toSet(), onDismiss = { adding = false }) { chosen ->
        adding = false
        scope.launch { chosen.sorted().forEach { LayoutRepository.addPsalm(context, hourId, it) } }
    }
}

/** At a hundred and twenty words a minute, which is the pace of praying aloud. */
internal fun prayingMinutes(sections: List<Section>): Int =
    ((sections.flatMap { it.verses }.sumOf { it.split(' ', '፡').count(String::isNotBlank) } + 60) / 120).coerceAtLeast(1)

/** Any number of the hundred and fifty at once; those already in the hour are shown taken. */
@Composable
private fun PsalmPicker(existing: Set<Int>, onDismiss: () -> Unit, onAdd: (Set<Int>) -> Unit) {
    val s = LocalStrings.current
    var chosen by remember { mutableStateOf(emptySet<Int>()) }
    SinqSheet(s.choosePsalm, onDismiss = onDismiss) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            val lines = (1..150).chunked(6)
            items(lines.size) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    lines[row].forEach { n ->
                        val on = n in chosen
                        val taken = n in existing
                        NumberCell(
                            label = s.numeral(n),
                            fill = if (on) sinqColors.hero else MaterialTheme.colorScheme.onSurface.copy(alpha = if (taken) 0.02f else 0.06f),
                            ink = if (on) sinqColors.onHero else MaterialTheme.colorScheme.onSurface.copy(alpha = if (taken) 0.35f else 1f),
                            spoken = "${s.psalterTitle} ${s.numeral(n)}", selected = on || taken,
                            onClick = { if (!taken) chosen = if (on) chosen - n else chosen + n },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        SinqPrimaryButton(onClick = { onAdd(chosen) }, enabled = chosen.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(top = Spacing.md)) {
            Text(if (chosen.isEmpty()) s.noneSelected else "${s.addPsalm} · ${s.numeral(chosen.size)}")
        }
    }
}
