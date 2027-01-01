package com.sinq.app.data

import com.sinq.app.model.ActivePlan
import com.sinq.app.model.BookVerses
import com.sinq.app.model.OwnPlan
import com.sinq.app.model.ReadingPlanContent
import com.sinq.app.model.ReadingPlanState
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class OwnPlansTest {

    private val json = Json { ignoreUnknownKeys = true }
    private fun asset(name: String) =
        listOf("src/main/assets/content/$name", "app/src/main/assets/content/$name").map(::File).first { it.isFile }.readText()

    private val verses: List<BookVerses> by lazy { json.decodeFromString(asset("reading/verses.json")) }
    private val bundled: ReadingPlanContent by lazy { json.decodeFromString(asset("reading/plans.json")) }
    private val today = LocalDate.of(2026, 12, 31)
    private val gospels = setOf("john", "mark", "luke", "matthew")

    private fun build(books: Set<String>, days: Int) = OwnPlans.build(OwnPlan("own-a", "x", books, days), verses)
    private fun keys(books: Set<String>) =
        verses.filter { it.b in books }.flatMap { b -> b.v.indices.map { "${b.b}:${it + 1}" } }

    @Test fun `every chapter is read once and in order, with no empty day`() {
        val every = verses.map { it.b }.toSet()
        listOf(gospels to 1, gospels to 7, gospels to 89, setOf("jude") to 1, every to 30, every to 400).forEach { (books, days) ->
            val plan = build(books, days)
            assertEquals(days, plan.readings.size)
            assertEquals((1..days).toList(), plan.readings.map { it.d })
            assertTrue(plan.readings.none { it.r.isEmpty() })
            assertEquals(keys(books), plan.readings.flatMap(ReadingPlanRepository::chaptersOf))
        }
    }

    @Test fun `a plan is never longer than its chapters nor empty of books`() {
        assertEquals(89, build(gospels, 500).days)
        assertEquals(1, build(gospels, 0).days)
        assertEquals(0, build(emptySet(), 10).days)
    }

    @Test fun `the verse counts cover the books the bundled plans read`() {
        val counts = verses.associate { it.b to it.v.size }
        bundled.plans.flatMap { it.readings }.flatMap { it.r }.forEach { assertTrue(it.b, it.to <= counts.getValue(it.b)) }
        assertEquals(150, counts["psalms"])
    }

    @Test fun `each step of the minutes changes them, until no step is left`() {
        val total = verses.filter { it.b in gospels }.sumOf { it.v.sum() }
        fun minutes(days: Int) = OwnPlans.minutes(build(gospels, days).versesADay)
        val less = OwnPlans.daysForMinutes(30, total, 89, up = false)!!
        val more = OwnPlans.daysForMinutes(30, total, 89, up = true)!!
        assertTrue(minutes(less) < minutes(30))
        assertTrue(minutes(more) > minutes(30))
        assertNull(OwnPlans.daysForMinutes(1, total, 89, up = true))
        assertNull(OwnPlans.daysForMinutes(89, total, 89, up = false))
    }

    @Test fun `the days step evenly and stop at both ends`() {
        assertEquals(30, OwnPlans.stepDays(29, 1000, up = true))
        assertEquals(35, OwnPlans.stepDays(30, 1000, up = true))
        assertEquals(29, OwnPlans.stepDays(30, 1000, up = false))
        assertEquals(30, OwnPlans.stepDays(33, 1000, up = false))
        assertEquals(360, OwnPlans.stepDays(390, 1000, up = false))
        assertEquals(89, OwnPlans.stepDays(85, 89, up = true).let { OwnPlans.stepDays(it!!, 89, up = true) ?: it })
        assertNull(OwnPlans.stepDays(1, 89, up = false))
    }

    @Test fun `changing a kept plan keeps its place and what was read`() {
        val read = (1..12).map { "matthew:$it" }.toSet()
        val before = ReadingPlanState(
            active = listOf(ActivePlan("gospels", "2026-12-01"), ActivePlan("psalter", "2026-12-01")),
            read = mapOf("gospels" to read), readChapters = read,
        )
        val own = OwnPlan("own-a", "x", gospels, 45)
        val plan = OwnPlans.build(own, verses)
        val after = OwnPlans.saved(before, own, plan, "gospels", today)

        assertEquals(listOf("own-a", "psalter"), after.active.map { it.planId })
        assertEquals(read, after.readFor("own-a"))
        assertEquals(read, after.readChapters)
        val due = ReadingPlanRepository.dueDay(after, plan.id, plan.readings, after.active[0].startedOn, today, plan.days)
        assertEquals(OwnPlans.firstUnread(plan, read), due)
        assertEquals(due, ReadingPlanRepository.dayOn(after.active[0].startedOn, today, plan.days))
    }

    @Test fun `a new plan begins today and saving it again does not double it`() {
        val own = OwnPlan("own-a", "x", gospels, 30)
        val once = OwnPlans.saved(ReadingPlanState(), own, OwnPlans.build(own, verses), null, today)
        val longer = own.copy(days = 60)
        val twice = OwnPlans.saved(once, longer, OwnPlans.build(longer, verses), null, today)
        assertEquals(listOf(ActivePlan("own-a", "2026-12-31")), once.active)
        assertEquals(listOf(longer), twice.own)
        assertEquals(1, twice.active.size)
    }

    @Test fun `saving a changed plan twice keeps one of it`() {
        val before = ReadingPlanState(active = listOf(ActivePlan("gospels", "2026-12-01")))
        val own = OwnPlan("own-a", "x", gospels, 45)
        val plan = OwnPlans.build(own, verses)
        val once = OwnPlans.saved(before, own, plan, "gospels", today)
        assertEquals(once, OwnPlans.saved(once, own, plan, "gospels", today))
    }

    @Test fun `a backup made before own plans existed is still accepted`() {
        val writing = Json { encodeDefaults = true }
        val data = writing.encodeToString(BackupRepository.BackupData.serializer(), BackupRepository.BackupData())
        assertTrue("own" !in data.substringAfter("\"readingPlan\""))
        val old = """{"schemaVersion":4,"checksum":"${BackupRepository.computeSha256(data)}","data":$data}"""
        assertTrue(BackupRepository.parseJson(old) != null)

        val mine = BackupRepository.BackupData(readingPlan = ReadingPlanState(own = listOf(OwnPlan("own-a", "x", gospels, 45))))
        val text = writing.encodeToString(BackupRepository.BackupData.serializer(), mine)
        val new = """{"schemaVersion":4,"checksum":"${BackupRepository.computeSha256(text)}","data":$text}"""
        assertEquals(mine, BackupRepository.parseJson(new)?.first)
    }

    @Test fun `the same books as a kept plan are refused`() {
        val content = bundled.copy(plans = bundled.plans + build(gospels, 60))
        val state = ReadingPlanState(active = listOf(ActivePlan("gospels", "2026-12-01")))
        assertEquals("gospels", ReadingPlanRepository.conflict(content, state, "own-a"))
    }
}
