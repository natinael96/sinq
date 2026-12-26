package com.sinq.app.data

import com.sinq.app.model.excerpt
import com.sinq.app.model.DailyQuote
import com.sinq.app.model.toBookmark
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * Tests for the bundled Desert Fathers daily quotes dataset and multi-year rotation invariants.
 */
class DailyQuoteRepositoryTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val file: File? =
        listOf("src/main/assets/content/daily_quotes.json", "app/src/main/assets/content/daily_quotes.json")
            .map(::File).firstOrNull { it.isFile }

    @Test
    fun `all 999 daily quotes decode cleanly with valid authors and texts`() {
        assertNotNull("daily_quotes.json must exist in assets", file)
        val raw = file!!.readText()
        val quotes: List<DailyQuote> = json.decodeFromString(raw)

        assertEquals("Must contain all 999 Desert Fathers quotes", 999, quotes.size)

        val seenDays = mutableSetOf<Int>()
        quotes.forEachIndexed { index, quote ->
            val day = index + 1
            assertEquals("Day number should be 1-indexed sequential", day, quote.day)
            assertTrue("Day $day must not be duplicated", seenDays.add(quote.day))
            assertTrue("Day $day must have non-blank quote text", quote.quote.isNotBlank())
            assertTrue("Day $day must have non-blank Amharic author", quote.authorAm.isNotBlank())
            assertTrue("Day $day must have non-blank English author", quote.authorEn.isNotBlank())
            assertTrue("Day $day must have non-blank Ge'ez numeral", quote.dayGeez.isNotBlank())
        }
    }

    @Test
    fun `multi-year rotation provides distinct quotes across consecutive years without repeating`() {
        val totalQuotes = 999

        val y2026Jan1 = DailyQuoteRepository.quoteIndexFor(LocalDate.of(2026, 1, 1), totalQuotes)
        val y2026Jan2 = DailyQuoteRepository.quoteIndexFor(LocalDate.of(2026, 1, 2), totalQuotes)
        val y2027Jan1 = DailyQuoteRepository.quoteIndexFor(LocalDate.of(2027, 1, 1), totalQuotes)
        val y2028Jan1 = DailyQuoteRepository.quoteIndexFor(LocalDate.of(2028, 1, 1), totalQuotes)

        assertEquals(0, y2026Jan1)
        assertEquals(1, y2026Jan2)
        assertEquals(365, y2027Jan1)
        assertEquals(730, y2028Jan1)

        // Consecutive years NEVER display the same quote on the same day
        assertTrue(y2026Jan1 != y2027Jan1)
        assertTrue(y2027Jan1 != y2028Jan1)
        assertTrue(y2026Jan1 != y2028Jan1)

        // Daily progression is contiguous
        for (i in 0 until 1000) {
            val date1 = LocalDate.of(2026, 1, 1).plusDays(i.toLong())
            val date2 = date1.plusDays(1)
            val idx1 = DailyQuoteRepository.quoteIndexFor(date1, totalQuotes)
            val idx2 = DailyQuoteRepository.quoteIndexFor(date2, totalQuotes)
            assertEquals((idx1 + 1) % totalQuotes, idx2)
        }
    }

    @Test
    fun `toBookmark generates stable bookmark key and correct route`() {
        assertNotNull("daily_quotes.json must exist in assets", file)
        val raw = file!!.readText()
        val quotes: List<DailyQuote> = json.decodeFromString(raw)
        val firstQuote = quotes.first()

        val bookmark = firstQuote.toBookmark("የአበው ምክር")

        assertEquals("daily_quote", bookmark.hourId)
        assertEquals("የአበው ምክር", bookmark.hourName)
        assertEquals(firstQuote.quoteId, bookmark.sectionId)
        assertEquals(firstQuote.authorAm, bookmark.title)
        assertEquals(firstQuote.quote, bookmark.subtitle)
        assertEquals("daily_quote?id=${firstQuote.quoteId}", bookmark.route)
    }

    private fun corpus(): List<DailyQuote> {
        assertNotNull("daily_quotes.json must exist in assets", file)
        return json.decodeFromString(file!!.readText())
    }

    @Test
    fun `interleaved rotation is a permutation of the whole corpus`() {
        val quotes = corpus()
        val order = DailyQuoteRepository.interleavedOrder(quotes.map { it.authorEn })
        assertEquals(quotes.indices.toList(), order.sorted())
    }

    @Test
    fun `consecutive days never give the same Father, across the wrap too`() {
        val authors = corpus().map { it.authorEn }
        val order = DailyQuoteRepository.interleavedOrder(authors)
        for (k in order.indices) {
            val today = authors[order[k]]
            val tomorrow = authors[order[(k + 1) % order.size]]
            assertTrue("Day $k and ${k + 1} both give $today", today != tomorrow)
        }
    }

    @Test
    fun `every saying shortens cleanly for the notification`() {
        for (q in corpus()) {
            val short = q.excerpt(120)
            assertTrue(q.quoteId, short.isNotBlank() && short.length <= 122)
            assertTrue(q.quoteId, '{' !in short && '}' !in short)
        }
    }

    @Test
    fun `interleaved rotation is deterministic`() {
        val authors = corpus().map { it.authorEn }
        assertTrue(
            DailyQuoteRepository.interleavedOrder(authors)
                .contentEquals(DailyQuoteRepository.interleavedOrder(authors)),
        )
    }

    @Test
    fun `another saying is never the same Father`() {
        val quotes = corpus()
        val random = kotlin.random.Random(7)
        repeat(500) {
            val current = quotes[random.nextInt(quotes.size)]
            val next = DailyQuoteRepository.randomFrom(quotes, current, random)
            assertTrue(next.authorEn != current.authorEn)
        }
    }

    @Test
    fun `another saying falls back to a different saying when only one Father exists`() {
        val quotes = corpus().filter { it.authorEn == "Abba Poemen" }
        val current = quotes.first()
        val next = DailyQuoteRepository.randomFrom(quotes, current, kotlin.random.Random(1))
        assertTrue(next.quoteId != current.quoteId)
    }
}
