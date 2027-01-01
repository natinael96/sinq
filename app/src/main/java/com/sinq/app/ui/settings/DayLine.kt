package com.sinq.app.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.data.HoursRepository
import com.sinq.app.data.ModesRepository
import com.sinq.app.ui.common.SinqStepperButton
import com.sinq.app.ui.common.clockTime
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val DAY = 24 * 60

/** The Ethiopian day begins at dawn, six in the morning, and so does the line. */
private const val DAWN = 6 * 60
private const val DRAG_STEP = 15
private const val TAP_REACH = 40

/** How far along the line a minute stands, from dawn at 0 round to the next dawn at 1. */
internal fun alongTheDay(minute: Int): Float = Math.floorMod(minute - DAWN, DAY) / DAY.toFloat()

/** The quarter hour, or other [step], at a place on the line; past either end it stays on the line. */
internal fun minuteAlong(fraction: Float, step: Int = DRAG_STEP): Int {
    val passed = (fraction * DAY / step).roundToInt().coerceIn(0, DAY / step - 1) * step
    return (passed + DAWN) % DAY
}

/** A tap close to an hour of prayer means that hour. */
internal fun tappedMinute(fraction: Float, prayers: Collection<Int>): Int {
    val at = fraction * DAY
    fun away(minute: Int) = abs(alongTheDay(minute) * DAY - at)
    return prayers.minByOrNull(::away)?.takeIf { away(it) <= TAP_REACH } ?: minuteAlong(fraction)
}

/** The next five minutes, or the last five, from wherever an older time stood. */
internal fun stepFive(minute: Int, forward: Boolean): Int =
    Math.floorMod(if (forward) (minute / 5 + 1) * 5 else (minute + 4) / 5 * 5 - 5, DAY)

/**
 * የቀኑ መስመር — a time chosen by carrying the flame along the day: up from dawn,
 * over noon, down through dusk into the night. Day and night cannot be mistaken
 * for each other, since they are different places. The dots are the hours of
 * prayer; the buttons beneath move it by five minutes.
 */
@Composable
internal fun DayLine(at: Int, s: Strings, onChange: (Int) -> Unit) {
    val context = LocalContext.current
    val prayers by produceState(emptyMap<Int, String>()) {
        value = runCatching { HoursRepository.visibleHours(context) }.getOrDefault(emptyList())
            .mapNotNull { hour -> ModesRepository.PRAYER_MINUTES[hour.id]?.let { it to hour.name } }.toMap()
    }
    val scheme = MaterialTheme.colorScheme
    val time = clockTime(at, s.isAmharic)
    Text(
        time,
        style = MaterialTheme.typography.headlineMedium,
        color = scheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.md).semantics { liveRegion = LiveRegionMode.Polite },
    )
    val change by rememberUpdatedState(onChange)
    val dots by rememberUpdatedState(prayers.keys)
    val dark = scheme.background.luminance() < 0.5f
    val night = if (dark) scheme.surfaceContainerLowest else sinqColors.hero
    val dayGold = scheme.secondary
    val nightGold = sinqColors.onHeroGold
    Box(
        Modifier
            .fillMaxWidth()
            .height(192.dp)
            .clip(RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures { change(tappedMinute(fractionAt(it.x, size.width, LineInset.toPx()), dots)) }
            }
            // Sideways only, so the sheet still scrolls and closes under the finger.
            .pointerInput(Unit) {
                detectHorizontalDragGestures { touch, _ ->
                    touch.consume()
                    change(minuteAlong(fractionAt(touch.position.x, size.width, LineInset.toPx())))
                }
            }
            .clearAndSetSemantics {
                contentDescription = s.whenTitle
                stateDescription = listOfNotNull(time, prayers[at]).joinToString("፣ ")
                progressBarRangeInfo = ProgressBarRangeInfo(alongTheDay(at), 0f..1f, DAY / DRAG_STEP - 1)
                // To five minutes, as the buttons go, so that asking for later never goes back.
                setProgress { change(minuteAlong(it, step = 5)); true }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth().background(scheme.onSurface.copy(alpha = 0.07f)).padding(horizontal = LineInset)) {
                Box(Modifier.weight(1f).fillMaxSize().padding(bottom = Spacing.sm), contentAlignment = Alignment.BottomCenter) {
                    Text(s.dayHalf, style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
            }
            Row(Modifier.weight(1f).fillMaxWidth().background(night).padding(horizontal = LineInset)) {
                Spacer(Modifier.weight(1f))
                Box(Modifier.weight(1f).fillMaxSize().padding(top = Spacing.sm), contentAlignment = Alignment.TopCenter) {
                    Text(s.nightHalf, style = MaterialTheme.typography.titleSmall, color = sinqColors.onHeroMuted)
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val inset = LineInset.toPx()
            val middle = size.height / 2
            val rise = middle - 26.dp.toPx()
            fun place(f: Float) = Offset(inset + (size.width - 2 * inset) * f, middle - rise * sin(f * 2 * PI).toFloat())
            val line = Path().apply {
                for (i in 0..96) place(i / 96f).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) }
            }
            clipRect(bottom = middle) { drawPath(line, dayGold, style = Stroke(2.dp.toPx())) }
            clipRect(top = middle) { drawPath(line, nightGold, style = Stroke(2.dp.toPx())) }
            prayers.keys.forEach { minute ->
                val f = alongTheDay(minute)
                drawCircle(if (f < 0.5f) dayGold else nightGold, 4.dp.toPx(), place(f))
            }
            flame(place(alongTheDay(at)))
        }
    }
    Text(
        prayers[at].orEmpty(),
        style = MaterialTheme.typography.titleSmall,
        color = scheme.secondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm).clearAndSetSemantics { },
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.07f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SinqStepperButton(Icons.Outlined.Remove, s.minuteLess, { onChange(stepFive(at, forward = false)) })
        Text(
            "${s.numeral(5)} ${s.minuteLabel}",
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        SinqStepperButton(Icons.Outlined.Add, s.minuteMore, { onChange(stepFive(at, forward = true)) })
    }
}

/** Room at each end of the line for the whole flame at dawn. */
private val LineInset = 24.dp

private fun fractionAt(x: Float, width: Int, inset: Float): Float = (x - inset) / (width - 2 * inset)

/** The flame being carried, on a round of gold wide enough to see around a finger. */
private fun DrawScope.flame(at: Offset) {
    fun tongue(height: Float, base: Float, color: Color) {
        val half = height * 0.36f
        val path = Path().apply {
            moveTo(at.x, at.y + base - height)
            cubicTo(at.x + half * 0.9f, at.y + base - height * 0.6f, at.x + half * 1.7f, at.y + base, at.x, at.y + base)
            cubicTo(at.x - half * 1.7f, at.y + base, at.x - half * 0.9f, at.y + base - height * 0.6f, at.x, at.y + base - height)
            close()
        }
        drawPath(path, color)
    }
    drawCircle(Color(0xFFE0BC65), 20.dp.toPx(), at)
    tongue(27.dp.toPx(), 13.dp.toPx(), Color(0xFFFFF6DC))
    tongue(14.dp.toPx(), 11.dp.toPx(), Color(0xFFC9701C))
}
