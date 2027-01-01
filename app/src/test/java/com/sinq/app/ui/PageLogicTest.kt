package com.sinq.app.ui

import com.sinq.app.model.HabitSchedule
import com.sinq.app.model.Section
import com.sinq.app.reminders.nextFastEve
import com.sinq.app.ui.common.CopyFormat
import com.sinq.app.ui.common.Passage
import com.sinq.app.ui.common.PassageFormat
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.common.contentsMatch
import com.sinq.app.ui.common.movedTo
import com.sinq.app.ui.common.ordinaryTime
import com.sinq.app.ui.customize.prayingMinutes
import com.sinq.app.ui.home.SayingPart
import com.sinq.app.ui.home.sayingParts
import com.sinq.app.ui.reading.hourGroups
import com.sinq.app.ui.reading.shortBookName
import com.sinq.app.ui.settings.alongTheDay
import com.sinq.app.ui.settings.minuteAlong
import com.sinq.app.ui.settings.nextRing
import com.sinq.app.ui.settings.releaseHistory
import com.sinq.app.ui.settings.stepFive
import com.sinq.app.ui.settings.tappedMinute
import com.sinq.app.ui.settings.versionLabel
import com.sinq.app.ui.strings.EnglishStrings
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The small rules the redesigned pages stand on. */
class PageLogicTest {

    @Test
    fun `contents are found by either numeral or by name`() {
        assertTrue(contentsMatch("", 7, null))
        assertTrue(contentsMatch("11", 118, null))
        assertFalse(contentsMatch("18", 118, null))
        assertTrue(contentsMatch("፳", 23, null))
        assertTrue(contentsMatch("ሰላም", 1, "ሠላም ለኪ"))
        assertFalse(contentsMatch("ሰላም", 1, null))
    }

    @Test
    fun `the Ethiopian clock stands six hours from the ordinary one`() {
        assertEquals("ጧት ፲፪ ሰዓት", clockTime(6 * 60, true))
        assertEquals("ጧት ፲፪:፴", clockTime(6 * 60 + 30, true))
        assertEquals("ቀን ፮ ሰዓት", clockTime(12 * 60, true))
        assertEquals("ሌሊት ፮ ሰዓት", clockTime(0, true))
        assertEquals("12:00 AM", ordinaryTime(0))
        assertEquals("6:05 PM", ordinaryTime(18 * 60 + 5))
    }

    @Test
    fun `the line of the day runs from dawn to dawn`() {
        assertEquals(0f, alongTheDay(6 * 60))
        assertEquals(0.25f, alongTheDay(12 * 60))
        assertEquals(0.5f, alongTheDay(18 * 60))
        assertEquals(0.75f, alongTheDay(0))
        for (minute in 0 until 1440 step 15) assertEquals(minute, minuteAlong(alongTheDay(minute)))
        // A finger past either end stays on the line.
        assertEquals(6 * 60, minuteAlong(-0.3f))
        assertEquals(5 * 60 + 45, minuteAlong(1.4f))
    }

    @Test
    fun `a screen reader asking for later is never taken back`() {
        for (minute in 0 until 1440 step 5) assertEquals(minute, minuteAlong(alongTheDay(minute), step = 5))
        assertEquals(5 * 60 + 55, minuteAlong(1f, step = 5))
    }

    @Test
    fun `a tap close to an hour of prayer means that hour`() {
        val prayers = listOf(6 * 60, 12 * 60, 18 * 60)
        assertEquals(12 * 60, tappedMinute(alongTheDay(12 * 60 + 30), prayers))
        assertEquals(13 * 60, tappedMinute(alongTheDay(13 * 60), prayers))
        assertEquals(13 * 60, tappedMinute(alongTheDay(13 * 60), emptyList()))
    }

    @Test
    fun `the buttons land on fives and go round midnight`() {
        assertEquals(0, stepFive(23 * 60 + 55, true))
        assertEquals(23 * 60 + 55, stepFive(0, false))
        assertEquals(10, stepFive(7, true))
        assertEquals(5, stepFive(7, false))
        assertEquals(60, stepFive(55, true))
    }

    @Test
    fun `a reminder rings later today, or on its next day`() {
        val monday = LocalDateTime.of(2026, 12, 28, 10, 0)
        val daily = HabitSchedule(HabitSchedule.Kind.WEEKLY, (1..7).toSet())
        assertEquals(monday.withHour(18), nextRing(daily, 18 * 60, monday))
        assertEquals(monday.plusDays(1).withHour(6), nextRing(daily, 6 * 60, monday))
        // A minute that is now has already rung.
        assertEquals(monday.plusDays(1), nextRing(daily, 10 * 60, monday))
        assertNull(nextRing(daily.copy(days = emptySet()), 600, monday))
    }

