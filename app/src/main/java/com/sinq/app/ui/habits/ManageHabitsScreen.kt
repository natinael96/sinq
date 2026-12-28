package com.sinq.app.ui.habits

import com.sinq.app.ui.common.reorderable
import com.sinq.app.ui.common.rememberUndo
import com.sinq.app.ui.common.rememberReorder
import com.sinq.app.ui.common.rememberFlowLoad
import com.sinq.app.ui.common.movedTo
import com.sinq.app.ui.common.contentLoadScreen
import com.sinq.app.ui.common.SinqSwitch
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.DragHandle
import com.sinq.app.ui.settings.WhenSheet
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Box
import com.sinq.app.ui.common.SinqPrimaryButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.HabitsRepository
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import com.sinq.app.model.HabitSchedule
import com.sinq.app.ui.settings.scheduleSummary

/** No schedule means every day; the sheet opens showing exactly that. */
private val DAILY_SCHEDULE = HabitSchedule(kind = HabitSchedule.Kind.WEEKLY, days = (1..7).toSet())

private const val NEW = "new"

/** ልማዶች: dragged into order, switched on or off, and named and scheduled in one sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageHabitsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val undo = rememberUndo()
    val load = rememberFlowLoad { HabitsRepository.state(context) }
    if (contentLoadScreen(load, s.habitsHeader, onBack)) return
    val state = load.value ?: return
    val stored = HabitsRepository.orderedHabitIds(state, includeHidden = true)
    // Held here so a row follows the finger; written down when it is let go.
    var ids by remember(stored) { mutableStateOf(stored) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = ids.filterNot { it in state.hidden }
    val hidden = ids.filter { it in state.hidden }

    val list = rememberLazyListState()
    fun keep(next: List<String>) { ids = next; scope.launch { HabitsRepository.setOrder(context, next) } }
    val order = rememberReorder(list, move = { from, to -> ids = ids.movedTo(from as String, to as String) }) { keep(ids) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = { SinqTopBar(title = s.habitsHeader, onBack = onBack) },
        bottomBar = {
            PageActions { SinqPrimaryButton(onClick = { editing = NEW }, modifier = Modifier.weight(1f)) { Text(s.newHabit) } }
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner), state = list,
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.xs),
        ) {
            fun group(items: List<String>, movable: Boolean) = items(items.size, key = { items[it] }) { i ->
                val id = items[i]
                Box(
                    if (movable) Modifier.reorderable(
                        order, id,
                        onUp = if (i > 0) { { keep(ids.movedTo(id, items[i - 1])) } } else null,
                        onDown = if (i < items.lastIndex) { { keep(ids.movedTo(id, items[i + 1])) } } else null,
                    ) else Modifier,
                ) {
                    GroupedRow(first = i == 0, last = i == items.lastIndex) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (movable) DragHandle(order, id)
                            ListRow(
                                habitName(id, state, s),
                                Modifier.weight(1f).heightIn(min = 56.dp),
                                subtitle = state.schedules[id]?.let { scheduleSummary(it, s, context) } ?: s.daysSummaryDaily,
                                onClick = { editing = id },
                            ) {
                                SinqSwitch(id !in state.hidden, { on -> scope.launch { HabitsRepository.setHidden(context, id, !on) } }, habitName(id, state, s))
                            }
                        }
                    }
                }
            }
            item(key = "shown") {
                SectionHeader(s.shownInJourney, Modifier.padding(vertical = Spacing.sm), trailing = {
                    Text(s.dragToReorder, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                })
            }
            group(shown, movable = true)
            if (hidden.isNotEmpty()) item(key = "hidden") { SectionHeader(s.hiddenGroup, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm)) }
            group(hidden, movable = false)
        }
    }

    editing?.let { id ->
        val existing = id.takeIf { it != NEW }
        val named = existing?.let { habitName(it, state, s) }.orEmpty()
        WhenSheet(
            title = named.ifBlank { s.newHabit }, label = named, labelHint = s.habitNameLabel, labelRequired = true,
            schedule = existing?.let { state.schedules[it] } ?: DAILY_SCHEDULE, allowOnce = false,
            onDismiss = { editing = null },
            extra = existing?.takeIf { it.startsWith("custom_") }?.let {
                {
                    TextButton(
                        onClick = {
                            editing = null
                            undo.run(s.removedNotice(named), undo = { HabitsRepository.restoreCustomHabit(context, it, state) }) {
                                HabitsRepository.deleteCustomHabit(context, it)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
                }
            },
        ) { ring ->
            editing = null
            scope.launch {
                val target = existing ?: HabitsRepository.addCustomHabit(context, ring.label).id
                if (existing != null && ring.label != named) HabitsRepository.renameHabit(context, target, ring.label)
                // Every weekday chosen is the same as no schedule at all, and
                // storing nothing keeps an untouched habit untouched.
                HabitsRepository.setSchedule(
                    context, target, ring.schedule.takeUnless { it.kind == HabitSchedule.Kind.WEEKLY && it.days.size == 7 },
                )
            }
        }
    }
}
