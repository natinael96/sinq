package com.sinq.app.ui.common

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.data.SettingsRepository
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.LocalMotion
import com.sinq.app.ui.theme.Motion
import com.sinq.app.ui.theme.ReadingMaxWidth
import com.sinq.app.ui.theme.Spacing

/** Room every reading leaves at its foot, so its last line clears [ReaderBottomBar]. */
val ReaderBarRoom = 96.dp

/**
 * The two bars of a reader, which leave as one when the text is scrolled down
 * and come back as one when it is scrolled up or tapped. With a screen reader
 * on they stay: a control that has slid away cannot be found by touch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
class ReaderBars internal constructor(val top: TopAppBarScrollBehavior) {
    val visible: Boolean by derivedStateOf { top.state.collapsedFraction < 0.5f }

    fun show() {
        top.state.heightOffset = 0f
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberReaderBars(): ReaderBars {
    val context = LocalContext.current
    val spoken = remember { SettingsRepository.isTalkBackEnabled(context) }
    val top = TopAppBarDefaults.enterAlwaysScrollBehavior(canScroll = { !spoken })
    return remember(top) { ReaderBars(top) }
}

@OptIn(ExperimentalMaterial3Api::class)
fun Modifier.readerBars(bars: ReaderBars): Modifier = nestedScroll(bars.top.nestedScrollConnection)

/** One side of the reader's bottom bar: what it leads to, and going there. */
class ReaderTurn(val label: String, val onClick: () -> Unit)

/**
 * The bar at the foot of every reader: back, where you are, on. The middle opens
 * the contents where there are any, or what [middleOpens] names.
 *
 * It floats over the text and takes no room of its own. Were it part of the
 * layout, its coming back at the end of a reading would move the very end that
 * brought it back.
 */
@Composable
fun ReaderBottomBar(
    visible: Boolean,
    middle: String,
    modifier: Modifier = Modifier,
    previous: ReaderTurn? = null,
    next: ReaderTurn? = null,
    /** What the middle opens, for the screen reader; the contents unless said otherwise. */
    middleOpens: String? = null,
    onMiddle: (() -> Unit)? = null,
) {
    val motion = LocalMotion.current
    val s = LocalStrings.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(motion.spec(Motion.standard)) { it } + fadeIn(motion.spec(Motion.fast)),
        exit = slideOutVertically(motion.spec(Motion.standard)) { it } + fadeOut(motion.spec(Motion.fast)),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = ReadingMaxWidth).fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = groupedCardColor(),
                shadowElevation = 6.dp,
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Where the letters are large there is room for one name, and the
                    // place comes first: the sides keep their arrows and are still
                    // read out by name.
                    val roomy = LocalDensity.current.fontScale <= 1.3f
                    val side = if (roomy) 1f else 0.4f
                    BarPart(previous?.onClick, previous?.let { s.readerPrevious(it.label) }, Modifier.weight(side), Arrangement.Start) {
                        previous?.let {
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(IconSize.small),
                            )
                            if (roomy) BarText(it.label, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f, fill = false))
                        }
                    }
                    BarPart(onMiddle, onMiddle?.let { "${middleOpens ?: s.contents}, $middle" }, Modifier.weight(1.15f), Arrangement.Center) {
                        BarText(middle, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f, fill = false))
                    }
                    BarPart(next?.onClick, next?.let { s.readerNext(it.label) }, Modifier.weight(side), Arrangement.End) {
                        next?.let {
                            if (roomy) BarText(it.label, MaterialTheme.colorScheme.secondary, Modifier.weight(1f, fill = false))
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(IconSize.small),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarText(text: String, color: Color, modifier: Modifier) {
    Text(
        text, modifier, color = color, style = MaterialTheme.typography.labelLarge,
        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
    )
}

@Composable
private fun BarPart(
    onClick: (() -> Unit)?,
    spoken: String?,
    modifier: Modifier,
    arrangement: Arrangement.Horizontal,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = arrangement,
        content = content,
    )
}

/** The end of a prayer: the flame, that it was prayed, what comes next, and the one way on. */
@Composable
fun ReaderEnding(
    title: String,
    body: String?,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(top = Spacing.huge, bottom = Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Candle(
            lit = true,
            contentDescription = title,
            bodyColor = MaterialTheme.colorScheme.onSurfaceVariant,
            flameColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(width = 26.dp, height = 44.dp),
        )
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        if (body != null) {
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.size(Spacing.xs))
        SinqPrimaryButton(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(actionLabel) }
    }
}
