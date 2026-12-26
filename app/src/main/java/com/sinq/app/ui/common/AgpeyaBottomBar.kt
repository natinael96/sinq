package com.sinq.app.ui.common

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.AgpeyaTheme
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.LocalMotion
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.sinqColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tan

enum class Tab(val route: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME("home", Icons.Outlined.Home, Icons.Filled.Home),
    // A path, not a flame: the tab is about where you have walked, not what
    // you might lose. (Route "journey" replaced "streak" with the rename.)
    JOURNEY("journey", Icons.Outlined.Route, Icons.Filled.Route),
    LIBRARY("library", Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Filled.MenuBook),
    SETTINGS("settings", Icons.Outlined.Settings, Icons.Filled.Settings),
}

/** Material's compact-to-rail breakpoint, evaluated from the current window width. */
internal fun usesNavigationRail(width: Dp): Boolean = width >= 600.dp

/** Past this the four labels no longer fit side by side on a narrow phone. */
private const val MAX_BAR_FONT_SCALE = 1.5f

/** What the bar adds to its height for enlarged text. */
@Composable
fun bottomBarTextGrowth(): Dp =
    (18 * (LocalDensity.current.fontScale.coerceIn(1f, MAX_BAR_FONT_SCALE) - 1f)).dp

/** False while the opening page is still over the app, so nothing interrupts it. */
val LocalOpeningDone = compositionLocalOf { true }

/** Extra bottom padding applied to scrollable content when the floating bottom bar is present. */
val LocalBottomBarPadding = compositionLocalOf { 0.dp }

/**
 * A custom bar background Shape: rounded rectangle with a smooth concave dip in
 * the top edge centered at [notchCenterX].
 *
 * Uses cubic Beziers with steeper eased shoulders so the dip reads as a clear cradle.
 */
class NotchedBarShape(
    val notchCenterX: Float,
    val cornerRadius: Dp = 24.dp,
    val notchWidth: Dp = 52.dp,
    val notchDepth: Dp = 13.dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Generic(Path())

        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(h / 2f)
        val nw = with(density) { notchWidth.toPx() }
        val nd = with(density) { notchDepth.toPx() }

        if (notchCenterX <= 0f) {
            val fallbackPath = Path().apply {
                addRoundRect(RoundRect(Rect(0f, 0f, w, h), CornerRadius(r, r)))
            }
            return Outline.Generic(fallbackPath)
        }

        val minX = (r + nw / 2f).coerceAtMost(w / 2f)
        val maxX = (w - r - nw / 2f).coerceAtLeast(minX)
        val cx = notchCenterX.coerceIn(minX, maxX)
        val left = cx - nw / 2f
        val right = cx + nw / 2f

        val path = Path().apply {
            moveTo(0f, r)
            // Top-left rounded corner
            arcTo(
                rect = Rect(0f, 0f, 2 * r, 2 * r),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )

            // Top edge to the start of the notch
            lineTo(left, 0f)

            // Smooth concave dip using cubic Beziers with steeper eased shoulders
            cubicTo(
                x1 = left + nw * 0.12f, y1 = 0f,
                x2 = cx - nw * 0.20f, y2 = nd,
                x3 = cx, y3 = nd,
            )
            cubicTo(
                x1 = cx + nw * 0.20f, y1 = nd,
                x2 = right - nw * 0.12f, y2 = 0f,
                x3 = right, y3 = 0f,
            )

            // Top edge to the top-right corner
            lineTo(w - r, 0f)
            // Top-right rounded corner
            arcTo(
                rect = Rect(w - 2 * r, 0f, w, 2 * r),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )

            // Right edge to bottom-right corner
            lineTo(w, h - r)
            // Bottom-right rounded corner
            arcTo(
                rect = Rect(w - 2 * r, h - 2 * r, w, h),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )

            // Bottom edge to bottom-left corner
            lineTo(r, h)
            // Bottom-left rounded corner
            arcTo(
                rect = Rect(0f, h - 2 * r, 2 * r, h),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )

            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NotchedBarShape) return false
        return notchCenterX == other.notchCenterX &&
            cornerRadius == other.cornerRadius &&
            notchWidth == other.notchWidth &&
            notchDepth == other.notchDepth
    }

    override fun hashCode(): Int {
        var result = notchCenterX.hashCode()
        result = 31 * result + cornerRadius.hashCode()
        result = 31 * result + notchWidth.hashCode()
        result = 31 * result + notchDepth.hashCode()
        return result
    }
}

