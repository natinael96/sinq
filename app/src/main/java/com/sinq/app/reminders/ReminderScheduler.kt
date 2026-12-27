package com.sinq.app.reminders

import androidx.core.net.toUri
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.sinq.app.MainActivity
import com.sinq.app.data.ModesRepository
import com.sinq.app.model.ReminderEntry
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Derives the alarm schedule from the active mode (PLAN.md §8.3–8.4).
 * Chain pattern: each alarm fires once; AlarmReceiver schedules the entry's
 * next occurrence. Uses setAlarmClock for true alarm-clock behaviour: exact and
 * doze-exempt — via USE_EXACT_ALARM on 13+ and SCHEDULE_EXACT_ALARM (capped at
 * API 32, auto-granted there) on 12/12L.
 */
object ReminderScheduler {

    private val scheduleMutex = Mutex()

    const val EXTRA_ENTRY_ID = "entryId"
    const val EXTRA_HOUR_ID = "hourId"
    const val EXTRA_HOUR_NAME = "hourName"
    const val EXTRA_SNOOZE = "snooze"
    const val EXTRA_SNOOZE_COUNT = "snooze_count"

    /** Stands where an hour id would in an alarm set only to be heard. */
    const val TEST_ID = "test"

    /**
     * Schedule a one-shot alarm for the same hour, as far ahead as the reader
     * asked for in ማንቂያ. [count] is how many times this hour has been postponed
     * already; it rides in the intent so it survives the process dying between
     * one ring and the next. Returns when the alarm will come back.
     */
    fun snooze(context: Context, hourId: String, hourName: String, count: Int = 1): LocalDateTime {
        val minutes = com.sinq.app.data.SettingsRepository.snoozeMinutesBlocking(context)
        val at = LocalDateTime.now().plusMinutes(minutes.toLong())
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.sinq.app.SNOOZE"
            data = "agpeya://snooze/$hourId".toUri()
            putExtra(EXTRA_ENTRY_ID, "snooze_$hourId")
            putExtra(EXTRA_HOUR_ID, hourId)
            putExtra(EXTRA_HOUR_NAME, hourName)
            putExtra(EXTRA_SNOOZE, true)
            putExtra(EXTRA_SNOOZE_COUNT, count)
        }
        val pi = PendingIntent.getBroadcast(
            context, "snooze_$hourId".hashCode(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        arm(context, at, pi)
        return at
    }

    /**
     * Ring once in a minute, by the road every prayer alarm takes, so that what
     * is proved is the thing itself. Returns when it will ring.
     */
    fun test(context: Context): LocalDateTime {
        val at = LocalDateTime.now().plusMinutes(1)
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.sinq.app.TEST"
            data = "agpeya://test".toUri()
            putExtra(EXTRA_ENTRY_ID, TEST_ID)
            putExtra(EXTRA_HOUR_ID, TEST_ID)
        }
        arm(
            context, at,
            PendingIntent.getBroadcast(
                context, TEST_ID.hashCode(), intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        return at
    }

    /**
     * Checks whether exact alarms can be scheduled on Android 12+ (API 31+).
     */
    fun canScheduleExact(context: Context): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val am = context.getSystemService(AlarmManager::class.java)
            am?.canScheduleExactAlarms() == true
        } else {
            true
        }
    }

    /** Next fire time for an entry, strictly after [now]. */
    fun nextOccurrence(entry: ReminderEntry, now: LocalDateTime): LocalDateTime? {
        if (entry.days.isEmpty()) return null
        for (offset in 0..7L) {
            val date = now.toLocalDate().plusDays(offset)
            if (date.dayOfWeek.value !in entry.days) continue
            val candidate = date.atTime(entry.hour, entry.minute)
            if (candidate.isAfter(now)) return candidate
        }
        return null
    }

