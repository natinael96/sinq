package com.sinq.app.ui.home

import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.GridOn
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sinq.app.ui.reading.geezNumeral
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VolunteerActivism
import com.sinq.app.ui.common.ReminderSetupSheet
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ContentRepository
import com.sinq.app.data.DayReadings
import com.sinq.app.data.GitsaweRepository
import com.sinq.app.data.HabitsRepository
import com.sinq.app.data.HomeHorizonMode
import com.sinq.app.data.HoursRepository
import com.sinq.app.data.PrayerJourney
import com.sinq.app.model.HabitsState
import com.sinq.app.model.Hour
import com.sinq.app.model.HoursConfig
import com.sinq.app.model.toBookmark
import com.sinq.app.ui.common.Candle
import com.sinq.app.ui.common.HeroCard
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqDivider
import com.sinq.app.ui.common.Tab
import com.sinq.app.ui.common.PrayerDisplay
import com.sinq.app.ui.common.liturgicalSeasonLabel
import com.sinq.app.ui.habits.CompactHeatmap
import com.sinq.app.ui.habits.journeyLine
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private const val PRAYER_AGGREGATE_ID = "prayer"

/** A glanceable dashboard; constrained accessibility layouts retain a scroll safety net. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenReading: () -> Unit = {},
    onManageHours: () -> Unit,
    onOpenHour: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenFasting: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenPrayerList: () -> Unit,
    onOpenPsalter: () -> Unit,
    onOpenZewotr: () -> Unit,
    onOpenMahlets: () -> Unit = {},
    onOpenScriptures: () -> Unit = {},
    onOpenGitsawe: (Long?) -> Unit = {},
    onOpenBatteryHelp: () -> Unit,
    onSelectTab: (Tab) -> Unit,
    onOpenDesertFathersHub: () -> Unit = {},
    onReflectQuote: ((com.sinq.app.model.DailyQuote) -> Unit)? = null,
    openDailyQuote: Boolean = false,
    onDailyQuoteConsumed: (() -> Unit)? = null,
    onOpenTour: () -> Unit = {},
    homeViewModel: HomeViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
) {
    val context = LocalContext.current
    val uiState by homeViewModel.uiState.collectAsState()
    val config = uiState.config
    val builtIn = uiState.dynamic.hours
    val hours = remember(builtIn, config) { HoursRepository.merge(builtIn, config, includeHidden = false) }

    // Keeps the date, daily content, and current prayer aligned to minute boundaries.
    val now by produceState(initialValue = LocalDateTime.now().withSecond(0).withNano(0)) {
        while (true) {
            val current = LocalDateTime.now()
            value = current.withSecond(0).withNano(0)
            val msToNextMinute = ((60 - current.second) * 1000L - current.nano / 1_000_000L).coerceIn(1_000L, 60_000L)
            delay(msToNextMinute)
        }
    }
    val today = now.toLocalDate()
    val wazemaRolloverEnabled = uiState.prefs.wazemaRolloverEnabled
    val wazemaRolloverTime = uiState.prefs.wazemaRolloverTime
    val homeHorizonMode = uiState.prefs.homeHorizonMode

    val isWazema = remember(now, wazemaRolloverEnabled, wazemaRolloverTime) {
        com.sinq.app.data.BahreHasab.isWazema(now, wazemaRolloverEnabled, wazemaRolloverTime)
    }
    val liturgicalDate = remember(now, wazemaRolloverEnabled, wazemaRolloverTime) {
        com.sinq.app.data.BahreHasab.liturgicalDate(now, wazemaRolloverEnabled, wazemaRolloverTime)
    }

    val currentHourId = remember(hours, now.hour, now.minute) {
        com.sinq.app.data.PrayerSchedule.currentHourId(hours, now.toLocalTime())
    }
    val suggestedId = remember(now.hour, isWazema) {
        if (isWazema) "vespers" else ContentRepository.suggestedHourId(now.hour)
    }
    val suggested = hours.find { it.id == suggestedId } ?: hours.find { it.id == currentHourId }

    val habitState = uiState.habitState
    val doneToday = habitState.records[today.toString()] ?: emptySet()
    val prayedAnyHour = doneToday.any { it.startsWith("hour_") }
    // Prayer, then only the habits today asks for: the count under ዛሬ is kept
    // of *due*, so a weekly habit does not read as missed six days a week.
    val habitIds = remember(habitState, today) {
        listOf(PRAYER_AGGREGATE_ID) + HabitsRepository.dueHabitIds(habitState, today)
    }
    val doneWithAggregate = if (prayedAnyHour) doneToday + PRAYER_AGGREGATE_ID else doneToday
    val strings = LocalStrings.current
    val effectiveDate = if (isWazema) liturgicalDate else today
    val seasonLabel = remember(effectiveDate, strings) { liturgicalSeasonLabel(effectiveDate, strings) }

    LaunchedEffect(today, effectiveDate) {
        homeViewModel.ensureDailyContent(today, effectiveDate)
    }
    val readingsState = uiState.dynamic.readingsState
    var showHours by remember { mutableStateOf(false) }
    var showReminderSetup by remember { mutableStateOf(false) }

    val dailyQuote = uiState.dynamic.dailyQuote
    var showDailyQuoteSheet by remember { mutableStateOf(false) }

    val bookmarks = uiState.bookmarks
    val isDailyQuoteBookmarked = remember(bookmarks, dailyQuote?.quoteId) {
        val id = dailyQuote?.quoteId
        id != null && bookmarks.any { it.hourId == "daily_quote" && it.sectionId == id }
    }

    LaunchedEffect(openDailyQuote) {
        if (openDailyQuote) {
            showDailyQuoteSheet = true
            onDailyQuoteConsumed?.invoke()
        }
    }

    // Android owns both settings, so refresh them whenever the app resumes
    // after a permission dialog or a visit to system settings.
    var permissionPulse by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionPulse++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    @Suppress("UNUSED_VARIABLE") val refreshSystemState = permissionPulse
    val notificationsReady = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED)
    val batteryReady = context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    val offerReminderSetup = uiState.prefs.offerReminderSetup
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permissionPulse++ }

    val installedVersionCode = homeViewModel.installedVersionCode
    val lastTourVersion = uiState.prefs.lastTourVersion
    val onboarded by com.sinq.app.data.SettingsRepository.onboarded(context)
        .collectAsState(initial = true)
    var showWhatsNewDialog by rememberSaveable { mutableStateOf(false) }

    // Notices wait for the opening page to finish, and come one per opening.
    val openingDone = com.sinq.app.ui.common.LocalOpeningDone.current
    var noticeShown by rememberSaveable { mutableStateOf(false) }
    val whatsNewDue = installedVersionCode > 0 && onboarded &&
        (lastTourVersion == null || lastTourVersion < installedVersionCode)

    LaunchedEffect(whatsNewDue, openingDone) {
        if (openingDone && whatsNewDue && !noticeShown) {
            noticeShown = true
            showWhatsNewDialog = true
        }
    }

    LaunchedEffect(offerReminderSetup, notificationsReady, batteryReady) {
        if (offerReminderSetup && notificationsReady && batteryReady) {
            com.sinq.app.data.SettingsRepository.dismissHomeReminderSetup(context)
            showReminderSetup = false
        }
    }

    val offerAlarmSoundNotice = uiState.prefs.offerAlarmSoundNotice
    val alarmAlert = uiState.prefs.alarmAlert
    var showAlarmSoundNotice by remember { mutableStateOf(false) }
    LaunchedEffect(offerAlarmSoundNotice, notificationsReady, openingDone) {
        if (!offerAlarmSoundNotice || !notificationsReady) return@LaunchedEffect
        if (!openingDone || whatsNewDue || noticeShown) return@LaunchedEffect
        noticeShown = true
        showAlarmSoundNotice = true
    }

    val scope = rememberCoroutineScope()
    val update = uiState.update
    val playUpdate = uiState.playUpdate

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The bar belongs to the host that holds all four tabs, and it carries
        // its own navigation-bar padding; this page only insets for the status bar.
        contentWindowInsets = WindowInsets.statusBars,
    ) { innerPadding ->
      Column(Modifier.fillMaxSize().padding(innerPadding)) {
        if (offerReminderSetup && (!notificationsReady || !batteryReady)) {
            ReminderSetupLine(
                onOpen = { showReminderSetup = true },
                onDismiss = {
                    scope.launch {
                        com.sinq.app.data.SettingsRepository.dismissHomeReminderSetup(context)
                    }
                },
            )
        }
        // Above the day, outside the screen margin: a notice about the app
        // itself has no business indenting the date beneath it.
        update?.let { found ->
            com.sinq.app.ui.common.UpdateLine(
                text = strings.updateAvailable(found.version),
                action = strings.updateDownload,
                onOpen = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                found.url.toUri(),
                            ),
                        )
                    }
                },
                onDismiss = {
                    scope.launch {
                        com.sinq.app.data.UpdateRepository.dismiss(context, found.version)
                    }
                },
            )
        }
        // Play has the new build on the device already; all that is left is the
        // restart, which only the app can ask for.
        playUpdate?.let {
            val activity = context as? android.app.Activity
            com.sinq.app.ui.common.UpdateLine(
                text = strings.updateReady,
                action = strings.updateRestart,
                onOpen = { activity?.let(com.sinq.app.data.PlayUpdateRepository::install) },
                onDismiss = { com.sinq.app.data.PlayUpdateRepository.dismiss() },
            )
        }
        val bottomBarPadding = com.sinq.app.ui.common.LocalBottomBarPadding.current
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val fontScale = LocalDensity.current.fontScale
            val stackReadingCards = maxWidth < 360.dp || fontScale > 1.15f
            HomeDashboard(
                modifier = Modifier
                    // A tablet should gain calm margins, not comically wide cards.
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen, vertical = Spacing.md)
                    .padding(bottom = bottomBarPadding),
                stackReadingCards = stackReadingCards,
                onManageHours = onManageHours,
                hoursLoading = uiState.dynamic.hoursLoading,
                hoursFailed = uiState.dynamic.hoursFailed,
                retryHours = { homeViewModel.loadHours() },
                today = today,
                seasonLabel = seasonLabel,
                suggested = suggested,
                hours = hours,
                readingsState = readingsState,
                isWazema = isWazema,
                horizonMode = homeHorizonMode,
                onToggleHorizonMode = {
                    scope.launch {
                        val nextMode = if (homeHorizonMode == HomeHorizonMode.DEVOTIONAL_HEATMAP) {
                            HomeHorizonMode.LITURGICAL_SEASON_HORIZON
                        } else {
                            HomeHorizonMode.DEVOTIONAL_HEATMAP
                        }
                        com.sinq.app.data.SettingsRepository.setHomeHorizonMode(context, nextMode)
                    }
                },
                habitIds = habitIds,
                doneToday = doneWithAggregate,
                habitState = habitState,
                onOpenHour = onOpenHour,
                onOpenSearch = onOpenSearch,
                onOpenFasting = onOpenFasting,
                onOpenBookmarks = onOpenBookmarks,
                onOpenPrayerList = onOpenPrayerList,
                onOpenAllHours = { showHours = true },
                onOpenGitsawe = { onOpenGitsawe(if (isWazema) effectiveDate.toEpochDay() else null) },
                onOpenJourney = { onSelectTab(Tab.JOURNEY) },
                onOpenPsalter = onOpenPsalter,
                onOpenZewotr = onOpenZewotr,
                onOpenMahlets = onOpenMahlets,
                onOpenScriptures = onOpenScriptures,
                dailyQuote = dailyQuote,
                isDailyQuoteBookmarked = isDailyQuoteBookmarked,
                onToggleDailyQuoteBookmark = {
                    dailyQuote?.let { q ->
                        scope.launch {
                            com.sinq.app.data.UserDataRepository.toggleBookmark(
                                context,
                                q.toBookmark(strings.dailyQuoteChannelName),
                            )
                        }
                    }
                },
                onOpenDailyQuote = { showDailyQuoteSheet = true },
                onOpenDesertFathersHub = onOpenDesertFathersHub,
            )
        }
      }
    }

    if (showDailyQuoteSheet && dailyQuote != null) {
        DailyQuoteSheet(
            quote = dailyQuote!!,
            isBookmarked = isDailyQuoteBookmarked,
            onToggleBookmark = {
                scope.launch {
                    dailyQuote?.let { q ->
                        com.sinq.app.data.UserDataRepository.toggleBookmark(
                            context,
                            q.toBookmark(strings.dailyQuoteChannelName),
                        )
                    }
                }
            },
            onDismiss = { showDailyQuoteSheet = false },
            onReflectInJournal = { q ->
                showDailyQuoteSheet = false
                onReflectQuote?.invoke(q)
            },
        )
    }

    if (showHours) {
        ModalBottomSheet(onDismissRequest = { showHours = false }) {
            AllHoursSheet(hours, currentHourId) {
                showHours = false
                onOpenHour(it)
            }
        }
    }
    if (showAlarmSoundNotice) {
        val dismissNotice: () -> Unit = {
            showAlarmSoundNotice = false
            scope.launch { com.sinq.app.data.SettingsRepository.dismissAlarmSoundNotice(context) }
        }
        var selectedAlert by remember { mutableStateOf(alarmAlert) }
        val options = listOf(
            Triple(
                Icons.Outlined.NotificationsActive,
                strings.alertChoiceAlarmTitle to strings.alertChoiceAlarmBody,
                com.sinq.app.data.AlarmAlert.SOUND_VIBRATE,
            ),
            Triple(
                Icons.Outlined.Vibration,
                strings.alertChoiceVibrateTitle to strings.alertChoiceVibrateBody,
                com.sinq.app.data.AlarmAlert.VIBRATE_ONLY,
            ),
            Triple(
                Icons.Outlined.Notifications,
                strings.alertChoiceNotificationTitle to strings.alertChoiceNotificationBody,
                com.sinq.app.data.AlarmAlert.SILENT,
            ),
        )
        androidx.compose.material3.AlertDialog(
            onDismissRequest = dismissNotice,
            title = { Text(strings.alertChoiceTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        strings.alertChoiceBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.xs))
                    options.forEach { (icon, texts, alert) ->
                        val isSel = selectedAlert == alert
                        Surface(
                            onClick = { selectedAlert = alert },
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSel) MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = if (isSel) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = if (isSel) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(IconSize.small),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(texts.first, style = MaterialTheme.typography.titleSmall)
                                    Text(texts.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                RadioButton(selected = isSel, onClick = null)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAlarmSoundNotice = false
                        scope.launch {
                            com.sinq.app.data.SettingsRepository.setAlarmAlert(context, selectedAlert)
                            com.sinq.app.data.SettingsRepository.dismissAlarmSoundNotice(context)
                        }
                    },
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = dismissNotice) {
                    Text(strings.notNow)
                }
            },
        )
    }
    if (showWhatsNewDialog) {
        com.sinq.app.ui.intro.WhatsNewUpdateDialog(
            versionName = com.sinq.app.BuildConfig.VERSION_NAME,
            onDismiss = {
                showWhatsNewDialog = false
                scope.launch {
                    com.sinq.app.data.SettingsRepository.setLastTourVersion(context, installedVersionCode)
                }
            },
            onOpenTour = {
                showWhatsNewDialog = false
                scope.launch {
                    com.sinq.app.data.SettingsRepository.setLastTourVersion(context, installedVersionCode)
                }
                onOpenTour()
            },
        )
    }
    if (showReminderSetup) {
        ReminderSetupSheet(
            notificationsReady = notificationsReady,
            batteryReady = batteryReady,
            onEnableNotifications = {
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    com.sinq.app.ui.common.openNotificationSettings(context)
                }
            },
            onReviewBattery = {
                showReminderSetup = false
                onOpenBatteryHelp()
            },
            onNotNow = {
                showReminderSetup = false
                scope.launch {
                    com.sinq.app.data.SettingsRepository.dismissHomeReminderSetup(context)
                }
            },
            onDismiss = { showReminderSetup = false },
        )
    }
}

/** A single notice line above the dashboard; details stay in the sheet. */
@Composable
private fun ReminderSetupLine(onOpen: () -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .heightIn(min = 48.dp)
                .clickable(onClick = onOpen)
                .padding(start = Spacing.screen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Icon(
                Icons.Outlined.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(IconSize.small),
            )
            Text(
                s.reminderSetupTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
            ) {
                Text(
                    s.enableAction,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = s.dismiss,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(IconSize.small),
                )
            }
        }
        SinqDivider()
    }
}

