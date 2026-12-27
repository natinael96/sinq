package com.sinq.app.data

import com.sinq.app.model.ReadingPlanContent
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the generated plans against the bundled Bible: every reading must
 * point at a real book and a chapter that exists, and each plan must cover the
 * corpus exactly once — a gap means a book silently never read, a duplicate
 * means a day wasted re-reading.
 */
class ReadingPlanDataTest {

    private val json = Json { ignoreUnknownKeys = true }
    private fun find(vararg rel: String): File =
        rel.map(::File).firstOrNull { it.isFile }
            ?: rel.map { File("app/$it") }.first { it.isFile }

    private val content: ReadingPlanContent by lazy {
        json.decodeFromString(find("src/main/assets/content/reading/plans.json").readText())
    }

    /** slug → chapter count, straight from the bundled canon. */
    private val chapters: Map<String, Int> by lazy {
        val canon = json.parseToJsonElement(
            find("src/main/assets/content/bible/canon.json").readText(),
        ).let { kotlinx.serialization.json.Json.parseToJsonElement(it.toString()) }
        val meta = kotlinx.serialization.json.Json.parseToJsonElement(
            find("src/main/assets/content/bible/am-1980/meta.json").readText(),
        ).let { it as kotlinx.serialization.json.JsonObject }
        val byId = (meta["books"] as kotlinx.serialization.json.JsonArray).associate { b ->
            val o = b as kotlinx.serialization.json.JsonObject
            o["id"].toString().trim('"') to o["chapters"].toString().trim('"').toInt()
        }
        (canon as kotlinx.serialization.json.JsonArray).mapNotNull { c ->
            val o = c as kotlinx.serialization.json.JsonObject
            val id = o["id"].toString().trim('"')
            val slug = o["slug"].toString().trim('"')
            byId[id]?.let { slug to it }
        }.toMap()
    }

    @Test
    fun `the first three tracks are present`() {
        val ids = content.plans.map { it.id }.toSet()
        assertTrue("annual missing", "annual" in ids)
        assertTrue("half missing", "half" in ids)
        assertTrue("psalter missing", "psalter" in ids)
    }

    @Test
    fun `the annual track is a year and the half track is six months`() {
        assertEquals(360, content.plans.first { it.id == "annual" }.days)
        assertEquals(180, content.plans.first { it.id == "half" }.days)
    }

    @Test
    fun `every reading points at a real book and an existing chapter`() {
        for (plan in content.plans) {
            for (day in plan.readings) {
                for (r in day.r) {
                    val max = chapters[r.b]
                    assertTrue("${plan.id} day ${day.d}: unknown book '${r.b}'", max != null)
                    assertTrue("${plan.id} day ${day.d}: ${r.b} ${r.c}..${r.to} out of range (max $max)",
                        r.c in 1..max!! && r.to in r.c..max)
                }
            }
        }
    }

    @Test
    fun `each track covers its own corpus exactly once`() {
        for (plan in content.plans) {
            val seen = mutableListOf<Pair<String, Int>>()
            for (day in plan.readings) for (r in day.r) for (c in r.chapters) seen += r.b to c
            val dupes = seen.groupingBy { it }.eachCount().filterValues { it > 1 }
            assertTrue("${plan.id} repeats ${dupes.keys.take(3)}", dupes.isEmpty())
            assertEquals("${plan.id} chapter total", CHAPTERS[plan.id], seen.size)
        }
    }

    @Test
    fun `the reading tracks read the whole canon, the Gospels and the Psalter included`() {
        // The plan used to skip the New Testament, because the ግጻዌ carries most
        // of it, and the Psalter, because it is prayed in the hours. That made
        // it a supplement: someone who finished it had still never read Matthew
        // straight through. It reads everything now, and overlapping the day's
        // ግጻዌ is the accepted cost.
        for (plan in content.plans.filter { it.id in WHOLE }) {
            val books = plan.readings.flatMap { day -> day.r.map { it.b } }.toSet()
            assertTrue("${plan.id}: the Psalter is missing", "psalms" in books)
            assertTrue("${plan.id}: Matthew is missing", "matthew" in books)
            assertTrue("${plan.id}: Revelation is missing", "revelation" in books)
        }
    }

