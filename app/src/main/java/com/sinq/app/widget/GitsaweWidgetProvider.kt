package com.sinq.app.widget

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.sinq.app.MainActivity
import com.sinq.app.R
import com.sinq.app.data.FastingCalendar
import com.sinq.app.data.GitsaweRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.WidgetLook
import com.sinq.app.model.GitsaweReading
import com.sinq.app.model.GitsaweService
import com.sinq.app.model.VerseRef
import com.sinq.app.reminders.GitsaweReminderScheduler
import com.sinq.app.stringsFor
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.reading.geezNumeral
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * የዕለቱ ግጻዌ — a home-screen widget showing today's ምስባክ and ወንጌል at a glance.
 * Tapping it opens the ግጻዌ screen.
 *
 * The provider renders the single card itself (no collection service): content
 * is read on a background thread via [BroadcastReceiver.goAsync], and the number
 * of readings — one to five — is chosen from the height the launcher grants, so
 * a tall card is worth making tall and a short one still says something. It
 * refreshes on date/time/locale changes and re-arms a just-past-midnight
 * alarm so the card never shows yesterday's readings.
 */
class GitsaweWidgetProvider : AppWidgetProvider() {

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

    /** The last widget left the home screen: the daily refresh has nothing to do. */
    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(dayRefreshIntent(context))
        super.onDisabled(context)
    }

    /** Read content and re-render off the main thread; the receiver stays alive for it. */
    private fun refreshAsync(context: Context, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        Thread {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val card = runCatching { buildCard(context) }.getOrNull()
                val look = SettingsRepository.widgetLookBlocking(context)
                ids.forEach { id ->
                    manager.updateAppWidget(id, render(context, manager, id, card, look))
                }
                scheduleDayRefresh(context)
            } finally {
                pending.finish()
            }
        }.start()
    }

    /** Today's content, fully resolved. Null on a failed load — the card falls back. */
    private data class Card(
        val header: String,
        val title: String,
        /** Every reading the day has, in liturgical order. Trimmed at render. */
        val rows: List<Pair<String, String>>,
        /** What kind of day it is: the anaphora, the fast, or both. */
        val status: String?,
        val emptyText: String,
        val hasContent: Boolean,
        val epochDay: Long,
    )

    private fun buildCard(context: Context): Card = runBlocking {
        val s = stringsFor(SettingsRepository.language(context).first())
        val now = java.time.LocalDateTime.now()
        val rolloverMin = SettingsRepository.widgetRolloverMinuteBlocking(context)
        val isEve = isWidgetEve(now, rolloverMin)
        // Not always today: from the chosen hour the card looks to tomorrow,
        // because the Church's day turns in the evening and a reader checking
        // the widget after supper is looking at what they will pray at dawn.
        val date = widgetDayFor(now, rolloverMin)
        val readings = GitsaweRepository.readingsFor(context, date)
        // Prefer the ቅዳሴ (liturgy) service, falling back to ነግህ (matins).
        val entry = readings.daily
        val service = entry?.kidassie ?: entry?.negh
        val feastName = readings.feasts.firstOrNull()?.let { if (s.isAmharic) it.amharicName else it.name }
        val realTitle = entry?.title?.takeIf { it.isNotBlank() } ?: feastName
        val rows = service?.let { allRows(it) }.orEmpty()

        val dateStr = formatEthiopian(date, s)
        val header = if (isEve) "${s.wazemaBadge}  ·  $dateStr" else dateStr
        val title = if (isEve && feastName != null) {
            if (s.isAmharic) "የ$feastName ዋዜማ" else "Eve of $feastName"
        } else {
            realTitle ?: s.gitsaweTitle
        }

        Card(
            // The date now owns its line, so it can be the whole date: it used
            // to share a row with the wordmark and get ellipsized on a 4×2.
            header = header,
            title = title,
            rows = rows,
            status = statusLine(s, date, service, isEve),
            emptyText = s.noGitsaweToday,
            hasContent = rows.isNotEmpty() || realTitle != null,
            epochDay = date.toEpochDay(),
        )
    }

    private fun render(context: Context, manager: AppWidgetManager, id: Int, card: Card?, look: WidgetLook): RemoteViews =
        sized(manager.getAppWidgetOptions(id), 250, 110) { w, h -> views(context, card, look, w, h) }

    /** The card as the Widgets page shows it. */
    internal fun preview(context: Context, look: WidgetLook, width: Int, height: Int): RemoteViews =
        views(context, runCatching { buildCard(context) }.getOrNull(), look, width, height)

    private fun views(context: Context, card: Card?, look: WidgetLook, width: Int, height: Int): RemoteViews {
        val views = cardViews(context, look.cards, R.layout.widget_gitsawe, R.layout.widget_gitsawe_chosen)
        // A failed load names the app and keeps the tap, never a blank card.
        val title = card?.title ?: context.getString(R.string.widget_gitsawe_label)
        val day = card?.epochDay ?: widgetDayFor(LocalDateTime.now(), SettingsRepository.widgetRolloverMinuteBlocking(context)).toEpochDay()
        val pen = Lettering(context, R.font.abba_garima)
        val room = (width - 36).coerceAtLeast(60)
        val fit = gitsaweFit(
            // The margins stay as they are when the letters grow.
            ((height - 34) / context.resources.configuration.fontScale + 34).toInt(),
            titleLines = pen.layout(title, TITLE_SP, room).lineCount,
            readings = card?.rows.orEmpty().size,
        )
        views.setTextViewText(R.id.widget_date, card?.header.orEmpty())
        views.setImageViewBitmap(R.id.widget_title, pen.layout(title, TITLE_SP, room, fit.titleLines).picture())
        views.setContentDescription(R.id.widget_title, title)

        val shown = trimToFit(card?.rows.orEmpty(), fit.readings)
        ROWS.forEachIndexed { i, row ->
            val reading = shown.getOrNull(i)
            val seen = if (reading == null) View.GONE else View.VISIBLE
            views.setViewVisibility(row.line, seen)
            views.setViewVisibility(row.root, seen)
            if (reading != null) {
                // A narrow card gives the reference the whole width instead.
                views.setViewVisibility(row.role, if (width >= 200) View.VISIBLE else View.GONE)
                views.setTextViewText(row.role, reading.first)
                views.setTextViewText(row.ref, reading.second)
            }
        }
        views.setViewVisibility(R.id.widget_empty, if (card != null && card.rows.isEmpty()) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.widget_empty, card?.emptyText.orEmpty())
        // What kind of day it is, the anaphora and the fast, under the last reading.
        val status = card?.status?.takeIf { fit.status && shown.isNotEmpty() }
        val statusSeen = if (status == null) View.GONE else View.VISIBLE
        views.setViewVisibility(R.id.widget_status_rule, statusSeen)
        views.setViewVisibility(R.id.widget_status, statusSeen)
        views.setTextViewText(R.id.widget_status, status.orEmpty())

        views.dress(
            context, look.cards, R.id.widget_root,
            ROWS.flatMap { listOf(it.role to Tone.RED, it.ref to Tone.INK) }.toMap() +
                mapOf(R.id.widget_date to Tone.GOLD, R.id.widget_empty to Tone.SOFT, R.id.widget_status to Tone.SOFT),
            mapOf(R.id.widget_title to Tone.INK),
            ROWS.map { it.line } + R.id.widget_status_rule,
        )
        views.setOnClickPendingIntent(R.id.widget_root, openGitsawe(context, day))
        return views
    }

    /** Every reading the service carries, in the order the liturgy reads them. */
    private fun allRows(service: GitsaweService): List<Pair<String, String>> =
        ROLES.mapNotNull { (label, pick) ->
            pick(service).firstOrNull()?.let { label to summarize(it) }
                ?.takeIf { it.second.isNotBlank() }
        }

    /**
     * The [max] most useful readings, still in liturgical order.
     *
     * Which ones go when there is no room is a different question from which
     * order they are read in: the ወንጌል is the one reading worth a single line,
     * and the ምስባክ the second — those two are what a glance is for, and what
     * the widget's own picker description promises. The epistles fill a taller
     * card. Dropping is by [ROLE_PRIORITY]; what survives is re-sorted back.
     */
    private fun trimToFit(rows: List<Pair<String, String>>, max: Int): List<Pair<String, String>> {
        if (max <= 0) return emptyList()
        if (rows.size <= max) return rows
        val keep = rows.sortedBy { ROLE_PRIORITY.indexOf(it.first) }.take(max).toSet()
        return rows.filter { it in keep }
    }

    /**
     * What kind of day it is, in one line: the anaphora sung at the ቅዳሴ, and
     * the fast in effect. Both are things a person wants before deciding
     * anything about the day, and neither reached the widget before.
     */
    private fun statusLine(s: Strings, date: LocalDate, service: GitsaweService?, isEve: Boolean = false): String? {
        val anaphora = service?.kidassie?.firstOrNull { it.isNotBlank() }?.trim()?.removeSuffix("።")?.trim()
        val fast = FastingCalendar.fastOn(date)?.let { if (s.isAmharic) it.nameAm else it.nameEn }
            ?: s.fastingWeekly.takeIf { FastingCalendar.isWeeklyFastDay(date) }
        val parts = mutableListOf<String>()
        if (isEve) parts += s.wazemaBadge
        anaphora?.let { parts += "ቅዳሴ $it" }
        fast?.let { parts += it }
        return parts.joinToString("  ·  ").ifBlank { null }
    }

    private fun summarize(reading: GitsaweReading): String =
        reading.verse?.let { verseRef(it) }?.takeIf { it.isNotBlank() }
            ?: reading.citation
            ?: reading.text?.amharic
            ?: reading.text?.geez
            ?: ""

    /** "መዝሙረ ዳዊት ፷፬፥፲፩–፲፪" — book with Ge'ez chapter:verse(range). */
    private fun verseRef(v: VerseRef): String = buildString {
        v.bookTitle?.let { append(it); append(" ") }
        v.chapter?.let { append(geezNumeral(it)) }
        v.start?.let { append("፥"); append(geezNumeral(it)) }
        v.end?.let { append("–"); append(geezNumeral(it)) }
    }.trim()

    private fun openGitsawe(context: Context, epochDay: Long): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_CODE,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(GitsaweReminderScheduler.EXTRA_OPEN_GITSAWE, true)
            putExtra(EXTRA_GITSAWE_EPOCH_DAY, epochDay)
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /**
     * Refresh when the card next says something different.
     *
     * With a rollover that is the rollover itself and not midnight — between
     * one evening and the next the card reads the same date throughout, and
     * waking at midnight would redraw an identical card. See
     * [nextWidgetRefresh].
     */
    @SuppressLint("MissingPermission") // Guarded by canScheduleExactAlarms; otherwise uses an inexact alarm.
    private fun scheduleDayRefresh(context: Context) {
        val next = nextWidgetRefresh(
            java.time.LocalDateTime.now(),
            SettingsRepository.widgetRolloverMinuteBlocking(context),
        )
        val alarm = context.getSystemService(AlarmManager::class.java)
        val triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = dayRefreshIntent(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent)
        } else {
            // A user can revoke exact-alarm access. The inexact fallback still
            // rolls the card forward without making widget refresh fragile.
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent)
        }
    }

    private fun dayRefreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        DAY_REFRESH_REQUEST_CODE,
        Intent(context, GitsaweWidgetProvider::class.java).setAction(ACTION_DAY_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val EXTRA_GITSAWE_EPOCH_DAY = "gitsaweWidgetEpochDay"
        /** Distinct from the reminder PendingIntents (0-3, 5-11) — see the audit. */
        private const val REQUEST_CODE = 3
        private const val DAY_REFRESH_REQUEST_CODE = 7
        // Value kept from the pre-1.5 evening refresh so an already-armed alarm
        // from before the update still routes here.
        private const val ACTION_DAY_REFRESH = "com.sinq.app.widget.EVENING_REFRESH"

        private val REFRESH_ACTIONS = setOf(
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCALE_CHANGED,
            ACTION_DAY_REFRESH,
        )

        private fun componentOf(context: Context) =
            ComponentName(context, GitsaweWidgetProvider::class.java)
    }
}