@Composable
private fun HomeDashboard(
    onManageHours: () -> Unit,
    hoursLoading: Boolean,
    hoursFailed: Boolean,
    retryHours: () -> Unit,
    modifier: Modifier,
    stackReadingCards: Boolean,
    today: LocalDate,
    seasonLabel: String?,
    suggested: Hour?,
    hours: List<Hour>,
    readingsState: HomeReadingsState,
    isWazema: Boolean = false,
    horizonMode: HomeHorizonMode = HomeHorizonMode.DEVOTIONAL_HEATMAP,
    onToggleHorizonMode: () -> Unit = {},
    habitIds: List<String>,
    doneToday: Set<String>,
    habitState: HabitsState,
    onOpenHour: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenFasting: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenPrayerList: () -> Unit,
    onOpenAllHours: () -> Unit,
    onOpenGitsawe: () -> Unit,
    onOpenJourney: () -> Unit,
    onOpenPsalter: () -> Unit,
    onOpenZewotr: () -> Unit,
    onOpenMahlets: () -> Unit,
    onOpenScriptures: () -> Unit,
    dailyQuote: com.sinq.app.model.DailyQuote? = null,
    isDailyQuoteBookmarked: Boolean = false,
    onToggleDailyQuoteBookmark: () -> Unit = {},
    onOpenDailyQuote: () -> Unit = {},
    onOpenDesertFathersHub: () -> Unit = {},
) {
    val cardScale = LocalDensity.current.fontScale.coerceAtLeast(1f)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        DayHeader(
            today, seasonLabel, onOpenSearch, onOpenFasting, onOpenBookmarks, onOpenPrayerList,
            horizonMode, onToggleHorizonMode,
        )
        if (suggested != null) {
            NowCard(
                hour = suggested,
                prayed = HabitsRepository.hourHabitId(suggested.id) in doneToday,
                onClick = { onOpenHour(suggested.id) },
            )
            HoursLine(
                next = com.sinq.app.data.PrayerSchedule.nextInCycle(hours, suggested.id),
                onOpenAll = onOpenAllHours,
            )
        } else {
            when {
                hoursLoading -> com.sinq.app.ui.common.LoadingPanel()
                hoursFailed -> com.sinq.app.ui.common.StatePanel(
                    title = LocalStrings.current.contentUnavailable,
                    actionLabel = LocalStrings.current.retryAction, onAction = retryHours,
                )
                else -> EmptyHoursCard(onManageHours)
            }
        }
        GitsaweCard(
            state = readingsState,
            isWazema = isWazema,
            onClick = onOpenGitsawe,
        )
        TodayAndQuoteSection(
            records = habitState.records,
            today = today,
            onClick = onOpenJourney,
            scale = cardScale,
            horizonMode = horizonMode,
            dailyQuote = dailyQuote,
            isDailyQuoteBookmarked = isDailyQuoteBookmarked,
            onToggleDailyQuoteBookmark = onToggleDailyQuoteBookmark,
            onOpenDailyQuote = onOpenDailyQuote,
            onOpenDesertFathersHub = onOpenDesertFathersHub,
        )
        ShortcutsRow(
            stacked = stackReadingCards,
            today = today,
            onOpenPsalter = onOpenPsalter,
            onOpenZewotr = onOpenZewotr,
            onOpenMahlets = onOpenMahlets,
            onOpenScriptures = onOpenScriptures,
        )
    }
}

