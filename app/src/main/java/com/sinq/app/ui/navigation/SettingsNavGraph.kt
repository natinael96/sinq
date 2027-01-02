package com.sinq.app.ui.navigation

import com.sinq.app.ui.settings.LicenseScreen
import com.sinq.app.ui.intro.WhatsNewTour
import com.sinq.app.ui.intro.TutorialSlides
import com.sinq.app.ui.intro.HelpScreen
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.sinq.app.ui.common.Tab
import com.sinq.app.ui.customize.CustomizeHourScreen
import com.sinq.app.ui.hours.ManageHoursScreen
import com.sinq.app.ui.modes.ModeEditorScreen
import com.sinq.app.ui.modes.ModesScreen
import com.sinq.app.ui.settings.AboutScreen
import com.sinq.app.ui.settings.BatteryHelpScreen
import com.sinq.app.ui.settings.ChangelogScreen
import com.sinq.app.ui.settings.CopyFormatScreen
import com.sinq.app.ui.settings.LicensesScreen
import com.sinq.app.ui.settings.PrayerSettingsScreen
import com.sinq.app.ui.settings.WidgetSettingsScreen
import com.sinq.app.ui.settings.ReadingFontScreen
import com.sinq.app.ui.settings.ReadingSettingsScreen
import com.sinq.app.ui.settings.RecordsScreen
import com.sinq.app.ui.settings.RemindersSettingsScreen

/** Settings, customization, modes, battery help, and about/changelog routes. */
fun NavGraphBuilder.settingsGraph(
    navController: NavController,
    goToTab: (Tab) -> Unit,
) {
    composable("settings/reading") {
        ReadingSettingsScreen(
            onBack = { navController.popBackStack() },
            onOpenFonts = { navController.navigate("settings/reading/fonts") { launchSingleTop = true } },
            onOpenCopyFormat = { navController.navigate("settings/reading/copy") { launchSingleTop = true } },
        )
    }
    composable("settings/reading/fonts") {
        ReadingFontScreen(onBack = { navController.popBackStack() })
    }
    composable("settings/reading/copy") {
        CopyFormatScreen(onBack = { navController.popBackStack() })
    }
    composable("settings/prayer") {
        PrayerSettingsScreen(
            onBack = { navController.popBackStack() },
            onOpenManageHours = { navController.navigate("customize") { launchSingleTop = true } },
            onOpenManageHabits = { navController.navigate("habits") { launchSingleTop = true } },
        )
    }
    composable("settings/reminders") {
        RemindersSettingsScreen(
            onBack = { navController.popBackStack() },
            onOpenModes = { navController.navigate("modes") { launchSingleTop = true } },
            onOpenHours = { navController.navigate("customize") { launchSingleTop = true } },
            onOpenSpecialHabit = { habit ->
                navController.navigate("intention/${habit.name.lowercase()}") { launchSingleTop = true }
            },
        )
    }
    composable("settings/widgets") {
        WidgetSettingsScreen(onBack = { navController.popBackStack() })
    }
    composable("settings/records") {
        RecordsScreen(
            onBack = { navController.popBackStack() },
            onOpenTithe = { navController.navigate("tithe") { launchSingleTop = true } },
            onOpenVows = { navController.navigate("vows") { launchSingleTop = true } },
            onOpenPenance = { navController.navigate("penance") { launchSingleTop = true } },
            onOpenMarks = { navController.navigate("bookmarks") { launchSingleTop = true } },
            onOpenPrayerList = { navController.navigate("prayerlist") { launchSingleTop = true } },
        )
    }
    composable("modes") {
        ModesScreen(
            onBack = { navController.popBackStack() },
            onEditMode = { modeId -> navController.navigate("mode/$modeId") { launchSingleTop = true } },
            onOpenBatteryHelp = { navController.navigate("battery") { launchSingleTop = true } },
        )
    }
    composable("battery") {
        BatteryHelpScreen(
            onBack = { navController.popBackStack() },
            onOpenModes = { navController.navigate("modes") { launchSingleTop = true } },
        )
    }
    composable("mode/{modeId}") { backStackEntry ->
        val modeId = backStackEntry.arguments?.getString("modeId") ?: return@composable
        ModeEditorScreen(modeId = modeId, onBack = { navController.popBackStack() })
    }
    composable("customize") {
        ManageHoursScreen(
            onBack = { navController.popBackStack() },
            onEditHour = { hourId -> navController.navigate("customize/$hourId") { launchSingleTop = true } },
            onOpenModes = { navController.navigate("modes") { launchSingleTop = true } },
        )
    }
    composable("customize/{hourId}") { backStackEntry ->
        val hourId = backStackEntry.arguments?.getString("hourId") ?: return@composable
        CustomizeHourScreen(hourId = hourId, onBack = { navController.popBackStack() })
    }
    // A tab is not a page to go to: it is where the pager has to turn.
    val openPage: (String) -> Unit = { route ->
        val tab = Tab.entries.firstOrNull { it.route == route }
        if (tab != null) {
            navController.popBackStack(Tab.HOME.route, inclusive = false)
            goToTab(tab)
        } else navController.navigate(route) { launchSingleTop = true }
    }
    composable("whatsNew") { WhatsNewTour(onBack = { navController.popBackStack() }, onOpenRoute = openPage) }
    composable("tutorial") {
        HelpScreen(
            onBack = { navController.popBackStack() },
            onOpenRoute = openPage,
            onOpenSlides = { navController.navigate("tutorial/slides") { launchSingleTop = true } },
        )
    }
    composable("tutorial/slides") { TutorialSlides(onBack = { navController.popBackStack() }) }
    composable("changelog") {
        ChangelogScreen(
            onBack = { navController.popBackStack() },
            onOpenTour = { navController.navigate("whatsNew") { launchSingleTop = true } },
        )
    }
    composable("about") {
        AboutScreen(
            onBack = { navController.popBackStack() },
            onOpenLicenses = { navController.navigate("licenses") { launchSingleTop = true } },
        )
    }
    composable("licenses") {
        LicensesScreen(
            onBack = { navController.popBackStack() },
            onOpen = { id -> navController.navigate("licenses/$id") { launchSingleTop = true } },
        )
    }
    composable("licenses/{id}") { entry ->
        LicenseScreen(id = entry.arguments?.getString("id").orEmpty(), onBack = { navController.popBackStack() })
    }
}
