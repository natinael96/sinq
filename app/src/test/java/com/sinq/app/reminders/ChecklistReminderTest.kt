package com.sinq.app.reminders

import com.sinq.app.model.ChecklistItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ChecklistReminderTest {
    private val first = ChecklistItem("ጸሎት", scheduledHour = "06:00", hasReminder = true)
    private val second = ChecklistItem("ንባብ", scheduledHour = "18:00", hasReminder = true)
    private val day = LocalDate.of(2026, 12, 26)
    private val six = LocalTime.of(6, 0)

    @Test
    fun `removing a task leaves the alarm of the next one alone`() {
        val before = ChecklistReminderScheduler.armed("e", listOf(first, second))
        val after = ChecklistReminderScheduler.armed("e", listOf(second))
        assertEquals(setOf(ChecklistReminderScheduler.taskId("e", first)), before.keys - after.keys)
        assertEquals(emptySet<String>(), after.keys - before.keys)
    }

    @Test
    fun `a finished or silent task is not armed`() {
        val items = listOf(first.copy(isDone = true), second.copy(hasReminder = false))
        assertEquals(emptySet<String>(), ChecklistReminderScheduler.armed("e", items).keys)
    }

    @Test
    fun `a task still ahead rings on its day`() {
        assertEquals(
            day.atTime(six),
            ChecklistReminderScheduler.nextRing(day, six, day.atTime(1, 0), day.atTime(5, 0)),
        )
    }

    @Test
    fun `a task written after its hour rings the next morning`() {
        assertEquals(
            day.plusDays(1).atTime(six),
            ChecklistReminderScheduler.nextRing(day, six, day.atTime(20, 0), day.atTime(21, 0)),
        )
    }

    @Test
    fun `a task that has rung does not ring again`() {
        assertNull(ChecklistReminderScheduler.nextRing(day, six, day.atTime(5, 0), day.atTime(7, 0)))
        assertNull(ChecklistReminderScheduler.nextRing(day, six, day.atTime(20, 0), day.plusDays(1).atTime(7, 0)))
    }
}
