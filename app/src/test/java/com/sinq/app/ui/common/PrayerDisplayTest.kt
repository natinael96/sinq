package com.sinq.app.ui.common

import com.sinq.app.data.Language
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PrayerDisplayTest {

    @Test
    fun `hours are named in Amharic`() {
        assertEquals("ጸሎተ ነግህ", PrayerDisplay.hourName("morning"))
        assertEquals("ነግህ", PrayerDisplay.hourName("morning", compact = true))
        assertEquals("ጸሎተ ሠለስት", PrayerDisplay.hourName("hour_terce"))
        assertEquals("ሌሊት ፱ ሰዓት", PrayerDisplay.hourName("veil"))
        assertEquals("የኔ ሰዓት", PrayerDisplay.hourName("custom_1", rawName = "የኔ ሰዓት"))
    }

    /** The rule in AGENTS.md: the English app names the hours in Amharic too. */
    @Test
    fun `the English words hold no English name of an hour`() {
        val file = listOf("src/main/java/com/sinq/app/ui/strings/EnglishStrings.kt", "app/src/main/java/com/sinq/app/ui/strings/EnglishStrings.kt")
            .map(::File).first { it.isFile }
        val names = Regex("Morning Prayer|Terce|Sext|Vespers|Compline|Midnight|Veil|\\b(3rd|6th|9th|11th) Hour")
        val found = file.readLines().filter { names.containsMatchIn(it.substringAfter('=', it)) }
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun `fastName returns appropriate formatting for language modes`() {
        // Weekly fast
        assertEquals("Wednesday Fast", PrayerDisplay.fastName(null, null, isWeeklyWednesday = true, isWeeklyFriday = false, mode = Language.ENGLISH))
        assertEquals("ጾመ ድህነት (ረቡዕ)", PrayerDisplay.fastName(null, null, isWeeklyWednesday = true, isWeeklyFriday = false, mode = Language.AMHARIC))

        // Seasonal fast
        val am = "ጾመ ነቢያት"
        val en = "Fast of the Prophets"
        assertEquals(en, PrayerDisplay.fastName(am, en, isWeeklyWednesday = false, isWeeklyFriday = false, mode = Language.ENGLISH))
        assertEquals(am, PrayerDisplay.fastName(am, en, isWeeklyWednesday = false, isWeeklyFriday = false, mode = Language.AMHARIC))
    }
}
