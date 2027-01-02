package com.sinq.app.ui.intro

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.TourRepository
import com.sinq.app.model.TourPage
import com.sinq.app.ui.settings.versionLabel
import com.sinq.app.ui.strings.EnglishStrings
import com.sinq.app.ui.theme.LatinSerif
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

// The page is a sky, and keeps its own colours in every theme.
private val Night = Color(0xFF06201A)
private val Green = Color(0xFF0E3B31)
private val Day = Color(0xFF2C6350)
private val Gold = Color(0xFFE8C46B)
private val Ivory = Color(0xFFF7F1DC)
private val Soft = Color(0xFFC3D5CA)

/**
 * ምን አዲስ ነገር አለ: opens once after an update, and from the list of releases.
 *
 * One page for each release. The sun climbs from dawn as they are turned, and reaches
 * noon at the newest. It is in English whatever the app language.
 */
@Composable
fun WhatsNew(onBack: () -> Unit, onOpenRoute: (String) -> Unit) {
    val context = LocalContext.current
    val pages by produceState(emptyList<TourPage>()) {
        value = TourRepository.content(context).tours.maxByOrNull { it.versionCode }?.pages.orEmpty()
    }
    // Seen once it is open: closing it early is not asking for it again.
    LaunchedEffect(Unit) {
        withContext(NonCancellable) { SettingsRepository.setLastTourVersion(context, TourRepository.installedVersionCode(context)) }
    }
    LightBars()
    if (pages.isEmpty()) Canvas(Modifier.fillMaxSize()) { drawRect(Night) } else Releases(pages, onBack, onOpenRoute)
}

@Composable
private fun Releases(pages: List<TourPage>, onBack: () -> Unit, onOpenRoute: (String) -> Unit) {
    val s = EnglishStrings
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { pages.size }
    val last = pager.currentPage == pages.lastIndex
    val dawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { dawn.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            sky(at = (pager.currentPage + pager.currentPageOffsetFraction) / pages.lastIndex.coerceAtLeast(1), dawn = dawn.value, marks = pages.size)
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.fillMaxWidth().padding(start = Spacing.screen, end = Spacing.sm, top = Spacing.sm).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    s.whatsNew, Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontFamily = LatinSerif, color = Ivory,
                )
                if (!last) TextButton(onBack, Modifier.heightIn(min = 48.dp)) { Text(s.skip, color = Soft) }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i -> Release(pages[i], here = i == pager.currentPage) }
            Row(
                Modifier.fillMaxWidth().widthIn(max = 560.dp).padding(horizontal = Spacing.screen, vertical = Spacing.lg),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val button = Modifier.weight(1f).heightIn(min = 52.dp)
                pages[pager.currentPage].route?.let { route ->
                    Button(
                        { onOpenRoute(route) }, button, shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Ivory.copy(alpha = 0.14f), contentColor = Ivory),
                    ) { Text(s.helpGoThere, textAlign = TextAlign.Center) }
                }
                Button(
                    { if (last) onBack() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1, animationSpec = tween(700)) } },
                    button, shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night),
                ) { Text(if (last) s.gotIt else s.next, textAlign = TextAlign.Center) }
            }
        }
    }
}

/** A release below the sky: its number, its name, and the few things worth knowing, one after another. */
@Composable
private fun Release(page: TourPage, here: Boolean) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.screen),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Box(Modifier.size(width = 1.dp, height = 200.dp))
        Text(
            versionLabel(page.version, amharic = false), Modifier.arriving(here, 0),
            fontFamily = LatinSerif, fontSize = 60.sp, lineHeight = 72.sp, color = Gold, maxLines = 1,
        )
        Text(
            page.title, Modifier.arriving(here, 1).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium, fontFamily = LatinSerif, color = Ivory, textAlign = TextAlign.Center,
        )
        Column(Modifier.widthIn(max = 480.dp).padding(top = Spacing.xl, bottom = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            page.points.forEachIndexed { k, point ->
                Row(Modifier.fillMaxWidth().arriving(here, k + 2), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Canvas(Modifier.padding(top = 9.dp).size(7.dp)) { drawCircle(Gold) }
                    Text(point, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = Ivory)
                }
            }
        }
    }
}

