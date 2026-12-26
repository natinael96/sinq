package com.sinq.app.model

import com.sinq.app.widget.DailyQuoteWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyQuoteTextTest {
    private fun saying(text: String) = DailyQuote(1, "፩", "Abba Or", "አባ ኦር", text, "1")

    @Test
    fun `glosses leave no braces and no double space`() {
        assertEquals(
            "He was beset by accidie, and prayed.",
            saying("He was beset by accidie {despondency, listlessness}, and prayed.").plainText(),
        )
    }

    @Test
    fun `a short saying is given whole`() {
        assertEquals("Seek God.", saying("Seek God.").excerpt(120))
    }

    @Test
    fun `a long saying stops at the end of a sentence`() {
        assertEquals(
            "The first sentence ends here. …",
            saying("The first sentence ends here. The second one is far too long to fit.").excerpt(45),
        )
    }

    @Test
    fun `a sentence too long to fit is cut between words`() {
        val out = saying("word ".repeat(80)).excerpt(52)
        assertTrue(out.endsWith("word …"))
        assertTrue(out.length <= 54)
    }

    @Test
    fun `the name follows the language and falls back`() {
        assertEquals("አባ ኦር", saying("x").author(amharic = true))
        assertEquals("Abba Or", saying("x").author(amharic = false))
        assertEquals("Abba Or", saying("x").copy(authorAm = "").author(amharic = true))
    }

    @Test
    fun `a taller widget shows more of the saying`() {
        assertEquals(5, DailyQuoteWidgetProvider.bodyLines(0))
        assertTrue(DailyQuoteWidgetProvider.bodyLines(110) < DailyQuoteWidgetProvider.bodyLines(250))
        assertEquals(1, DailyQuoteWidgetProvider.bodyLines(40))
    }
}
