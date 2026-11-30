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



/**
 * Shown when a notification-only reminder is switched on but the system will
 * not deliver it. Once POST_NOTIFICATIONS has been denied twice the runtime
 * prompt no longer appears, so the only way back is the system settings page.
 */
@Composable
private fun NotificationsOffBanner(onOpenSettings: () -> Unit) {
    val s = com.sinq.app.ui.strings.LocalStrings.current
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(
                s.notifDisabledTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                s.notifDisabledBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(Spacing.xs))
            TextButton(onClick = onOpenSettings) { Text(s.openSettings) }
        }
    }
}
/** Label + current value; tapping opens a dialog with a single text field. */

@Composable
private fun QuietHoursCard(s: com.sinq.app.ui.strings.Strings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val quiet by SettingsRepository.quietHours(context)
        .collectAsState(initial = com.sinq.app.data.QuietHours())
    var editingQuietHours by remember { mutableStateOf(false) }

    fun fmt(minute: Int) = "%02d:%02d".format(minute / 60, minute % 60)

    val today by com.sinq.app.ui.common.rememberCurrentDate()
    val schedule by remember(today) { com.sinq.app.data.DaySchedule.observe(context, today) }
        .collectAsState(initial = emptyList())
    val swallowed = schedule.count { it.today && it.silenced }

    ReminderSplitCard(
        title = s.quietHours,
        subtitle = if (quiet.enabled && swallowed > 0) s.quietHoursConflict(swallowed) else s.quietHoursDesc,
        icon = Icons.Outlined.Bedtime,
        timeBadge = "${fmt(quiet.startMinute)} – ${fmt(quiet.endMinute)}",
        checked = quiet.enabled,
        onClickConfig = { editingQuietHours = true },
        onToggle = { on ->
            scope.launch { SettingsRepository.setQuietHours(context, quiet.copy(enabled = on)) }
        },
    )

    if (editingQuietHours) {
        var activeTab by remember { mutableIntStateOf(0) }
        val startPickerState = androidx.compose.material3.rememberTimePickerState(
            initialHour = quiet.startMinute / 60,
            initialMinute = quiet.startMinute % 60,
            is24Hour = true,
        )
        val endPickerState = androidx.compose.material3.rememberTimePickerState(
            initialHour = quiet.endMinute / 60,
            initialMinute = quiet.endMinute % 60,
            is24Hour = true,
        )

        com.sinq.app.ui.common.SinqTimePickerDialog(
            title = s.quietHours,
            onDismiss = { editingQuietHours = false },
            onConfirm = {
                val startMinute = startPickerState.hour * 60 + startPickerState.minute
                val endMinute = endPickerState.hour * 60 + endPickerState.minute
                editingQuietHours = false
                scope.launch {
                    SettingsRepository.setQuietHours(
                        context,
                        quiet.copy(startMinute = startMinute, endMinute = endMinute),
                    )
                }
            },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    androidx.compose.material3.FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = {
                            Text("${s.startTimeLabel}: %02d:%02d".format(startPickerState.hour, startPickerState.minute))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material3.FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = {
                            Text("${s.endTimeLabel}: %02d:%02d".format(endPickerState.hour, endPickerState.minute))
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (activeTab == 0) {
                    androidx.compose.material3.TimePicker(
                        state = startPickerState,
                        colors = com.sinq.app.ui.common.sinqTimePickerColors(),
                    )
                } else {
                    androidx.compose.material3.TimePicker(
                        state = endPickerState,
                        colors = com.sinq.app.ui.common.sinqTimePickerColors(),
                    )
                }
            }
        }
    }
}

/**
 * Bottom sheet to configure reading reminder frequency and individual time slots.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ReadingScheduleSheet(
    initialTimes: List<Int>,
    onDismiss: () -> Unit,
    onSave: (List<Int>) -> Unit,
) {
    val s = com.sinq.app.ui.strings.LocalStrings.current
    var times by remember { mutableStateOf(initialTimes.ifEmpty { SettingsRepository.DEFAULT_READING_REMINDER_TIMES }) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }

    fun fmt(minute: Int) = "%02d:%02d".format(minute / 60, minute % 60)

    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = s.settingsReadingReminder,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = s.settingsReadingReminderDesc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )

            Spacer(Modifier.height(Spacing.lg))
            Text(
                text = s.readingFrequencyTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                listOf(
                    1 to listOf(6 * 60 + 30),
                    2 to listOf(6 * 60 + 30, 20 * 60),
                    3 to listOf(6 * 60 + 30, 14 * 60, 20 * 60),
                ).forEach { (count, presetTimes) ->
                    val isSelected = times.size == count && (count != 3 || times == presetTimes)
                    androidx.compose.material3.FilterChip(
                        selected = isSelected,
                        onClick = { times = presetTimes },
                        label = {
                            Text(
                                if (s.isAmharic) "${com.sinq.app.ui.reading.geezNumeral(count)} ጊዜ"
                                else "${count}x daily"
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(Spacing.lg))
            Text(
                text = if (s.isAmharic) "የማስታወሻ ሰዓታት" else "Reminder Times",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xs))

            times.forEachIndexed { index, minute ->
                androidx.compose.material3.Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { editingSlotIndex = index },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(Spacing.sm))
                            Text(
                                text = s.readingTimeSlot(index + 1),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.SuggestionChip(
                                onClick = { editingSlotIndex = index },
                                label = {
                                    Text(
                                        fmt(minute),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                            )
                            if (times.size > 1) {
                                Spacer(Modifier.width(Spacing.xs))
                                androidx.compose.material3.IconButton(
                                    onClick = {
                                        times = times.filterIndexed { i, _ -> i != index }
                                    },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = s.delete,
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (times.size < 5) {
                Spacer(Modifier.height(Spacing.xs))
                androidx.compose.material3.TextButton(
                    onClick = {
                        val nextDefault = when (times.size) {
                            1 -> 20 * 60
                            2 -> 14 * 60
                            else -> ((times.lastOrNull() ?: 720) + 180) % 1440
                        }
                        times = (times + nextDefault).distinct().sorted()
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.xs))
                    Text(s.addReminderTime)
                }
            }

            Spacer(Modifier.height(Spacing.lg))
            com.sinq.app.ui.common.SinqPrimaryButton(
                onClick = { onSave(times.distinct().sorted()) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (s.isAmharic) "አስቀምጥ" else "Save Schedule")
            }
        }
    }

    editingSlotIndex?.let { slotIdx ->
        val currentMin = times.getOrElse(slotIdx) { 720 }
        val timePickerState = androidx.compose.material3.rememberTimePickerState(
            initialHour = currentMin / 60,
            initialMinute = currentMin % 60,
            is24Hour = true,
        )
        com.sinq.app.ui.common.SinqTimePickerDialog(
            title = s.readingTimeSlot(slotIdx + 1),
            onDismiss = { editingSlotIndex = null },
            onConfirm = {
                val newMin = timePickerState.hour * 60 + timePickerState.minute
                times = times.mapIndexed { i, m -> if (i == slotIdx) newMin else m }.distinct().sorted()
                editingSlotIndex = null
            },
        ) {
            androidx.compose.material3.TimePicker(
                state = timePickerState,
                colors = com.sinq.app.ui.common.sinqTimePickerColors(),
            )
        }
    }
}

/**
 * Split reminder card featuring an interactive configuration side on the left
 * (showing icon, title, description, and time badge) and an independent toggle switch
 * on the right separated by a clean vertical divider.
 */
@Composable
fun ReminderSplitCard(
    title: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    timeBadge: String? = null,
    onClickConfig: (() -> Unit)? = null,
) {
    SinqCard(
        modifier = modifier.fillMaxWidth(),
        accented = checked,
        contentPadding = PaddingValues(0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (onClickConfig != null) {
                            Modifier.clickable(onClick = onClickConfig)
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (checked) MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (checked) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(Spacing.md))
                }
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (timeBadge != null && checked) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                                contentColor = MaterialTheme.colorScheme.secondary,
                            ) {
                                Text(
                                    text = timeBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    if (subtitle != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp,
                        )
                    }
                }
                if (onClickConfig != null) {
                    Spacer(Modifier.width(Spacing.xs))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(IconSize.small),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .padding(vertical = Spacing.sm)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = Spacing.md),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Switch(
                    checked = checked,
                    onCheckedChange = onToggle,
                )
            }
        }
    }
}

