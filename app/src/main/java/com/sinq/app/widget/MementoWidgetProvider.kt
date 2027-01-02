package com.sinq.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.Layout
import android.view.View
import android.widget.RemoteViews
import com.sinq.app.MainActivity
import com.sinq.app.R
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.WidgetCards
import com.sinq.app.data.WidgetLook
import com.sinq.app.stringsFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * ሞትን አስብ — the memento mori widget.
 *
 * One phrase and nothing else: no date, no reading, no state. The splash opens
 * on *memento mori* because it frames why one prays at all, and a widget that
 * kept the words in view is the same thought left standing on the home screen.
 * Deliberately without a refresh: something that updated would be a different
 * thing entirely, and the point of this one is that it does not change.
 */
class MementoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, render(context, manager, it)) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, MementoWidgetProvider::class.java),
                )
                onUpdate(context, manager, ids)
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun render(context: Context, manager: AppWidgetManager, id: Int): RemoteViews {
        val words = runCatching {
            runBlocking { stringsFor(SettingsRepository.language(context).first()).mementoMoriGloss }
        }.getOrDefault(context.getString(R.string.widget_memento_label))
        val look = SettingsRepository.widgetLookBlocking(context)
        return sized(manager.getAppWidgetOptions(id), 180, 110) { w, h -> views(context, words, look, w, h) }
    }

    internal companion object {
        /** Distinct from the reminder and ግጻዌ PendingIntents (0-3, 5-11). */
        private const val REQUEST_CODE = 12

        fun views(context: Context, words: String, look: WidgetLook, width: Int, height: Int): RemoteViews {
            val cards = if (look.goldMemento) WidgetCards.GREEN else look.cards
            val views = cardViews(context, cards, R.layout.widget_memento, R.layout.widget_memento_chosen)
            // A strip has one line and nothing under it; anything taller, a line for each half.
            val strip = height < 90
            val split = words.indexOf(' ').takeIf { it > 0 } ?: words.length
            val text = if (strip) words else words.replaceFirst(' ', '\n')
            // The Latin goes only where the phone's letters leave it a whole line.
            val scale = context.resources.configuration.fontScale
            val withLatin = !strip && width >= 24 + 110 * scale
            val latin = if (withLatin) (24 * scale).toInt() else 0
            val pen = Lettering(context, R.font.abba_garima)
            val sizes = (52 downTo 16 step 2).map { it.toFloat() }
            val room = (width - 24).coerceAtLeast(60)
            val lines = if (strip) 1 else 2
            val fit = pen.fitting(text, sizes, room, height - 24 - latin, lines, Layout.Alignment.ALIGN_CENTER)
            val size = fit.paint.textSize
            fun part(shown: IntRange) = pen.layoutAt(only(text, listOf(shown)), size, room, lines, Layout.Alignment.ALIGN_CENTER).picture()
            views.setImageViewBitmap(R.id.memento_first, part(0 until split))
            views.setImageViewBitmap(R.id.memento_rest, part(split until text.length))
            views.setContentDescription(R.id.memento_root, words)
            views.setViewVisibility(R.id.memento_latin, if (withLatin) View.VISIBLE else View.GONE)
            views.dress(
                context, cards, R.id.memento_root, mapOf(R.id.memento_latin to Tone.SOFT),
                if (look.goldMemento) mapOf(R.id.memento_first to Tone.GOLD, R.id.memento_rest to Tone.GOLD)
                else mapOf(R.id.memento_first to Tone.RED, R.id.memento_rest to Tone.INK),
            )
            if (look.goldMemento) views.setInt(R.id.memento_root, "setBackgroundResource", R.drawable.widget_clock_background)
            views.setOnClickPendingIntent(
                R.id.memento_root,
                PendingIntent.getActivity(
                    context,
                    REQUEST_CODE,
                    Intent(context, MainActivity::class.java).apply {
                        putExtra(MainActivity.EXTRA_SKIP_INTRO, true)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            return views
        }
    }
}