/** How long the flame stays lively before it burns still. */
private const val FLICKER_SECONDS = 4f

/**
 * Realistic candle flame indicator.
 *
 * Built in 5 layers back to front:
 *  1. Outer glow (radial gradient circle, BlendMode.Plus)
 *  2. Outer flame body (asymmetric teardrop with vertical gold-orange-amber gradient)
 *  3. Inner core (smaller bright white-yellow teardrop fading to edges)
 *  4. Base cooler region (translucent cool blue)
 *  5. Wick (curved dark 1dp stroke)
 *
 * Driven by layered sine waves (2.1Hz, 3.7Hz, 5.3Hz) for organic non-repeating
 * flicker, dynamic tip lean during navigation, and reduced-motion compliance.
 */
@Composable
fun CandleFlame(
    modifier: Modifier = Modifier,
    leanAngle: Float = 0f,
    scale: Float = 1f,
    alpha: Float = 1f,
    accentColor: Color = sinqColors.onHeroGold,
    timeSeconds: Float? = null,
    /** Change it to light the flame again. */
    burnKey: Any? = Unit,
    motionEnabled: Boolean = LocalMotion.current.enabled,
) {
    val sinq = sinqColors
    // The flame flickers as it is lit and then settles. It sits on every tab, so
    // a loop that never ended kept the whole app drawing for as long as it was open.
    val flicker = remember { Animatable(0f) }
    LaunchedEffect(burnKey, motionEnabled) {
        flicker.snapTo(0f)
        if (motionEnabled) {
            flicker.animateTo(FLICKER_SECONDS, tween((FLICKER_SECONDS * 1000).toInt(), easing = LinearEasing))
        }
    }
    val arke = sinq.arke
    val highlightBlue = sinq.highlightBlue
    val heroColor = sinq.hero

    // Reusable Path instances to prevent allocations in draw loop
    val outerPath = remember { Path() }
    val innerPath = remember { Path() }
    val wickPath = remember { Path() }

    Canvas(
        modifier = modifier
            .size(width = 48.dp, height = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                clip = false
            },
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val flameW = 14.dp.toPx()
        val flameH = 22.dp.toPx()

        // Read here and not above, so a flicker only redraws the flame.
        val time = timeSeconds ?: flicker.value
        val live = if (timeSeconds != null) 1f
        else ((FLICKER_SECONDS - time) / 1.5f).coerceIn(0f, 1f)

        // Multi-frequency sine waves
        val t = time.toDouble()
        val s1 = sin(2.1 * 2 * PI * t).toFloat() * live
        val s2 = sin(3.7 * 2 * PI * t).toFloat() * live
        val s3 = sin(5.3 * 2 * PI * t).toFloat() * live

        val sway = if (motionEnabled) (0.50f * s1 + 0.35f * s2 + 0.15f * s3) else 0f
        val stretch = if (motionEnabled) (1.0f + 0.08f * (0.6f * s2 + 0.4f * s1)) else 1.0f
        val widthFactor = if (motionEnabled) (1.0f - 0.05f * (0.6f * s2 + 0.4f * s1)) else 1.0f
        val tipSwayPx = sway * 1.5.dp.toPx()

        // Lean tilt in direction of travel
        val leanRad = Math.toRadians(leanAngle.toDouble()).toFloat()
        val leanTipOffset = (flameH * tan(leanRad.toDouble())).toFloat()

        val baseY = 38.dp.toPx()
        val tipX = cx + tipSwayPx + leanTipOffset
        val tipY = (baseY - flameH * stretch).coerceAtLeast(2.dp.toPx())

        // 1. Outer glow: cubic ease-out radial gradient behind flame in accent color
        val glowPulse = if (motionEnabled) {
            (0.24f + 0.05f * (0.6f * s1 + 0.4f * s3)).coerceIn(0.14f, 0.32f)
        } else {
            0.24f
        }
        val glowRadius = 24.dp.toPx()
        val flameMidY = (tipY + baseY) / 2f
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to accentColor.copy(alpha = glowPulse),
                0.24f to accentColor.copy(alpha = glowPulse * 0.55f),
                0.48f to accentColor.copy(alpha = glowPulse * 0.20f),
                0.72f to accentColor.copy(alpha = glowPulse * 0.04f),
                0.90f to accentColor.copy(alpha = glowPulse * 0.01f),
                1.0f to accentColor.copy(alpha = 0f),
                center = Offset(cx, flameMidY),
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = Offset(cx, flameMidY),
        )

        // 2. Wick: 1dp curved line, mostly hidden inside the flame base
        val wickColor = heroColor.copy(alpha = 0.90f)
        wickPath.reset()
        wickPath.moveTo(cx, baseY + 1.2.dp.toPx())
        wickPath.quadraticTo(
            cx + 0.3.dp.toPx(),
            baseY - 0.8.dp.toPx(),
            cx + 0.1.dp.toPx(),
            baseY - 2.8.dp.toPx(),
        )
        drawPath(
            path = wickPath,
            color = wickColor,
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
        )

        // 3. Outer flame body: 14dp x 22dp asymmetric teardrop with vertical gold-orange-amber gradient
        outerPath.reset()
        outerPath.moveTo(cx, baseY)
        // Left belly
        outerPath.cubicTo(
            x1 = cx - flameW * 0.62f * widthFactor,
            y1 = baseY - (baseY - tipY) * 0.28f,
            x2 = cx - flameW * 0.48f * widthFactor + tipSwayPx * 0.25f,
            y2 = baseY - (baseY - tipY) * 0.70f,
            x3 = tipX,
            y3 = tipY,
        )
        // Right belly (organic asymmetric control points)
        outerPath.cubicTo(
            x1 = cx + flameW * 0.52f * widthFactor + tipSwayPx * 0.25f,
            y1 = baseY - (baseY - tipY) * 0.68f,
            x2 = cx + flameW * 0.65f * widthFactor,
            y2 = baseY - (baseY - tipY) * 0.26f,
            x3 = cx,
            y3 = baseY,
        )
        outerPath.close()

        val warmOrange = Color(0xFFFF9800)
        val deepAmber = Color(0xFFE64A19)
        drawPath(
            path = outerPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor, warmOrange, deepAmber),
                startY = tipY,
                endY = baseY,
            ),
        )

        // 4. Inner core: smaller teardrop inside, brighter center fading to edges
        val coreS1 = sin(2.1 * 2 * PI * t + 0.85).toFloat() * live
        val coreS2 = sin(3.7 * 2 * PI * t + 1.25).toFloat() * live
        val coreSway = if (motionEnabled) (0.55f * coreS1 + 0.45f * coreS2) else 0f
        val coreTipX = cx + coreSway * 1.0.dp.toPx() + leanTipOffset * 0.65f
        val coreTipY = baseY - (baseY - tipY) * 0.60f
        val coreW = flameW * 0.50f * widthFactor

        innerPath.reset()
        innerPath.moveTo(cx, baseY - 0.5.dp.toPx())
        innerPath.cubicTo(
            x1 = cx - coreW * 0.60f,
            y1 = baseY - (baseY - coreTipY) * 0.30f,
            x2 = cx - coreW * 0.40f,
            y2 = baseY - (baseY - coreTipY) * 0.75f,
            x3 = coreTipX,
            y3 = coreTipY,
        )
        innerPath.cubicTo(
            x1 = cx + coreW * 0.42f,
            y1 = baseY - (baseY - coreTipY) * 0.75f,
            x2 = cx + coreW * 0.58f,
            y2 = baseY - (baseY - coreTipY) * 0.30f,
            x3 = cx,
            y3 = baseY - 0.5.dp.toPx(),
        )
        innerPath.close()

        val coreCenter = lerp(accentColor, Color.White, 0.88f)
        val coreYellow = lerp(accentColor, Color.White, 0.40f).copy(alpha = 0.40f)
        drawPath(
            path = innerPath,
            brush = Brush.radialGradient(
                colors = listOf(coreCenter, coreYellow, coreYellow.copy(alpha = 0f)),
                center = Offset(cx, baseY - (baseY - coreTipY) * 0.45f),
                radius = (baseY - coreTipY) * 0.75f,
            ),
        )

        // 5. Base cooler region: translucent blue-ish region at very bottom of flame
        val coolBlue = highlightBlue.copy(alpha = 0.55f)
        val deepBlue = lerp(highlightBlue, sinq.hero, 0.40f).copy(alpha = 0.35f)
        val baseRadiusW = flameW * 0.45f
        val baseRadiusH = 3.2.dp.toPx()
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(coolBlue, deepBlue, deepBlue.copy(alpha = 0f)),
                center = Offset(cx, baseY),
                radius = baseRadiusW,
            ),
            topLeft = Offset(cx - baseRadiusW, baseY - baseRadiusH * 0.65f),
            size = Size(baseRadiusW * 2f, baseRadiusH * 1.3f),
        )
    }
}

