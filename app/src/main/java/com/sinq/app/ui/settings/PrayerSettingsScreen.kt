@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sinq.app.ui.settings

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Remove
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqStepperButton
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Church
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.runtime.CompositionLocalProvider
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.PrayerLevel
import com.sinq.app.data.ThemeChoice
import com.sinq.app.data.HomeHorizonMode
import com.sinq.app.ui.common.AgpeyaBottomBar
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.Tab
import com.sinq.app.ui.common.ToggleRow
import com.sinq.app.ui.theme.LocalMotion
import com.sinq.app.ui.theme.Motion
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField



@Composable
fun PrayerSettingsScreen(onBack: () -> Unit, onOpenManageHours: () -> Unit, onOpenManageHabits: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = com.sinq.app.ui.strings.LocalStrings.current
    val level by SettingsRepository.prayerLevel(context).collectAsState(initial = PrayerLevel.FULL)
    val wazemaRollover by SettingsRepository.wazemaRollover(context).collectAsState(initial = true)
    val wazemaRolloverTime by SettingsRepository.wazemaRolloverTime(context).collectAsState(initial = SettingsRepository.DEFAULT_WAZEMA_ROLLOVER_MIN)
    val horizonMode by SettingsRepository.homeHorizonMode(context).collectAsState(initial = HomeHorizonMode.DEVOTIONAL_HEATMAP)
    val journeyViewMode by SettingsRepository.journeyViewMode(context).collectAsState(initial = com.sinq.app.data.JourneyViewMode.GRID)
    var levelSheetOpen by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { com.sinq.app.ui.common.SinqTopBar(s.prayerSettingsTitle, onBack) },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
        ) {
            item {
                // Sacred intro card
                SinqCard(
                    modifier = Modifier.padding(bottom = Spacing.lg),
                    accented = true,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("☩", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        Column {
                            Text(
                                s.prayerSettingsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                if (s.isAmharic) "የሰዓታት ጸሎት ሥርዓት፣ የጸሎት ደረጃና መንፈሳዊ ጉዞ"
                                else "Canonical prayer structure, depth level, and devotional habits",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Grouped navigation card
                SinqCard(
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
                ) {
                    NavRow(
                        title = s.prayerLevelTitle,
                        onClick = { levelSheetOpen = true },
                        subtitle = com.sinq.app.ui.settings.prayerLevelLabel(level, s),
                        leadingIcon = Icons.Outlined.Church,
                    )
                    SinqDivider()
                    NavRow(
                        title = s.manageHours,
                        onClick = onOpenManageHours,
                        subtitle = if (s.isAmharic) "የሰባቱ ሰዓታት ጸሎት ክፍሎችን ማስተካከያ" else "Canonical prayer hours configuration",
                        leadingIcon = Icons.Outlined.Schedule,
                    )
                    SinqDivider()
                    NavRow(
                        title = s.manageHabits,
                        onClick = onOpenManageHabits,
                        subtitle = if (s.isAmharic) "መንፈሳዊ ጉዞና የጸሎት ልማዶች" else "Spiritual journey and devotional habits",
                        leadingIcon = Icons.Outlined.VolunteerActivism,
                    )
                }

                Spacer(Modifier.height(Spacing.lg))
                SectionHeader(s.wazemaRolloverTitle)
                val wazemaHours = wazemaRolloverTime / 60
                val wazemaMins = wazemaRolloverTime % 60
                val wazemaTimeStr = String.format(java.util.Locale.US, "%02d:%02d", wazemaHours, wazemaMins)
                ReminderSplitCard(
                    title = s.wazemaRolloverTitle,
                    subtitle = s.wazemaRolloverSubtitle,
                    icon = Icons.Outlined.Schedule,
                    timeBadge = "$wazemaTimeStr (18:00)",
                    checked = wazemaRollover,
                    onClickConfig = {
                        scope.launch {
                            val nextTime = if (wazemaRolloverTime == 18 * 60) 0 else 18 * 60
                            SettingsRepository.setWazemaRolloverTime(context, nextTime)
                        }
                    },
                    onToggle = { scope.launch { SettingsRepository.setWazemaRollover(context, it) } },
                )

                Spacer(Modifier.height(Spacing.lg))
                SectionHeader(if (s.isAmharic) "የመነሻ ገጽ እይታ" else "Home Horizon Mode")
                SinqCard(
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
                ) {
                    NavRow(
                        title = if (s.isAmharic) "የመነሻ ገጽ እይታ ሁነታ" else "Home Horizon Display",
                        subtitle = when (horizonMode) {
                            HomeHorizonMode.DEVOTIONAL_HEATMAP -> s.homeHorizonModeHeatmap
                            HomeHorizonMode.LITURGICAL_SEASON_HORIZON -> s.homeHorizonModeSeason
                        },
                        onClick = {
                            scope.launch {
                                val nextMode = if (horizonMode == HomeHorizonMode.DEVOTIONAL_HEATMAP) {
                                    HomeHorizonMode.LITURGICAL_SEASON_HORIZON
                                } else {
                                    HomeHorizonMode.DEVOTIONAL_HEATMAP
                                }
                                SettingsRepository.setHomeHorizonMode(context, nextMode)
                            }
                        },
                    )
                }

                Spacer(Modifier.height(Spacing.lg))
                SectionHeader(s.journeyViewTitle)
                SinqCard(
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
                ) {
                    NavRow(
                        title = s.journeyViewTitle,
                        subtitle = when (journeyViewMode) {
                            com.sinq.app.data.JourneyViewMode.GRID -> s.journeyViewGrid
                            com.sinq.app.data.JourneyViewMode.LIST -> s.journeyViewList
                        },
                        onClick = {
                            scope.launch {
                                val nextMode = if (journeyViewMode == com.sinq.app.data.JourneyViewMode.GRID) {
                                    com.sinq.app.data.JourneyViewMode.LIST
                                } else {
                                    com.sinq.app.data.JourneyViewMode.GRID
                                }
                                SettingsRepository.setJourneyViewMode(context, nextMode)
                            }
                        },
                    )
                }
            }
        }
    }
    if (levelSheetOpen) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { levelSheetOpen = false }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.screen).padding(bottom = 28.dp)) {
                Text(s.prayerLevelTitle, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.height(Spacing.sm))
                Text(s.prayerLevelDescription, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Spacing.md))
                PrayerLevel.entries.forEach { choice ->
                    SettingsRadioRow(
                        label = com.sinq.app.ui.settings.prayerLevelLabel(choice, s),
                        selected = choice == level,
                        subtitle = com.sinq.app.ui.settings.prayerLevelDetail(choice, s),
                    ) {
                        scope.launch { SettingsRepository.setPrayerLevel(context, choice) }
                    }
                }
            }
        }
    }
}

/** All notification and alarm behavior in one place. */