/**
 * Adaptive 2×2 shortcut grid (Psalter, Wudase Maryam, Mahlet, Scripture),
 * stacked vertically when the page is narrow or at large font scales.
 */
@Composable
private fun ShortcutsRow(
    stacked: Boolean,
    today: LocalDate,
    onOpenPsalter: () -> Unit,
    onOpenZewotr: () -> Unit,
    onOpenMahlets: () -> Unit,
    onOpenScriptures: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (stacked) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            DailyPsalmCard(today, onOpenPsalter, Modifier.fillMaxWidth())
            ZewotrCard(onOpenZewotr, Modifier.fillMaxWidth())
            MahletShortcutCard(onOpenMahlets, Modifier.fillMaxWidth())
            ScripturesShortcutCard(onOpenScriptures, Modifier.fillMaxWidth())
        }
    } else {
        // IntrinsicSize.Min so each pair matches the taller of the two rather
        // than a guessed height — they read as one balanced row either way.
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                DailyPsalmCard(today, onOpenPsalter, Modifier.weight(1f).fillMaxHeight())
                ZewotrCard(onOpenZewotr, Modifier.weight(1f).fillMaxHeight())
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                MahletShortcutCard(onOpenMahlets, Modifier.weight(1f).fillMaxHeight())
                ScripturesShortcutCard(onOpenScriptures, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun DayHeader(
    today: LocalDate,
    seasonLabel: String?,
    onOpenSearch: () -> Unit,
    onOpenFasting: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenPrayerList: () -> Unit,
    horizonMode: HomeHorizonMode,
    onToggleHorizonMode: () -> Unit,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val profileName by com.sinq.app.data.SettingsRepository.profileName(context).collectAsState(initial = "")
    val christianName by com.sinq.app.data.SettingsRepository.christianName(context).collectAsState(initial = "")
    val callName = christianName.ifBlank { profileName }
    var menuOpen by remember { mutableStateOf(false) }

    // Two lines where there were four. The wordmark went: an app that is open
    // does not need to say its own name, and it was pushing the day — the one
    // thing this header exists to say — into third place.
    Row(
        Modifier.fillMaxWidth().heightIn(min = com.sinq.app.ui.common.TabHeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                com.sinq.app.ui.common.formatEthiopian(today, s),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // The greeting leads in gold and survives the ellipsis; the season
            // and the Gregorian date follow it, quietly, on the same line.
            val greeting = callName.takeIf { it.isNotBlank() }?.let { s.greeting(it) }
            val tail = listOfNotNull(
                com.sinq.app.ui.common.formatGregorianShort(today, s).takeIf { it.isNotBlank() },
                seasonLabel,
            ).joinToString("  ·  ")
            Text(
                buildAnnotatedString {
                    if (greeting != null) {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.secondary)) {
                            append(greeting)
                        }
                        if (tail.isNotEmpty()) append("  ·  ")
                    }
                    append(tail)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onOpenSearch) {
            Icon(Icons.Outlined.Search, contentDescription = s.tabSearch, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = s.more, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                HomeMenuItem(Icons.Outlined.CalendarMonth, s.fastingTitle) { menuOpen = false; onOpenFasting() }
                HomeMenuItem(Icons.Outlined.Bookmarks, s.bookmarksTitle) { menuOpen = false; onOpenBookmarks() }
                HomeMenuItem(Icons.Outlined.VolunteerActivism, s.prayerListTitle) { menuOpen = false; onOpenPrayerList() }
                // Which graph stands beside ዛሬ. It used to change when the graph
                // was tapped, on a row whose every other point opens ጉዞ.
                val season = horizonMode == HomeHorizonMode.LITURGICAL_SEASON_HORIZON
                HomeMenuItem(
                    if (season) Icons.Outlined.GridOn else Icons.Outlined.DonutLarge,
                    if (season) s.homeHorizonModeHeatmap else s.homeHorizonModeSeason,
                ) { menuOpen = false; onToggleHorizonMode() }
            }
        }
    }
}

@Composable
private fun HomeMenuItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
    )
}

