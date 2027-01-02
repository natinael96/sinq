package com.sinq.app.widget

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.sinq.app.MainActivity
import com.sinq.app.R
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.WidgetLook
import com.sinq.app.stringsFor
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.strings.Strings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** የጸሎት ሰዓት: the prayer of this hour and the next, with the sun or the moon on its way past them. */
class PrayerClockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context)
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in REFRESH_ACTIONS) refresh(context) else super.onReceive(context, intent)
    }
    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(refreshIntent(context))
    }

    private fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        if (manager.getAppWidgetIds(ComponentName(context, javaClass)).isEmpty()) return
        val pending = goAsync()
        Thread {
            try {
                // Re-read after starting the worker: removal must not leave a repeating alarm.
                val ids = manager.getAppWidgetIds(ComponentName(context, javaClass))
                if (ids.isEmpty()) return@Thread
                val s = stringsFor(runBlocking { SettingsRepository.language(context).first() })
                val look = SettingsRepository.widgetLookBlocking(context)
                ids.forEach { id ->
                    manager.updateAppWidget(
                        id, sized(manager.getAppWidgetOptions(id), 250, 110) { w, h -> views(context, s, look, LocalTime.now(), w, h) },
                    )
                }
                if (manager.getAppWidgetIds(ComponentName(context, javaClass)).isNotEmpty()) schedule(context)
            } catch (error: Exception) {
                Log.w("PrayerClockWidget", "Could not refresh clock", error)
            } finally { pending.finish() }
        }.start()
    }

    /** Non-wakeup refresh, every five minutes: as far as the sun moves in less could not be seen. */
    @SuppressLint("ScheduleExactAlarm")
    private fun schedule(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val next = (System.currentTimeMillis() / STEP_MS + 1) * STEP_MS
        val operation = refreshIntent(context)
        if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) {
            try { alarm.setExact(AlarmManager.RTC, next, operation); return }
            catch (_: SecurityException) { /* Access may have been revoked since the check. */ }
        }
        alarm.set(AlarmManager.RTC, next, operation)
    }

    private fun refreshIntent(context: Context) = PendingIntent.getBroadcast(context, 0,
        Intent(context, PrayerClockWidgetProvider::class.java).setAction(ACTION_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    companion object {
        const val EXTRA_OPEN_CLOCK = "openPrayerClock"
        private const val STEP_MS = 5 * 60_000L
        private const val ACTION_OPEN = "com.sinq.app.widget.OPEN_PRAYER_CLOCK"
        private const val ACTION_REFRESH = "com.sinq.app.widget.REFRESH_PRAYER_CLOCK"
        private val REFRESH_ACTIONS = setOf(ACTION_REFRESH, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED, Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)

        /** Narrower than this there is no room for the next prayer beside the one of this hour. */
        private const val WIDE_DP = 220

        internal fun views(context: Context, s: Strings, look: WidgetLook, time: LocalTime, width: Int, height: Int): RemoteViews {
            val scale = context.resources.configuration.fontScale
            val wide = width >= WIDE_DP * scale
            val views = RemoteViews(context.packageName, if (wide) R.layout.widget_prayer_clock else R.layout.widget_prayer_clock_small)
            val current = PrayerClock.current(time)
            val next = PrayerClock.next(time)
            val name = if (s.isAmharic) current.fullAmharic else current.english
            val nextName = if (s.isAmharic) next.shortAmharic else next.english
            val at = clockTime(current.hour * 60, s.isAmharic)
            val nextAt = clockTime(next.hour * 60, s.isAmharic)
            val pen = Lettering(context, R.font.abba_garima)

            val nameWidth = if (wide) width - 36 - (110 * scale).toInt() else width - 20
            val lettered = pen.fitting(name, listOf(25f, 23f, 21f, 19f, 17f, 15f, 13f), nameWidth.coerceAtLeast(60), 60, 1)
            views.setImageViewBitmap(R.id.prayer_clock_name, lettered.trimmed())
            views.setViewVisibility(R.id.prayer_clock_time, if (look.clockTime) View.VISIBLE else View.GONE)
            if (wide) {
                // ሌሊት ፱ ሰዓት is its own hour, and is not said twice.
                views.setTextViewText(R.id.prayer_clock_sub, at.takeIf { it != name }.orEmpty())
                views.setTextViewText(R.id.prayer_clock_next, nextAt.takeIf { it != nextName }.orEmpty())
                views.setViewVisibility(R.id.prayer_clock_next, if (look.clockTime) View.GONE else View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.prayer_clock_next_label, if (look.clockTime) View.GONE else View.VISIBLE)
            }

            views.setTextViewText(R.id.prayer_clock_next_label, "${s.hoursNext} $nextName")

            val arcWidth = if (wide) width - 36 else width - 20
            val room = if (wide) height - 28 - (50 * scale).toInt() else height - 24 - (52 * scale).toInt()
            views.setViewVisibility(R.id.prayer_clock_arc, if (room < 28) View.GONE else View.VISIBLE)
            if (room >= 28) {
                views.setImageViewBitmap(R.id.prayer_clock_arc, arc(time, arcWidth, room.coerceAtMost(arcWidth / 2 + 10), context.resources.displayMetrics.density))
            }
            views.setContentDescription(R.id.prayer_clock_root, "$name, $at. ${s.hoursNext} $nextName, $nextAt")
            views.setOnClickPendingIntent(R.id.prayer_clock_root, PendingIntent.getActivity(context, 0,
                Intent(context, MainActivity::class.java).apply {
                    action = ACTION_OPEN
                    putExtra(MainActivity.EXTRA_SKIP_INTRO, true)
                    putExtra(EXTRA_OPEN_CLOCK, true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            return views
        }

        private fun arc(time: LocalTime, width: Int, height: Int, density: Float): Bitmap {
            val bitmap = createBitmap((width * density).toInt(), (height * density).toInt())
            val canvas = Canvas(bitmap)
            canvas.scale(density, density)
            val gold = 0xFFE0BC65.toInt()
            val side = 17f
            val ground = height - 8f
            // A low card gives the height to the arc, and draws the light in closer.
            val rise = ground - minOf(side, height * 0.3f)
            fun x(t: Float) = side + (width - 2 * side) * (1 - cos(PI * t).toFloat()) / 2
            fun y(t: Float) = ground - rise * sin(PI * t).toFloat()
            fun way(to: Float) = Path().apply {
                moveTo(x(0f), y(0f))
                for (i in 1..60) lineTo(x(to * i / 60), y(to * i / 60))
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
            fun line(path: Path, color: Int, thick: Float) {
                paint.style = Paint.Style.STROKE; paint.color = color; paint.strokeWidth = thick
                canvas.drawPath(path, paint)
            }
            fun disc(cx: Float, cy: Float, r: Float, color: Int) {
                paint.style = Paint.Style.FILL; paint.color = color
                canvas.drawCircle(cx, cy, r, paint)
            }
            val now = PrayerClock.along(time)
            line(way(1f), 0x38FFFFFF, 1.6f)
            line(way(now), gold, 2.4f)
            for (i in 0..4) {
                val t = i / 4f
                // The one the light stands on is hidden by it.
                if (abs(t - now) < 0.045f) continue
                disc(x(t), y(t), 4f, if (t < now) gold else 0xFF8FA99C.toInt())
                if (t > now) disc(x(t), y(t), 2.7f, 0xFF0E3B31.toInt())
            }
            val cx = x(now)
            val cy = y(now)
            val glow = minOf(side, maxOf(cy, 9f))
            paint.shader = RadialGradient(cx, cy, glow, 0x8CE0BC65.toInt(), 0x00E0BC65, Shader.TileMode.CLAMP)
            disc(cx, cy, glow, Color.WHITE)
            paint.shader = null
            if (!PrayerClock.isNight(time)) disc(cx, cy, 6.5f, 0xFFF4D584.toInt())
            else canvas.withTranslation(cx, cy) {
                val full = Path().apply { addCircle(0f, 0f, 8f, Path.Direction.CW) }
                val bite = Path().apply { addCircle(4.4f, -4.4f, 6.6f, Path.Direction.CW) }
                full.op(bite, Path.Op.DIFFERENCE)
                paint.style = Paint.Style.FILL; paint.color = 0xFFF7F1DC.toInt()
                drawPath(full, paint)
            }
            return bitmap
        }
    }
}
