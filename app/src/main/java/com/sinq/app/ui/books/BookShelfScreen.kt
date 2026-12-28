package com.sinq.app.ui.books

import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.SearchTopBar
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.common.CollapsibleHeader
import com.sinq.app.search.AmharicSearch
import com.sinq.app.data.UserDataRepository
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Church
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.BookRepository
import com.sinq.app.model.BookIndex
import com.sinq.app.model.BookMeta
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing

/**
 * ሌሎች መጻሕፍት — the church books outside the 81, as six shelves.
 *
 * Ninety-six of them, and seventy are መልክእ: listed on one page, the shelf was a
 * single run of near-identical names that no heading could break up, and the
 * five smaller groups sat below it where nobody scrolled. So the shelf is now
 * the six groups themselves — the way the Church divides them — and each opens
 * its own page. The count on each row is the reason to tap it or not.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun BookShelfScreen(
    onBack: () -> Unit,
    onOpenShelf: (String) -> Unit,
    onOpenMahlets: () -> Unit = {},
    onOpenKidase: () -> Unit = {},
    onOpenBook: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val indexLoad = com.sinq.app.ui.common.rememberContentLoad { BookRepository.index(context) }
    val index = indexLoad.value ?: BookIndex()
    if (com.sinq.app.ui.common.contentLoadScreen(indexLoad, s.booksTitle, onBack, index.shelves.isEmpty())) return
    val books = remember(index) { index.shelves.flatMap { it.books } }
    val places by UserDataRepository.positions(context).collectAsState(initial = emptyMap())
    val last = places[UserDataRepository.LAST_BOOK]?.let { at -> books.firstOrNull { it.id == at.sectionId }?.let { it to at.index } }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val mahletOrders by produceState(0) {
        value = runCatching { com.sinq.app.data.MahletRepository.months(context).sumOf { it.orders.size } }
            .getOrDefault(0)
    }

    val kidaseTexts by produceState(0) {
        value = runCatching { com.sinq.app.data.KidaseRepository.index(context).groups.sumOf { it.texts.size } }
            .getOrDefault(0)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (searching) SearchTopBar(query, { query = it }, s.bookSearchHint) { searching = false; query = "" }
            else SinqTopBar(title = s.booksTitle, onBack = onBack, actions = { SearchIcon { searching = true } })
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            if (searching && query.isNotBlank()) {
                val q = AmharicSearch.fold(query.trim())
                bookRows(books.filter { AmharicSearch.fold(it.title).contains(q) }, places, onOpenBook, s.noResults)
                return@ReadingColumn
            }
            last?.let { (book, chapter) ->
                item(key = "continue") {
                    val many = book.chapterCount > 1
                    LeadCard(
                        kicker = s.continueReading,
                        title = book.title,
                        body = if (many) s.partOf(chapter + 1, book.chapterCount) else null,
                        progress = if (many) (chapter + 1) / book.chapterCount.toFloat() else null,
                        button = s.continueReading,
                        onClick = { onOpenBook(book.id) },
                        modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.lg),
                    )
                }
            }
            // ማኅሌት and ቅዳሴ are books of the Church, not sections of the app:
            // they sit with the shelves, their orders and prayers counted where
            // the shelves count their books.
            item(key = "shelves") {
                RowGroup(
                    buildList {
                        add { ShelfRow(s.mahletTitle, s.mahletSubtitle, mahletOrders, Icons.Outlined.MusicNote, onOpenMahlets) }
                        add { ShelfRow(s.kidaseTitle, s.kidaseSubtitle, kidaseTexts, Icons.Outlined.Church, onOpenKidase) }
                        index.shelves.forEach { shelf ->
                            val icon = when (shelf.key) {
                                "zema" -> Icons.AutoMirrored.Outlined.LibraryBooks
                                "melkie" -> Icons.Outlined.Person
                                else -> Icons.AutoMirrored.Outlined.MenuBook
                            }
                            add { ShelfRow(shelf.name, shelf.subtitle, shelf.books.size, icon) { onOpenShelf(shelf.key) } }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SearchIcon(onClick: () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick) {
        Icon(Icons.Outlined.Search, LocalStrings.current.tabSearch, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A run of books in one card; [none] is said when there are none. */