    @Test
    fun `a one-time reminder is due on its date and never again`() {
        val once = HabitSchedule(HabitSchedule.Kind.ONCE, anchor = "2027-01-07")
        assertTrue(once.isDueOn(LocalDate.of(2027, 1, 7)))
        assertEquals(LocalDate.of(2027, 1, 7), once.nextDueOnOrAfter(LocalDate.of(2026, 12, 28)))
        assertNull(once.nextDueOnOrAfter(LocalDate.of(2027, 1, 8)))
        assertNull(once.copy(anchor = "").nextDueOnOrAfter(LocalDate.of(2027, 1, 8)))
    }

    @Test
    fun `the eve of a fast is the evening before it begins, and always ahead`() {
        var at = LocalDateTime.of(2026, 9, 11, 0, 0)
        repeat(8) {
            val (eve, fast) = nextFastEve(at)!!
            assertTrue(eve.isAfter(at))
            assertEquals(18, eve.hour)
            assertEquals(fast.start, eve.toLocalDate().plusDays(1))
            at = eve
        }
    }

    private fun section(type: String, number: Int? = null, part: String? = null, verses: List<String> = listOf("a")) =
        Section(id = "$type$number$part", type = type, number = number, title = "", part = part, verses = verses)

    @Test
    fun `an hour is grouped as it is prayed`() {
        val s = EnglishStrings
        assertEquals(
            listOf(s.openingGroup, s.psalmsGroup, s.psalmsGroup, s.gospelTag, s.closingGroup),
            hourGroups(listOf(section("prayer"), section("psalm", 1), section("psalm", 2), section("gospel"), section("prayer")), s),
        )
        assertEquals(listOf("ክፍል ፩"), hourGroups(listOf(section("psalm", 1, "ክፍል ፩")), s))
    }

    @Test
    fun `the length of a prayer is told in whole minutes, never none`() {
        assertEquals(1, prayingMinutes(emptyList()))
        assertEquals(2, prayingMinutes(listOf(section("psalm", 1, verses = List(24) { "one two three four five six seven eight nine ten" }))))
    }

    @Test
    fun `a book is named in a few letters`() {
        assertEquals("ዘፍጥ", shortBookName("ኦሪት ዘፍጥረት", "ዘፍጥ"))
        assertEquals("፩ሳሙኤ", shortBookName("መጽሐፈ ሳሙኤል ቀዳማዊ", "መጽሐፈ ሳ"))
        assertEquals("ሱቱኤል", shortBookName("መጽሐፈ ዕዝራ ሱቱኤል", "መጽሐፈ ዕ"))
    }

    @Test
    fun `an explanation is taken off the page and kept with its word`() {
        assertEquals(
            listOf(SayingPart("He fell to "), SayingPart("accidie", "listlessness"), SayingPart(".")),
            sayingParts("He fell to accidie {listlessness}."),
        )
        assertEquals(listOf(SayingPart("Be still")), sayingParts("Be still"))
    }

    @Test
    fun `a moved row takes the other's place`() {
        val rows = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), rows.movedTo("a", "c"))
        assertEquals(listOf("d", "a", "b", "c"), rows.movedTo("d", "a"))
        assertEquals(rows, rows.movedTo("x", "a"))
        assertEquals(rows, rows.movedTo("a", "x"))
    }

    @Test
    fun `a version is written in either numeral`() {
        assertEquals("፩.፲፩", versionLabel("1.11.0", true))
        assertEquals("፩.0.፪", versionLabel("1.0.2", true))
        assertEquals("1.10.1", versionLabel("1.10.1", false))
        assertTrue(releaseHistory.all { r -> r.version.split('.').all { it.toIntOrNull() != null } })
    }

    @Test
    fun `a long passage is halved without losing a word`() {
        val verses = Passage((1..5).map { it to "verse $it" }, citation = "x")
        val two = PassageFormat.halves(verses)
        assertEquals(2, two.size)
        assertEquals(verses.verses, two.flatMap { it.verses })
        assertTrue(two.all { it.verses.isNotEmpty() && it.citation == "x" })

        val lone = Passage(listOf(3 to "የመጀመሪያው። ሁለተኛው። ሦስተኛው።"))
        val parts = PassageFormat.halves(lone)
        assertEquals("የመጀመሪያው። ሁለተኛው። ሦስተኛው።", parts.joinToString(" ") { PassageFormat.body(it, CopyFormat(verseNumbers = false)) })
        assertEquals(listOf(3, null), parts.map { it.verses.single().first })

        assertEquals(1, PassageFormat.halves(Passage(listOf(1 to "no break here"))).size)
        // A long last verse still leaves something on each side.
        assertTrue(PassageFormat.halves(Passage(listOf(1 to "a", 2 to "b".repeat(90)))).all { it.verses.isNotEmpty() })
    }
}
