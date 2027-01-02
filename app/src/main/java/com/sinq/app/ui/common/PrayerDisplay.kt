package com.sinq.app.ui.common

import com.sinq.app.data.Language

/** Names of the canonical hours and the fasts, as the pages show them. */
object PrayerDisplay {

    /**
     * The name of an hour: "ጸሎተ ነግህ", or "ነግህ" when [compact].
     *
     * Always in Amharic, in the English app too. These are the names the prayers go by in
     * the Church, and "Terce" or "Sext" would be the names of another rite's hours.
     */
    fun hourName(hourId: String, rawName: String = "", compact: Boolean = false): String {
        val name = when (hourId.removePrefix("hour_")) {
            "morning" -> "ነግህ"
            "terce" -> "ሠለስት"
            "sext" -> "ቀትር"
            "none" -> "ተሰዓት"
            "vespers" -> "ሰርክ"
            "compline" -> "ንዋም"
            "midnight" -> "መንፈቀ ሌሊት"
            "veil" -> return "ሌሊት ፱ ሰዓት"
            else -> return rawName.ifBlank { hourId }
        }
        return if (compact) name else "ጸሎተ $name"
    }

    fun fastName(
        seasonalNameAm: String?,
        seasonalNameEn: String?,
        isWeeklyWednesday: Boolean,
        isWeeklyFriday: Boolean,
        mode: Language = Language.AMHARIC,
    ): String? {
        if (seasonalNameAm != null) {
            val en = seasonalNameEn ?: seasonalNameAm
            return when (mode) {
                Language.ENGLISH -> en
                Language.AMHARIC -> seasonalNameAm
            }
        }
        if (isWeeklyWednesday) {
            return when (mode) {
                Language.ENGLISH -> "Wednesday Fast"
                Language.AMHARIC -> "ጾመ ድህነት (ረቡዕ)"
            }
        }
        if (isWeeklyFriday) {
            return when (mode) {
                Language.ENGLISH -> "Friday Fast"
                Language.AMHARIC -> "ጾመ ድህነት (ዓርብ)"
            }
        }
        return null
    }

    fun fastName(
        date: java.time.LocalDate,
        mode: Language = Language.AMHARIC,
    ): String? {
        val seasonal = com.sinq.app.data.FastingCalendar.fastOn(date)
        val isWed = date.dayOfWeek == java.time.DayOfWeek.WEDNESDAY && com.sinq.app.data.FastingCalendar.isWeeklyFastDay(date)
        val isFri = date.dayOfWeek == java.time.DayOfWeek.FRIDAY && com.sinq.app.data.FastingCalendar.isWeeklyFastDay(date)
        return fastName(
            seasonalNameAm = seasonal?.nameAm,
            seasonalNameEn = seasonal?.nameEn,
            isWeeklyWednesday = isWed,
            isWeeklyFriday = isFri,
            mode = mode,
        )
    }
}