private fun LazyListScope.bookRows(
    books: List<BookMeta>,
    places: Map<String, UserDataRepository.ReaderPosition>,
    onOpen: (String) -> Unit,
    none: String,
) {
    if (books.isEmpty()) item(key = "none") {
        Text(
            none,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = Spacing.xxl),
        )
    }
    items(books.size, key = { books[it].id }) { i ->
        GroupedRow(first = i == 0, last = i == books.lastIndex) { BookRow(books[i], places["book:${books[i].id}"]?.index, onOpen) }
    }
}

/**
 * One shelf's books, on its own page.
 *
 * An unknown [shelfKey] draws an empty page under the group name rather than
 * failing: a stale back-stack entry after a content update is not worth a crash.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun BookShelfPageScreen(shelfKey: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val indexLoad = com.sinq.app.ui.common.rememberContentLoad { BookRepository.index(context) }
    val index = indexLoad.value ?: BookIndex()
    if (com.sinq.app.ui.common.contentLoadScreen(indexLoad, s.booksTitle, onBack, index.shelves.isEmpty())) return
    val shelf = index.shelves.firstOrNull { it.key == shelfKey }
    val books = shelf?.books.orEmpty()
    if (com.sinq.app.ui.common.contentLoadScreen(indexLoad, s.booksTitle, onBack, shelf == null)) return

    val places by UserDataRepository.positions(context).collectAsState(initial = emptyMap())
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var lang by rememberSaveable { mutableStateOf("") }
    var laterOpen by rememberSaveable { mutableStateOf(false) }
    val (later, ready) = books.partition { it.comingSoon }
    val langs = ready.map { it.lang }.distinct()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (searching) SearchTopBar(query, { query = it }, s.bookSearchHint) { searching = false; query = "" }
            else SinqTopBar(
                title = shelf?.name ?: s.booksTitle,
                subtitle = s.booksCount(books.size),
                onBack = onBack,
                actions = { if (books.size > 8) SearchIcon { searching = true } },
            )
        },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            if (langs.size > 1) item(key = "lang") {
                Row(
                    Modifier.padding(bottom = Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    SelectPill(s.filterAll, lang.isEmpty(), { lang = "" })
                    langs.forEach { SelectPill(langName(it, s), lang == it, { lang = it }) }
                }
            }
            val q = AmharicSearch.fold(query.trim())
            bookRows(
                ready.filter { (lang.isEmpty() || it.lang == lang) && AmharicSearch.fold(it.title).contains(q) },
                places, onOpen, s.noResults,
            )
            if (later.isNotEmpty() && query.isBlank()) {
                item(key = "later") {
                    CollapsibleHeader(
                        s.beingPrepared, laterOpen, { laterOpen = !laterOpen },
                        Modifier.padding(top = Spacing.lg), badge = s.numeral(later.size),
                    )
                }
                if (laterOpen) bookRows(later, places, onOpen, "")
            }
        }
    }
}

private fun langName(lang: String, s: com.sinq.app.ui.strings.Strings): String = when (lang) {
    "amh" -> s.booksInAmharic
    "mixed" -> s.booksBilingual
    else -> s.geezOnly
}

/** One group: its name and what is in it, then how many books that is. */
@Composable
private fun ShelfRow(name: String, subtitle: String, count: Int, icon: ImageVector, onOpen: () -> Unit) {
    val s = LocalStrings.current
    ListRow(name, subtitle = subtitle, leadingIcon = icon, onClick = onOpen, modifier = Modifier.heightIn(min = 56.dp)) {
        if (count > 0) Text(s.numeral(count), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
    }
}

/** One book: its name, how long it is, what language it is in, and how far it has been read. */
@Composable
private fun BookRow(book: BookMeta, at: Int?, onOpen: (String) -> Unit) {
    val s = LocalStrings.current
    val many = book.chapterCount > 1
    NavRow(
        title = book.title,
        subtitle = if (book.comingSoon) s.comingSoon else listOfNotNull(
            // A one-part book's length in stanzas tells most readers little.
            s.booksChapters(book.chapterCount).takeIf { many },
            langName(book.lang, s),
            at?.takeIf { many }?.let { "${s.continueReading} ${s.numeral(it + 1)}" },
        ).joinToString(" · "),
        onClick = { onOpen(book.id) },
        modifier = Modifier.heightIn(min = 56.dp),
    )
}
