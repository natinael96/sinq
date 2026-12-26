package com.sinq.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One place to build the text styles used by every reader (prayers, Psalter,
 * scripture, ስንክሳር, ውዳሴ ማርያም), so the bundled faces stay optically consistent.
 *
 * Two things make this necessary:
 *
 *  1. **The faces are not the same size at the same `sp`.** Their x-heights
 *     differ by up to 10% (Zemenay 0.528 em vs Abyssinica 0.480 em), so a page
 *     set at 19sp looks noticeably bigger or smaller purely from the choice of
 *     font. [opticalScale] normalizes that against Abyssinica, the default.
 *
 *  2. **Their vertical metrics differ even more** (total line box ranges from
 *     0.88 em to 1.41 em). Left alone, Android derives line spacing from those
 *     metrics and the same `lineHeight` yields visibly different leading per
 *     font. Turning off the legacy font padding and centering the line box makes
 *     the requested `lineHeight` authoritative instead of advisory.
 */

/** Per-face size correction, normalized to Abyssinica SIL's x-height (0.480 em). */
private fun opticalScale(family: FontFamily): Float = when (family) {
    AbayLight -> 1.05f     // x-height 0.459 em — runs small
    BelaBereka -> 0.96f    // 0.500 em
    Zemenay -> 0.91f       // 0.528 em
    AbbaGarima -> 0.96f    // 0.500 em
    else -> 1f             // Abyssinica SIL, the baseline
}

/**
 * Leading for Ethiopic body text, as a multiple of the font size. Ethiopic needs
 * more air than Latin, but the previous 1.85–2.0 range left prayer pages feeling
 * sparse and pushed long ስንክሳር readings well past a screenful.
 */
const val READING_LINE_HEIGHT = 1.62f

val LocalReadingLineSpacing = staticCompositionLocalOf { READING_LINE_HEIGHT }
val LocalReadingTextAlign = staticCompositionLocalOf { TextAlign.Justify }
val LocalFollowSystemFontScale = staticCompositionLocalOf { false }

/** Tighter leading for headings and single-line labels, which don't need the air. */
const val TITLE_LINE_HEIGHT = 1.35f

/** Even line distribution with the legacy font padding removed. */
private val EvenLines = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

@Suppress("DEPRECATION")
private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

/**
 * The body style for reader text at [fontSp] (the user's font-size step), in the
 * face they picked. [lineHeightMultiplier] can be raised for verse-like text
 * that benefits from extra air.
 */
@Composable
@ReadOnlyComposable
fun readingBodyStyle(
    fontSp: Int,
    lineHeightMultiplier: Float = LocalReadingLineSpacing.current,
): TextStyle {
    val family = LocalReadingFont.current
    val followSystem = LocalFollowSystemFontScale.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val optical = opticalScale(family)
    val effectiveSp = if (followSystem || density.fontScale <= 0f) {
        fontSp * optical
    } else {
        (fontSp * optical) / density.fontScale
    }
    return TextStyle(
        fontFamily = family,
        fontSize = effectiveSp.sp,
        lineHeight = (effectiveSp * lineHeightMultiplier).sp,
        platformStyle = NoFontPadding,
        lineHeightStyle = EvenLines,
        textAlign = LocalReadingTextAlign.current,
        fontSynthesis = androidx.compose.ui.text.font.FontSynthesis.None,
    )
}


/** The rendered size of [fontSp] in the current face — for callers that need to
 *  size something (a numeral gutter, a superscript) against the running text. */
@Composable
@ReadOnlyComposable
fun scaledReadingSp(fontSp: Int): TextUnit {
    val family = LocalReadingFont.current
    val followSystem = LocalFollowSystemFontScale.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val optical = opticalScale(family)
    val effectiveSp = if (followSystem || density.fontScale <= 0f) {
        fontSp * optical
    } else {
        (fontSp * optical) / density.fontScale
    }
    return effectiveSp.sp
}

/**
 * The gap between two verses, scaled with the text.
 *
 * Fixed padding is wrong here: at 17sp a 4dp gap separates verses cleanly, but
 * at 29sp — where the leading inside a verse has itself grown to ~47dp — that
 * same gap disappears and the page turns into one undifferentiated block. Tying
 * it to the font size keeps verses distinct at every step.
 */
fun readingVerseGap(fontSp: Int): Dp = (fontSp * 0.26f).dp

/**
 * The widest a column of reading text is allowed to get.
 *
 * On a phone this never binds; on a tablet or an unfolded foldable it stops a
 * line from running to 90+ characters, which is where the eye starts losing its
 * place on the return sweep.
 */
val ReadingMaxWidth: Dp = 640.dp

/**
 * Re-cast a Material type-scale style (a section title, a psalm heading) in the
 * reader's face. Applies the same optical correction and even line distribution
 * as the body, so a heading in Zemenay doesn't tower over one in Abay Light.
 */
@Composable
@ReadOnlyComposable
fun TextStyle.inReadingFont(lineHeightMultiplier: Float = TITLE_LINE_HEIGHT): TextStyle {
    val family = LocalReadingFont.current
    val size = fontSize * opticalScale(family)
    return copy(
        fontFamily = family,
        fontSize = size,
        lineHeight = size * lineHeightMultiplier,
        platformStyle = NoFontPadding,
        lineHeightStyle = EvenLines,
        textAlign = LocalReadingTextAlign.current,
    )
}