/**
 * The hour due now — its name, its time, and whether it has been prayed.
 *
 * What follows it, and the way to all of them, is [HoursLine] beneath: the hero
 * says one thing, and the strip under the hairline carries the sequence.
 *
 * The chip on the right is the only prayer state on the page above the fold:
 * አሁን while the hour is due, a lit candle once it has been prayed — which the
 * reader no longer has to tell the app, since reaching the foot of the hour
 * records it.
 */
@Composable
private fun NowCard(
    hour: Hour,
    prayed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val sinq = sinqColors
    // The room the ንባብ card left goes here rather than to the gap below it.
    // This is the one card on ቤት that says what to do now, and it was the same
    // height as the two shortcuts under it.
    HeroCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = Spacing.xl, vertical = Spacing.xl),
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.suggestedByTime,
                        style = MaterialTheme.typography.labelMedium, color = sinq.onHeroMuted)
                    Spacer(Modifier.height(Spacing.xs))
                    val hourDisplayName = PrayerDisplay.hourName(
                        hour.id,
                        rawName = hour.name,
                        transliteration = hour.transliteration,
                        mode = s.languageMode,
                        compact = false,
                    )
                    Text(
                        buildAnnotatedString {
                            append(hourDisplayName)
                            if (hour.timeHint.isNotBlank()) {
                                withStyle(SpanStyle(color = sinq.onHeroMuted)) { append("  ·  ${hour.timeHint}") }
                            }
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = sinq.onHero,
                        // ጸሎተ መንፈቀ ሌሊት with its time hint does not fit one line
                        // on a narrow phone, and clipping the name of the hour
                        // you are being sent to is the wrong thing to clip.
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(Spacing.sm))
                if (prayed) {
                    Candle(
                        lit = true,
                        contentDescription = s.journeyTodayLit,
                        bodyColor = sinq.onHeroMuted,
                        flameColor = sinq.onHeroGold,
                        modifier = Modifier.size(width = 13.dp, height = 22.dp),
                    )
                } else {
                    Text(
                        s.nowChip,
                        style = MaterialTheme.typography.labelSmall,
                        color = sinq.onHero,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(sinq.onHero.copy(alpha = 0.16f))
                            .padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
                    )
                }
            }
        }
    }
}