/** Reading-specific preferences, separated from the Settings landing page. */

@Composable
fun RemindersSettingsScreen(
    onBack: () -> Unit,
    onOpenModes: () -> Unit,
    onOpenHours: () -> Unit,
    onOpenSpecialHabit: (com.sinq.app.reminders.SpecialHabit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = com.sinq.app.ui.strings.LocalStrings.current
    val streak by SettingsRepository.streakReminder(context).collectAsState(initial = true)
    val streakTime by SettingsRepository.streakReminderTime(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_STREAK_REMINDER_MIN)
    val gitsawe by SettingsRepository.gitsaweReminder(context).collectAsState(initial = true)
    val gitsaweTime by SettingsRepository.gitsaweReminderTime(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_GITSAWE_REMINDER_MIN)
    val breath by SettingsRepository.breathReminder(context).collectAsState(initial = true)
    val reading by SettingsRepository.readingReminder(context).collectAsState(initial = true)
    val dailyQuote by SettingsRepository.dailyQuoteLockscreen(context).collectAsState(initial = true)
    val dailyQuoteTime by SettingsRepository.dailyQuoteTime(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_DAILY_QUOTE_MIN)
    val readingTimes by SettingsRepository.readingReminderTimes(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_READING_REMINDER_TIMES)

    var pickingStreakTime by remember { mutableStateOf(false) }
    var pickingGitsaweTime by remember { mutableStateOf(false) }
    var pickingDailyQuoteTime by remember { mutableStateOf(false) }
    var pickingReadingSchedule by remember { mutableStateOf(false) }
    var showLockscreenPrompt by remember { mutableStateOf(false) }
    val almsEntries by SettingsRepository.almsReminders(context).collectAsState(initial = emptyList())
    val repentanceEntries by SettingsRepository.repentanceReminders(context).collectAsState(initial = emptyList())
    val titheEntries by SettingsRepository.titheReminders(context).collectAsState(initial = emptyList())
    val vowEntries by com.sinq.app.data.OfferingRepository.vows(context).collectAsState(initial = emptyList())
    val penanceEntries by com.sinq.app.data.PenanceRepository.penances(context).collectAsState(initial = emptyList())
    val alert by SettingsRepository.alarmAlert(context).collectAsState(initial = com.sinq.app.data.AlarmAlert.SOUND_VIBRATE)
    val sound by SettingsRepository.alarmSound(context).collectAsState(initial = com.sinq.app.data.AlarmSound.ALARM)
    val snoozeMinutes by SettingsRepository.snoozeMinutes(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_SNOOZE_MINUTES)
    var soundSheetOpen by remember { mutableStateOf(false) }
    var permissionPulse by remember { mutableIntStateOf(0) }
    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionPulse++
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    val modes by com.sinq.app.data.ModesRepository.state(context)
        .collectAsState(initial = com.sinq.app.model.ModesState("", emptyList()))
    val armedHours = modes.activeMode?.entries?.count { it.enabled } ?: 0
    val remindersOn = armedHours > 0 || streak || gitsawe || breath || reading ||
        almsEntries.any { it.enabled } || repentanceEntries.any { it.enabled } ||
        titheEntries.any { it.enabled } || vowEntries.any { it.remindsStill } ||
        penanceEntries.any { it.remindsStill }
    @Suppress("UNUSED_VARIABLE") val refreshPermissions = permissionPulse
    val batteryRestricted = remindersOn &&
        !(context.getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: true)
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { com.sinq.app.ui.common.SinqTopBar(s.remindersSettingsTitle, onBack) },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
        ) {
            item {
                if (!NotificationManagerCompat.from(context).areNotificationsEnabled() && remindersOn) {
                    NotificationsOffBanner {
                        com.sinq.app.ui.common.openNotificationSettings(context)
                    }
                    Spacer(Modifier.height(Spacing.md))
                }
                if (armedHours == 0) {
                    SettingsWarningPanel(
                        title = s.noHourWillRingTitle,
                        body = s.noHourWillRingBody,
                        action = s.noHourWillRingAction,
                        onClick = onOpenModes,
                    )
                    Spacer(Modifier.height(Spacing.md))
                }
                if (batteryRestricted) {
                    SettingsWarningPanel(
                        title = s.backgroundRestrictedTitle,
                        body = s.backgroundRestrictedBody,
                        action = s.allowBackground,
                    ) {
                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                    Spacer(Modifier.height(Spacing.md))
                }
                // How a reminder sounds governs every reminder on the page, so
                // it is settled before the list of which ones ring. It used to
                // sit last, under the day, the four switches and the two ledger
                // doors — past the fold on any phone.
                // The hours come first, and they lead to ሰዓታት — where the time
                // an hour rings now sits beside the hour itself. This row used
                // to open the modes list, from under a heading about sound,
                // while the hours those modes point at lived in another branch
                // of Settings entirely.
                SectionHeader(s.settingsGroupPrayer)
                SinqCard(contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                    NavRow(
                        s.manageHours,
                        onOpenHours,
                        subtitle = when (armedHours) {
                            -1 -> s.manageHoursSubtitle
                            0 -> s.remindersOff
                            else -> s.remindersOn(armedHours)
                        },
                        leadingIcon = Icons.Outlined.Schedule,
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
                SectionHeader(s.remindersGroupSound)
                val alertLabel = when (alert) {
                    com.sinq.app.data.AlarmAlert.SOUND_VIBRATE -> s.alertSoundVibrate
                    com.sinq.app.data.AlarmAlert.SOUND_ONLY -> s.alertSoundOnly
                    com.sinq.app.data.AlarmAlert.VIBRATE_ONLY -> s.alertVibrateOnly
                    com.sinq.app.data.AlarmAlert.SILENT -> s.alertSilent
                }
                val soundLabel = when (sound) {
                    com.sinq.app.data.AlarmSound.ALARM -> s.soundAlarm
                    com.sinq.app.data.AlarmSound.RINGTONE -> s.soundRingtone
                    com.sinq.app.data.AlarmSound.NOTIFICATION -> s.soundNotification
                }
                SinqCard(contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                    NavRow(
                        title = s.alarmSection,
                        subtitle = listOfNotNull(
                            alertLabel,
                            soundLabel.takeIf {
                                alert == com.sinq.app.data.AlarmAlert.SOUND_VIBRATE ||
                                    alert == com.sinq.app.data.AlarmAlert.SOUND_ONLY
                            },
                            s.snoozeMinutesLabel(snoozeMinutes),
                        ).joinToString(" · "),
                        onClick = { soundSheetOpen = true },
                        leadingIcon = Icons.AutoMirrored.Outlined.VolumeUp,
                    )
                    SinqDivider()
                    NotificationTimeoutRow(s)
                }
                Spacer(Modifier.height(Spacing.sm))
                QuietHoursCard(s)
                Spacer(Modifier.height(Spacing.lg))
                DayTimeline()
                Spacer(Modifier.height(Spacing.lg))
                SectionHeader(s.remindersGroupDaily)

                // 1. Nightly reminder (Streak)
                ReminderSplitCard(
                    title = s.settingsNightReminder,
                    subtitle = s.settingsNightReminderDesc,
                    icon = Icons.Outlined.Schedule,
                    timeBadge = "%02d:%02d".format(streakTime / 60, streakTime % 60),
                    checked = streak,
                    onClickConfig = { pickingStreakTime = true },
                    onToggle = { on ->
                        if (on) requestNotifications()
                        scope.launch {
                            SettingsRepository.setStreakReminder(context, on)
                            com.sinq.app.reminders.StreakReminderScheduler.sync(context, on)
                        }
                    },
                )
                Spacer(Modifier.height(Spacing.sm))

                // 2. Gitsawe daily reminder
                ReminderSplitCard(
                    title = s.settingsGitsaweReminder,
                    subtitle = s.settingsGitsaweReminderDesc,
                    icon = Icons.Outlined.AutoStories,
                    timeBadge = "%02d:%02d".format(gitsaweTime / 60, gitsaweTime % 60),
                    checked = gitsawe,
                    onClickConfig = { pickingGitsaweTime = true },
                    onToggle = { on ->
                        if (on) requestNotifications()
                        scope.launch {
                            SettingsRepository.setGitsaweReminder(context, on)
                            com.sinq.app.reminders.GitsaweReminderScheduler.sync(context, on)
                        }
                    },
                )
                Spacer(Modifier.height(Spacing.sm))

                // 3. Desert Fathers lockscreen quote
                ReminderSplitCard(
                    title = if (s.isAmharic) "የአበው ምክር በመቆለፊያ ገጽ" else "Desert Fathers Lockscreen Quote",
                    subtitle = s.dailyQuoteLockscreenDesc,
                    icon = Icons.Outlined.FormatQuote,
                    timeBadge = "%02d:%02d".format(dailyQuoteTime / 60, dailyQuoteTime % 60),
                    checked = dailyQuote,
                    onClickConfig = { pickingDailyQuoteTime = true },
                    onToggle = { on ->
                        if (on) {
                            requestNotifications()
                            if (!com.sinq.app.reminders.DailyQuoteReceiver.isLockscreenVisible(context)) {
                                showLockscreenPrompt = true
                            }
                        }
                        scope.launch {
                            SettingsRepository.setDailyQuoteLockscreen(context, on)
                            com.sinq.app.reminders.DailyQuoteScheduler.sync(context, on)
                        }
                    },
                )
                if (dailyQuote) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.sm),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                com.sinq.app.reminders.DailyQuoteReceiver.postNow(context)
                                android.widget.Toast.makeText(
                                    context,
                                    if (s.isAmharic) "የአበው ምክር ማሳሰቢያ ተልኳል (በመቆለፊያ ገጽ ላይ ይመልከቱ)"
                                    else "Quote notification sent (check lock screen)",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            },
                        ) {
                            Icon(
                                Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(Modifier.width(Spacing.xs))
                            Text(
                                if (s.isAmharic) "የሙከራ ማሳሰቢያ ላክ" else "Send test notification",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.sm))

                // 4. Daily Scripture Reading reminder
                fun fmtTime(min: Int) = "%02d:%02d".format(min / 60, min % 60)
                ReminderSplitCard(
                    title = s.settingsReadingReminder,
                    subtitle = s.settingsReadingReminderDesc,
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    timeBadge = if (readingTimes.size == 1) {
                        fmtTime(readingTimes[0])
                    } else {
                        "${readingTimes.size}x · " + readingTimes.joinToString(", ") { fmtTime(it) }
                    },
                    checked = reading,
                    onClickConfig = { pickingReadingSchedule = true },
                    onToggle = { on ->
                        if (on) requestNotifications()
                        scope.launch {
                            SettingsRepository.setReadingReminder(context, on)
                            com.sinq.app.reminders.ReadingReminderScheduler.sync(context, on)
                        }
                    },
                )
                Spacer(Modifier.height(Spacing.sm))

                // 5. Breath prayer (Prayer of the heart)
                ReminderSplitCard(
                    title = s.settingsBreathReminder,
                    subtitle = s.settingsBreathReminderDesc,
                    icon = Icons.Outlined.VolunteerActivism,
                    checked = breath,
                    onToggle = { on ->
                        if (on) requestNotifications()
                        scope.launch {
                            SettingsRepository.setBreathReminder(context, on)
                            com.sinq.app.reminders.BreathPrayerScheduler.sync(context, on)
                        }
                    },
                )

                Spacer(Modifier.height(Spacing.lg))
                SectionHeader(s.remindersGroupGiving)
                SinqCard(contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                    NavRow(
                        s.settingsAlmsReminder,
                        { onOpenSpecialHabit(com.sinq.app.reminders.SpecialHabit.ALMS) },
                        subtitle = s.settingsAlmsReminderDesc,
                        leadingIcon = Icons.Outlined.VolunteerActivism,
                    )
                    SinqDivider()
                    NavRow(
                        s.settingsRepentReminder,
                        { onOpenSpecialHabit(com.sinq.app.reminders.SpecialHabit.REPENTANCE) },
                        subtitle = s.settingsRepentReminderDesc,
                        leadingIcon = Icons.Outlined.FavoriteBorder,
                    )
                }
                Spacer(Modifier.height(Spacing.xxl))
            }
        }
    }
    if (showLockscreenPrompt) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLockscreenPrompt = false },
            title = { androidx.compose.material3.Text(s.dailyQuoteLockscreen) },
            text = { androidx.compose.material3.Text(s.dailyQuoteLockscreenPrompt) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showLockscreenPrompt = false
                    com.sinq.app.reminders.DailyQuoteReceiver.openChannelSettings(context)
                }) {
                    androidx.compose.material3.Text(s.dailyQuoteSettingsAction)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showLockscreenPrompt = false }) {
                    androidx.compose.material3.Text(s.cancel)
                }
            },
        )
    }
    if (soundSheetOpen) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { soundSheetOpen = false }) {
            ReminderSoundSheetContent(
                alert = alert,
                sound = sound,
                snoozeMinutes = snoozeMinutes,
                onAlert = { scope.launch { SettingsRepository.setAlarmAlert(context, it) } },
                onSound = { scope.launch { SettingsRepository.setAlarmSound(context, it) } },
                onSnooze = { scope.launch { SettingsRepository.setSnoozeMinutes(context, it) } },
            )
        }
    }
    if (pickingStreakTime) {
        val timeState = androidx.compose.material3.rememberTimePickerState(
            initialHour = streakTime / 60,
            initialMinute = streakTime % 60,
            is24Hour = true,
        )
        com.sinq.app.ui.common.SinqTimePickerDialog(
            title = s.settingsNightReminder,
            onDismiss = { pickingStreakTime = false },
            onConfirm = {
                pickingStreakTime = false
                scope.launch {
                    SettingsRepository.setStreakReminderTime(
                        context,
                        timeState.hour * 60 + timeState.minute,
                    )
                    com.sinq.app.reminders.StreakReminderScheduler.sync(context, true)
                }
            },
        ) {
            androidx.compose.material3.TimePicker(
                state = timeState,
                colors = com.sinq.app.ui.common.sinqTimePickerColors(),
            )
        }
    }
    if (pickingGitsaweTime) {
        val timeState = androidx.compose.material3.rememberTimePickerState(
            initialHour = gitsaweTime / 60,
            initialMinute = gitsaweTime % 60,
            is24Hour = true,
        )
        com.sinq.app.ui.common.SinqTimePickerDialog(
            title = s.settingsGitsaweReminder,
            onDismiss = { pickingGitsaweTime = false },
            onConfirm = {
                pickingGitsaweTime = false
                scope.launch {
                    SettingsRepository.setGitsaweReminderTime(
                        context,
                        timeState.hour * 60 + timeState.minute,
                    )
                    com.sinq.app.reminders.GitsaweReminderScheduler.sync(context, true)
                }
            },
        ) {
            androidx.compose.material3.TimePicker(
                state = timeState,
                colors = com.sinq.app.ui.common.sinqTimePickerColors(),
            )
        }
    }
    if (pickingDailyQuoteTime) {
        val timeState = androidx.compose.material3.rememberTimePickerState(
            initialHour = dailyQuoteTime / 60,
            initialMinute = dailyQuoteTime % 60,
            is24Hour = true,
        )
        com.sinq.app.ui.common.SinqTimePickerDialog(
            title = s.dailyQuoteTitle,
            onDismiss = { pickingDailyQuoteTime = false },
            onConfirm = {
                pickingDailyQuoteTime = false
                scope.launch {
                    SettingsRepository.setDailyQuoteTime(
                        context,
                        timeState.hour * 60 + timeState.minute,
                    )
                    com.sinq.app.reminders.DailyQuoteScheduler.schedule(context)
                }
            },
        ) {
            androidx.compose.material3.TimePicker(
                state = timeState,
                colors = com.sinq.app.ui.common.sinqTimePickerColors(),
            )
        }
    }
    if (pickingReadingSchedule) {
        ReadingScheduleSheet(
            initialTimes = readingTimes,
            onDismiss = { pickingReadingSchedule = false },
            onSave = { updatedTimes ->
                pickingReadingSchedule = false
                scope.launch {
                    SettingsRepository.setReadingReminderTimes(context, updatedTimes)
                    com.sinq.app.reminders.ReadingReminderScheduler.sync(context, true)
                }
            },
        )
    }
}

