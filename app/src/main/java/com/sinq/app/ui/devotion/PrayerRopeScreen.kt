package com.sinq.app.ui.devotion

import android.os.PowerManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import com.sinq.app.data.DevotionRepository
import com.sinq.app.ui.common.ReaderAwake
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.reading.geezCount
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.LocalMotion
import com.sinq.app.ui.theme.Motion
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.theme.sinqColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * መቁጠሪያ — a rope of forty-one knots, drawn down through the hand one by one,
 * with እግዚኦ መሐረነ ክርስቶስ beside it. The whole page is the knot, so it can be
 * prayed without looking, and the volume buttons can take the place of the touch,
 * with the screen off too. What was counted is written nowhere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerRopeScreen(onBack: () -> Unit) {
    ReaderAwake(always = true)
    val s = LocalStrings.current
    val context = LocalContext.current
    // A page newly opened begins a new rope; one that was turned or woken goes on with its own.
    var begun by rememberSaveable { mutableStateOf(false) }
    if (!begun) {
        RopeCount.put(0)
        begun = true
    }
    val at by RopeCount.at.collectAsState()
    val vibrates by DevotionRepository.ropeVibrates(context).collectAsState(initial = true)
    val volumeKeys by DevotionRepository.ropeVolumeKeys(context).collectAsState(initial = false)
    SideEffect { RopeCount.vibrates = vibrates }
    LifecycleResumeEffect(volumeKeys) {
        RopeCount.takesKeys = volumeKeys
        onPauseOrDispose { RopeCount.takesKeys = false }
    }
    LifecycleStartEffect(volumeKeys) {
        if (volumeKeys) RopeService.start(context, s.ropeTitle, s.ropeVolumeNotice, s.ropeVolumeStop)
        // Left for another page or app, the buttons are the phone's again. Only a screen turned off keeps the rope.
        onStopOrDispose {
            if (context.getSystemService(PowerManager::class.java).isInteractive) RopeService.stop(context)
        }
    }
    val shown by animateFloatAsState(at.toFloat(), LocalMotion.current.spec(Motion.standard), label = "rope")
    fun count() = RopeCount.next(context)
    val hint = when {
        at == KNOTS -> s.ropeDone
        volumeKeys -> s.ropeVolumeHint
        else -> s.ropeHint
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(s.ropeTitle, onBack, actions = {
                RopeToggle(Icons.Outlined.Vibration, s.ropeVibration, vibrates) { DevotionRepository.setRopeVibrates(context, it) }
                RopeToggle(Icons.AutoMirrored.Outlined.VolumeUp, s.ropeVolume, volumeKeys) { DevotionRepository.setRopeVolumeKeys(context, it) }
                IconButton(onClick = { RopeCount.put(0) }, enabled = at > 0) {
                    Icon(Icons.Outlined.Refresh, contentDescription = s.ropeRestart, modifier = Modifier.size(IconSize.medium))
                }
            })
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            // The whole page counts. The prayer lies over it and lets the touch through, so a
            // screen reader finds the words by themselves and is told only the count at each knot.
            Rope(
                shown,
                Modifier
                    .fillMaxSize()
                    .clickable(remember { MutableInteractionSource() }, indication = null, onClick = ::count)
                    .clearAndSetSemantics {
                        contentDescription = "${geezCount(at)} ${s.ropeOf}. $hint"
                        liveRegion = LiveRegionMode.Polite
                        role = Role.Button
                        onClick { count(); true }
                    },
            )
            Column(Modifier.align(BiasAlignment(-1f, -0.15f)).padding(start = 150.dp, end = Spacing.lg)) {
                Text(
                    buildAnnotatedString {
                        append(geezCount(at))
                        withStyle(SpanStyle(fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)) { append("  ${s.ropeOf}") }
                    },
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 60.sp, lineHeight = 78.sp).inReadingFont(),
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                val red = SpanStyle(color = sinqColors.arke)
                Text(
                    buildAnnotatedString {
                        withStyle(red) { append("እግዚኦ") }
                        append("\nመሐረነ\n")
                        withStyle(red) { append("ክርስቶስ") }
                        append("።")
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, lineHeight = 46.sp).inReadingFont(),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = Spacing.lg),
                )
            }
            Text(
                hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 150.dp, end = Spacing.lg, bottom = Spacing.xxl)
                    .clearAndSetSemantics { },
            )
        }
    }
}

/** A choice of the page, gold on its own ground while it is on. */
@Composable
private fun RopeToggle(icon: ImageVector, name: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    IconToggleButton(
        checked = on,
        onCheckedChange = onChange,
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = scheme.onSurfaceVariant.copy(alpha = 0.6f),
            checkedContentColor = scheme.secondary,
            checkedContainerColor = scheme.secondary.copy(alpha = 0.16f),
        ),
    ) { Icon(icon, contentDescription = name, modifier = Modifier.size(IconSize.medium)) }
}

