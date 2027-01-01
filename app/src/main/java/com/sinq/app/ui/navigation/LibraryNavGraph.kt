package com.sinq.app.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.sinq.app.search.AmharicSearch
import com.sinq.app.ui.books.BookScreen
import com.sinq.app.ui.books.BookShelfPageScreen
import com.sinq.app.ui.books.BookShelfScreen
import com.sinq.app.ui.catena.CatenaScreen
import com.sinq.app.ui.kidase.KidaseReaderScreen
import com.sinq.app.ui.kidase.KidaseScreen
import com.sinq.app.ui.library.BahreHasabReferenceScreen
import com.sinq.app.ui.library.ScriptureHubScreen
import com.sinq.app.ui.library.ScriptureListScreen
import com.sinq.app.ui.library.ScriptureReaderScreen
import com.sinq.app.ui.library.WudaseMaryamScreen
import com.sinq.app.ui.marks.MarksScreen
import com.sinq.app.ui.psalter.PSALTER_BOOKMARK_ID
import com.sinq.app.ui.psalter.PsalterScreen
import com.sinq.app.ui.reading.OwnPlanScreen
import com.sinq.app.ui.reading.ReadingChooseScreen
import com.sinq.app.ui.reading.ReadingMapScreen
import com.sinq.app.ui.reading.ReadingPlanDaysScreen
import com.sinq.app.ui.reading.ReadingPlanScreen
import com.sinq.app.ui.reading.ReadingScreen
import com.sinq.app.ui.search.SearchScreen

