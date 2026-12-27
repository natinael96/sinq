package com.sinq.app.data

import com.sinq.app.model.SynaxariumManifest
import com.sinq.app.model.SynaxariumMonth
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards the bundled ስንክሳር: every month decodes and the totals hold. */
class SynaxariumDataTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val dir: File? =
        listOf("src/main/assets/content/sinksar", "app/src/main/assets/content/sinksar")
            .map(::File).firstOrNull { it.isDirectory }

    @Test
    fun `all 13 months of both editions decode with the expected totals`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        val manifestFile = File(dir!!, "manifest.json")
        val manifest: SynaxariumManifest =
            json.decodeFromString(manifestFile.readText())
        assertEquals(13, manifest.months.size)
        assertEquals(listOf("am", "ge", "en"), manifest.editions.map { it.code })

        var days = 0
        var entries = 0
        for (m in 1..13) {
            val month: SynaxariumMonth = json.decodeFromString(File(dir, "am-$m.json").readText())
            assertEquals(m, month.month)
            days += month.days.size
            entries += month.days.sumOf { it.entries.size }
            assertTrue("month $m has days", month.days.isNotEmpty())
            // The manifest drives the month list; if it disagrees with the file
            // a month advertises a day the reader cannot open.
            assertEquals(
                "manifest day count for month $m",
                manifest.months.first { it.month == m }.days,
                month.days.size,
            )
        }
        // The whole fixed-calendar book: twelve months of thirty days plus all
        // six of ጳጉሜን — the synaxarium keeps the leap day whatever the year does.
        assertEquals(366, days)
        assertEquals(1084, entries)

        // The Ge'ez edition covers the same year, built from its own scan.
        var geezDays = 0
        var geezEntries = 0
        for (m in 1..13) {
            val month: SynaxariumMonth = json.decodeFromString(File(dir, "ge-$m.json").readText())
            geezDays += month.days.size
            geezEntries += month.days.sumOf { it.entries.size }
        }
        assertEquals(366, geezDays)
        assertEquals(1084, geezEntries)

        // The English edition covers all 366 days
        var enDays = 0
        var enEntries = 0
        for (m in 1..13) {
            val month: SynaxariumMonth = json.decodeFromString(File(dir, "en-$m.json").readText())
            enDays += month.days.size
            enEntries += month.days.sumOf { it.entries.size }
        }
        assertEquals(366, enDays)
        assertEquals(1390, enEntries)
    }

    /**
     * Bookmarks point at an entry id, so two entries sharing one in the same day
     * would make a bookmark on either light up on both.
     */
    @Test
    fun `entry ids are unique within their day`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        for (edition in listOf("am", "ge", "en")) {
            for (m in 1..13) {
                val month: SynaxariumMonth =
                    json.decodeFromString(File(dir!!, "$edition-$m.json").readText())
                for (day in month.days) {
                    val ids = day.entries.map { it.id }
                    assertEquals(
                        "$edition month $m day ${day.day} repeats an entry id",
                        ids.distinct().size,
                        ids.size,
                    )
                }
            }
        }
    }

    /**
     * A month must cover 1..n with no gap and no repeat: a duplicate shadows a
     * day, and a hole leaves the reader on that date with nothing at all.
     */
    @Test
    fun `every month covers its days exactly once`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        for (m in 1..13) {
            val month: SynaxariumMonth = json.decodeFromString(File(dir!!, "am-$m.json").readText())
            val dayNumbers = month.days.map { it.day }
            assertEquals("month $m has duplicate days", dayNumbers.distinct().size, dayNumbers.size)
            assertEquals(
                "month $m skips a day",
                (1..dayNumbers.size).toList(),
                dayNumbers.sorted(),
            )
        }
    }

    @Test
    fun `Meskerem 1 has commemorations with text`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        val meskerem: SynaxariumMonth = json.decodeFromString(File(dir!!, "am-1.json").readText())
        val day1 = meskerem.days.first { it.day == 1 }
        assertTrue(day1.entries.isNotEmpty())
        assertTrue("first entry has narrative text", day1.entries.first().text.length > 50)
        assertTrue("the day carries its own heading", day1.header.startsWith("ስንክሳር ዘወርኀ") || day1.header.startsWith("ስንክሳር፡ዘወርኀ"))
    }

    @Test
    fun `arke hymns carry traditional liturgical punctuation with semicolons and periods`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        val meskerem: SynaxariumMonth = json.decodeFromString(File(dir!!, "am-1.json").readText())
        val arke = meskerem.days.first().entries.first().arke
        org.junit.Assert.assertNotNull("Meskerem 1 entry 0 has arke", arke)
        assertTrue("Arke carries traditional semicolon line breaks", arke!!.contains("፤"))
        assertTrue("Arke ends with full stop", arke.endsWith("።"))
    }

    @Test
    fun `synaxarium narrative paragraphs preserve Ethiopic manuscript wordspace and punctuation`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        val meskeremAm: SynaxariumMonth = json.decodeFromString(File(dir!!, "am-1.json").readText())
        val meskeremGe: SynaxariumMonth = json.decodeFromString(File(dir!!, "ge-1.json").readText())
        val amText = meskeremAm.days.first().entries.first().paragraphs.first().text
        val geText = meskeremGe.days.first().entries.first().paragraphs.first().text
        assertTrue("Amharic text preserves wordspace ፡", amText.contains("፡"))
        assertTrue("Amharic text preserves period ።", amText.contains("።"))
        assertTrue("Ge'ez text preserves wordspace ፡", geText.contains("፡"))
        assertTrue("Ge'ez text preserves period ።", geText.contains("።"))
    }

    @Test
    fun `formatSinksarText toggles word-space colon while preserving sentence and clause punctuation`() {
        val original = "፩፡አንድ፡አምላክ፡በሆነ፡በአብ፡በወልድ፡በመንፈስ፡ቅዱስ፡ስም፤ ይህን፡መጽሐፍ፡እንጀምራለን።"
        assertEquals(original, com.sinq.app.ui.gitsawe.formatSinksarText(original, liturgicalPunctuation = true))

        val formatted = com.sinq.app.ui.gitsawe.formatSinksarText(original, liturgicalPunctuation = false)
        assertEquals(
            "፩ አንድ አምላክ በሆነ በአብ በወልድ በመንፈስ ቅዱስ ስም፤ ይህን መጽሐፍ እንጀምራለን።",
            formatted,
        )
        assertTrue("Contains semicolon ፤", formatted.contains("፤"))
        assertTrue("Contains period ።", formatted.contains("።"))
        assertTrue("Colon ፡ removed", !formatted.contains("፡"))
    }

    private fun days(edition: String) = (1..13).flatMap { m ->
        json.decodeFromString<SynaxariumMonth>(File(dir!!, "$edition-$m.json").readText())
            .days.map { "$edition $m-${it.day}" to it }
    }

    /** The two books were once merged line by line and each printed pieces of the other. */
    @Test
    fun `each edition is in its own language`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        val foreign = mapOf(
            "am" to setOf("ውእቱ", "ወእምዝ", "ወሶበ", "ወይቤሎ", "ምስሌነ", "ኀቤሁ"),
            "ge" to setOf("ነው", "ነበር", "ናቸው", "ስለዚህ", "እንዲህ", "ከዚህም"),
        )
        for ((edition, words) in foreign) for ((where, day) in days(edition)) {
            day.entries.flatMap { it.paragraphs }.forEach { p ->
                val found = p.text.split('፡', '።', '፤', '፣', ' ').firstOrNull { it in words }
                org.junit.Assert.assertNull("$where paragraph ${p.n} has $found", found)
            }
        }
    }

    @Test
    fun `no hymn is printed twice in a day`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        for (edition in listOf("am", "ge")) for ((where, day) in days(edition)) {
            val stanzas = day.entries.flatMap { it.arke?.split("\n").orEmpty() }
            assertEquals(where, stanzas.distinct(), stanzas)
        }
    }

    @Test
    fun `the Amharic day carries its feasts and closing reading`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        val all = days("am").map { it.second }
        assertTrue(all.count { it.feasts.isNotEmpty() } >= 360)
        assertTrue(all.count { it.monthly.isNotEmpty() } >= 350)
        assertTrue(all.count { it.readings.isNotEmpty() } >= 340)
    }

    /** An id an entry used to have must not also be another entry's id that day. */
    @Test
    fun `earlier ids lead to one entry`() {
        org.junit.Assume.assumeTrue(dir != null && File(dir, "manifest.json").exists())
        for (edition in listOf("am", "ge")) for ((where, day) in days(edition)) {
            val ids = day.entries.flatMap { listOf(it.id) + it.was }
            assertEquals(where, ids.distinct(), ids)
        }
    }
}
