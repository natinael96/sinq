package com.sinq.app.ui.psalter

import org.junit.Assert.assertEquals
import org.junit.Test

class PsalterModeTest {

    @Test
    fun `the edition last read in is the one reopened`() {
        PsalterMode.entries.forEach { assertEquals(it, PsalterMode.of(it.name)) }
    }

    @Test
    fun `nothing stored, or something unknown, opens in amharic`() {
        assertEquals(PsalterMode.AMHARIC, PsalterMode.of(""))
        assertEquals(PsalterMode.AMHARIC, PsalterMode.of("LATIN"))
    }
}