/** Rises into place once its page is the one in front, the [turn]th to do so. */
@Composable
private fun Modifier.arriving(here: Boolean, turn: Int): Modifier {
    val come by animateFloatAsState(if (here) 1f else 0f, if (here) tween(520, 140 + turn * 110) else tween(200), label = "arriving")
    return graphicsLayer { alpha = come; translationY = (1 - come) * 22.dp.toPx() }
}

/** The sky with the sun [at] its place between dawn (0) and noon (1). [dawn] is the first rising, as the page opens. */
private fun DrawScope.sky(at: Float, dawn: Float, marks: Int) {
    val light = at.coerceIn(0f, 1f) * dawn
    drawRect(Brush.verticalGradient(listOf(lerp(Night, Day, light), lerp(Night, Green, 0.45f + 0.55f * light), Night)))

    val ground = 292.dp.toPx()
    val rise = 168.dp.toPx()
    val side = 40.dp.toPx()
    fun place(t: Float) = Offset(side + (size.width - 2 * side) * t, ground - rise * sin(PI.toFloat() / 2 * t))

    // The stars go out as it grows light.
    STARS.forEachIndexed { i, (x, y, r) ->
        drawCircle(Ivory, r.dp.toPx(), Offset(size.width * x, ground * y), alpha = (0.75f - 0.15f * (i % 3)) * (1 - light))
    }

    val sun = place(at.coerceIn(0f, 1f)).let { it.copy(y = it.y + (1 - dawn) * 70.dp.toPx()) }
    val reach = (150 + 130 * light).dp.toPx()
    drawCircle(Brush.radialGradient(listOf(Gold.copy(alpha = (0.34f + 0.22f * light) * dawn), Color.Transparent), sun, reach), reach, sun)

    fun way(to: Float) = Path().apply {
        place(0f).let { moveTo(it.x, it.y) }
        for (i in 1..48) place(to * i / 48).let { lineTo(it.x, it.y) }
    }
    drawPath(way(1f), Ivory.copy(alpha = 0.22f * dawn), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
    if (at > 0f) drawPath(way(at.coerceAtMost(1f)), Gold.copy(alpha = dawn), style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
    repeat(marks) { i ->
        val t = i / (marks - 1).coerceAtLeast(1).toFloat()
        drawCircle(if (t <= at) Gold else Color(0xFF7F9C8F), 4.dp.toPx(), place(t), alpha = dawn)
    }

    // Twelve rays, longer with the day.
    repeat(12) { i ->
        val turn = (i * 30f + at * 60f) * PI.toFloat() / 180
        val way = Offset(kotlin.math.cos(turn), sin(turn))
        drawLine(Gold, sun + way * 21.dp.toPx(), sun + way * (26 + 9 * light).dp.toPx(), 2.dp.toPx(), StrokeCap.Round, alpha = 0.85f * dawn)
    }
    drawCircle(Color(0xFFF8DF9A), 14.dp.toPx(), sun, alpha = dawn)
}

/** Across and down the sky, and how large. */
private val STARS = listOf(
    Triple(0.08f, 0.34f, 1.3f), Triple(0.17f, 0.52f, 0.9f), Triple(0.26f, 0.30f, 1.1f), Triple(0.35f, 0.44f, 1.5f), Triple(0.46f, 0.28f, 0.9f),
    Triple(0.55f, 0.50f, 1.2f), Triple(0.63f, 0.33f, 1.0f), Triple(0.72f, 0.58f, 1.4f), Triple(0.81f, 0.29f, 1.1f), Triple(0.93f, 0.60f, 1.3f),
    Triple(0.12f, 0.72f, 1.0f), Triple(0.40f, 0.66f, 0.9f), Triple(0.60f, 0.78f, 1.1f), Triple(0.86f, 0.74f, 0.9f),
)

/** The clock and the buttons of the phone in light, over a dark page. */
@Composable
private fun LightBars() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}
