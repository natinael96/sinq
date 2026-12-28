package com.sinq.app.ui.modes

import com.sinq.app.ui.settings.CannotRingRow
import com.sinq.app.reminders.BreathPrayerScheduler
import com.sinq.app.data.HoursRepository
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.reading.ReadingColumn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.sinq.app.ui.common.SinqTopBar
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ModesRepository
import com.sinq.app.model.PrayerMode
import com.sinq.app.reminders.ReminderScheduler
import com.sinq.app.ui.theme.Spacing

/** የደወል ዝርዝሮች: the circle puts a list in use, the row opens it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModesScreen(onBack: () -> Unit, onEditMode: (String) -> Unit, onOpenBatteryHelp: () -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val load = com.sinq.app.ui.common.rememberFlowLoad { ModesRepository.state(context) }
    val action = com.sinq.app.ui.common.rememberUserAction()
    if (com.sinq.app.ui.common.contentLoadScreen(load, s.modesTitle, onBack)) return
    val state = load.value ?: return
    val names by produceState(emptyMap<String, String>()) { value = HoursRepository.visibleHours(context).associate { it.id to it.name } }
    var adding by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = s.modesTitle, onBack = onBack) },
        bottomBar = { PageActions { SinqPrimaryButton(onClick = { adding = true }, modifier = Modifier.weight(1f)) { Text(s.newMode) } } },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item {
                CannotRingRow(state.activeMode?.entries?.any { it.enabled } == true, Modifier.padding(bottom = Spacing.lg))
                RowGroup(
                    state.modes.map { mode ->
                        {
                            val active = mode.id == state.activeModeId
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    active,
                                    onClick = {
                                        action.run {
                                            ModesRepository.setActiveMode(context, mode.id)
                                            ReminderScheduler.rescheduleAll(context, names)
                                            BreathPrayerScheduler.schedule(context)
                                        }
                                    },
                                    modifier = Modifier.semantics { contentDescription = mode.name },
                                )
                                NavRow(
                                    mode.name, { onEditMode(mode.id) }, Modifier.weight(1f).heightIn(min = 56.dp),
                                    // Which hours it rings, since that is what tells one list from another.
                                    subtitle = mode.entries.filter { it.enabled }.sortedBy { it.hour * 60 + it.minute }
                                        .mapNotNull { names[it.hourId] }.distinct().joinToString(if (s.isAmharic) "፣ " else ", ").ifBlank { s.remindersOff },
                                )
                            }
                        }
                    },
                )
                RowGroup(listOf { NavRow(s.remindersNotFiringTitle, onOpenBatteryHelp, Modifier.heightIn(min = 56.dp)) }, Modifier.padding(top = Spacing.xl))
            }
        }
    }
    if (adding) SinqSheet(s.newMode, onDismiss = { adding = false }) {
        fun add(source: PrayerMode?) {
            adding = false
            action.run { onEditMode(ModesRepository.addMode(context, name = s.newModeName, copyFrom = source).id) }
        }
        RowGroup(
            state.modes.map { mode -> @Composable { NavRow(s.copyOf(mode.name), { add(mode) }, Modifier.heightIn(min = 56.dp)) } } +
                @Composable { NavRow(s.startEmptyShort, { add(null) }, Modifier.heightIn(min = 56.dp)) },
        )
    }
}