/**
 * Redesigned bottom navigation bar featuring a custom notched card surface
 * and a realistic animated candle flame active indicator.
 */
@Composable
fun AgpeyaBottomBar(
    current: Tab,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val sinq = sinqColors
    val motion = LocalMotion.current
    val density = LocalDensity.current

    val label: (Tab) -> String = {
        when (it) {
            Tab.HOME -> s.tabHome
            Tab.JOURNEY -> s.tabJourney
            Tab.LIBRARY -> s.tabLibrary
            Tab.SETTINGS -> s.tabSettings
        }
    }

    val canvasWidth = 48.dp
    val notchDepth = 13.dp
    val notchWidth = 52.dp
    val cornerRadius = 24.dp
    // The labels grow with the phone's text size, and the bar grows with them.
    val barSurfaceHeight = 60.dp + bottomBarTextGrowth()
    val flameOverlap = 12.dp
    val totalBarHeight = barSurfaceHeight + flameOverlap

    var barWidthPx by remember { mutableFloatStateOf(0f) }

    // Navigation and flame motion animatables
    val notchXAnim = remember { Animatable(0f) }
    val leanAngleAnim = remember { Animatable(0f) }
    val igniteScale = remember { Animatable(1f) }
    val igniteAlpha = remember { Animatable(1f) }

    val targetX = if (barWidthPx > 0f) {
        barWidthPx * (current.ordinal + 0.5f) / Tab.entries.size
    } else 0f

    LaunchedEffect(targetX, barWidthPx) {
        if (barWidthPx <= 0f) return@LaunchedEffect
        if (notchXAnim.value <= 0f) {
            notchXAnim.snapTo(targetX)
            leanAngleAnim.snapTo(0f)
            igniteScale.snapTo(1f)
            igniteAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        if (targetX == notchXAnim.value) return@LaunchedEffect

        if (motion.enabled) {
            val dir = if (targetX > notchXAnim.value) 1f else -1f
            // Flame leans in direction of travel, then settles upright with damped spring
            launch {
                leanAngleAnim.animateTo(
                    targetValue = dir * 14f,
                    animationSpec = tween(durationMillis = 110, easing = LinearOutSlowInEasing),
                )
                leanAngleAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow,
                    ),
                )
            }
            // Decelerating slide for notch and flame, with ignition pop on arrival
            launch {
                igniteScale.animateTo(
                    targetValue = 0.70f,
                    animationSpec = tween(80),
                )
                notchXAnim.animateTo(
                    targetValue = targetX,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                )
                launch {
                    igniteAlpha.snapTo(0.6f)
                    igniteAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(150),
                    )
                }
                igniteScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
        } else {
            notchXAnim.snapTo(targetX)
            leanAngleAnim.snapTo(0f)
            igniteScale.snapTo(1f)
            igniteAlpha.snapTo(1f)
        }
    }

    val barShape = remember(notchXAnim.value) {
        NotchedBarShape(
            notchCenterX = notchXAnim.value,
            cornerRadius = cornerRadius,
            notchWidth = notchWidth,
            notchDepth = notchDepth,
        )
    }

    val barGradient = remember {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.06f),
            0.55f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.18f),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer(clip = false)
            .navigationBarsPadding()
            .padding(horizontal = Spacing.md)
            .padding(bottom = Spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalBarHeight)
                .graphicsLayer(clip = false),
        ) {
            // 1. Notched bar surface with tabs
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = flameOverlap)
                    .height(barSurfaceHeight)
                    .clip(barShape)
                    .background(sinq.hero, barShape)
                    .background(barGradient, barShape)
                    .border(BorderStroke(1.dp, sinq.onHeroGold.copy(alpha = 0.20f)), barShape)
                    .onSizeChanged { barWidthPx = it.width.toFloat() },
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Tab.entries.forEach { tab ->
                        TabSlot(
                            tab = tab,
                            label = label(tab),
                            selected = tab == current,
                            onSelect = { onSelect(tab) },
                        )
                    }
                }
            }

            // 2. Active Indicator: Candle Flame (unclipped in parent Box)
            // Flame base is at flameOverlap + 2.5dp (inside the dip).
            // In CandleFlame Canvas, baseY is at 38dp.
            // Translation places baseY at (flameOverlap + 2.5dp).
            if (barWidthPx > 0f) {
                val canvasWidthPx = with(density) { canvasWidth.toPx() }
                val flameTopYPx = with(density) { (flameOverlap + 2.5.dp - 38.dp).toPx() }

                CandleFlame(
                    burnKey = current,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .graphicsLayer {
                            translationX = notchXAnim.value - canvasWidthPx / 2f
                            translationY = flameTopYPx
                            scaleX = igniteScale.value
                            scaleY = igniteScale.value
                            this.alpha = igniteAlpha.value
                            clip = false
                        },
                    leanAngle = leanAngleAnim.value,
                    accentColor = sinq.onHeroGold,
                    motionEnabled = motion.enabled,
                )
            }
        }
    }
}

