@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sinq.app.ui.settings

import com.sinq.app.data.JourneyViewMode
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.reading.ReadingColumn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.PrayerLevel
import com.sinq.app.data.HomeHorizonMode
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.ToggleRow
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch



/** ጸሎት: how much is prayed, and what of it Home and ጉዞ show. */
@Composable
fun PrayerSettingsScreen(onBack: () -> Unit, onOpenManageHours: () -> Unit, onOpenManageHabits: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val level by SettingsRepository.prayerLevel(context).collectAsState(initial = PrayerLevel.FULL)
    val wazema by SettingsRepository.wazemaRollover(context).collectAsState(initial = true)
    val horizon by SettingsRepository.homeHorizonMode(context).collectAsState(initial = HomeHorizonMode.DEVOTIONAL_HEATMAP)
    val journey by SettingsRepository.journeyViewMode(context).collectAsState(initial = JourneyViewMode.GRID)
    val row = Modifier.heightIn(min = 56.dp)
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(s.prayerSettingsTitle, onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item {
                SectionHeader(s.prayerLevelTitle, Modifier.padding(bottom = Spacing.sm))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PrayerLevel.entries.forEach { choice ->
                        SelectPill(prayerLevelLabel(choice, s), choice == level, { scope.launch { SettingsRepository.setPrayerLevel(context, choice) } })
                    }
                }
                Text(
                    prayerLevelDetail(level, s), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.xl),
                )
                RowGroup(
                    listOf(
                        { NavRow(s.manageHours, onOpenManageHours, row, leadingIcon = Icons.Outlined.Schedule) },
                        { NavRow(s.manageHabits, onOpenManageHabits, row, leadingIcon = Icons.Outlined.VolunteerActivism) },
                        {
                            ToggleRow(
                                s.wazemaRolloverTitle, wazema, { scope.launch { SettingsRepository.setWazemaRollover(context, it) } },
                                row, subtitle = s.wazemaRolloverSubtitle,
                            )
                        },
                    ),
                )
                SectionHeader(s.groupAppearance, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    listOf(
                        {
                            ValueRow(
                                s.homeGraphTitle, if (horizon == HomeHorizonMode.DEVOTIONAL_HEATMAP) s.homeHorizonModeHeatmap else s.homeHorizonModeSeason,
                                row, onClick = { choosing = "home" },
                            )
                        },
                        {
                            ValueRow(
                                s.journeyViewTitle, if (journey == JourneyViewMode.GRID) s.journeyViewGrid else s.journeyViewList,
                                row, onClick = { choosing = "journey" },
                            )
                        },
                    ),
                )
            }
        }
    }
    @Composable
    fun <T> Choice(title: String, options: List<Pair<T, String>>, current: T, onPick: suspend (T) -> Unit) =
        SinqSheet(title, onDismiss = { choosing = null }) {
            RowGroup(options.map { (value, label) -> { SettingsRadioRow(label, value == current) { choosing = null; scope.launch { onPick(value) } } } })
        }
    when (choosing) {
        "home" -> Choice(
            s.homeGraphTitle,
            listOf(HomeHorizonMode.DEVOTIONAL_HEATMAP to s.homeHorizonModeHeatmap, HomeHorizonMode.LITURGICAL_SEASON_HORIZON to s.homeHorizonModeSeason),
            horizon,
        ) { SettingsRepository.setHomeHorizonMode(context, it) }
        "journey" -> Choice(
            s.journeyViewTitle, listOf(JourneyViewMode.GRID to s.journeyViewGrid, JourneyViewMode.LIST to s.journeyViewList), journey,
        ) { SettingsRepository.setJourneyViewMode(context, it) }
    }
}