    @Test
    fun `the psalter track is one psalm a day, all 150`() {
        val psalter = content.plans.first { it.id == "psalter" }
        assertEquals(150, psalter.days)
        assertEquals(150, psalter.readings.size)
        psalter.readings.forEachIndexed { i, day ->
            assertEquals("day ${day.d} is not a single reading", 1, day.r.size)
            val r = day.r.single()
            assertEquals("day ${day.d} is not from the Psalter", "psalms", r.b)
            // A psalm is a unit of prayer, never split and never doubled up.
            assertEquals("day ${day.d} spans more than one psalm", r.c, r.to)
            assertEquals("psalms are out of order", i + 1, r.c)
        }
    }

    @Test
    fun `day numbers run 1 to N with no gaps`() {
        for (plan in content.plans) {
            assertEquals(plan.id, (1..plan.days).toList(), plan.readings.map { it.d })
        }
    }

    @Test
    fun `no day is punishingly long`() {
        // A day that runs far past its budget is where people quit.
        //
        // Measured in verses, which is what the plans are packed by and what a
        // reader feels: ten of the shortest psalms are a lighter day than two
        // chapters of ኦሪት. A chapter is never split, so one long chapter alone
        // is as short as its day can be.
        for (plan in content.plans) {
            val perDay = plan.readings.map { day -> day.r.sumOf { r -> r.chapters.sumOf { verses.getValue(r.b to it) } } }
            val average = perDay.average()
            plan.readings.zip(perDay).forEach { (day, n) ->
                assertTrue(
                    "${plan.id} day ${day.d} has $n verses, over 3x the ${"%.0f".format(average)} average",
                    n <= average * 3 || day.r.sumOf { it.chapterCount } == 1,
                )
            }
        }
    }

    @Test
    fun `the plans already in readers' hands have not moved`() {
        // Someone is on day 214 of these. If this fails, the plan was repacked:
        // give the new packing a new id instead.
        val shipped = content.plans.filter { it.id in setOf("annual", "half", "psalter") }
        val said = shipped.joinToString("\n") { plan ->
            plan.id + plan.readings.joinToString("|") { day -> day.r.joinToString(",") { "${it.b}:${it.c}-${it.to}" } }
        }
        assertEquals(FINGERPRINT, said.hashCode())
    }

    @Test
    fun `the plan declares that it carries the day's gitsawe`() {
        assertTrue(content.plans.all { it.withGitsawe })
    }

    /** (book, chapter) → how many verses it has. */
    private val verses: Map<Pair<String, Int>, Int> by lazy {
        val dir = listOf("src/main", "app/src/main").map { File("$it/assets/content/bible/am-1980/books") }.first { it.isDirectory }
        dir.listFiles()!!.flatMap { file ->
            val slug = file.nameWithoutExtension.substringAfter('-').let { if (it.startsWith("psalms")) "psalms" else it }
            val book = Json.parseToJsonElement(file.readText()) as kotlinx.serialization.json.JsonObject
            (book["chapters"] as kotlinx.serialization.json.JsonArray).mapIndexed { i, c ->
                (slug to i + 1) to ((c as kotlinx.serialization.json.JsonObject)["verses"] as kotlinx.serialization.json.JsonArray).size
            }
        }.toMap()
    }

    private companion object {
        val WHOLE = setOf("annual", "half", "two-year")

        /** The year and the six months predate the books only two-year has. */
        val CHAPTERS = mapOf(
            "annual" to 1188, "half" to 1188, "two-year" to 1610, "psalter" to 150, "psalter-month" to 150,
            "gospels" to 89, "acts" to 28, "epistles" to 121, "new-testament" to 260,
            "torah" to 187, "prophets" to 250, "wisdom" to 121, "kufale-enoch" to 74, "tobit-ezra" to 213,
        )
        const val FINGERPRINT = 1073404909
    }
}
