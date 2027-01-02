package com.sinq.app.widget

import com.sinq.app.model.DailyQuote
import com.sinq.app.model.withoutSpeaker
import com.sinq.app.model.author
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.Layout
import android.view.View
import android.widget.RemoteViews
import com.sinq.app.MainActivity
import com.sinq.app.R
import com.sinq.app.data.DailyQuoteRepository
import com.sinq.app.data.Language
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.WidgetLook
import com.sinq.app.reminders.DailyQuoteReceiver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * የአበው ምክር home-screen and lock-screen widget.
 * Refreshes daily at midnight and on date/time/timezone/locale broadcasts.
 */
class DailyQuoteWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                    ?: AppWidgetManager.getInstance(context).getAppWidgetIds(componentOf(context))
                refreshAsync(context, ids)
            }
            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED -> {
                val id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) refreshAsync(context, intArrayOf(id))
            }
            in REFRESH_ACTIONS -> {
                refreshAsync(context, AppWidgetManager.getInstance(context).getAppWidgetIds(componentOf(context)))
            }
            else -> super.onReceive(context, intent)
        }
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(dayRefreshIntent(context))
        super.onDisabled(context)
    }

    private fun refreshAsync(context: Context, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        Thread {
            try {
                val manager = AppWidgetManager.getInstance(context)
                ids.forEach { id ->
                    manager.updateAppWidget(id, render(context, manager, id))
                }
                scheduleDayRefresh(context)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun render(context: Context, manager: AppWidgetManager, id: Int): RemoteViews {
        val quote = DailyQuoteRepository.quoteForBlocking(context, LocalDate.now())
        val amharic = runCatching { runBlocking { SettingsRepository.language(context).first() } }.getOrDefault(Language.AMHARIC) != Language.ENGLISH
        val look = SettingsRepository.widgetLookBlocking(context)
        return sized(manager.getAppWidgetOptions(id), 180, 110) { w, h -> views(context, quote, amharic, look, w, h) }
    }

    @SuppressLint("MissingPermission")
    private fun scheduleDayRefresh(context: Context) {
        val next = LocalDateTime.now().toLocalDate().plusDays(1).atStartOfDay().plusSeconds(5)
        val triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = dayRefreshIntent(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    private fun dayRefreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REFRESH_REQUEST_CODE,
        Intent(context, DailyQuoteWidgetProvider::class.java).setAction(ACTION_DAY_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        private const val ACTION_DAY_REFRESH = "com.sinq.app.widget.DAILY_QUOTE_DAY_REFRESH"
        private const val REQUEST_CODE = 9601
        private const val REFRESH_REQUEST_CODE = 9602

        private val REFRESH_ACTIONS = setOf(
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
            ACTION_DAY_REFRESH,
        )

        internal fun views(context: Context, quote: DailyQuote, amharic: Boolean, look: WidgetLook, width: Int, height: Int): RemoteViews {
            val views = cardViews(context, look.cards, R.layout.widget_daily_quote, R.layout.widget_daily_quote_chosen)
            val text = "«${quote.withoutSpeaker()}»"
            val pen = Lettering(context, R.font.abyssinica_sil)
            val room = (width - 32).coerceAtLeast(60)
            val scale = context.resources.configuration.fontScale
            val named = height >= 24 + 36 * scale
            val tall = height - 24 - if (named) (20 * scale).toInt() else 0
            val fit = pen.fitting(text, listOf(17f, 16f, 15f, 14f, 13f), room, tall, Int.MAX_VALUE, Layout.Alignment.ALIGN_CENTER, LINE)
            val lines = fit.lineCount
            fun part(shown: List<IntRange>) =
                pen.layoutAt(only(text, shown), fit.paint.textSize, room, lines, Layout.Alignment.ALIGN_CENTER, LINE).picture()
            views.setImageViewBitmap(R.id.widget_quote_words, part(listOf(1..text.length - 2)))
            views.setImageViewBitmap(R.id.widget_quote_marks, part(listOf(0..0, text.lastIndex..text.lastIndex)))
            val author = quote.author(amharic)
            views.setTextViewText(R.id.widget_quote_author, author)
            views.setViewVisibility(R.id.widget_quote_author, if (named) View.VISIBLE else View.GONE)
            views.setContentDescription(R.id.widget_quote_root, "$text $author")
            views.dress(
                context, look.cards, R.id.widget_quote_root, mapOf(R.id.widget_quote_author to Tone.GOLD),
                mapOf(R.id.widget_quote_words to Tone.INK, R.id.widget_quote_marks to Tone.GOLD),
            )
            views.setOnClickPendingIntent(R.id.widget_quote_root, openApp(context, quote.quoteId))
            return views
        }

        private const val LINE = 1.08f

        private fun openApp(context: Context, quoteId: String): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_SKIP_INTRO, true)
                putExtra(DailyQuoteReceiver.EXTRA_OPEN_DAILY_QUOTE, true)
                putExtra(DailyQuoteReceiver.EXTRA_QUOTE_ID, quoteId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun componentOf(context: Context) = ComponentName(context, DailyQuoteWidgetProvider::class.java)
    }
}
