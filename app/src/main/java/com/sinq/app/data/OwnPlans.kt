package com.sinq.app.data

import com.sinq.app.model.ActivePlan
import com.sinq.app.model.BookVerses
import com.sinq.app.model.OwnPlan
import com.sinq.app.model.PlanDay
import com.sinq.app.model.PlanReading
import com.sinq.app.model.ReadingPlan
import com.sinq.app.model.ReadingPlanState
import java.time.LocalDate

/**
 * The reader's own plans: the books they chose, packed into the days they chose.
 *
 * What comes out is an ordinary [ReadingPlan], so the count, the reminder, the
 * catching up and the map treat it as they treat the bundled ones. Pure; no Context.
 */
object OwnPlans {

    private const val ID_PREFIX = "own-"

    /** Never reused, and told apart between two phones when a backup is merged. */
    fun newId(now: Long = System.currentTimeMillis()): String = ID_PREFIX + now.toString(36)

    fun isOwn(planId: String): Boolean = planId.startsWith(ID_PREFIX)

    /** Chapters are never split, so a plan has at most a day for each. */
    fun chaptersIn(books: Set<String>, verses: List<BookVerses>): Int =
        verses.sumOf { if (it.b in books) it.v.size else 0 }

    /** The chosen books in the canon's order, whatever order they were tapped in. */
    fun build(own: OwnPlan, verses: List<BookVerses>): ReadingPlan {
        val units = verses.filter { it.b in own.books }
            .flatMap { book -> book.v.mapIndexed { i, count -> Chapter(book.b, i + 1, count) } }
        val days = own.days.coerceIn(minOf(1, units.size), units.size)
        return ReadingPlan(
            id = own.id,
            title = own.title,
            days = days,
            versesADay = versesADay(units.sumOf { it.verses }, days),
            readings = pack(units, days),
        )
    }

    private data class Chapter(val book: String, val chapter: Int, val verses: Int)

    /** The packing of tools/build_reading_plans.py: an even share of verses, and no empty day. */
    private fun pack(units: List<Chapter>, days: Int): List<PlanDay> {
        var left = units.sumOf { it.verses }
        var i = 0
        return (1..days).map { d ->
            val after = days - d
            val budget = left.toFloat() / (after + 1)
            val readings = mutableListOf<PlanReading>()
            var got = 0
            while (i < units.size) {
                val unit = units[i]
                // The last day takes all that is left; the others stop at their share,
                // or where one chapter must be kept for each day still to come.
                if (after > 0 && readings.isNotEmpty() &&
                    (got >= budget || got + unit.verses > budget * 1.35f || units.size - i <= after)
                ) break
                val last = readings.lastOrNull()
                if (last != null && last.b == unit.book) readings[readings.lastIndex] = last.copy(to = unit.chapter)
                else readings += PlanReading(unit.book, unit.chapter, unit.chapter)
                got += unit.verses
                i++
            }
            left -= got
            PlanDay(d, readings)
        }
    }

    private fun versesADay(verses: Int, days: Int): Int =
        if (days <= 0) 0 else maxOf(1, Math.round(verses.toFloat() / days))

    /** Eighteen words to a verse and two hundred words a minute. */
    fun minutes(versesADay: Int): Int =
        if (versesADay <= 0) 0 else maxOf(1, Math.round(versesADay * 18f / 200f))

    /**
     * The nearest number of days that makes a day longer ([up]) or shorter, or
     * null when no number of days up to [chapters] does.
     */
    fun daysForMinutes(days: Int, verses: Int, chapters: Int, up: Boolean): Int? {
        val now = minutes(versesADay(verses, days))
        val range = if (up) days - 1 downTo 1 else days + 1..chapters
        return range.firstOrNull { minutes(versesADay(verses, it)) != now }
    }

    /** One step along the days: single days for a month, then fives, tens and thirties. */
    fun stepDays(days: Int, chapters: Int, up: Boolean): Int? {
        val from = if (up) days else days - 1
        val step = when {
            from < 30 -> 1
            from < 100 -> 5
            from < 360 -> 10
            else -> 30
        }
        val next = if (up) (days / step + 1) * step else (days - 1) / step * step
        return next.coerceIn(1, maxOf(1, chapters)).takeIf { it != days }
    }

    /** The day of [plan] a reader with these chapters read would be handed. */
    fun firstUnread(plan: ReadingPlan, read: Set<String>): Int =
        plan.readings.firstOrNull { day -> ReadingPlanRepository.chaptersOf(day).any { it !in read } }?.d ?: plan.days

    /**
     * [own] kept from today, in the place of [replaces] or of its earlier self.
     *
     * What was read for the plan it replaces is still read, and today is the
     * first day not finished: rearranging a plan never puts the reader behind.
     */
    fun saved(
        st: ReadingPlanState, own: OwnPlan, plan: ReadingPlan, replaces: String?, today: LocalDate,
    ): ReadingPlanState {
        // Saved a second time, the plan it replaced is already gone.
        val from = replaces?.takeIf { st.kept(it) != null } ?: own.id
        val read = st.readFor(from)
        val kept = ActivePlan(own.id, today.minusDays(firstUnread(plan, read) - 1L).toString())
        val inPlace = st.kept(from) != null
        return st.copy(
            own = if (st.own.any { it.id == own.id }) st.own.map { if (it.id == own.id) own else it } else st.own + own,
            active = if (inPlace) st.plansKept.map { if (it.planId == from) kept else it } else st.plansKept + kept,
            activePlanId = "", startedOn = "",
            read = st.read + (own.id to read),
            redistributed = st.redistributed - from - own.id,
        )
    }
}
