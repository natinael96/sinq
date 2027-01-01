package com.sinq.app.ui

import com.sinq.app.model.CommunionPlan
import com.sinq.app.model.CommunionPrayer
import com.sinq.app.model.CommunionStep
import com.sinq.app.model.EveningReview
import com.sinq.app.model.KidaseLine
import com.sinq.app.model.KidaseText
import com.sinq.app.ui.devotion.AFTER_RECEIVING
import com.sinq.app.ui.devotion.BEFORE_RECEIVING
import com.sinq.app.ui.devotion.COMMUNION_TEXT
import com.sinq.app.ui.devotion.communionPrayer
import com.sinq.app.ui.devotion.RopeCount
import com.sinq.app.ui.devotion.nextKnot
import com.sinq.app.ui.kidase.office
import com.sinq.app.ui.reading.mapBookName
import com.sinq.app.ui.strings.AmharicStrings
import com.sinq.app.ui.strings.EnglishStrings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class DevotionTest {

    private val json = Json { ignoreUnknownKeys = true }
    private fun asset(path: String) = listOf("src/main/assets/$path", "app/src/main/assets/$path").map(::File).first { it.exists() }

    @Test
    fun `the offices of the liturgy are named in Amharic`() {
        assertEquals("ካህን", office(KidaseLine(who = KidaseLine.PRIEST)))
        assertEquals("ዲያቆን", office(KidaseLine(who = KidaseLine.DEACON)))
        assertEquals("ሕዝብ", office(KidaseLine(who = KidaseLine.PEOPLE)))
        assertEquals("ንፍቅ ካህን", office(KidaseLine(who = KidaseLine.PRIEST, assist = true)))
        assertEquals(null, office(KidaseLine()))
    }

    @Test
    fun `the reading bar says only the count`() {
        assertEquals("3/9", EnglishStrings.contentsAt(3, 9))
        assertEquals("፩/፻፶", AmharicStrings.contentsAt(1, 150))
    }

    @Test
    fun `a book on the map goes by its whole name without the word every book has`() {
        mapOf(
            "ኦሪት ዘፍጥረት" to "ዘፍጥረት", "መጽሐፈ ኢያሱ ወልደ ነዌ" to "ኢያሱ", "መጽሐፈ ዜና መዋዕል ካልዕ" to "፪ ዜና መዋዕል",
            "መጽሐፈ መቃብያን ሣልስ" to "፫ መቃብያን", "መጽሐፈ ዕዝራ ሱቱኤል" to "ዕዝራ ሱቱኤል", "መኃልየ መኃልይ ዘሰሎሞን" to "መኃልየ መኃልይ",
            "ሰቆቃወ ኤርምያስ" to "ሰቆቃወ ኤርምያስ", "የማቴዎስ ወንጌል" to "ማቴዎስ", "የሐዋርያት ሥራ" to "የሐዋርያት ሥራ",
            "1ኛ ወደ ቆሮንቶስ ሰዎች" to "፩ ቆሮንቶስ", "3ኛ የዮሐንስ መልእክት" to "፫ ዮሐንስ", "የዮሐንስ ራዕይ" to "የዮሐንስ ራዕይ", "መዝሙረ ዳዊት" to "መዝሙረ ዳዊት",
        ).forEach { (name, short) -> assertEquals(short, mapBookName(name)) }
    }

    @Test
    fun `no two books share a name on the map but the two of Esther`() {
        val names = json.parseToJsonElement(asset("content/bible/am-1980/meta.json").readText()).jsonObject["books"]!!.jsonArray
            .map { mapBookName(it.jsonObject["name"]!!.jsonPrimitive.content) }
        assertEquals(listOf("አስቴር"), names.groupBy { it }.filterValues { it.size > 1 }.keys.toList())
    }

    @Test
    fun `a finished rope begins again at its first knot`() {
        assertEquals(1, nextKnot(0))
        assertEquals(41, nextKnot(40))
        assertEquals(1, nextKnot(41))
    }

    @Test
    fun `a held volume button is one knot and two presses are two`() {
        assertEquals(true, RopeCount.isNewPress(1, 2_000))
        assertEquals(false, RopeCount.isNewPress(1, 2_050))
        assertEquals(false, RopeCount.isNewPress(0, 2_100))
        // Once letting go has been heard, even the pause before a held button repeats is no new press.
        assertEquals(true, RopeCount.isNewPress(1, 2_200))
        for (held in 2_700L..4_000L step 50) assertEquals(false, RopeCount.isNewPress(1, held))
        assertEquals(false, RopeCount.isNewPress(0, 4_020))
        assertEquals(true, RopeCount.isNewPress(-1, 4_100))
    }

    @Test
    fun `the review belongs to one evening, which runs past midnight`() {
        val day = LocalDate.of(2026, 12, 31)
        assertEquals(day, EveningReview.dayAt(LocalDateTime.of(2027, 1, 1, 0, 30)))
        assertEquals(day.plusDays(1), EveningReview.dayAt(LocalDateTime.of(2027, 1, 1, 4, 0)))
        val kept = EveningReview(day.toString(), done = 2, notes = mapOf(0 to "a"))
        assertEquals(kept, kept.forDay(day))
        assertEquals(EveningReview("2027-01-01"), kept.forDay(day.plusDays(1)))
    }

    @Test
    fun `a new Communion keeps the arrangement and not what was finished`() {
        val friday = LocalDate.of(2027, 1, 1)
        val sunday = LocalDate.of(2027, 1, 3)
        val first = CommunionPlan().forDay(friday)
        assertEquals(sunday, first.date)
        assertEquals(2, first.daysLeft(friday))
        val arranged = first.copy(off = setOf(CommunionStep.EVE), done = setOf(CommunionStep.CONFESSION)).moveHour(CommunionStep.FAST, -2)
        assertEquals(CommunionStep.FAST, arranged.next)
        assertEquals(arranged, arranged.forDay(sunday))
        val after = arranged.forDay(sunday.plusDays(1))
        assertEquals(sunday.plusDays(7), after.date)
        assertEquals(emptySet<CommunionStep>(), after.done)
        assertEquals(setOf(CommunionStep.EVE), after.off)
        assertEquals(22, after.hourOf(CommunionStep.FAST))
    }

    @Test
    fun `an hour stops at its limits`() {
        var plan = CommunionPlan()
        repeat(20) { plan = plan.moveHour(CommunionStep.EVE, 1) }
        assertEquals(22, plan.hourOf(CommunionStep.EVE))
        assertFalse(plan.canMoveHour(CommunionStep.EVE, 1))
        assertTrue(plan.canMoveHour(CommunionStep.EVE, -1))
        assertEquals(null, plan.hourOf(CommunionStep.THANKS))
    }

    @Test
    fun `an arranged plan is read back as it was written`() {
        val plan = CommunionPlan("2027-01-03", setOf(CommunionStep.EVE), setOf(CommunionStep.FAST), prayers = setOf(CommunionPrayer.ROPE)).moveHour(CommunionStep.LITURGY, 1)
        assertEquals(plan, json.decodeFromString(CommunionPlan.serializer(), json.encodeToString(CommunionPlan.serializer(), plan)))
    }

    @Test
    fun `the prayers of Communion are found in both editions with their rubrics apart`() {
        listOf("am" to "ቍርባኑን ከመቀበል አስቀድሞ", "ge" to "ወእምቅድመ ተመጥዎ ቍርባን").forEach { (edition, opening) ->
            val text = json.decodeFromString(KidaseText.serializer(), asset("content/kidase/$edition/$COMMUNION_TEXT.json").readText())
            val before = communionPrayer(text, BEFORE_RECEIVING)
            assertEquals(3, before.size)
            assertTrue(before.first().first.startsWith(opening))
            assertTrue(before.drop(1).all { it.first.isEmpty() && it.second.isNotEmpty() })
            val after = communionPrayer(text, AFTER_RECEIVING)
            assertEquals(2, after.size)
            assertTrue(after.first().first.isNotEmpty())
        }
        assertTrue(asset("content/books/6d3aa579d6.json").exists())
    }
}
