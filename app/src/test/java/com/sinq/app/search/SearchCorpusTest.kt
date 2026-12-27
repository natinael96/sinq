package com.sinq.app.search

import com.sinq.app.data.CorpusIndexer
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The real bundled texts, through the real index: what a reader's tap opens. */
class SearchCorpusTest {

    private companion object {
        val assets: File = listOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
        val docs by lazy {
            AmharicSearch.toDocs(CorpusIndexer.indexAll { File(assets, it).inputStream() }, 2015)
        }
        val labels = AmharicSearch.Labels("መዝሙረ ዳዊት", "መዝሙር · ግዕዝ", "መጽሐፍ ቅዱስ", "ስንክሳር", "ውዳሴ ማርያም")
    }

    private fun search(query: String) =
        AmharicSearch.searchDocs(docs, AmharicSearch.fold(query), labels, rawQuery = query)

    @Test
    fun `every document has an address the app can open`() {
        val bible = File(assets, "content/bible/am-1980/books").list()!!
            .map { it.substringAfter('-').removeSuffix(".json") }.toSet()
        docs.forEach { doc ->
            val route = doc.route
            when (doc.source) {
                AmharicSearch.Source.SCRIPTURE -> {
                    val (_, book, chapter) = route.split('/')
                    assertTrue("no such book: $route", book in bible)
                    assertEquals(doc.targetIndex, chapter.toInt())
                }
                AmharicSearch.Source.SYNAXARIUM ->
                    LocalDate.ofEpochDay(route.removePrefix("synaxarium/").substringBefore('?').toLong())
                AmharicSearch.Source.HOUR ->
                    assertTrue(route, Regex("reading/\\w+\\?section=\\d+&sectionId=\\w+").matches(route))
                AmharicSearch.Source.PSALTER ->
                    assertTrue(route, Regex("psalter\\?section=\\d+&lang=(am|geez)").matches(route))
                AmharicSearch.Source.WUDASE -> assertTrue(route, route.startsWith("wudase?sec="))
                AmharicSearch.Source.BOOK -> {
                    val missal = Regex("kidase/([\\w-]+)\\?section=(s\\d+)&edition=(am|ge)").matchEntire(route)
                    if (missal == null) {
                        assertTrue(route, Regex("book/\\w+\\?ch=\\d+").matches(route))
                    } else {
                        val (text, section, edition) = missal.destructured
                        val file = File(assets, "content/kidase/$edition/$text.json")
                        assertTrue(route, file.isFile && "\"id\":\"$section\"" in file.readText())
                    }
                }
            }
        }
    }

    @Test
    fun `the highlight is the word that was searched for`() {
        for (query in listOf("እግዚአብሔር", "ጸሎት", "ገብርኤል", "ጎልጎታ", "ቅድስት ሥላሴ")) {
            val results = search(query)
            assertTrue("nothing for $query", results.isNotEmpty())
            results.forEach { r ->
                val marked = r.snippet.substring(r.snippetMatchStart, r.snippetMatchStart + r.snippetMatchLen)
                assertEquals(AmharicSearch.fold(query), AmharicSearch.fold(marked))
            }
        }
    }

    @Test
    fun `scanning the text finds what folding the text would`() {
        for (query in listOf("ሰላም", "ማርታ", "በመጀመሪያ እግዚአብሔር", "ሐዋርያት")) {
            val needle = AmharicSearch.fold(query)
            val expected = docs.filter { needle in AmharicSearch.fold(it.haystack.replace('\n', ' ')) }
            assertEquals(query, expected.map { it.route }.toSet().size, search(query).map { it.targetId to it.targetIndex to it.source }.toSet().size)
        }
    }

    @Test
    fun `a verse is opened where its words are`() {
        val hit = search("በመጀመሪያ እግዚአብሔር ሰማይንና ምድርን").first { it.targetId == "genesis" }
        assertEquals("scripture/genesis/1?start=1", hit.route)
        val psalm = search("ነገር ግን፥ በእግዚአብሔር ሕግ ደስ ይለዋል").first { it.source == AmharicSearch.Source.PSALTER }
        assertEquals("psalter?section=0&lang=am&start=2", psalm.route)
    }

    @Test
    fun `a keystroke is answered at once`() {
        search("ሰላም")
        val times = listOf("እግዚአብሔር", "ማርያም", "ጎልጎታ", "ሰላምታ").associateWith { q ->
            (1..5).minOf { val t = System.nanoTime(); search(q); (System.nanoTime() - t) / 1_000_000.0 }
        }
        println("=== search over the real corpus (ms): $times")
        assertTrue("$times", times.values.all { it < 250 })
    }

    @Test
    fun `short names and verses are understood`() {
        assertEquals(Triple("ማቴ", 5, 3), AmharicSearch.parseVerseReference("ማቴ 5 3"))
        assertEquals(Triple("ማቴ", 5, 3), AmharicSearch.parseVerseReference("ማቴ ፭፥፫"))
        assertEquals(Triple("1 ዮሐ", 3, null), AmharicSearch.parseVerseReference("1 ዮሐ 3"))
        val names = listOf("መጽሐፈ ነገሥት ቀዳማዊ", "መጽሐፈ ነገሥት ካልዕ", "የማቴዎስ ወንጌል", "የዮሐንስ ወንጌል", "1ኛ የዮሐንስ መልእክት")
        assertEquals(2, AmharicSearch.bookByShortName("ማቴ", names))
        assertEquals(3, AmharicSearch.bookByShortName("ዮሐ", names))
        assertEquals(4, AmharicSearch.bookByShortName("1 ዮሐ", names))
        assertEquals(1, AmharicSearch.bookByShortName("2 ነገ", names))
        assertEquals(-1, AmharicSearch.bookByShortName("ሰላም", names))
    }

    @Test
    fun `numerals match in either script`() {
        assertTrue(AmharicSearch.find("መዝሙር ፳፫ ዘዳዊት", AmharicSearch.fold("መዝሙር 23")) >= 0)
        assertTrue(AmharicSearch.find("መዝሙር 23", AmharicSearch.fold("መዝሙር ፳፫")) >= 0)
        assertEquals(-1L, AmharicSearch.find("መዝሙር ፳፬", AmharicSearch.fold("መዝሙር 23")))
    }
}