/** The rope with knot [at] in the hand; a fraction is the rope on its way to the next one. */
@Composable
private fun Rope(at: Float, modifier: Modifier) {
    val density = LocalDensity.current
    val wool = remember(density) { knotPicture(gold = false, density) }
    val gold = remember(density) { knotPicture(gold = true, density) }
    Canvas(modifier.clipToBounds()) {
        val hand = size.height * 0.48f
        // How far a knot is above the hand, in knots, gives its place on the cord's slight bend.
        fun x(d: Float) = (84 - 0.32f * d * d).dp.toPx()
        fun y(d: Float) = hand - (d * 40 + 12 * d.coerceIn(-1f, 1f)).dp.toPx()
        fun knot(picture: ImageBitmap, centre: Offset, wide: Float, turn: Float, alpha: Float = 1f) = rotate(turn, centre) {
            drawImage(
                picture,
                dstOffset = IntOffset((centre.x - wide / 2).roundToInt(), (centre.y - wide / 2).roundToInt()),
                dstSize = IntSize(wide.roundToInt(), wide.roundToInt()),
                alpha = alpha,
            )
        }

        // The knotted cross the rope ends in, below its first knot.
        val end = -at
        val arm = 25.dp.toPx()
        // Before the first knot is counted the hand holds nothing, and the cross closes the gap.
        val foot = Offset(x(end), y(end) - (8 * (1 - at).coerceAtLeast(0f)).dp.toPx())
        val small = 28.dp.toPx()
        if (foot.y - small < size.height) {
            listOf(0 to 0, 0 to 1, -1 to 2, 1 to 2, 0 to 2, 0 to 3, 0 to 4).forEach { (across, down) ->
                knot(wool, foot + Offset(across * arm, (down - 0.4f) * arm), small, 0f)
            }
        }
        val near = (1..KNOTS).map { it to it - at }.filter { (_, d) -> y(d) in -60.dp.toPx()..size.height + 60.dp.toPx() }
        // The one in the hand lies over its neighbours.
        near.sortedByDescending { (_, d) -> abs(d) }.forEach { (_, d) ->
            val held = (1 - abs(d)).coerceIn(0f, 1f)
            val wide = (44 + 22 * held).dp.toPx()
            val centre = Offset(x(d), y(d))
            knot(wool, centre, wide, d * 2.2f)
            if (held > 0f) knot(gold, centre, wide, d * 2.2f, held)
        }
    }
}

private class Yarn(val edge: Color, val body: Color, val light: Color, val shine: Color, val ground: List<Color>)

private val WOOL = Yarn(
    Color(0xFF070707), Color(0xFF2A2927), Color(0xFF474541), Color(0xFF6B6862),
    listOf(Color(0xFF45433F), Color(0xFF232220), Color(0xFF080808)),
)
private val GOLD = Yarn(
    Color(0xFF8A5C0C), Color(0xFFD9A42A), Color(0xFFF7DC7C), Color(0xFFFFF3C4),
    listOf(Color(0xFFF7DC7C), Color(0xFFD9A42A), Color(0xFF8A5C0C)),
)

/** The strands of one knot on a field of 48: the sides first, then the two that cross in front. */
private val STRANDS = listOf(
    "M-3 14C8 8 14 16 12 26S6 44 -2 42", "M51 10C40 8 34 16 36 24S42 42 51 40",
    "M46 2C38 6 30 14 24 24S10 42 2 47", "M2 3C12 5 20 14 25 24S38 43 47 45",
)

/** Drawn once at its largest; the rope then only moves pictures about. */
private fun knotPicture(gold: Boolean, density: Density): ImageBitmap {
    val side = with(density) { 66.dp.roundToPx() }
    val picture = ImageBitmap(side, side)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(picture), Size(side.toFloat(), side.toFloat())) {
        scale(side / 48f, pivot = Offset.Zero) { knot(if (gold) GOLD else WOOL) }
    }
    return picture
}

private fun DrawScope.knot(yarn: Yarn) {
    val centre = Offset(24f, 24f)
    val round = Path().apply { addOval(androidx.compose.ui.geometry.Rect(centre, 24f)) }
    clipPath(round) {
        drawRect(Brush.radialGradient(yarn.ground, Offset(17f, 13f), 34f), size = Size(48f, 48f))
        STRANDS.forEach { strand ->
            val path = PathParser().parsePathString(strand).toPath()
            drawPath(path, yarn.edge, style = Stroke(15f))
            drawPath(path, yarn.body, style = Stroke(12f))
            drawPath(path, yarn.light, style = Stroke(7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.5f, 1.6f))))
            drawPath(path, yarn.shine, alpha = 0.7f, style = Stroke(1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))))
        }
        // The far side of the knot falls into shadow.
        drawRect(
            Brush.radialGradient(0.55f to Color.Transparent, 1f to yarn.edge.copy(alpha = 0.75f), center = Offset(20f, 19f), radius = 30f),
            size = Size(48f, 48f),
        )
    }
}