    /** Cancel everything previously scheduled, then schedule the active mode's enabled entries. */
    suspend fun rescheduleAll(context: Context, hourNames: Map<String, String>) =
        scheduleMutex.withLock {
        val app = context.applicationContext
        val alarmManager = app.getSystemService(AlarmManager::class.java)

        for (id in ModesRepository.scheduledIds(app)) {
            pendingIntent(app, id, null, null, create = false)?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }

        val state = ModesRepository.current(app)
        // A snooze is armed under its own id, keyed by the hour, and was never
        // written into scheduledIds — so the loop above could not reach one. It
        // outlived the mode being switched and the entry being deleted, and the
        // old hour rang anyway, half an hour after the reader had moved on.
        cancelSnoozes(app, alarmManager, state.modes.flatMap { m -> m.entries.map { it.hourId } })

        val active = state.activeMode ?: return ModesRepository.setScheduledIds(app, emptySet())
        val now = LocalDateTime.now()
        val scheduled = mutableSetOf<String>()

        for (entry in active.entries) {
            if (!entry.enabled) continue
            // Hidden hours don't ring: hourNames is built from the visible hours.
            if (entry.hourId !in hourNames) continue
            val at = nextOccurrence(entry, now) ?: continue
            scheduleAt(app, entry, hourNames[entry.hourId] ?: entry.hourId, at)
            scheduled += entry.id
        }
        ModesRepository.setScheduledIds(app, scheduled)
    }

    /**
     * Drop any snooze still pending for these hours.
     *
     * Looked up with NO_CREATE so a hour that has no snooze costs nothing and
     * none is conjured into being by the asking.
     */
    private fun cancelSnoozes(context: Context, alarmManager: AlarmManager, hourIds: List<String>) {
        for (hourId in hourIds.distinct()) {
            val pi = PendingIntent.getBroadcast(
                context,
                "snooze_$hourId".hashCode(),
                Intent(context, AlarmReceiver::class.java).apply {
                    action = "com.sinq.app.SNOOZE"
                    data = "agpeya://snooze/$hourId".toUri()
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
            ) ?: continue
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    /** Schedule one entry's next occurrence — used by the chain after a fire. */
    suspend fun scheduleNext(context: Context, entry: ReminderEntry, hourName: String): Boolean =
        scheduleMutex.withLock {
        // A mode switch, toggle, retime or hidden-hour edit may have completed
        // while this broadcast was waiting. Schedule from current state, never
        // from the stale entry carried by the receiver.
        val current = ModesRepository.current(context).activeMode
            ?.entries?.firstOrNull { it.id == entry.id && it.enabled }
            ?: return@withLock false
        val visible = com.sinq.app.data.HoursRepository.visibleHours(context)
            .any { it.id == current.hourId }
        if (!visible) return@withLock false
        val at = nextOccurrence(current, LocalDateTime.now()) ?: return@withLock false
        scheduleAt(context, current, hourName, at)
        true
    }

    private fun scheduleAt(
        context: Context,
        entry: ReminderEntry,
        hourName: String,
        at: LocalDateTime,
    ) {
        arm(context, at, pendingIntent(context, entry.id, entry.hourId, hourName, create = true)!!)
    }

    private fun arm(context: Context, at: LocalDateTime, pi: PendingIntent) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val triggerAt = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val showPi = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Respect SCHEDULE_EXACT_ALARM on Android 12+; fall back to inexact when not granted.
        if (canScheduleExact(context)) {
            try {
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showPi), pi)
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    private fun pendingIntent(
        context: Context,
        entryId: String,
        hourId: String?,
        hourName: String?,
        create: Boolean,
    ): PendingIntent? {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.sinq.app.REMINDER"
            data = "agpeya://reminder/$entryId".toUri()
            putExtra(EXTRA_ENTRY_ID, entryId)
            if (hourId != null) putExtra(EXTRA_HOUR_ID, hourId)
            if (hourName != null) putExtra(EXTRA_HOUR_NAME, hourName)
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or
            (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE)
        return PendingIntent.getBroadcast(context, entryId.hashCode(), intent, flags)
    }
}
