package com.sinq.app.ui.navigation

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
        DesertFathersHubScreen(
            onBack = { navController.popBackStack() },
            onReflectInJournal = { quote ->
                val author = quote.authorAm.ifBlank { quote.authorEn }
                val label = "የአበው ምክር · $author"
                navController.navigate(
                    "journal/entry?kind=${JournalKind.REFLECTION.name}&label=${android.net.Uri.encode(label)}",
                ) { launchSingleTop = true }
            },
        )
    }
    composable(
        route = "daily_quote?id={id}",
        arguments = listOf(
            navArgument("id") { type = NavType.StringType; defaultValue = "" },
        ),
    ) { backStackEntry ->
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
                    val author = reflectedQuote.authorAm.ifBlank { reflectedQuote.authorEn }
                    val label = "የአበው ምክር · $author"
                    navController.navigate(
                        "journal/entry?kind=${JournalKind.REFLECTION.name}&label=${android.net.Uri.encode(label)}",
                    ) { launchSingleTop = true }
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
            onOpenPenance = { navController.navigate("penance") { launchSingleTop = true } },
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
    composable("confessionPrep") {
        ConfessionPrepScreen(
            onBack = { navController.popBackStack() },
        )
    }
}
