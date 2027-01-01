package com.sinq.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SayingSpeakerTest {
    private fun said(quote: String, author: String = "Abba Elias") = DailyQuote(
        day = 1, dayGeez = "፩", authorEn = author, authorAm = "", quote = quote, quoteId = "1",
    ).withoutSpeaker()

    @Test
    fun `the Father's own words lose the opening that names him`() {
        assertEquals("What can sin do? Don't fear.", said("Abba Elias, the minister, said, 'What can sin do? Don't fear.'"))
        assertEquals("Be still.", said("He also said, 'Be still.'"))
        assertEquals("Be still.", said("Abba Elias said \"Be still.\""))
    }

    @Test
    fun `a story, another speaker or an unfinished quotation is left whole`() {
        listOf(
            "Abba Daniel said, 'Abba Elias kept silence.'",
            "Abba Elias said, 'Who is it?' and the brother said, 'It is I.'",
            "Abba Elias said, 'Be still.' Then he wept.",
            "A brother asked Abba Elias, 'What shall I do?'",
            "Abba Elias said to Abba Poemen, 'Be still.'",
        ).forEach { assertEquals(it, said(it)) }
    }
}
