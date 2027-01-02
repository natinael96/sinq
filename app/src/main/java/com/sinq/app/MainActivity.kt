package com.sinq.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.sinq.app.data.Language
import com.sinq.app.ui.strings.AmharicStrings
import com.sinq.app.ui.strings.EnglishStrings
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.ThemeChoice
import com.sinq.app.reminders.ReminderScheduler
import com.sinq.app.reminders.StreakReminderScheduler
import kotlinx.coroutines.flow.first
import com.sinq.app.ui.common.Tab
import com.sinq.app.ui.home.HomeScreen
import com.sinq.app.ui.navigation.gitsaweGraph
import com.sinq.app.ui.navigation.journalGraph
import com.sinq.app.ui.navigation.libraryGraph
import com.sinq.app.ui.navigation.settingsGraph
import com.sinq.app.ui.settings.SettingsScreen
import com.sinq.app.ui.theme.AgpeyaTheme
import com.sinq.app.ui.theme.Motion

class MainActivity : ComponentActivity() {

    /** The volume buttons count the prayer rope while its page is in front. */
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean =
        com.sinq.app.ui.devotion.RopeCount.onKey(this, event) || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean =
        com.sinq.app.ui.devotion.RopeCount.onKey(this, event) || super.onKeyUp(keyCode, event)

    // The hour to deep-link to from a fired alarm. Observable so a warm launch
    // (onNewIntent, singleTask reuses this instance) reaches the NavHost too.
    private val pendingDeepLinkHourId = mutableStateOf<String?>(null)

    // Set when opened from the nightly reminder notification.
    private val pendingOpenJourney = mutableStateOf(false)

    // Set when opened from the morning ግጻዌ-reminder notification.
    private val pendingOpenOffering = mutableStateOf<String?>(null)
    private val pendingOpenGitsawe = mutableStateOf(false)
    private val bypassLaunchOverlays = mutableStateOf(false)
    private val pendingOpenReading = mutableStateOf(false)
    private val pendingGitsaweEpochDay = mutableStateOf<Long?>(null)
    private val pendingOpenDailyQuote = mutableStateOf(false)
    private val pendingDailyQuoteId = mutableStateOf<String?>(null)
    private val pendingShortcutRoute = mutableStateOf<String?>(null)