/** Controls how long notifications linger before being automatically dismissed. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun NotificationTimeoutRow(s: com.sinq.app.ui.strings.Strings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val timeoutMinutes by SettingsRepository.notificationTimeoutMinutes(context)
        .collectAsState(initial = SettingsRepository.DEFAULT_NOTIFICATION_TIMEOUT_MINUTES)
    var sheetOpen by remember { mutableStateOf(false) }

    NavRow(
        title = s.notificationTimeoutTitle,
        subtitle = s.notificationTimeoutOption(timeoutMinutes),
        onClick = { sheetOpen = true },
        leadingIcon = Icons.Outlined.Schedule,
    )

    if (sheetOpen) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { sheetOpen = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    s.notificationTimeoutTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    s.notificationTimeoutSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.height(Spacing.md))
                SettingsRepository.NOTIFICATION_TIMEOUT_CHOICES.forEach { choice ->
                    SettingsRadioRow(
                        label = s.notificationTimeoutOption(choice),
                        selected = choice == timeoutMinutes,
                    ) {
                        scope.launch {
                            SettingsRepository.setNotificationTimeoutMinutes(context, choice)
                        }
                        sheetOpen = false
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsWarningPanel(title: String, body: String, action: String, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.height(Spacing.xs))
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(onClick = onClick) { Text(action) }
        }
    }
}

@Composable
private fun ReminderSoundSheetContent(
    alert: com.sinq.app.data.AlarmAlert,
    sound: com.sinq.app.data.AlarmSound,
    snoozeMinutes: Int,
    onAlert: (com.sinq.app.data.AlarmAlert) -> Unit,
    onSound: (com.sinq.app.data.AlarmSound) -> Unit,
    onSnooze: (Int) -> Unit,
) {
    val s = com.sinq.app.ui.strings.LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<android.media.Ringtone?>(null) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, sound, alert) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) { preview?.stop(); preview = null }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { preview?.stop(); preview = null; lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.screen).padding(bottom = 28.dp)) {
        Text(s.alarmSection, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(Spacing.md))
        listOf(
            com.sinq.app.data.AlarmAlert.SOUND_VIBRATE to s.alertSoundVibrate,
            com.sinq.app.data.AlarmAlert.SOUND_ONLY to s.alertSoundOnly,
            com.sinq.app.data.AlarmAlert.VIBRATE_ONLY to s.alertVibrateOnly,
            com.sinq.app.data.AlarmAlert.SILENT to s.alertSilent,
        ).forEach { (choice, label) -> SettingsRadioRow(label, choice == alert) { onAlert(choice) } }
        if (alert == com.sinq.app.data.AlarmAlert.SOUND_VIBRATE || alert == com.sinq.app.data.AlarmAlert.SOUND_ONLY) {
            Spacer(Modifier.height(Spacing.lg))
            Text(s.soundLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            listOf(
                com.sinq.app.data.AlarmSound.ALARM to s.soundAlarm,
                com.sinq.app.data.AlarmSound.RINGTONE to s.soundRingtone,
                com.sinq.app.data.AlarmSound.NOTIFICATION to s.soundNotification,
            ).forEach { (choice, label) -> SettingsRadioRow(label, choice == sound) { onSound(choice) } }
            TextButton(onClick = {
                if (preview != null) { preview?.stop(); preview = null }
                else {
                    val type = when (sound) {
                        com.sinq.app.data.AlarmSound.ALARM -> android.media.RingtoneManager.TYPE_ALARM
                        com.sinq.app.data.AlarmSound.RINGTONE -> android.media.RingtoneManager.TYPE_RINGTONE
                        com.sinq.app.data.AlarmSound.NOTIFICATION -> android.media.RingtoneManager.TYPE_NOTIFICATION
                    }
                    val ring = runCatching { android.media.RingtoneManager.getRingtone(context,
                        android.media.RingtoneManager.getDefaultUri(type)) }.getOrNull()
                    preview = ring
                    runCatching { ring?.play() }
                    scope.launch { kotlinx.coroutines.delay(5000); ring?.stop(); if (preview === ring) preview = null }
                }
            }) { Text(if (preview != null) s.stopSoundPreview else s.soundPreview) }

        }
        // How long አሳድር puts the hour off. It belongs beside the alarm's other
        // settings rather than on the reminders page, because it is only ever
        // reached from a ringing alarm.
        Spacer(Modifier.height(Spacing.lg))
        Text(s.snoozeLengthTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
        SettingsRepository.SNOOZE_CHOICES.forEach { minutes ->
            SettingsRadioRow(s.snoozeMinutesLabel(minutes), minutes == snoozeMinutes) { onSnooze(minutes) }
        }
    }
}


@Composable
private fun DayTimeline() {
    val context = LocalContext.current
    val s = com.sinq.app.ui.strings.LocalStrings.current
    val today by com.sinq.app.ui.common.rememberCurrentDate()
    val entries by remember(today) { com.sinq.app.data.DaySchedule.observe(context, today) }
        .collectAsState(initial = emptyList())
    if (entries.isEmpty()) return

    val silenced = entries.count { it.today && it.silenced }
    // Folded shut by default. Read end to end it is the tallest thing on the
    // page — one row per reminder, the whole day — and it answers a question
    // ("what is set for today?") that is asked far less often than the switches
    // below it are reached for. The count stays on the header, so shut it still
    // says how many times the phone will speak today.
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable { open = !open }
                .padding(vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SectionHeader(s.remindersDayTitle)
                Text(
                    s.remindersDaySubtitle(entries.count { it.today }),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(IconSize.medium),
            )
        }
        if (!open) return
        Spacer(Modifier.height(Spacing.sm))
        entries.forEach { entry ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    entry.minute?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "—",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(46.dp),
                )
                Text(
                    text = entry.label.ifBlank { s.reminderKindLabel(entry.kind) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (entry.today && !entry.silenced) MaterialTheme.colorScheme.onBackground
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                // Why a row will not reach you today, said where it is read.
                val note = when {
                    entry.silenced -> s.reminderSilenced
                    !entry.today -> s.reminderNotToday
                    else -> null
                }
                note?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.silenced) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (silenced > 0) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                s.remindersQuietWarning(silenced),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
