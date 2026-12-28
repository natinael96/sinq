package com.sinq.app.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.sinq.app.data.GitsaweLinks
import com.sinq.app.data.ReadingTarget
import com.sinq.app.ui.gitsawe.GitsawePassageScreen
import com.sinq.app.ui.gitsawe.GitsaweScreen
import com.sinq.app.ui.gitsawe.SundayCycleScreen
import com.sinq.app.ui.gitsawe.SynaxariumScreen
import com.sinq.app.ui.mahlet.MahletListScreen
import com.sinq.app.ui.mahlet.MahletScreen
import com.sinq.app.ui.mahlet.MahletSeasonScreen

/** Lectionary (Gitsawe), Synaxarium, Sunday cycle, and Mahlet routes. */
fun NavGraphBuilder.gitsaweGraph(
    navController: NavController,
    writeNoteRoute: (route: String, label: String) -> String,
) {
    composable(
        route = "gitsawe?epochDay={epochDay}",
        arguments = listOf(
            navArgument("epochDay") { type = NavType.LongType; defaultValue = Long.MIN_VALUE },
        ),
    ) { backStackEntry ->
        val epochDay = backStackEntry.arguments?.getLong("epochDay")
            ?.takeUnless { it == Long.MIN_VALUE }
        GitsaweScreen(
            initialEpochDay = epochDay,
            onBack = { navController.popBackStack() },
            onOpenReading = { target, role, reading ->
                navController.navigate(
                    GitsaweLinks.passageRoute(
                        target, role, reading.text?.geez, reading.text?.amharic,
                    ),
                ) { launchSingleTop = true }
            },
            onOpenSynaxarium = { day -> navController.navigate("synaxarium/$day") { launchSingleTop = true } },
            onOpenMahlet = { id -> navController.navigate("mahlet/$id") { launchSingleTop = true } },
            onOpenKidase = { id -> navController.navigate("kidase/$id") { launchSingleTop = true } },
            onOpenSundayCycle = { day -> navController.navigate("sundayGitsawe/$day") { launchSingleTop = true } },
        )
    }
    composable("sundayGitsawe/{epochDay}") { backStackEntry ->
        SundayCycleScreen(
            epochDay = backStackEntry.arguments?.getString("epochDay")?.toLongOrNull()
                ?: java.time.LocalDate.now().toEpochDay(),
            onBack = { navController.popBackStack() },
            onOpenReading = { target, role, reading ->
                navController.navigate(
                    GitsaweLinks.passageRoute(
                        target, role, reading.text?.geez, reading.text?.amharic,
                    ),
                ) { launchSingleTop = true }
            },
            onOpenKidase = { id -> navController.navigate("kidase/$id") { launchSingleTop = true } },
            onOpenBook = { id, chapter ->
                navController.navigate("book/$id?ch=$chapter") { launchSingleTop = true }
            },
        )
    }
    composable(
        route = "gitsawePassage?psalm={psalm}&book={book}&chapter={chapter}&start={start}&end={end}" +
            "&role={role}&chant={chant}&chantAm={chantAm}",
        arguments = listOf(
            navArgument("psalm") { type = NavType.IntType; defaultValue = -1 },
            navArgument("book") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("chapter") { type = NavType.IntType; defaultValue = 1 },
            navArgument("start") { type = NavType.IntType; defaultValue = -1 },
            navArgument("end") { type = NavType.IntType; defaultValue = -1 },
            navArgument("role") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("chant") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("chantAm") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { backStackEntry ->
        val args = backStackEntry.arguments
        val psalm = args?.getInt("psalm") ?: -1
        val bookKey = args?.getString("book")
        val chapter = args?.getInt("chapter") ?: 1
        val start = args?.getInt("start") ?: -1
        val end = args?.getInt("end") ?: -1
        val target = if (psalm >= 1) {
            ReadingTarget.Psalm(
                number = psalm,
                sectionIndex = psalm - 1,
                startVerse = start.takeIf { it >= 1 },
                endVerse = end.takeIf { it >= 1 },
            )
        } else {
            ReadingTarget.NtPassage(
                bookKey = bookKey ?: "matthew",
                chapter = chapter,
                start = start.takeIf { it >= 1 },
                end = end.takeIf { it >= 1 },
            )
        }
        val role = args?.getString("role")
        val chant = args?.getString("chant")
        val chantAm = args?.getString("chantAm")
        GitsawePassageScreen(
            route = GitsaweLinks.passageRoute(target, role, chant, chantAm),
            // Turning to the next reading is not a page to come back through.
            onTurnTo = { route ->
                navController.navigate(route) { popUpTo(backStackEntry.destination.id) { inclusive = true } }
            },
            onWriteNote = { route, label ->
                navController.navigate(writeNoteRoute(route, label)) { launchSingleTop = true }
            },
            psalm = psalm,
            bookKey = bookKey,
            chapter = chapter,
            start = start,
            end = end,
            role = role,
            onOpenCatena = { route -> navController.navigate(route) { launchSingleTop = true } },
            chant = chant,
            chantAmharic = chantAm,
            onBack = { navController.popBackStack() },
            onOpenBook = {
                navController.navigate(GitsaweLinks.bookRoute(target)) { launchSingleTop = true }
            },
            onOpenChapter = { geez ->
                val route = GitsaweLinks.chapterRoute(target) +
                    if (target is ReadingTarget.Psalm && geez) "&lang=gez" else ""
                navController.navigate(route) { launchSingleTop = true }
            },
        )
    }
    composable(
        route = "synaxarium/{epochDay}?entry={entry}&section={section}",
        arguments = listOf(
            navArgument("section") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("epochDay") { type = NavType.LongType },
            navArgument("entry") { type = NavType.IntType; defaultValue = -1 },
        ),
    ) { backStackEntry ->
        SynaxariumScreen(
            epochDay = backStackEntry.arguments?.getLong("epochDay") ?: 0L,
            initialEntry = backStackEntry.arguments?.getInt("entry") ?: -1,
            initialSection = backStackEntry.arguments?.getString("section"),
            onWriteNote = { route, label -> navController.navigate(writeNoteRoute(route, label)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable("mahlets") {
        MahletListScreen(
            onBack = { navController.popBackStack() },
            onOpen = { id -> navController.navigate("mahlet/$id") { launchSingleTop = true } },
            onOpenSeason = { navController.navigate("mahlet/season") { launchSingleTop = true } },
        )
    }
    composable("mahlet/season") {
        MahletSeasonScreen(
            onBack = { navController.popBackStack() },
            onOpen = { id -> navController.navigate("mahlet/$id") { launchSingleTop = true } },
        )
    }
    composable(
        route = "mahlet/{orderId}",
        arguments = listOf(navArgument("orderId") { type = NavType.StringType }),
    ) { backStackEntry ->
        MahletScreen(
            orderId = backStackEntry.arguments?.getString("orderId").orEmpty(),
            onWriteNote = { route, label -> navController.navigate(writeNoteRoute(route, label)) },
            onBack = { navController.popBackStack() },
            onOpenBook = { id, ch, blk ->
                navController.navigate("book/$id?ch=$ch&blk=$blk") { launchSingleTop = true }
            },
        )
    }
}