    // Play's own consent dialog for an update. Registered unconditionally —
    // registerForActivityResult must run before the activity is started — but
    // only ever launched by PlayUpdateRepository, which is dark in the
    // hand-installed build. A declined or cancelled dialog needs no handling:
    // nothing was downloaded, and the next launch will ask again.
    private lateinit var updateConsent: ActivityResultLauncher<IntentSenderRequest>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateConsent = registerForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult(),
        ) { /* declined, cancelled or failed: ask again next launch */ }
        enableEdgeToEdge()
        consumeDeepLink(intent)
        setContent {
            val stored by SettingsRepository.startupAppearance(this)
                .collectAsState(initial = lastAppearance)
            // Nothing is drawn until the saved theme and language are known; the
            // window's own green stands in. Guessing Light flashed ivory at
            // someone who keeps the app dark.
            val appearance = stored ?: return@setContent
            lastAppearance = appearance
            val darkTheme = when (appearance.theme) {
                com.sinq.app.data.ThemeChoice.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                com.sinq.app.data.ThemeChoice.LIGHT -> false
                com.sinq.app.data.ThemeChoice.DARK, com.sinq.app.data.ThemeChoice.VIGIL_BLACK -> true
            }
            // enableEdgeToEdge reads the phone's dark mode; the clock and the
            // battery have to follow the theme this app is actually drawing.
            androidx.compose.runtime.SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            AgpeyaTheme(themeChoice = appearance.theme) {
                CompositionLocalProvider(
                    LocalStrings provides stringsFor(appearance.language),
                    com.sinq.app.ui.theme.LocalReadingFont provides
                        com.sinq.app.ui.theme.readingFontFamily(appearance.readingFont),
                    com.sinq.app.ui.theme.LocalReadingLineSpacing provides appearance.readingLineSpacing.multiplier,
                    com.sinq.app.ui.theme.LocalFollowSystemFontScale provides appearance.followSystemFontScale,
                    com.sinq.app.ui.theme.LocalReadingTextAlign provides when (appearance.readingAlignment) {
                        com.sinq.app.data.ReadingAlignment.JUSTIFIED -> androidx.compose.ui.text.style.TextAlign.Justify
                        com.sinq.app.data.ReadingAlignment.LEFT -> androidx.compose.ui.text.style.TextAlign.Left
                        com.sinq.app.data.ReadingAlignment.RIGHT -> androidx.compose.ui.text.style.TextAlign.Right
                        com.sinq.app.data.ReadingAlignment.CENTER -> androidx.compose.ui.text.style.TextAlign.Center
                    },
                ) {
                    // The opening reminder sits over the graph rather than inside
                    // it: the start destination already flips once onboarding
                    // resolves, and a third destination in that race would be
                    // fragile. Once per activity launch. The Box is what makes it
                    // an overlay — without it the two are merely siblings.
                    var opened by rememberSaveable { mutableStateOf(false) }
                    // Asked once per launch, while the opening page is drawing:
                    // the notice is only ever read with the app open, so this is
                    // the moment it can matter.
                    LaunchedEffect(Unit) {
                        launch(kotlinx.coroutines.Dispatchers.IO) {
                            com.sinq.app.search.AmharicSearch.warm(applicationContext)
                        }
                        com.sinq.app.data.UpdateRepository.check(this@MainActivity)
                        // Its Play counterpart. Only one of the two does
                        // anything in a given build.
                        com.sinq.app.data.PlayUpdateRepository.check(
                            this@MainActivity,
                        ) { manager, info ->
                            runCatching {
                                manager.startUpdateFlowForResult(
                                    info,
                                    updateConsent,
                                    com.sinq.app.data.PlayUpdateRepository.flexibleOptions(),
                                )
                            }
                        }
                    }

                    val openingDone = opened || bypassLaunchOverlays.value
                    CompositionLocalProvider(
                        com.sinq.app.ui.common.LocalOpeningDone provides opened,
                    ) {
                    Box(Modifier.fillMaxSize()) {
                        AgpeyaNavHost(
                            deepLinkHourId = pendingDeepLinkHourId.value,
                            onDeepLinkHandled = { pendingDeepLinkHourId.value = null },
                            openJourney = pendingOpenJourney.value,
                            onJourneyHandled = { pendingOpenJourney.value = false },
                            openOffering = pendingOpenOffering.value,
                            onOfferingHandled = { pendingOpenOffering.value = null },
                            openReading = pendingOpenReading.value,
                            onReadingHandled = { pendingOpenReading.value = false },
                            openGitsawe = pendingOpenGitsawe.value,
                            gitsaweEpochDay = pendingGitsaweEpochDay.value,
                            onGitsaweHandled = {
                                pendingOpenGitsawe.value = false
                                pendingGitsaweEpochDay.value = null
                            },
                            openDailyQuote = pendingOpenDailyQuote.value,
                            dailyQuoteId = pendingDailyQuoteId.value,
                            onDailyQuoteHandled = {
                                pendingOpenDailyQuote.value = false
                                pendingDailyQuoteId.value = null
                            },
                            shortcutRoute = pendingShortcutRoute.value,
                            onShortcutRouteHandled = { pendingShortcutRoute.value = null },
                        )
                        if (!openingDone) {
                            val today = remember { java.time.LocalDate.now().toEpochDay() }
                            val again = rememberSaveable { appearance.lastOpening == today }
                            com.sinq.app.ui.intro.MementoMoriScreen(
                                again = again,
                                onDone = {
                                    opened = true
                                    if (!again) lifecycleScope.launch { SettingsRepository.setLastOpening(applicationContext, today) }
                                },
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    companion object {
        /** The appearance last drawn, so a recreated activity never blanks. */
        private var lastAppearance: SettingsRepository.StartupAppearance? = null

        /**
         * Which offering page a fired አስራት / ስዕለት reminder wants opened —
         * the [com.sinq.app.reminders.SpecialHabit] name.
         */
        const val EXTRA_SKIP_INTRO = "skipIntro"
        const val EXTRA_OPEN_OFFERING = "openOffering"
    }

    override fun onStop() {
        com.sinq.app.ui.journal.JournalSession.lock()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeDeepLink(intent)
    }

    /**
     * A flexible download can finish while ስንቅ is in the background, and Play
     * does not announce it again when the app comes back. Without this the
     * update would sit on the device with the restart never offered.
     */
    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            com.sinq.app.data.UpdateRepository.check(applicationContext)
        }
        if (!com.sinq.app.data.PlayUpdateRepository.handlesUpdates) return
        lifecycleScope.launch {
            com.sinq.app.data.PlayUpdateRepository.check(this@MainActivity) { manager, info ->
                runCatching {
                    manager.startUpdateFlowForResult(
                        info,
                        updateConsent,
                        com.sinq.app.data.PlayUpdateRepository.flexibleOptions(),
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        com.sinq.app.data.PlayUpdateRepository.release()
        super.onDestroy()
    }

    /** Read the notification extras and strip them, so a rotation can't replay them. */
    private fun consumeDeepLink(intent: Intent?) {
        intent ?: return
        if (intent.getBooleanExtra(EXTRA_SKIP_INTRO, false) ||
            intent.hasExtra(ReminderScheduler.EXTRA_HOUR_ID) ||
            intent.getBooleanExtra(com.sinq.app.reminders.ReadingReminderScheduler.EXTRA_OPEN_READING, false) ||
            intent.getBooleanExtra(StreakReminderScheduler.EXTRA_OPEN_STREAK, false) ||
            intent.hasExtra(EXTRA_OPEN_OFFERING) ||
            intent.getBooleanExtra(com.sinq.app.reminders.DailyQuoteReceiver.EXTRA_OPEN_DAILY_QUOTE, false) ||
            intent.getBooleanExtra(com.sinq.app.reminders.GitsaweReminderScheduler.EXTRA_OPEN_GITSAWE, false)) {
            bypassLaunchOverlays.value = true
            // Persist the launch intent marker across activity recreation.
            intent.putExtra(EXTRA_SKIP_INTRO, true)
        }
        if (intent.getBooleanExtra(com.sinq.app.reminders.DailyQuoteReceiver.EXTRA_OPEN_DAILY_QUOTE, false)) {
            pendingOpenDailyQuote.value = true
            pendingDailyQuoteId.value =
                intent.getStringExtra(com.sinq.app.reminders.DailyQuoteReceiver.EXTRA_QUOTE_ID)
            intent.removeExtra(com.sinq.app.reminders.DailyQuoteReceiver.EXTRA_OPEN_DAILY_QUOTE)
        }
        if (intent.getBooleanExtra(com.sinq.app.widget.PrayerClockWidgetProvider.EXTRA_OPEN_CLOCK, false)) {
            // Resolve at tap time, even if the launcher delayed refreshing the dial.
            pendingDeepLinkHourId.value = com.sinq.app.widget.PrayerClock.current(java.time.LocalTime.now()).id
            intent.removeExtra(com.sinq.app.widget.PrayerClockWidgetProvider.EXTRA_OPEN_CLOCK)
        }
        intent.getStringExtra(ReminderScheduler.EXTRA_HOUR_ID)?.let {
            // Opening a ringing reminder is also an answer: end the alarm (and
            // let it ask "done?") before navigating to the requested hour.
            com.sinq.app.reminders.AlarmRinger.answered(
                this,
                it,
                intent.getStringExtra(com.sinq.app.reminders.AlarmRinger.EXTRA_ALARM_SESSION),
            )
            pendingDeepLinkHourId.value = it
            intent.removeExtra(ReminderScheduler.EXTRA_HOUR_ID)
            intent.removeExtra(com.sinq.app.reminders.AlarmRinger.EXTRA_ALARM_SESSION)
        }
        if (intent.getBooleanExtra(
                com.sinq.app.reminders.ReadingReminderScheduler.EXTRA_OPEN_READING, false,
            )
        ) {
            pendingOpenReading.value = true
            intent.removeExtra(com.sinq.app.reminders.ReadingReminderScheduler.EXTRA_OPEN_READING)
        }
        if (intent.getBooleanExtra(StreakReminderScheduler.EXTRA_OPEN_STREAK, false)) {
            pendingOpenJourney.value = true
            intent.removeExtra(StreakReminderScheduler.EXTRA_OPEN_STREAK)
        }
        intent.getStringExtra(EXTRA_OPEN_OFFERING)?.let {
            pendingOpenOffering.value = it
            intent.removeExtra(EXTRA_OPEN_OFFERING)
        }
        if (intent.getBooleanExtra(com.sinq.app.reminders.GitsaweReminderScheduler.EXTRA_OPEN_GITSAWE, false)) {
            pendingOpenGitsawe.value = true
            pendingGitsaweEpochDay.value = intent
                .takeIf { it.hasExtra(com.sinq.app.widget.GitsaweWidgetProvider.EXTRA_GITSAWE_EPOCH_DAY) }
                ?.getLongExtra(com.sinq.app.widget.GitsaweWidgetProvider.EXTRA_GITSAWE_EPOCH_DAY, 0L)
            intent.removeExtra(com.sinq.app.reminders.GitsaweReminderScheduler.EXTRA_OPEN_GITSAWE)
            intent.removeExtra(com.sinq.app.widget.GitsaweWidgetProvider.EXTRA_GITSAWE_EPOCH_DAY)
        }
        intent.getStringExtra("route")?.let {
            bypassLaunchOverlays.value = true
            pendingShortcutRoute.value = it
            intent.removeExtra("route")
        }
    }
}

fun stringsFor(language: Language): Strings = when (language) {
    Language.AMHARIC -> AmharicStrings
    Language.ENGLISH -> EnglishStrings
}

/** Switch bottom-nav tabs preserving each tab's state. */
/**
 * Bring the tab host to the front, whatever page is showing over it.
 *
 * The four tabs stopped being four destinations when they became four pages of
 * one pager, so switching between them is a scroll rather than a navigation —
 * see the [Tab.HOME] destination below. This only handles the other half: a
 * reminder that wants ጉዞ while the reader is open has to close the reader
 * first.
 */
private fun NavController.showTabs() {
    if (currentDestination?.route != Tab.HOME.route) {
        popBackStack(Tab.HOME.route, inclusive = false)
    }
}

@Composable
private fun AgpeyaNavHost(
    deepLinkHourId: String?,
    onDeepLinkHandled: () -> Unit,
    openJourney: Boolean,
    onJourneyHandled: () -> Unit,
    openOffering: String?,
    onOfferingHandled: () -> Unit,
    openReading: Boolean,
    onReadingHandled: () -> Unit,
    openGitsawe: Boolean,
    gitsaweEpochDay: Long?,
    onGitsaweHandled: () -> Unit,
    openDailyQuote: Boolean = false,
    dailyQuoteId: String? = null,
    onDailyQuoteHandled: () -> Unit = {},
    shortcutRoute: String? = null,
    onShortcutRouteHandled: () -> Unit = {},
) {
    val amharic = LocalStrings.current.isAmharic
    val navController = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    // Wait until we know whether onboarding is done so the start destination is
    // correct from the first frame (no flash of Home before the intro).
    val onboarded by SettingsRepository.onboarded(context).collectAsState(initial = null as Boolean?)

    val ready = onboarded ?: return
    // The four tabs live side by side in one pager, so a swipe carries the page
    // under the finger and the bar's light follows it. Selecting a tab is the
    // same movement, asked for from the other end.
    val tabPager = androidx.compose.foundation.pager.rememberPagerState(
        pageCount = { Tab.entries.size },
    )
    var tabSwipeEnabled by remember { mutableStateOf(true) }
    val goToTab: (Tab) -> Unit = { tab ->
        navController.showTabs()
        scope.launch {
            // Neighbours slide; a far tab is simply opened, rather than dragged
            // past every page in between.
            if (kotlin.math.abs(tabPager.currentPage - tab.ordinal) > 1) {
                tabPager.scrollToPage(tab.ordinal)
            } else {
                tabPager.animateScrollToPage(tab.ordinal)
            }
        }
    }

    // Self-heal the alarm schedule on every launch. Alarm chains are otherwise
    // only re-armed on boot/update/time-change or a mode edit, so an OEM
    // battery manager force-stopping the app (which cancels all pending alarms)
    // would silence prayer reminders for days until the next reboot. Rearming
    // here is idempotent — rescheduleAll cancels and re-adds; the nightly nudge
    // reuses its single alarm — so opening the app restores anything dropped.
    LaunchedEffect(ready) {
        if (ready) {
            runCatching {
                com.sinq.app.data.HighlightRepository.migrateLegacyPsalterKeys(context)
            }
            runCatching { com.sinq.app.data.DevotionRepository.clearPastReview(context) }
            // Fold the plan's old day-number ledger into chapters, and drop a
            // repacking a new bundle has renumbered. Before any screen reads it.
            runCatching {
                val plans = com.sinq.app.data.ReadingPlanRepository.content(context)
                com.sinq.app.data.ReadingPlanRepository.reconcile(context, plans)
            }
            runCatching {
                val names = com.sinq.app.data.HoursRepository
                    .visibleHours(context).associate { it.id to it.name }
                ReminderScheduler.rescheduleAll(context, names)
            }
            runCatching {
                StreakReminderScheduler.sync(
                    context,
                    SettingsRepository.streakReminder(context).first(),
                )
            }
            runCatching {
                com.sinq.app.reminders.GitsaweReminderScheduler.sync(
                    context,
                    SettingsRepository.gitsaweReminder(context).first(),
                )
            }
            runCatching {
                com.sinq.app.reminders.ReadingReminderScheduler.sync(
                    context,
                    SettingsRepository.readingReminder(context).first(),
                )
            }
            runCatching {
                com.sinq.app.reminders.BreathPrayerScheduler.sync(
                    context,
                    SettingsRepository.breathReminder(context).first(),
                )
            }
            // ምጽዋት, ንስሐ, አስራት and ስዕለት together — one call, so adding a
            // fifth intention never means remembering to re-arm it here.
            runCatching {
                com.sinq.app.reminders.SpecialHabitReminderScheduler.syncAll(context)
            }
            runCatching {
                com.sinq.app.reminders.ChecklistReminderScheduler.rearmAll(context)
            }
            runCatching {
                com.sinq.app.reminders.FastEveScheduler.sync(context, SettingsRepository.fastEveReminder(context).first())
            }
            runCatching {
                com.sinq.app.reminders.DailyQuoteScheduler.sync(
                    context,
                    SettingsRepository.dailyQuoteLockscreen(context).first(),
                )
            }
        }
    }

    // Deep link from a fired alarm. Gated on `ready` so it never runs before the
    // NavHost graph below is composed (navigating earlier crashes the app).
    // Consume it once so it isn't re-navigated on the next recomposition.
    LaunchedEffect(ready, deepLinkHourId) {
        if (ready && deepLinkHourId != null) {
            navController.navigate("reading/$deepLinkHourId") { launchSingleTop = true }
            onDeepLinkHandled()
        }
    }

    // Opened from the nightly reminder notification → jump to the Journey tab.
    LaunchedEffect(ready, openJourney) {
        if (ready && openJourney) {
            goToTab(Tab.JOURNEY)
            onJourneyHandled()
        }
    }


    // Opened from an አስራት, ስዕለት or ቀኖና reminder → the page that records it.
    LaunchedEffect(ready, openOffering) {
        if (ready && openOffering != null) {
            val route = when (openOffering) {
                com.sinq.app.reminders.SpecialHabit.VOW.name -> "vows"
                com.sinq.app.reminders.SpecialHabit.PENANCE.name -> "penance"
                else -> "tithe"
            }
            runCatching { navController.navigate(route) { launchSingleTop = true } }
            onOfferingHandled()
        }
    }

    // Opened from the reading-plan nudge → open the plan, where the day it
    // named is the first thing on the screen.
    LaunchedEffect(ready, openReading) {
        if (ready && openReading) {
            navController.navigate("reading") { launchSingleTop = true }
            onReadingHandled()
        }
    }

    // Opened from the morning ግጻዌ-reminder notification → open the ግጻዌ screen.
    LaunchedEffect(ready, openGitsawe, gitsaweEpochDay) {
        if (ready && openGitsawe) {
            val route = gitsaweEpochDay?.let { "gitsawe?epochDay=$it" } ?: "gitsawe"
            navController.navigate(route) { launchSingleTop = true }
            onGitsaweHandled()
        }
    }

    // Opened from an App Shortcut (Launcher quick action).
    LaunchedEffect(ready, shortcutRoute) {
        if (ready && shortcutRoute != null) {
            val target = when (shortcutRoute) {
                "sinksar" -> "synaxarium/${java.time.LocalDate.now().toEpochDay()}"
                else -> shortcutRoute
            }
            runCatching { navController.navigate(target) { launchSingleTop = true } }
            onShortcutRouteHandled()
        }
    }

    // Freeze the start destination at the first resolved value. Finishing
    // onboarding writes the flag asynchronously; when that emits, `ready` flips
    // and an expression here would re-anchor the graph under the user — who may
    // by then have navigated somewhere else. The intro navigates on explicitly.
    // A note started from a reading carries the route back to it and a label
    // naming the passage, so the entry still says what it was about later.
    fun writeNoteRoute(route: String, label: String): String =
        "journal/entry?kind=${com.sinq.app.model.JournalKind.PASSAGE.name}" +
            "&route=${android.net.Uri.encode(route)}&label=${android.net.Uri.encode(label)}"

    val startDestination = rememberSaveable { if (ready) Tab.HOME.route else "intro" }


    // One motion for the whole graph: the page fades and drifts a fraction of a
    // screen in the direction of travel. Short (220ms) and small (a twelfth of
    // the width) — enough to say "this came from there" and not enough to make
    // anyone wait for it. At zero animation scale every duration below collapses
    // to nothing, so the system's reduce-motion setting is honoured rather than
    // approximated.
    val motion = com.sinq.app.ui.theme.LocalMotion.current
    val fadeIn = androidx.compose.animation.fadeIn(motion.spec(Motion.standard))
    val fadeOut = androidx.compose.animation.fadeOut(motion.spec(Motion.fast))

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            fadeIn + androidx.compose.animation.slideInHorizontally(motion.spec(Motion.standard)) { it / 12 }
        },
        exitTransition = { fadeOut },
        popEnterTransition = { fadeIn },
        popExitTransition = {
            fadeOut + androidx.compose.animation.slideOutHorizontally(motion.spec(Motion.fast)) { it / 12 }
        },
    ) {
        composable("intro") {
            com.sinq.app.ui.intro.IntroScreen(
                onDone = { hourId ->
                    scope.launch {
                        SettingsRepository.setOnboarded(context)
                        SettingsRepository.setLastTourVersion(context, com.sinq.app.data.TourRepository.installedVersionCode(context))
                    }
                    navController.navigate(Tab.HOME.route) {
                        popUpTo("intro") { inclusive = true }
                    }
                    // The first prayer opens over Home, so back leads there.
                    if (hourId != null) navController.navigate("reading/$hourId") { launchSingleTop = true }
                },
            )
        }
        composable(Tab.HOME.route) {
            // The four tabs are one destination now, laid side by side, so a
            // swipe carries the page under the finger and the bar's light
            // follows it. They used to be four destinations, and the only way
            // between them was a tap.
            val page = Tab.entries[tabPager.targetPage]
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val expanded = com.sinq.app.ui.common.usesNavigationRail(maxWidth)
                androidx.compose.material3.Scaffold(
                    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
                    // Every page is a Scaffold of its own and insets for the status
                    // bar. Compact navigation carries the bottom inset; the expanded
                    // rail carries both system-bar insets itself.
                    contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
                    bottomBar = {
                        if (!expanded) {
                            com.sinq.app.ui.common.AgpeyaBottomBar(current = page, onSelect = goToTab)
                        }
                    },
                ) { inner ->
                    val bottomBarPadding = if (expanded) 0.dp else com.sinq.app.ui.common.bottomBarClearance()
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.sinq.app.ui.common.LocalBottomBarPadding provides bottomBarPadding,
                    ) {
                        androidx.compose.foundation.layout.Row(
                            Modifier
                                .fillMaxSize()
                                .padding(
                                    top = inner.calculateTopPadding(),
                                    bottom = if (expanded) inner.calculateBottomPadding() else 0.dp,
                                ),
                        ) {
                        if (expanded) {
                            com.sinq.app.ui.common.AgpeyaNavigationRail(
                                current = page,
                                onSelect = goToTab,
                            )
                        }
                        androidx.compose.foundation.pager.HorizontalPager(
                            state = tabPager,
                            modifier = Modifier.fillMaxSize().weight(1f),
                            userScrollEnabled = tabSwipeEnabled,
                            // The next page is composed before it is reached, so a swipe
                            // uncovers a page rather than a blank that fills in late.
                            beyondViewportPageCount = 1,
                            key = { it },
                        ) { index ->
                            Box(
                                Modifier.fillMaxSize(),
                                contentAlignment = androidx.compose.ui.Alignment.TopCenter,
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .then(if (expanded) Modifier.widthIn(max = 840.dp) else Modifier),
                                ) {
                                    when (Tab.entries[index]) {
                                        Tab.HOME ->
                                            HomeScreen(
                                                onOpenReading = { navController.navigate("reading") { launchSingleTop = true } },
                                                onManageHours = { navController.navigate("customize") { launchSingleTop = true } },
                                                onOpenHour = { hourId -> navController.navigate("reading/$hourId") { launchSingleTop = true } },
                                                onOpenSearch = { navController.navigate("search") { launchSingleTop = true } },
                                                onOpenFasting = { navController.navigate("fasting") { launchSingleTop = true } },
                                                onOpenBookmarks = { navController.navigate("bookmarks") { launchSingleTop = true } },
                                                onOpenPrayerList = { navController.navigate("prayerlist") { launchSingleTop = true } },
                                                onOpenPsalter = { navController.navigate("psalter") { launchSingleTop = true } },
                                                onOpenZewotr = { navController.navigate("wudase?sec=daily") { launchSingleTop = true } },
                                                onOpenGitsawe = { epochDay ->
                                                    val route = epochDay?.let { "gitsawe?epochDay=$it" } ?: "gitsawe"
                                                    navController.navigate(route) { launchSingleTop = true }
                                                },
                                                onOpenBatteryHelp = { navController.navigate("battery") { launchSingleTop = true } },
                                                onSelectTab = goToTab,
                                                onReflectQuote = { quote ->
                                                    navController.navigate(com.sinq.app.ui.navigation.reflectOnSayingRoute(quote, amharic)) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                openDailyQuote = openDailyQuote,
                                                dailyQuoteId = dailyQuoteId,
                                                onDailyQuoteConsumed = onDailyQuoteHandled,
                                                onOpenRoute = { route -> navController.navigate(route) { launchSingleTop = true } },
                                            )
                                        Tab.JOURNEY ->
                                            com.sinq.app.ui.habits.JourneyScreen(
                                                onOpenJournal = { navController.navigate("journal") { launchSingleTop = true } },
                                                onOpenEntry = { id -> navController.navigate("journal/entry?id=$id") { launchSingleTop = true } },
                                                onOpenManageHabits = { navController.navigate("habits") { launchSingleTop = true } },
                                                onOpenPrayerList = { navController.navigate("prayerlist") { launchSingleTop = true } },
                                                onOpenHour = { hourId -> navController.navigate("reading/$hourId") { launchSingleTop = true } },
                                                onOpenReview = { navController.navigate("review") { launchSingleTop = true } },
                                                onOpenCommunion = { navController.navigate("communion") { launchSingleTop = true } },
                                                onInteractingHeatmap = { interacting -> tabSwipeEnabled = !interacting },
                                            )
                                        Tab.LIBRARY ->
                                            com.sinq.app.ui.library.LibraryScreen(
                                                onSearch = { navController.navigate("search") { launchSingleTop = true } },
                                                onOpenScriptures = { navController.navigate("scriptures") { launchSingleTop = true } },
                                                onOpenWudase = { navController.navigate("wudase") { launchSingleTop = true } },
                                                onOpenBahreHasab = { navController.navigate("bahreHasabReference") { launchSingleTop = true } },
                                                onOpenKidase = { navController.navigate("kidase") { launchSingleTop = true } },
                                                onOpenBooks = { navController.navigate("books") { launchSingleTop = true } },
                                                onOpenSynaxarium = {
                                                    navController.navigate("synaxarium/${java.time.LocalDate.now().toEpochDay()}") { launchSingleTop = true }
                                                },
                                                onOpenReading = { navController.navigate("reading") { launchSingleTop = true } },
                                                onOpenMarks = { navController.navigate("bookmarks") { launchSingleTop = true } },
                                                onOpenDesertFathersHub = { navController.navigate("desert_fathers") { launchSingleTop = true } },
                                                onOpenFasting = { navController.navigate("fasting") { launchSingleTop = true } },
                                            )
                                        Tab.SETTINGS ->
                                            SettingsScreen(
                                                onOpenReading = { navController.navigate("settings/reading") { launchSingleTop = true } },
                                                onOpenPrayer = { navController.navigate("settings/prayer") { launchSingleTop = true } },
                                                onOpenReminders = { navController.navigate("settings/reminders") { launchSingleTop = true } },
                                                onOpenWidgets = { navController.navigate("settings/widgets") { launchSingleTop = true } },
                                                onOpenRecords = { navController.navigate("settings/records") { launchSingleTop = true } },
                                                onOpenTutorial = { navController.navigate("tutorial") { launchSingleTop = true } },
                                                onOpenChangelog = { navController.navigate("changelog") { launchSingleTop = true } },
                                                onOpenAbout = { navController.navigate("about") { launchSingleTop = true } },
                                            )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
            // Back from any other tab returns to ቤት before it leaves the app,
            // which is what four separate destinations used to do for free.
            androidx.activity.compose.BackHandler(enabled = tabPager.currentPage != 0) {
                goToTab(Tab.HOME)
            }
        }
        libraryGraph(navController = navController, writeNoteRoute = ::writeNoteRoute)
        gitsaweGraph(navController = navController, writeNoteRoute = ::writeNoteRoute)
        journalGraph(navController = navController, context = context)
        settingsGraph(navController = navController, goToTab = goToTab)
    }
}