/**
 * The hours line: what is being prayed now, what follows it, and the way to all
 * of them — on the page itself, between the hero and the ግጻዌ, fenced by a
 * hairline top and bottom.
 *
 * It lived here before and was folded into the hero's foot; it is back out on
 * the page, but without repeating the hour the hero has just named in full.
 * The hero says what is due now, the strip says what comes after it, and
 * ሁሉም opens the rest — each thing said once.
 */
@Composable
private fun HoursLine(next: Hour?, onOpenAll: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    // One block on the page, so its two hairlines and the strip between them
    // travel together — see [HomeDashboard].
    Column(modifier.fillMaxWidth()) {
        SinqDivider()
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Box(
                Modifier.size(5.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
            )
            Text(
                text = next?.let {
                    val nextName = PrayerDisplay.hourName(
                        it.id,
                        rawName = it.name,
                        transliteration = it.transliteration,
                        mode = s.languageMode,
                        compact = true,
                    )
                    listOf("${s.hoursNext} $nextName", it.timeHint)
                        .filter { part -> part.isNotBlank() }.joinToString("  ·  ")
                }.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // Its own target, so tapping "all" never opens the current hour.
            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onOpenAll)
                    .padding(start = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    s.hoursAll,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                )
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(IconSize.small),
                )
            }
        }
        SinqDivider()
    }
}

