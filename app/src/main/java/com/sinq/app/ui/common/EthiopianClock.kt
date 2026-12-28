package com.sinq.app.ui.common

import com.sinq.app.ui.reading.geezNumeral

/**
 * A time of day as it is said: in Amharic counted from dawn and dusk — six in
 * the morning is ጧት ፲፪ ሰዓት — and in English on the ordinary clock.
 */
fun clockTime(minuteOfDay: Int, amharic: Boolean): String {
    val hour = minuteOfDay / 60 % 24
    val minute = minuteOfDay % 60
    if (!amharic) return ordinaryTime(minuteOfDay)
    val part = when (hour) {
        in 0..5 -> "ሌሊት"
        in 6..11 -> "ጧት"
        in 12..16 -> "ቀን"
        in 17..18 -> "ምሽት"
        else -> "ማታ"
    }
    val said = geezNumeral((hour + 5) % 12 + 1)
    return if (minute == 0) "$part $said ሰዓት" else "$part $said:${geezNumeral(minute)}"
}

/** "6:30 AM", which stands beside the Ethiopian time where six hours could be mistaken. */
fun ordinaryTime(minuteOfDay: Int): String {
    val hour = minuteOfDay / 60 % 24
    return "${(hour + 11) % 12 + 1}:${(minuteOfDay % 60).toString().padStart(2, '0')} ${if (hour < 12) "AM" else "PM"}"
}