/**
 * The five readings of a ቅዳሴ, in the order the liturgy reads them and under the
 * names the text goes by rather than whose turn it is to read it — the same
 * list, and the same reasoning, as `ROLE_LABELS` on the ግጻዌ screen. ነግህ and
 * ሠርክ carry only the psalm and the Gospel; the roles they lack contribute
 * nothing. The names stay Amharic in every language, as they do on the screen.
 */
private val ROLES: List<Pair<String, (GitsaweService) -> List<GitsaweReading>>> = listOf(
    "ጳውሎስ" to { s: GitsaweService -> s.firstDeacon },
    "ሐዋርያ" to { s: GitsaweService -> s.secondDeacon },
    "ግብረ ሐዋርያት" to { s: GitsaweService -> s.secondKahn },
    "ምስባክ" to { s: GitsaweService -> s.msbak },
    "ወንጌል" to { s: GitsaweService -> s.wengel },
)

/** Which readings survive a short card, most worth keeping first. */
private val ROLE_PRIORITY = listOf("ወንጌል", "ምስባክ", "ጳውሎስ", "ሐዋርያ", "ግብረ ሐዋርያት")

private const val TITLE_SP = 16.5f

private class Row(val line: Int, val root: Int, val role: Int, val ref: Int)

/** The layout's five rows, top to bottom. */
private val ROWS = listOf(
    Row(R.id.widget_line_1, R.id.widget_row_1, R.id.widget_role_1, R.id.widget_ref_1),
    Row(R.id.widget_line_2, R.id.widget_row_2, R.id.widget_role_2, R.id.widget_ref_2),
    Row(R.id.widget_line_3, R.id.widget_row_3, R.id.widget_role_3, R.id.widget_ref_3),
    Row(R.id.widget_line_4, R.id.widget_row_4, R.id.widget_role_4, R.id.widget_ref_4),
    Row(R.id.widget_line_5, R.id.widget_row_5, R.id.widget_role_5, R.id.widget_ref_5),
)