@Composable
private fun EmptyHoursCard(onClick: () -> Unit) {
    val s = LocalStrings.current
    SinqCard(onClick = onClick, accented = true, contentPadding = PaddingValues(Spacing.lg)) {
        Text(s.hoursHeader, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(s.manageHours, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
    }
}



/** Preserves the full feast and reading content from the existing Home card. */
@Composable
private fun GitsaweCard(
    state: HomeReadingsState,
    isWazema: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val readings = (state as? HomeReadingsState.Ready)?.readings
    val feast = readings?.feasts?.firstOrNull()?.amharicName
    val reading = readings?.daily?.title
        ?: readings?.seasonal?.firstOrNull()?.title
        ?: readings?.monthly?.firstOrNull()?.let { it.title ?: it.raw }
        ?: readings?.sundayCycle?.firstOrNull()?.title
    val mezmur = readings?.sundayCycle?.firstNotNullOfOrNull { it.mezmur }
    val lectionaryTitle = reading ?: feast
    val kickerText = when {
        isWazema -> if (feast != null) s.wazemaEveOf(feast) else s.wazemaBadge
        feast != null && reading != null -> feast
        else -> null
    }

    SinqCard(
        onClick = onClick,
        accented = true,
        fillMaxHeight = false,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = Spacing.xl, vertical = Spacing.lg),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(IconSize.large),
                )
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    if (kickerText != null) {
                        Text(
                            text = kickerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(Spacing.xxs))
                    }
                    Text(s.gitsaweTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    when (state) {
                        HomeReadingsState.Loading -> Text(s.loadingLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HomeReadingsState.Unavailable -> Text(s.contentMissingTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        is HomeReadingsState.Ready -> {
                            lectionaryTitle?.let {
                                Spacer(Modifier.height(Spacing.xxs))
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            mezmur?.let {
                                Spacer(Modifier.height(Spacing.xxs))
                                Text(
                                    text = "${s.sundayMezmurTitle} · $it",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(Spacing.sm))
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
/**
 * Merged Today (ዛሬ) and Desert Father saying (የአበው ምክር) section.
 *
 * Today sits upper and Desert Father below, sharing a single middle dividing
 * hairline to eliminate duplicate parallel divider lines.
 */
@Composable
private fun TodayAndQuoteSection(
    records: Map<String, Set<String>>,
    today: LocalDate,
    onClick: () -> Unit,
    scale: Float,
    horizonMode: HomeHorizonMode,
    dailyQuote: com.sinq.app.model.DailyQuote?,
    isDailyQuoteBookmarked: Boolean,
    onToggleDailyQuoteBookmark: () -> Unit,
    onOpenDailyQuote: () -> Unit,
    onOpenDesertFathersHub: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SinqDivider()
        TodayRowContent(
            records = records,
            today = today,
            onClick = onClick,
            scale = scale,
            horizonMode = horizonMode,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp),
        )
        if (dailyQuote != null) {
            SinqDivider()
            DailyQuoteRowContent(
                quote = dailyQuote,
                isBookmarked = isDailyQuoteBookmarked,
                onToggleBookmark = onToggleDailyQuoteBookmark,
                onClick = onOpenDailyQuote,
                onOpenHub = onOpenDesertFathersHub,
            )
        }
        SinqDivider()
    }
}

@Composable
private fun TodayRowContent(
    records: Map<String, Set<String>>,
    today: LocalDate,
    onClick: () -> Unit,
    scale: Float,
    horizonMode: HomeHorizonMode,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val summary = remember(records, today) { PrayerJourney.summarize(records, today) }
    // The heatmap is drawn in dp, so it ignores the font scale that stretches
    // the text beside it. It grows with the row, but capped: past 1.5x it
    // would take the width that text needs.
    val glyphScale = scale.coerceAtMost(1.5f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { role = Role.Button }
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.todayLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                )
                Spacer(Modifier.width(Spacing.sm))
                Candle(
                    lit = summary.prayedToday,
                    contentDescription = if (summary.prayedToday) s.journeyTodayLit else s.journeyTodayUnlit,
                    bodyColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    flameColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(width = 13.dp * glyphScale, height = 22.dp * glyphScale),
                )
            }
            Text(
                journeyLine(summary, s),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(Spacing.xs))
        when (horizonMode) {
            HomeHorizonMode.DEVOTIONAL_HEATMAP -> {
                CompactHeatmap(
                    records = records,
                    today = today,
                    weeks = 12,
                    maxCell = 11.dp * glyphScale,
                )
            }
            HomeHorizonMode.LITURGICAL_SEASON_HORIZON -> {
                LiturgicalSeasonArc(
                    today = today,
                    scale = glyphScale,
                )
            }
        }
    }
}

@Composable
private fun ShortcutCard(
    title: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // SinqCard lays its content out in a Column, so the row has to be one:
    // Modifier.weight in a column whose height is its content measures to
    // zero, which is why these cards shipped in 1.8.1 drawing nothing at all.
    SinqCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.sm),
    ) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(Spacing.sm))
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(IconSize.small),
        )
      }
    }
}

