package com.sinq.app.ui.reading

import com.sinq.app.ui.strings.AmharicStrings
import org.junit.Assert.assertEquals
import org.junit.Test

class GeezCountTest {
    @Test
    fun `nothing kept yet still shows a number`() {
        assertEquals("0/፲፯", AmharicStrings.keptOf(0, 17))
        assertEquals("፫/፲፯", AmharicStrings.keptOf(3, 17))
    }
}
