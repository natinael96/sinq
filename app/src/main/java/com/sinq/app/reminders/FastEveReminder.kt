package com.sinq.app.reminders

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.sinq.app.MainActivity
import com.sinq.app.R
import com.sinq.app.data.FastingCalendar
import com.sinq.app.data.Language
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.applyNotificationTimeout
import com.sinq.app.stringsFor
import com.sinq.app.ui.common.EthiopianDate
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The next evening, six o'clock, before a fast begins, strictly after [now]. */
internal fun nextFastEve(now: LocalDateTime): Pair<LocalDateTime, FastingCalendar.Fast>? {
    val year = EthiopianDate.from(now.toLocalDate()).year
    return (year..year + 1).flatMap { FastingCalendar.fastsOf(it) }
        .map { it.start.minusDays(1).atTime(18, 0) to it }
        // ጾመ ገሃድ falls inside ጾመ ነቢያት; on its eve one is already fasting.
        .filter { (at, fast) -> at.isAfter(now) && FastingCalendar.fastOn(at.toLocalDate()).let { it == null || it.key == fast.key } }
        .minByOrNull { it.first }
}

/** One quiet notification on the evening before a fast. Off until it is asked for. */
object FastEveScheduler {
    private const val REQUEST_CODE = 9700

    @SuppressLint("MissingPermission")
    fun sync(context: Context, enabled: Boolean) = ReminderDispatchGate.locked {
        val am = context.getSystemService(AlarmManager::class.java)
        val pending = pendingIntent(context)
        am.cancel(pending)
        if (!enabled) return@locked
        val at = nextFastEve(LocalDateTime.now())?.first ?: return@locked
        // A few minutes either way do not matter here, so no exact alarm is asked for.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pending)
    }

    private fun pendingIntent(context: Context) = PendingIntent.getBroadcast(
        context, REQUEST_CODE, Intent(context, FastEveReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class FastEveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try {
                runBlocking {
                    if (!SettingsRepository.fastEveReminder(context).first()) return@runBlocking
                    post(context)
                    FastEveScheduler.sync(context, true)
                }
            } finally {
                pending.finish()
            }
        }.start()
    }

    private suspend fun post(context: Context) {
        val tomorrow = LocalDate.now().plusDays(1)
        val fast = FastingCalendar.fastOn(tomorrow)?.takeIf { it.start == tomorrow } ?: return
        val language = SettingsRepository.language(context).first()
        val s = stringsFor(language)
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, s.fastEveTitle, NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            context, NotificationIds.FAST_EVE,
            Intent(context, MainActivity::class.java).putExtra("route", "fasting")
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(
            NotificationIds.FAST_EVE,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(s.fastBeginsTomorrow(if (language == Language.ENGLISH) fast.nameEn else fast.nameAm))
                .setContentText(s.fastingDays(fast.days))
                .setAutoCancel(true)
                .setContentIntent(open)
                .applyNotificationTimeout(context)
                .build(),
        )
    }

    private companion object {
        const val CHANNEL = "fast_eve"
    }
}
