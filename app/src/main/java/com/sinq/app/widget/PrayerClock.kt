package com.sinq.app.widget

import java.time.LocalTime

/** Prayer dial times, deliberately independent of personal notification schedules. */
internal data class ClockHour(val id: String, val number: String, val amharic: String, val english: String, val hour: Int) {
    /** The name by itself, as it is said of an hour still to come. */
    val shortAmharic: String get() = amharic.removePrefix(PRAYER)

    /** The name as the prayer's own page has it. The night watches are named for their time. */
    val fullAmharic: String get() = if (id in NIGHT_WATCHES) amharic else PRAYER + shortAmharic

    private companion object {
        const val PRAYER = "ጸሎተ "
        val NIGHT_WATCHES = setOf("midnight", "veil")
    }
}

internal object PrayerClock {
    val hours = listOf(
        ClockHour("morning", "፩", "ጸሎተ ነግህ", "Morning", 6),
        ClockHour("terce", "፪", "ሠለስት", "Terce", 9),
        ClockHour("sext", "፫", "ቀትር", "Sext", 12),
        ClockHour("none", "፬", "ተሰዓት", "None", 15),
        ClockHour("vespers", "፭", "ሰርክ", "Vespers", 18),
        ClockHour("compline", "፮", "ንዋም", "Compline", 21),
        ClockHour("midnight", "፯", "መንፈቀ ሌሊት", "Midnight", 0),
        ClockHour("veil", "፰", "ሌሊት ፱ ሰዓት", "Night ninth hour", 3),
    )
    fun current(time: LocalTime): ClockHour = hours.filter { it.hour <= time.hour }.maxBy { it.hour }
    fun next(time: LocalTime): ClockHour = hours[(hours.indexOf(current(time)) + 1) % hours.size]

    /** The sun's way runs from six in the morning to six in the evening, the moon's through the rest. */
    fun isNight(time: LocalTime): Boolean = time.hour < 6 || time.hour >= 18

    /** How far along its way the sun or the moon is. */
    fun along(time: LocalTime): Float = ((time.hour * 60 + time.minute + 18 * 60) % (12 * 60)) / (12 * 60f)
}