@Composable
private fun DailyPsalmCard(today: LocalDate, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val range = remember(today) { com.sinq.app.ui.psalter.dailyRange(today.dayOfWeek) }
    ShortcutCard(
        title = s.psalterTitle,
        caption = range?.let { s.psalmRange(it.first, it.last) } ?: s.dailyPsalms,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun ZewotrCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    ShortcutCard(
        title = s.wudaseMariam,
        caption = s.zewotrTselot,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun MahletShortcutCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    ShortcutCard(
        title = s.mahletTitle,
        caption = s.mahletSubtitle,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun ScripturesShortcutCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    ShortcutCard(
        title = s.bibleTitle,
        caption = s.scripturesTitle,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun AllHoursSheet(hours: List<Hour>, currentHourId: String?, onOpenHour: (String) -> Unit) {
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.screen).padding(bottom = Spacing.xxl)) {
        Text(s.hoursHeader, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(Spacing.md))
        if (hours.isEmpty()) {
            Text(s.manageHours, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            hours.forEachIndexed { index, hour ->
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(MaterialTheme.shapes.small).clickable { onOpenHour(hour.id) }.padding(vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        val hourTitle = PrayerDisplay.hourName(
                            hour.id,
                            rawName = hour.name,
                            transliteration = hour.transliteration,
                            mode = s.languageMode,
                            compact = false,
                        )
                        Text(hourTitle, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        if (hour.id == currentHourId) {
                            Spacer(Modifier.width(Spacing.sm))
                            Text(
                                s.currentHourBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)).padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
                            )
                        }
                    }
                    Text(hour.timeHint, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (index < hours.lastIndex) SinqDivider()
            }
        }
    }
}

/**
 * Ultra-compact single-line hairline row content for today's Desert Father saying (የአበው ምክር).
 */
@Composable
private fun DailyQuoteRowContent(
    quote: com.sinq.app.model.DailyQuote,
    isBookmarked: Boolean = false,
    onToggleBookmark: () -> Unit = {},
    onClick: () -> Unit,
    onOpenHub: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    val author = quote.authorAm.ifBlank { quote.authorEn }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = Spacing.xs, vertical = Spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "☩",
                    style = MaterialTheme.typography.labelSmall,
                    color = gold,
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    text = s.dailyQuoteChannelName,
                    style = MaterialTheme.typography.titleSmall,
                    color = gold,
                    maxLines = 1,
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    text = author,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = s.bookmarkAction,
                        tint = if (isBookmarked) gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(IconSize.small),
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(IconSize.small),
                )
            }
        }
        val quoteText = quote.quote.trim()
        if (quoteText.isNotBlank()) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = "“$quoteText”",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
