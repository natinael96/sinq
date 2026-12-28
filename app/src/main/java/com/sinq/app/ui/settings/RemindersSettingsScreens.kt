@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sinq.app.ui.settings

import com.sinq.app.reminders.StreakReminderScheduler
import com.sinq.app.reminders.SpecialHabit
import com.sinq.app.reminders.ReadingReminderScheduler
import com.sinq.app.reminders.GitsaweReminderScheduler
import com.sinq.app.reminders.FastEveScheduler
import com.sinq.app.reminders.DailyQuoteScheduler
import com.sinq.app.reminders.DailyQuoteReceiver
import com.sinq.app.reminders.BreathPrayerScheduler
import com.sinq.app.data.QuietHours
import com.sinq.app.data.ModesRepository
import com.sinq.app.data.DaySchedule
import com.sinq.app.data.AlarmSound
import com.sinq.app.data.AlarmAlert
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.SinqSwitch
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.reading.ReadingColumn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import com.sinq.app.ui.common.SinqPrimaryButton
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.SettingsRepository
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver



/** ማንቂያዎች: whether the phone will ring, then one line for each thing that rings. */
@Composable
fun RemindersSettingsScreen(
    onBack: () -> Unit,
    onOpenModes: () -> Unit,
    onOpenHours: () -> Unit,
    onOpenSpecialHabit: (SpecialHabit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val setup = rememberReminderSetup()
    val streak by SettingsRepository.streakReminder(context).collectAsState(initial = true)
    val streakTime by SettingsRepository.streakReminderTime(context).collectAsState(initial = SettingsRepository.DEFAULT_STREAK_REMINDER_MIN)
    val gitsawe by SettingsRepository.gitsaweReminder(context).collectAsState(initial = true)
    val gitsaweTime by SettingsRepository.gitsaweReminderTime(context).collectAsState(initial = SettingsRepository.DEFAULT_GITSAWE_REMINDER_MIN)
    val breath by SettingsRepository.breathReminder(context).collectAsState(initial = true)
    val fastEve by SettingsRepository.fastEveReminder(context).collectAsState(initial = false)
    val reading by SettingsRepository.readingReminder(context).collectAsState(initial = true)
    val readingTimes by SettingsRepository.readingReminderTimes(context).collectAsState(initial = SettingsRepository.DEFAULT_READING_REMINDER_TIMES)
    val dailyQuote by SettingsRepository.dailyQuoteLockscreen(context).collectAsState(initial = true)
    val dailyQuoteTime by SettingsRepository.dailyQuoteTime(context).collectAsState(initial = SettingsRepository.DEFAULT_DAILY_QUOTE_MIN)
    val alms by SettingsRepository.almsReminders(context).collectAsState(initial = emptyList())
    val repentance by SettingsRepository.repentanceReminders(context).collectAsState(initial = emptyList())
    val quiet by SettingsRepository.quietHours(context).collectAsState(initial = QuietHours())
    val alert by SettingsRepository.alarmAlert(context).collectAsState(initial = AlarmAlert.SOUND_VIBRATE)
    val sound by SettingsRepository.alarmSound(context).collectAsState(initial = AlarmSound.ALARM)
    val snooze by SettingsRepository.snoozeMinutes(context).collectAsState(initial = SettingsRepository.DEFAULT_SNOOZE_MINUTES)
    val timeout by SettingsRepository.notificationTimeoutMinutes(context).collectAsState(initial = SettingsRepository.DEFAULT_NOTIFICATION_TIMEOUT_MINUTES)
    val modes by ModesRepository.state(context).collectAsState(initial = null)
    val armed = modes?.activeMode?.entries?.count { it.enabled } ?: 0
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }

    @Composable
    fun Reminder(title: String, on: Boolean, minutes: List<Int>, detail: String? = null, onOpen: (() -> Unit)? = null, onSwitch: suspend (Boolean) -> Unit) {
        val silent = on && quiet.enabled && minutes.any(quiet::covers)
        ListRow(
            title, Modifier.heightIn(min = 56.dp),
            subtitle = listOfNotNull(
                detail ?: minutes.joinToString(" · ") { clockTime(it, s.isAmharic) }, s.duringQuiet.takeIf { silent },
            ).joinToString("\n"),
            onClick = onOpen,
        ) {
            SinqSwitch(on, { value -> if (value) setup(); scope.launch { onSwitch(value) } }, title)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(s.remindersSettingsTitle, onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item(key = "status") {
                if (modes != null) StatusRow(armed, onOpenHours) { sheet = "day" }
                RowGroup(
                    listOf {
                        NavRow(
                            s.manageHours, onOpenHours, Modifier.heightIn(min = 56.dp),
                            subtitle = if (armed == 0) s.remindersOff else s.remindersOn(armed), leadingIcon = Icons.Outlined.Schedule,
                        )
                    },
                    Modifier.padding(top = Spacing.md),
                )
            }
            item(key = "daily") {
                SectionHeader(s.remindersGroupDaily, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    listOf(
                        {
                            Reminder(s.settingsNightReminder, streak, listOf(streakTime), onOpen = { sheet = "night" }) {
                                SettingsRepository.setStreakReminder(context, it)
                                StreakReminderScheduler.sync(context, it)
                            }
                        },
                        {
                            Reminder(s.settingsGitsaweReminder, gitsawe, listOf(gitsaweTime), onOpen = { sheet = "gitsawe" }) {
                                SettingsRepository.setGitsaweReminder(context, it)
                                GitsaweReminderScheduler.sync(context, it)
                            }
                        },
                        {
                            Reminder(s.quoteLockscreenTitle, dailyQuote, listOf(dailyQuoteTime), onOpen = { sheet = "quote" }) {
                                if (it && !DailyQuoteReceiver.isLockscreenVisible(context)) sheet = "lockscreen"
                                SettingsRepository.setDailyQuoteLockscreen(context, it)
                                DailyQuoteScheduler.sync(context, it)
                            }
                        },
                        {
                            Reminder(s.settingsReadingReminder, reading, readingTimes, onOpen = { sheet = "reading" }) {
                                SettingsRepository.setReadingReminder(context, it)
                                ReadingReminderScheduler.sync(context, it)
                            }
                        },
                        {
                            Reminder(s.settingsBreathReminder, breath, emptyList(), detail = s.settingsBreathReminderDesc) {
                                SettingsRepository.setBreathReminder(context, it)
                                BreathPrayerScheduler.sync(context, it)
                            }
                        },
                        {
                            Reminder(s.fastEveTitle, fastEve, emptyList(), detail = s.fastEveBody) {
                                SettingsRepository.setFastEveReminder(context, it)
                                FastEveScheduler.sync(context, it)
                            }
                        },
                    ),
                )
                SectionHeader(s.remindersGroupGiving, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    listOf(
                        SpecialHabit.ALMS to (s.settingsAlmsReminder to alms), SpecialHabit.REPENTANCE to (s.settingsRepentReminder to repentance),
                    ).map { (habit, row) ->
                        {
                            val on = row.second.count { it.enabled }
                            NavRow(row.first, { onOpenSpecialHabit(habit) }, Modifier.heightIn(min = 56.dp), subtitle = if (on == 0) s.remindersOff else s.remindersOn(on))
                        }
                    },
                )
                SectionHeader(s.groupOther, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    listOf(
                        {
                            NavRow(
                                s.alarmSection, { sheet = "sound" }, Modifier.heightIn(min = 56.dp),
                                subtitle = when (alert) {
                                    AlarmAlert.SOUND_VIBRATE -> s.alertSoundVibrate
                                    AlarmAlert.SOUND_ONLY -> s.alertSoundOnly
                                    AlarmAlert.VIBRATE_ONLY -> s.alertVibrateOnly
                                    AlarmAlert.SILENT -> s.alertSilent
                                },
                                leadingIcon = Icons.AutoMirrored.Outlined.VolumeUp,
                            )
                        },
                        {
                            ListRow(
                                s.quietHours, Modifier.heightIn(min = 56.dp), leadingIcon = Icons.Outlined.Bedtime,
                                subtitle = "${clockTime(quiet.startMinute, s.isAmharic)} – ${clockTime(quiet.endMinute, s.isAmharic)}",
                                onClick = { sheet = "quiet" },
                            ) {
                                SinqSwitch(quiet.enabled, { scope.launch { SettingsRepository.setQuietHours(context, quiet.copy(enabled = it)) } }, s.quietHours)
                            }
                        },
                        { NavRow(s.modesTitle, onOpenModes, Modifier.heightIn(min = 56.dp), subtitle = modes?.activeMode?.name, leadingIcon = Icons.Outlined.Checklist) },
                    ),
                )
            }
        }
    }

    val close = { sheet = null }
    @Composable
    fun At(title: String, minute: Int, extra: (@Composable () -> Unit)? = null, save: suspend (Int) -> Unit) =
        WhenSheet(title, minute = minute, onDismiss = close, extra = extra) { ring -> close(); scope.launch { save(ring.minute) } }
    when (sheet) {
        "day" -> SinqSheet(s.remindersDayTitle, onDismiss = close) { DayTimeline() }
        // Choosing a time for a reminder that is off is a wish to have it on.
        "night" -> At(s.settingsNightReminder, streakTime) {
            SettingsRepository.setStreakReminderTime(context, it)
            SettingsRepository.setStreakReminder(context, true)
            StreakReminderScheduler.sync(context, true)
        }
        "gitsawe" -> At(s.settingsGitsaweReminder, gitsaweTime) {
            SettingsRepository.setGitsaweReminderTime(context, it)
            SettingsRepository.setGitsaweReminder(context, true)
            GitsaweReminderScheduler.sync(context, true)
        }
        "quote" -> At(s.quoteLockscreenTitle, dailyQuoteTime, extra = {
            TextButton(onClick = {
                DailyQuoteReceiver.postNow(context)
                android.widget.Toast.makeText(context, s.quoteTestSent, android.widget.Toast.LENGTH_SHORT).show()
            }) { Text(s.sendTest) }
        }) {
            SettingsRepository.setDailyQuoteTime(context, it)
            SettingsRepository.setDailyQuoteLockscreen(context, true)
            DailyQuoteScheduler.sync(context, true)
        }
        "reading" -> ReadingTimesSheet(readingTimes, close) { times ->
            close()
            scope.launch {
                SettingsRepository.setReadingReminderTimes(context, times)
                SettingsRepository.setReadingReminder(context, true)
                ReadingReminderScheduler.sync(context, true)
            }
        }
        "quiet" -> QuietHoursSheet(quiet, close) { close(); scope.launch { SettingsRepository.setQuietHours(context, it) } }
        "lockscreen" -> SinqSheet(s.dailyQuoteLockscreen, onDismiss = close) {
            Text(s.dailyQuoteLockscreenPrompt, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SinqPrimaryButton(
                onClick = { close(); DailyQuoteReceiver.openChannelSettings(context) }, modifier = Modifier.fillMaxWidth().padding(top = Spacing.lg),
            ) { Text(s.dailyQuoteSettingsAction) }
        }
        "sound" -> ReminderSoundSheet(
            alert, sound, snooze,
            onAlert = { scope.launch { SettingsRepository.setAlarmAlert(context, it) } },
            onSound = { scope.launch { SettingsRepository.setAlarmSound(context, it) } },
            onSnooze = { scope.launch { SettingsRepository.setSnoozeMinutes(context, it) } },
            timeout = timeout,
            onTimeout = { scope.launch { SettingsRepository.setNotificationTimeoutMinutes(context, it) } },
            onDismiss = close,
        )
    }
}

/** One line: that all is well and what rings next, or the one thing in the way of it. */
@Composable
private fun StatusRow(armed: Int, onOpenHours: () -> Unit, onOpenDay: () -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val now = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    val today by com.sinq.app.ui.common.rememberCurrentDate()
    val entries by remember(today) { DaySchedule.observe(context, today) }.collectAsState(initial = emptyList())
    val tomorrow by remember(today) { DaySchedule.observe(context, today.plusDays(1)) }.collectAsState(initial = emptyList())
    fun List<DaySchedule.Entry>.first(after: Int) = filter { it.today && !it.silenced && (it.minute ?: -1) > after }.minByOrNull { it.minute!! }
    val soon = entries.first(now)
    val next = soon ?: tomorrow.first(-1)
    val canRing = rememberCanRing()
    val onTime = rememberCanRing(exact = true)
    // Read again after a visit to the phone's settings, as the two above are.
    val restricted = remember(canRing, onTime, armed) {
        context.getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == false
    }
    @Composable
    fun Row(title: String, body: String?, bad: Boolean, onClick: () -> Unit) = RowGroup(
        listOf {
            NavRow(
                title, onClick, Modifier.heightIn(min = 56.dp), subtitle = body,
                leadingIcon = if (bad) Icons.Outlined.NotificationsOff else Icons.Outlined.CheckCircle,
            )
        },
    )
    when {
        !canRing -> Row(s.cannotRing, s.cannotRingBody, true) { com.sinq.app.ui.common.openNotificationSettings(context) }
        armed == 0 -> Row(s.noHourWillRingTitle, s.noHourWillRingAction, true, onOpenHours)
        !onTime -> Row(s.exactAlarmWarningTitle, s.allowAction, true) { openExactAlarmSettings(context) }
        restricted -> Row(s.backgroundRestrictedTitle, s.allowBackground, true) {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        else -> Row(
            s.allWillRing,
            next?.let {
                val name = it.label.ifBlank { s.reminderKindLabel(it.kind) }
                s.ringsNext("$name · ${if (soon == null) "${s.tomorrowLabel} " else ""}${clockTime(it.minute!!, s.isAmharic)}")
            },
            false, onOpenDay,
        )
    }
}

/** Quiet hours: from when, until when. */
@Composable
private fun QuietHoursSheet(quiet: QuietHours, onDismiss: () -> Unit, onSave: (QuietHours) -> Unit) {
    val s = LocalStrings.current
    var from by rememberSaveable { mutableIntStateOf(quiet.startMinute) }
    var until by rememberSaveable { mutableIntStateOf(quiet.endMinute) }
    var end by rememberSaveable { mutableStateOf(false) }
    SinqSheet(s.quietHours, onDismiss = onDismiss) {
        Text(s.quietHoursDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SwitchBar(
            listOf(false to "${s.quietFrom} ${clockTime(from, s.isAmharic)}", true to "${s.quietTo} ${clockTime(until, s.isAmharic)}"),
            end, { end = it }, Modifier.padding(vertical = Spacing.md),
        )
        TimeDial(if (end) until else from, s) { if (end) until = it else from = it }
        SinqPrimaryButton(
            onClick = { onSave(quiet.copy(enabled = true, startMinute = from, endMinute = until)) }, enabled = from != until,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.lg),
        ) { Text(s.save) }
    }
}

/** The day's reading reminders: up to five times, each chosen from the row and set beneath it. */
@Composable
private fun ReadingTimesSheet(initial: List<Int>, onDismiss: () -> Unit, onSave: (List<Int>) -> Unit) {
    val s = LocalStrings.current
    var times by remember { mutableStateOf(initial) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    SinqSheet(s.settingsReadingReminder, onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            times.forEachIndexed { i, minute -> SelectPill(clockTime(minute, s.isAmharic), i == at, { at = i }) }
            if (times.size < 5) SelectPill("+", false, { times = times + (times.last() + 180) % 1440; at = times.lastIndex }, Modifier.semantics { contentDescription = s.addReminderTime })
        }
        TimeDial(times[at], s) { minute -> times = times.mapIndexed { i, it -> if (i == at) minute else it } }
        if (times.size > 1) TextButton(
            onClick = { times = times.filterIndexed { i, _ -> i != at }; at = 0 }, modifier = Modifier.fillMaxWidth(),
        ) { Text(s.remove, color = MaterialTheme.colorScheme.error) }
        SinqPrimaryButton(onClick = { onSave(times.distinct().sorted()) }, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)) { Text(s.save) }
    }
}

@Composable
private fun ReminderSoundSheet(
    alert: com.sinq.app.data.AlarmAlert,
    sound: com.sinq.app.data.AlarmSound,
    snoozeMinutes: Int,
    onAlert: (com.sinq.app.data.AlarmAlert) -> Unit,
    onSound: (com.sinq.app.data.AlarmSound) -> Unit,
    onSnooze: (Int) -> Unit,
    timeout: Int,
    onTimeout: (Int) -> Unit,
    onDismiss: () -> Unit,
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
    SinqSheet(s.alarmSection, onDismiss = onDismiss) {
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
        Pills(SettingsRepository.SNOOZE_CHOICES, snoozeMinutes, s::snoozeMinutesLabel, onSnooze)
        // How long an unanswered reminder waits before it clears itself.
        Spacer(Modifier.height(Spacing.lg))
        Text(s.notificationTimeoutTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
        Pills(SettingsRepository.NOTIFICATION_TIMEOUT_CHOICES, timeout, s::notificationTimeoutOption, onTimeout)
    }
}

@Composable
private fun <T> Pills(options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) = Row(
    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = Spacing.sm),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
) { options.forEach { SelectPill(label(it), it == selected, { onPick(it) }) } }

/** The whole day, in clock order, with why a line will not reach you said on it. */
@Composable
private fun DayTimeline() {
    val context = LocalContext.current
    val s = LocalStrings.current
    val today by com.sinq.app.ui.common.rememberCurrentDate()
    val entries by remember(today) { DaySchedule.observe(context, today) }.collectAsState(initial = emptyList())
    if (entries.isNotEmpty()) RowGroup(
        entries.map { entry ->
            {
                ListRow(
                    entry.label.ifBlank { s.reminderKindLabel(entry.kind) },
                    subtitle = when {
                        entry.silenced -> s.reminderSilenced
                        !entry.today -> s.reminderNotToday
                        else -> null
                    },
                ) {
                    Text(
                        entry.minute?.let { clockTime(it, s.isAmharic) } ?: "—",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}
