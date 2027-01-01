package com.sinq.app.ui.navigation

import com.sinq.app.model.author
import com.sinq.app.model.DailyQuote
import com.sinq.app.ui.strings.LocalStrings
import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.sinq.app.data.DailyQuoteRepository
import com.sinq.app.model.JournalKind
import com.sinq.app.reminders.SpecialHabit
import com.sinq.app.ui.devotion.CommunionPrayerScreen
import com.sinq.app.ui.devotion.CommunionScreen
import com.sinq.app.ui.devotion.EveningReviewScreen
import com.sinq.app.ui.devotion.PrayerRopeScreen
import com.sinq.app.ui.fasting.FastingScreen
import com.sinq.app.ui.habits.ManageHabitsScreen
import com.sinq.app.ui.home.DailyQuoteSheet
import com.sinq.app.ui.home.DesertFathersHubScreen
import com.sinq.app.ui.journal.JournalEntryScreen
import com.sinq.app.ui.journal.JournalScreen
import com.sinq.app.ui.nisiha.ConfessionPrepScreen
import com.sinq.app.ui.nisiha.PenanceScreen
import com.sinq.app.ui.prayerlist.PrayerListScreen
import com.sinq.app.ui.settings.SpecialHabitScreen
import com.sinq.app.ui.settings.TitheScreen
import com.sinq.app.ui.settings.VowScreen

/** Journal, habits, devotionals, desert fathers, and spiritual-records routes. */
fun NavGraphBuilder.journalGraph(
    navController: NavController,
    context: Context,
) {
    composable("prayerlist") {
        PrayerListScreen(onBack = { navController.popBackStack() })
    }
    composable("fasting") {
        FastingScreen(onBack = { navController.popBackStack() })
    }
    composable("desert_fathers") {
        val amharic = LocalStrings.current.isAmharic
        DesertFathersHubScreen(
            onBack = { navController.popBackStack() },
            onReflectInJournal = { quote ->
                navController.navigate(reflectOnSayingRoute(quote, amharic)) { launchSingleTop = true }
            },
        )
    }
    composable(
        route = "daily_quote?id={id}",
        arguments = listOf(
            navArgument("id") { type = NavType.StringType; defaultValue = "" },
        ),
    ) { backStackEntry ->
        val amharic = LocalStrings.current.isAmharic
        val quoteId = backStackEntry.arguments?.getString("id").orEmpty()
        val quote = remember(quoteId) {
            DailyQuoteRepository.quotesBlocking(context).find { it.quoteId == quoteId }
        }
        if (quote != null) {
            DailyQuoteSheet(
                quote = quote,
                onDismiss = { navController.popBackStack() },
                onReflectInJournal = { reflectedQuote ->
                    navController.popBackStack()
                    navController.navigate(reflectOnSayingRoute(reflectedQuote, amharic)) { launchSingleTop = true }
                },
            )
        } else {
            LaunchedEffect(Unit) {
                navController.popBackStack()
            }
        }
    }
    composable(
        route = "journal?date={date}",
        arguments = listOf(
            navArgument("date") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { backStackEntry ->
        val initialDate = backStackEntry.arguments?.getString("date")
        JournalScreen(
            onBack = { navController.popBackStack() },
            onOpenEntry = { id ->
                navController.navigate("journal/entry?id=$id") { launchSingleTop = true }
            },
            onNewEntry = { kind, date ->
                val dateParam = date?.let { "&date=$it" } ?: ""
                navController.navigate("journal/entry?kind=${kind.name}$dateParam") { launchSingleTop = true }
            },
            onStartConfessionPrep = {
                navController.navigate("confessionPrep") { launchSingleTop = true }
            },
            initialDate = initialDate,
        )
    }
    composable(
        route = "journal/entry?id={id}&kind={kind}&route={route}&label={label}&date={date}",
        arguments = listOf(
            navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("kind") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("route") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("label") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("date") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { backStackEntry ->
        val args = backStackEntry.arguments
        val targetDate = args?.getString("date")?.let {
            runCatching { java.time.LocalDate.parse(it) }.getOrNull()
        }
        JournalEntryScreen(
            entryId = args?.getString("id"),
            initialKind = runCatching {
                JournalKind.valueOf(args?.getString("kind") ?: "")
            }.getOrDefault(JournalKind.REFLECTION),
            anchorRoute = args?.getString("route"),
            anchorLabel = args?.getString("label"),
            targetDate = targetDate,
            onOpenPenance = { navController.popBackStack(); navController.navigate("penance") { launchSingleTop = true } },
            onBack = { navController.popBackStack() },
            onOpenAnchor = { route ->
                runCatching { navController.navigate(route) { launchSingleTop = true } }
            },
        )
    }
    composable("habits") {
        ManageHabitsScreen(onBack = { navController.popBackStack() })
    }
    composable(
        route = "intention/{habit}",
        arguments = listOf(navArgument("habit") { type = NavType.StringType }),
    ) { backStackEntry ->
        val habit = when (backStackEntry.arguments?.getString("habit")) {
            "repentance" -> SpecialHabit.REPENTANCE
            "tithe" -> SpecialHabit.TITHE
            else -> SpecialHabit.ALMS
        }
        SpecialHabitScreen(
            habit = habit,
            onBack = { navController.popBackStack() },
            onOpenConfessionPrep = {
                navController.navigate("confessionPrep") { launchSingleTop = true }
            },
            onOpenPenance = { navController.navigate("penance") { launchSingleTop = true } },
        )
    }
    composable("tithe") {
        TitheScreen(
            onBack = { navController.popBackStack() },
            onOpenReminders = {
                navController.navigate("intention/tithe") { launchSingleTop = true }
            },
        )
    }
    composable("vows") {
        VowScreen(onBack = { navController.popBackStack() })
    }
    composable("penance") {
        PenanceScreen(onBack = { navController.popBackStack() })
    }
    composable("rope") {
        PrayerRopeScreen(onBack = { navController.popBackStack() })
    }
    composable("review") {
        EveningReviewScreen(
            onBack = { navController.popBackStack() },
            onOpenRoute = { route -> navController.navigate(route) { launchSingleTop = true } },
        )
    }
    composable("communion") {
        CommunionScreen(
            onBack = { navController.popBackStack() },
            onOpenRoute = { route -> navController.navigate(route) { launchSingleTop = true } },
        )
    }
    composable(
        route = "communionPrayer?after={after}",
        arguments = listOf(navArgument("after") { type = NavType.BoolType; defaultValue = false }),
    ) { backStackEntry ->
        CommunionPrayerScreen(
            after = backStackEntry.arguments?.getBoolean("after") ?: false,
            onBack = { navController.popBackStack() },
        )
    }
    composable("confessionPrep") {
        ConfessionPrepScreen(
            onBack = { navController.popBackStack() },
            onOpenPenance = { navController.popBackStack(); navController.navigate("penance") { launchSingleTop = true } },
        )
    }
}

/** A reflection on [quote], holding a way back to the saying it was written about. */
internal fun reflectOnSayingRoute(quote: DailyQuote, amharic: Boolean): String {
    val title = if (amharic) "የአበው ምክር" else "Sayings of the Fathers"
    val label = android.net.Uri.encode("$title · ${quote.author(amharic)}")
    val route = android.net.Uri.encode("daily_quote?id=${quote.quoteId}")
    return "journal/entry?kind=${JournalKind.REFLECTION.name}&route=$route&label=$label"
}