/** Material's expanded-width counterpart to [AgpeyaBottomBar]. */
@Composable
fun AgpeyaNavigationRail(current: Tab, onSelect: (Tab) -> Unit) {
    val s = LocalStrings.current
    val sinq = sinqColors
    val label: (Tab) -> String = {
        when (it) {
            Tab.HOME -> s.tabHome
            Tab.JOURNEY -> s.tabJourney
            Tab.LIBRARY -> s.tabLibrary
            Tab.SETTINGS -> s.tabSettings
        }
    }
    NavigationRail(
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        header = { SinqWordmark(Modifier.padding(vertical = Spacing.lg)) },
    ) {
        Tab.entries.forEach { tab ->
            NavigationRailItem(
                selected = tab == current,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        imageVector = if (tab == current) tab.selectedIcon else tab.icon,
                        contentDescription = null,
                        modifier = Modifier.size(IconSize.medium),
                    )
                },
                label = {
                    Text(
                        label(tab),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = sinq.onHeroGold,
                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                    indicatorColor = sinq.hero,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@Composable
private fun RowScope.TabSlot(
    tab: Tab,
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val sinq = sinqColors
    val motion = LocalMotion.current

    // Spring scale pop on selection
    val iconScale = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected && motion.enabled) {
            iconScale.snapTo(0.90f)
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        } else {
            iconScale.snapTo(1f)
        }
    }

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(MaterialTheme.shapes.medium)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onSelect,
            )
            .semantics { contentDescription = label }
            .padding(top = 6.5.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        // Active icon with warm flame glow, scale pop, and crossfade
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = iconScale.value
                    scaleY = iconScale.value
                }
                .then(
                    if (selected) {
                        Modifier.drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        sinq.onHeroGold.copy(alpha = 0.16f),
                                        Color.Transparent,
                                    ),
                                    radius = size.maxDimension * 0.95f,
                                ),
                            )
                        }
                    } else Modifier
                ),
        ) {
            Crossfade(
                targetState = selected,
                animationSpec = motion.spec(150),
                label = "tabIconCrossfade",
            ) { isSelected ->
                Icon(
                    imageVector = if (isSelected) tab.selectedIcon else tab.icon,
                    contentDescription = null,
                    tint = if (isSelected) sinq.onHeroGold else sinq.onHeroMuted,
                    modifier = Modifier.size(IconSize.medium),
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(
                density.density,
                density.fontScale.coerceAtMost(MAX_BAR_FONT_SCALE),
            ),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) sinq.onHeroGold else sinq.onHeroMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFEFEDE2)
@Composable
fun AgpeyaBottomBarPreview() {
    AgpeyaTheme {
        AgpeyaBottomBar(current = Tab.HOME, onSelect = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0E3B31)
@Composable
fun CandleFlamePreview() {
    AgpeyaTheme {
        Box(modifier = Modifier.padding(24.dp)) {
            CandleFlame()
        }
    }
}
