package com.sinq.app.model

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * One evening's review, የዕለቱ ምርመራ: how many of its four parts are finished and
 * what was noted beside them. Only the present evening is kept; the notes are
 * for the prayer and are gone when the next day's begins.
 */
@Serializable
data class EveningReview(
    val day: String = "",
    val done: Int = 0,
    val notes: Map<Int, String> = emptyMap(),
) {
    fun forDay(today: LocalDate): EveningReview = if (day == today.toString()) this else EveningReview(today.toString())

    companion object {
        const val PARTS = 4

        /** The evening runs past midnight: until four it is still the day before. */
        fun dayAt(now: LocalDateTime): LocalDate = now.minusHours(4).toLocalDate()
    }
}

/** What stands on the way to Holy Communion, in its order. Names are stored; do not rename. */
enum class CommunionStep { CONFESSION, EVE, FAST, LITURGY, THANKS }

/** A prayer or page a step opens. Names are stored; do not rename. */
enum class CommunionPrayer(val step: CommunionStep, val route: String, val chosen: Boolean = false) {
    CONFESSION_PREP(CommunionStep.CONFESSION, "confessionPrep", true),
    PSALM_50(CommunionStep.CONFESSION, "psalter?section=49", true),
    PSALM_129(CommunionStep.CONFESSION, "psalter?section=128"),
    VESPERS(CommunionStep.EVE, "reading/vespers", true),
    COMPLINE(CommunionStep.EVE, "reading/compline", true),
    REVIEW(CommunionStep.EVE, "review"),
    ROPE(CommunionStep.EVE, "rope"),
    BEFORE(CommunionStep.LITURGY, "communionPrayer?after=false", true),
    AFTER(CommunionStep.LITURGY, "communionPrayer?after=true", true),
    MELKIE(CommunionStep.LITURGY, "book/6d3aa579d6", true),
    LITURGY_TEXT(CommunionStep.LITURGY, "kidase"),
    MORNING(CommunionStep.LITURGY, "reading/morning"),
    PSALM_102(CommunionStep.THANKS, "psalter?section=101", true),
    WUDASE(CommunionStep.THANKS, "wudase", true),
    JOURNAL(CommunionStep.THANKS, "journal"),
}

/**
 * The preparation for Holy Communion as this person has arranged it. [hours] are
 * counted from the midnight that begins the eve, so 24 is the midnight between
 * the two days.
 */
@Serializable
data class CommunionPlan(
    val day: String = "",
    val off: Set<CommunionStep> = emptySet(),
    val done: Set<CommunionStep> = emptySet(),
    val hours: Map<CommunionStep, Int> = emptyMap(),
    val prayers: Set<CommunionPrayer> = CommunionPrayer.entries.filterTo(mutableSetOf()) { it.chosen },
) {
    /** The arrangement stays; the day and what was finished belong to one Communion only. */
    fun forDay(today: LocalDate): CommunionPlan {
        val kept = runCatching { LocalDate.parse(day) }.getOrNull()
        if (kept != null && !kept.isBefore(today)) return this
        return copy(day = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).toString(), done = emptySet())
    }

    /** Only once [forDay] has given it one. */
    val date: LocalDate get() = LocalDate.parse(day)

    fun daysLeft(today: LocalDate): Int = ChronoUnit.DAYS.between(today, date).toInt()

    val steps: List<CommunionStep> get() = CommunionStep.entries.filter { it !in off }

    val next: CommunionStep? get() = steps.firstOrNull { it !in done }

    fun prayersOf(step: CommunionStep): List<CommunionPrayer> = CommunionPrayer.entries.filter { it.step == step && it in prayers }

    fun hourOf(step: CommunionStep): Int? = HOURS[step]?.let { (first, range) -> (hours[step] ?: first).coerceIn(range) }

    fun moveHour(step: CommunionStep, by: Int): CommunionPlan {
        val now = hourOf(step) ?: return this
        return copy(hours = hours + (step to (now + by).coerceIn(HOURS.getValue(step).second)))
    }

    fun canMoveHour(step: CommunionStep, by: Int): Boolean = hourOf(step)?.let { it + by in HOURS.getValue(step).second } == true

    companion object {
        /** The hour a step begins with, and how early and late it may be put. */
        private val HOURS = mapOf(
            CommunionStep.EVE to (18 to 16..22),
            CommunionStep.FAST to (24 to 18..28),
            CommunionStep.LITURGY to (30 to 27..33),
        )
    }
}