/** Library, scripture, psalter, reading-plan, prayer-hour, and search routes. */
fun NavGraphBuilder.libraryGraph(
    navController: NavController,
    writeNoteRoute: (route: String, label: String) -> String,
) {
    composable("search") {
        SearchScreen(
            onBack = { navController.popBackStack() },
            onOpenResult = { result ->
                val route = result.route ?: when (result.source) {
                    AmharicSearch.Source.PSALTER -> "psalter?section=${result.targetIndex}"
                    else -> "reading/${result.targetId}?section=${result.targetIndex}"
                }
                runCatching { navController.navigate(route) { launchSingleTop = true } }
            },
        )
    }
    composable("bookmarks") {
        MarksScreen(
            onBack = { navController.popBackStack() },
            onOpen = { hourId, index, sectionId ->
                if (hourId == PSALTER_BOOKMARK_ID) {
                    navController.navigate("psalter?section=$index") { launchSingleTop = true }
                } else {
                    navController.navigate(
                        "reading/$hourId?section=$index&sectionId=${android.net.Uri.encode(sectionId)}",
                    ) { launchSingleTop = true }
                }
            },
            onOpenRoute = { route ->
                runCatching { navController.navigate(route) { launchSingleTop = true } }
            },
        )
    }
    composable(
        route = "catena?url={url}&ref={ref}",
        arguments = listOf(
            navArgument("url") { type = NavType.StringType },
            navArgument("ref") { type = NavType.StringType; defaultValue = "" },
        ),
    ) { backStackEntry ->
        CatenaScreen(
            url = backStackEntry.arguments?.getString("url").orEmpty(),
            reference = backStackEntry.arguments?.getString("ref").orEmpty(),
            onBack = { navController.popBackStack() },
        )
    }
    composable("bahreHasabReference") {
        BahreHasabReferenceScreen(onBack = { navController.popBackStack() })
    }
    composable(
        route = "psalter?section={section}&start={start}&end={end}&lang={lang}&whole={whole}",
        arguments = listOf(
            navArgument("section") { type = NavType.IntType; defaultValue = -1 },
            navArgument("start") { type = NavType.IntType; defaultValue = -1 },
            navArgument("end") { type = NavType.IntType; defaultValue = -1 },
            // Empty leaves the edition to the one last read in.
            navArgument("lang") { type = NavType.StringType; defaultValue = "" },
            navArgument("whole") { type = NavType.BoolType; defaultValue = false },
        ),
    ) { backStackEntry ->
        PsalterScreen(
            initialPsalmIndex = backStackEntry.arguments?.getInt("section") ?: -1,
            initialStartVerse = backStackEntry.arguments?.getInt("start") ?: -1,
            initialEndVerse = backStackEntry.arguments?.getInt("end") ?: -1,
            initialGeez = backStackEntry.arguments?.getString("lang")?.takeIf { it.isNotEmpty() }
                ?.let { it in setOf("gez", "geez") },
            whole = backStackEntry.arguments?.getBoolean("whole") ?: false,
            onBack = { navController.popBackStack() },
            onOpenRoute = { route -> navController.navigate(route) { launchSingleTop = true } },
            onWriteNote = { route, label ->
                navController.navigate(writeNoteRoute(route, label)) { launchSingleTop = true }
            },
            onOpenBook = { id, chapter ->
                navController.navigate("book/$id?ch=$chapter") { launchSingleTop = true }
            },
        )
    }
    composable(
        route = "wudase?sec={sec}&lang={lang}",
        arguments = listOf(
            navArgument("sec") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("lang") { type = NavType.StringType; defaultValue = "" },
        ),
    ) { backStackEntry ->
        WudaseMaryamScreen(
            onBack = { navController.popBackStack() },
            initialSectionId = backStackEntry.arguments?.getString("sec"),
            initialGeez = backStackEntry.arguments?.getString("lang")?.takeIf { it.isNotEmpty() }
                ?.let { it == "gez" },
            onWriteNote = { route, label -> navController.navigate(writeNoteRoute(route, label)) },
            onOpenBook = { id -> navController.navigate("book/$id") { launchSingleTop = true } },
            onOpenPrayerList = { navController.navigate("prayerlist") { launchSingleTop = true } },
        )
    }
    composable("scriptures") {
        ScriptureHubScreen(
            onSearch = { navController.navigate("search") { launchSingleTop = true } },
            onBack = { navController.popBackStack() },
            onOpenOldTestament = { navController.navigate("scripture/books/old") { launchSingleTop = true } },
            onOpenNewTestament = { navController.navigate("scripture/books/new") { launchSingleTop = true } },
            onOpenPsalms = { navController.navigate("psalter?whole=true") { launchSingleTop = true } },
            onContinue = { key -> navController.navigate(bibleBookRoute(key)) { launchSingleTop = true } },
            onOpenChapter = { key, chapter -> navController.navigate(bibleChapterRoute(key, chapter)) { launchSingleTop = true } },
        )
    }
    composable("scripture/books/{testament}") { backStackEntry ->
        ScriptureListScreen(
            testament = backStackEntry.arguments?.getString("testament") ?: "new",
            onBack = { navController.popBackStack() },
            onOpenBook = { key -> navController.navigate(bibleBookRoute(key)) { launchSingleTop = true } },
            onOpenChapter = { key, chapter -> navController.navigate(bibleChapterRoute(key, chapter)) { launchSingleTop = true } },
            onSearch = { navController.navigate("search") { launchSingleTop = true } },
        )
    }
    composable(
        route = "scripture/{book}/{chapter}?start={start}&end={end}&plan={plan}&day={day}",
        arguments = listOf(
            navArgument("plan") { type = NavType.StringType; defaultValue = "" },
            navArgument("day") { type = NavType.IntType; defaultValue = 0 },
            navArgument("book") { type = NavType.StringType },
            navArgument("chapter") { type = NavType.IntType; defaultValue = 1 },
            navArgument("start") { type = NavType.IntType; defaultValue = -1 },
            navArgument("end") { type = NavType.IntType; defaultValue = -1 },
        ),
    ) { backStackEntry ->
        ScriptureReaderScreen(
            bookKey = backStackEntry.arguments?.getString("book") ?: "matthew",
            selectedPlanId = backStackEntry.arguments?.getString("plan").orEmpty(),
            selectedPlanDay = backStackEntry.arguments?.getInt("day") ?: 0,
            initialChapter = backStackEntry.arguments?.getInt("chapter") ?: 1,
            onWriteNote = { route, label ->
                navController.navigate(writeNoteRoute(route, label)) { launchSingleTop = true }
            },
            initialStart = backStackEntry.arguments?.getInt("start") ?: -1,
            initialEnd = backStackEntry.arguments?.getInt("end") ?: -1,
            onBack = { navController.popBackStack() },
            onOpenRoute = { route ->
                runCatching { navController.navigate(route) { launchSingleTop = true } }
            },
        )
    }
    composable("kidase") {
        KidaseScreen(
            onBack = { navController.popBackStack() },
            onOpen = { id -> navController.navigate("kidase/$id") { launchSingleTop = true } },
        )
    }
    composable(
        route = "kidase/{text}?section={section}&n={n}&edition={edition}",
        arguments = listOf(
            navArgument("text") { type = NavType.StringType },
            navArgument("section") { type = NavType.StringType; defaultValue = "" },
            navArgument("n") { type = NavType.IntType; defaultValue = 0 },
            // Empty leaves the edition to the one last read in.
            navArgument("edition") { type = NavType.StringType; defaultValue = "" },
        ),
    ) { backStackEntry ->
        KidaseReaderScreen(
            textId = backStackEntry.arguments?.getString("text").orEmpty(),
            openAtSection = backStackEntry.arguments?.getString("section").orEmpty(),
            openAtNumber = backStackEntry.arguments?.getInt("n") ?: 0,
            openInEdition = backStackEntry.arguments?.getString("edition").orEmpty(),
            onBack = { navController.popBackStack() },
            onOpenRoute = { route -> navController.navigate(route) },
            // Turning to the next part is not a page to come back through.
            onTurnTo = { id ->
                navController.navigate("kidase/$id") { popUpTo(backStackEntry.destination.id) { inclusive = true } }
            },
            onWriteNote = { route, label -> navController.navigate(writeNoteRoute(route, label)) { launchSingleTop = true } },
        )
    }
    composable("books") {
        BookShelfScreen(
            onBack = { navController.popBackStack() },
            onOpenShelf = { key -> navController.navigate("books/$key") { launchSingleTop = true } },
            onOpenBook = { id -> navController.navigate("book/$id") { launchSingleTop = true } },
            onOpenKidase = { navController.navigate("kidase") { launchSingleTop = true } },
            onOpenMahlets = { navController.navigate("mahlets") { launchSingleTop = true } },
        )
    }
    composable(
        route = "books/{shelf}",
        arguments = listOf(navArgument("shelf") { type = NavType.StringType }),
    ) { backStackEntry ->
        BookShelfPageScreen(
            shelfKey = backStackEntry.arguments?.getString("shelf").orEmpty(),
            onBack = { navController.popBackStack() },
            onOpen = { id -> navController.navigate("book/$id") { launchSingleTop = true } },
        )
    }
    composable(
        route = "book/{bookId}?ch={ch}&blk={blk}",
        arguments = listOf(
            navArgument("bookId") { type = NavType.StringType },
            navArgument("ch") { type = NavType.IntType; defaultValue = 0 },
            navArgument("blk") { type = NavType.IntType; defaultValue = -1 },
        ),
    ) { backStackEntry ->
        BookScreen(
            bookId = backStackEntry.arguments?.getString("bookId").orEmpty(),
            openAtChapter = backStackEntry.arguments?.getInt("ch") ?: 0,
            openAtBlock = backStackEntry.arguments?.getInt("blk") ?: -1,
            onWriteNote = { route, label -> navController.navigate(writeNoteRoute(route, label)) { launchSingleTop = true } },
            onBack = { navController.popBackStack() },
            onOpenBook = { id -> navController.navigate("book/$id") { launchSingleTop = true } },
        )
    }
    composable("reading") {
        ReadingPlanScreen(
            onBack = { navController.popBackStack() },
            onOpenRoute = { route -> navController.navigate(route) { launchSingleTop = true } },
            onOpenGitsawe = { navController.navigate("gitsawe") { launchSingleTop = true } },
            onOpenAllDays = { planId ->
                navController.navigate("reading/days/$planId") { launchSingleTop = true }
            },
            onOpenMap = { navController.navigate("reading/map") { launchSingleTop = true } },
            onWriteNote = { route, label ->
                navController.navigate(writeNoteRoute(route, label)) { launchSingleTop = true }
            },
        )
    }
    composable("reading/choose") {
        ReadingChooseScreen(
            onBack = { navController.popBackStack() },
            onStarted = { navController.popBackStack() },
            onOpenRoute = { route -> navController.navigate(route) { launchSingleTop = true } },
        )
    }
    composable(
        route = "reading/own?plan={plan}",
        arguments = listOf(navArgument("plan") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { backStackEntry ->
        OwnPlanScreen(
            planId = backStackEntry.arguments?.getString("plan"),
            onBack = { navController.popBackStack() },
            // Past the chooser, to the plan that was just kept.
            onSaved = { if (!navController.popBackStack("reading", inclusive = false)) navController.popBackStack() },
        )
    }
    composable("reading/map") {
        ReadingMapScreen(
            onBack = { navController.popBackStack() },
            onOpenRoute = { route -> navController.navigate(route) { launchSingleTop = true } },
        )
    }
    composable(
        route = "reading/days/{planId}",
        arguments = listOf(navArgument("planId") { type = NavType.StringType }),
    ) { backStackEntry ->
        ReadingPlanDaysScreen(
            planId = backStackEntry.arguments?.getString("planId").orEmpty(),
            onBack = { navController.popBackStack() },
            onOpenRoute = { route -> navController.navigate(route) { launchSingleTop = true } },
        )
    }
    composable(
        route = "reading/{hourId}?section={section}&sectionId={sectionId}",
        arguments = listOf(
            navArgument("hourId") { type = NavType.StringType },
            navArgument("section") { type = NavType.IntType; defaultValue = -1 },
            navArgument("sectionId") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { backStackEntry ->
        ReadingScreen(
            hourId = backStackEntry.arguments?.getString("hourId") ?: "morning",
            initialSectionIndex = backStackEntry.arguments?.getInt("section") ?: -1,
            initialSectionId = backStackEntry.arguments?.getString("sectionId"),
            onBack = { navController.popBackStack() },
            onSwitchHour = { id ->
                navController.navigate("reading/$id") {
                    popUpTo("reading/{hourId}?section={section}&sectionId={sectionId}") { inclusive = true }
                }
            },
            onWriteNote = { route, label ->
                navController.navigate(writeNoteRoute(route, label)) { launchSingleTop = true }
            },
        )
    }
    composable(
        route = "hour/{hourId}",
        arguments = listOf(
            navArgument("hourId") { type = NavType.StringType },
        ),
    ) { backStackEntry ->
        val hourId = backStackEntry.arguments?.getString("hourId") ?: "morning"
        ReadingScreen(
            hourId = hourId,
            initialSectionIndex = -1,
            initialSectionId = null,
            onBack = { navController.popBackStack() },
            onSwitchHour = { id ->
                navController.navigate("reading/$id") {
                    popUpTo("hour/{hourId}") { inclusive = true }
                }
            },
            onWriteNote = { route, label ->
                navController.navigate(writeNoteRoute(route, label)) { launchSingleTop = true }
            },
        )
    }
}

/** A book opened as a book, where it was left. The Psalms have one reader, the Psalter. */
private fun bibleBookRoute(key: String): String =
    if (key == "psalms") "psalter?whole=true" else "scripture/$key/0"

private fun bibleChapterRoute(key: String, chapter: Int): String =
    if (key == "psalms") "psalter?section=${chapter - 1}" else "scripture/$key/$chapter"
