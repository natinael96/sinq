package com.sinq.app.widget

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalTime

class PrayerClockTest {
    @Test fun `every hour changes exactly at the dial boundary`() {
        PrayerClock.hours.forEach { hour ->
            assertEquals(hour, PrayerClock.current(LocalTime.of(hour.hour, 0)))
            assertNotEquals(hour, PrayerClock.current(LocalTime.of(hour.hour, 0).minusMinutes(1)))
        }
    }
    @Test fun `night ninth hour lasts until six`() {
        assertEquals("midnight", PrayerClock.current(LocalTime.of(2, 59)).id)
        assertEquals("veil", PrayerClock.current(LocalTime.of(3, 0)).id)
        assertEquals("veil", PrayerClock.current(LocalTime.of(5, 59)).id)
        assertEquals("compline", PrayerClock.current(LocalTime.of(23, 59)).id)
    }
    @Test fun `the sun rises and sets at six and the moon takes the night`() {
        assertEquals(0f, PrayerClock.along(LocalTime.of(6, 0)), 0f)
        assertEquals(0.5f, PrayerClock.along(LocalTime.NOON), 0f)
        assertEquals(0f, PrayerClock.along(LocalTime.of(18, 0)), 0f)
        assertEquals(0.5f, PrayerClock.along(LocalTime.MIDNIGHT), 0f)
        assertTrue(PrayerClock.along(LocalTime.of(5, 59)) > 0.99f)
        assertFalse(PrayerClock.isNight(LocalTime.of(6, 0)))
        assertTrue(PrayerClock.isNight(LocalTime.of(18, 0)))
        assertTrue(PrayerClock.isNight(LocalTime.of(5, 59)))
    }
    @Test fun `each prayer is followed by the next through the whole day`() {
        assertEquals("sext", PrayerClock.next(LocalTime.of(9, 20)).id)
        assertEquals("midnight", PrayerClock.next(LocalTime.of(22, 0)).id)
        assertEquals("veil", PrayerClock.next(LocalTime.of(0, 40)).id)
        assertEquals("morning", PrayerClock.next(LocalTime.of(4, 0)).id)
    }
    @Test fun `a prayer is named in full now and shortly when it is still to come`() {
        val terce = PrayerClock.current(LocalTime.of(9, 0))
        assertEquals("ጸሎተ ሠለስት", terce.fullAmharic)
        assertEquals("ሠለስት", terce.shortAmharic)
        assertEquals("ነግህ", PrayerClock.current(LocalTime.of(6, 0)).shortAmharic)
        assertEquals("መንፈቀ ሌሊት", PrayerClock.current(LocalTime.of(0, 0)).fullAmharic)
    }
    @Test fun `all eight destinations have unique reader ids and numerals`() {
        assertEquals(8, PrayerClock.hours.map { it.id }.toSet().size)
        assertEquals(8, PrayerClock.hours.map { it.number }.toSet().size)
    }
}
