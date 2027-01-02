package com.sinq.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.FontRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import com.sinq.app.R
import com.sinq.app.data.WidgetCards
import kotlin.math.ceil

/*
 * What the home-screen cards share: their colours, their lettering, and their size.
 *
 * The layouts name their colours from res/values and res/values-night, so a card that
 * follows the phone turns by itself. A chosen colour is set over that. The launcher keeps
 * a card's view while its layout id stays the same, colours and all, so the chosen look goes
 * by a second id for the same layout: going back to following the phone begins a clean view.
 */

internal enum class Tone(@param:ColorRes val color: Int) {
    INK(R.color.widget_ink), SOFT(R.color.widget_soft), GOLD(R.color.widget_gold), RED(R.color.widget_red), LINE(R.color.widget_line)
}

internal fun cardViews(context: Context, cards: WidgetCards, following: Int, chosen: Int) =
    RemoteViews(context.packageName, if (cards == WidgetCards.PHONE) following else chosen)

/** Sets a chosen colour over the layout's own. [images] are letterings, [lines] hairlines. */
internal fun RemoteViews.dress(
    context: Context,
    cards: WidgetCards,
    root: Int,
    texts: Map<Int, Tone>,
    images: Map<Int, Tone>,
    lines: List<Int> = emptyList(),
) {
    if (cards == WidgetCards.PHONE) return
    val green = cards == WidgetCards.GREEN
    val palette = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (green) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        },
    )
    fun color(tone: Tone) = ContextCompat.getColor(palette, tone.color)
    setInt(root, "setBackgroundResource", if (green) R.drawable.widget_background_green else R.drawable.widget_background_ivory)
    texts.forEach { (id, tone) -> setTextColor(id, color(tone)) }
    images.forEach { (id, tone) -> setInt(id, "setColorFilter", color(tone)) }
    lines.forEach { setInt(it, "setBackgroundColor", color(Tone.LINE)) }
}

/**
 * The card for the size it was given. The launcher reports two: narrow and tall for an
 * upright phone, wide and low for one on its side. [width] and [height] are for one that
 * does not say.
 */
internal fun sized(options: Bundle, width: Int, height: Int, build: (Int, Int) -> RemoteViews): RemoteViews {
    fun dp(key: String, otherwise: Int) = options.getInt(key).takeIf { it > 0 } ?: otherwise
    val narrow = dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
    val low = dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height)
    val wide = dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, narrow).coerceAtLeast(narrow)
    val tall = dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, low).coerceAtLeast(low)
    val upright = build(narrow, tall)
    return if (wide == narrow && tall == low) upright else RemoteViews(build(wide, low), upright)
}

/**
 * Words in one of the app's own faces, drawn here because a launcher will not load a font from
 * another app. Only the shape is kept, and the layout gives the colour: a card with too many
 * bytes of pictures is refused, and a long saying in large letters would come near to it.
 */
internal class Lettering(context: Context, @FontRes font: Int) {
    private val metrics = context.resources.displayMetrics
    private val face = runCatching { ResourcesCompat.getFont(context, font) }.getOrNull() ?: Typeface.DEFAULT

    fun px(dp: Int): Int = (dp * metrics.density).toInt().coerceAtLeast(1)

    fun layout(
        text: CharSequence,
        sizeSp: Float,
        widthDp: Int,
        maxLines: Int = Int.MAX_VALUE,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        spacing: Float = 1f,
    ): StaticLayout = layoutAt(text, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp, metrics), widthDp, maxLines, align, spacing)

    /** The same with the size in pixels, to set words again at the size that was found to fit. */
    fun layoutAt(
        text: CharSequence,
        sizePx: Float,
        widthDp: Int,
        maxLines: Int,
        align: Layout.Alignment,
        spacing: Float = 1f,
    ): StaticLayout {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = face
            textSize = sizePx
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, px(widthDp))
            .setAlignment(align)
            .setIncludePad(false)
            .setLineSpacing(0f, spacing)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    /** The largest of [sizes] that needs no more than [lines] lines and [heightDp]; the last of them if none does. */
    fun fitting(
        text: CharSequence,
        sizes: List<Float>,
        widthDp: Int,
        heightDp: Int,
        lines: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        spacing: Float = 1f,
    ): StaticLayout {
        sizes.forEach { size ->
            val whole = layout(text, size, widthDp, align = align, spacing = spacing)
            if (whole.lineCount <= lines && whole.height <= px(heightDp)) return whole
        }
        val one = layout(text, sizes.last(), widthDp, 1, align, spacing)
        return layout(text, sizes.last(), widthDp, (px(heightDp) / one.height.coerceAtLeast(1)).coerceIn(1, lines), align, spacing)
    }
}

internal fun StaticLayout.picture(wide: Int = width): Bitmap =
    createBitmap(wide.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ALPHA_8).also { draw(Canvas(it)) }

/** The same, cut to the width of its one line. */
internal fun StaticLayout.trimmed(): Bitmap = picture(ceil(getLineWidth(0)).toInt().coerceAtMost(width))

/** [text] with only [shown] of it visible, so that two colours can lie over each other. */
internal fun only(text: String, shown: List<IntRange>): CharSequence = SpannableString(text).apply {
    var from = 0
    (shown + listOf(text.length..text.length)).forEach { part ->
        if (part.first > from) setSpan(ForegroundColorSpan(Color.TRANSPARENT), from, part.first, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        from = part.last + 1
    }
}

/** Draws every placed card again, after a setting it shows has changed. */
fun refreshWidgets(context: Context) {
    val manager = AppWidgetManager.getInstance(context) ?: return
    listOf<Class<out AppWidgetProvider>>(
        GitsaweWidgetProvider::class.java, PrayerClockWidgetProvider::class.java,
        DailyQuoteWidgetProvider::class.java, MementoWidgetProvider::class.java,
    ).forEach { provider ->
        val ids = manager.getAppWidgetIds(ComponentName(context, provider))
        if (ids.isNotEmpty()) {
            context.sendBroadcast(
                Intent(context, provider)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
