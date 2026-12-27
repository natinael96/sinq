package com.sinq.app.ui.common

import androidx.compose.ui.semantics.selected
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.core.net.toUri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.LocalMotion
import com.sinq.app.ui.theme.Motion
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.theme.sinqColors
import kotlinx.coroutines.delay

/**
 * The app's shared surfaces and rows.
 *
 * Screens are expected to reach for these rather than assembling their own
 * `Surface(shape = …, border = …)` each time — that is what kept four slightly
 * different cards and three slightly different list rows alive at once.
 */

// ── Section headers ──────────────────────────────────────────────────────────

/**
 * The gold heading that names a block of the page. Set at [SectionTitleStyle] —
 * a step up from the labels around it, and bold — so a long scroll reads as a
 * sequence of named blocks rather than one undifferentiated column.
 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = SectionTitleStyle,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

/**
 * The one type role for section names, shared by [SectionHeader] and
 * [CollapsibleHeader] so a collapsible block sits at the same rank as a plain
 * one instead of looking like a lesser heading with a chevron.
 */
private val SectionTitleStyle: androidx.compose.ui.text.TextStyle
    @Composable get() = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)

/**
 * A section header that opens and closes what follows it. The chevron rotates
 * rather than swapping glyphs, which reads as one continuous gesture instead of
 * two states.
 */
@Composable
fun CollapsibleHeader(
    text: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    /** A count or short status shown before the chevron. */
    badge: String? = null,
) {
    val motion = LocalMotion.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.spec(Motion.standard),
        label = "chevron",
    )
    val s = LocalStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            // The chevron's direction is the only thing telling a sighted user
            // what this tap will do; onClickLabel says the same to everyone else.
            .clickable(
                onClickLabel = if (expanded) s.collapse else s.expand,
                onClick = onToggle,
            )
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = SectionTitleStyle,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
        )
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(Spacing.sm))
        }
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(IconSize.medium)
                .rotate(rotation),
        )
    }
}

// ── Surfaces ─────────────────────────────────────────────────────────────────

/**
 * The one card in the app: same radius, same padding, whether or not it is
 * tappable, set on the page by its colour alone.
 *
 * No line around it and no shadow under it. A line is only ever a hairline
 * between two rows of the same card.
 */
/**
 * The app's name, small, at the top of a root page.
 *
 * Not a headline — a mark. The full-size wordmark went in the compaction and
 * took the pages' top edge with it: with nothing above the first line, ቤት and
 * ጉዞ read as content pushed against the status bar. This gives the eye
 * somewhere to start for about 22 dp instead of the 40 the headline cost.
 */
/**
 * Open this app's notification settings, falling back to the app's own page.
 *
 * `ACTION_APP_NOTIFICATION_SETTINGS` only exists from Oreo, and minSdk here is
 * 23, so on API 23–25 the unguarded call throws ActivityNotFoundException and
 * takes the screen down. Those versions have no per-app notification page at
 * all; the app detail page is where the setting lives.
 */
fun openNotificationSettings(context: android.content.Context) {
    val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        android.content.Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", context.packageName, null),
        )
    }
    runCatching { context.startActivity(intent) }
}

fun openBatteryOptimizationSettings(context: android.content.Context) {
    runCatching {
        val intent = android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        runCatching {
            val intent = android.content.Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.fromParts("package", context.packageName, null),
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}

/**
 * Open a link in whatever the reader browses with.
 *
 * Wrapped because a device can have no browser at all — a stripped ROM, a
 * managed profile, an emulator — and an unhandled ACTION_VIEW takes the screen
 * down. Report unavailable handlers so the person knows why a link did not open.
 */
fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, url.toUri()),
        )
    }.onFailure {
        android.widget.Toast.makeText(context, com.sinq.app.R.string.external_link_unavailable,
            android.widget.Toast.LENGTH_LONG).show()
    }
}
/** Where the app sends people who have something to tell the maintainer. */
const val FEEDBACK_URL = "https://sinq.natinael96.tech/feedback.html"
/** The full public privacy policy hosted on the app's website. */
const val PRIVACY_URL = "https://sinq.natinael96.tech/privacy-policy.html"
/** Comprehensive liturgical user manual and button flow guide. */
const val GUIDE_URL = "https://sinq.natinael96.tech/guide.html"
const val PLAY_STORE_URL = "market://details?id=com.sinq.app"
const val PLAY_STORE_WEB_URL = "https://play.google.com/store/apps/details?id=com.sinq.app"

/** Opens the app's Google Play Store listing for reviews, falling back to browser. */
fun openPlayStore(context: android.content.Context) {
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, PLAY_STORE_URL.toUri()).apply {
        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        openUrl(context, PLAY_STORE_WEB_URL)
    }
}

@Composable
fun SinqWordmark(modifier: Modifier = Modifier) {
    Text(
        text = "ስንቅ",
        style = MaterialTheme.typography.titleLarge.inReadingFont(),
        color = MaterialTheme.colorScheme.secondary,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
fun SinqCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    /** Draw attention to this card without changing its shape or size. */
    accented: Boolean = false,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.xl, vertical = Spacing.lg),
    fillMaxHeight: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (fillMaxHeight) Arrangement.Center else Arrangement.Top,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.large,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalMotion.current
    // On ትጋት's pure black the usual card is all but black itself, and with no
    // line around it there would be nothing left to see.
    val scheme = MaterialTheme.colorScheme
    val plain = if (scheme.background == Color.Black) scheme.surfaceContainerHighest else scheme.surface
    val fill by animateColorAsState(
        targetValue = if (accented) scheme.secondary.copy(alpha = 0.10f).compositeOver(plain) else plain,
        animationSpec = motion.spec(Motion.standard),
        label = "cardFill",
    )
    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillMaxHeight) Modifier.fillMaxHeight() else Modifier)
                .padding(contentPadding),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = fill,
            content = body,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = fill,
            content = body,
        )
    }
}

/**
 * The brand's green gradient card — reserved for primary daily actions such as
 * the prayer for now and today's Gitsawe.
 *
 * [glow] adds the soft gold bloom in the top corner. It is a single clipped
 * radial gradient, not a blur, so it costs nothing to draw.
 */
@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    glow: Boolean = true,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.xl, vertical = Spacing.lg),
    content: @Composable RowScope.() -> Unit,
) {
    val sinq = sinqColors
    val glowColor = sinq.heroGlow
    val body: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (!glow) Modifier else Modifier.drawWithCache {
                        // The same bloom as before — a 104dp circle hung off the
                        // top-end corner, clipped by the card — but drawn rather
                        // than laid out. As a child it had a size of its own, so
                        // a card asked how short it could be answered 104dp,
                        // which is not true of the card and matters now that
                        // FillColumn asks exactly that question.
                        val radius = 52.dp.toPx()
                        val centre = Offset(size.width - 28.dp.toPx(), 28.dp.toPx())
                        val brush = Brush.radialGradient(
                            colors = listOf(glowColor, Color.Transparent),
                            center = centre,
                            radius = radius,
                        )
                        onDrawBehind { drawCircle(brush, radius = radius, center = centre) }
                    },
                ),
            // Given more height than the text needs — which is what FillColumn
            // does on a tall screen — the text sits in the middle of the card
            // rather than at the top of it. At its own height this is a no-op.
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f
    val goldBorder = if (isDark) {
        BorderStroke(0.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f))
    } else null

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = sinq.hero,
            contentColor = sinq.onHero,
            border = goldBorder,
            content = body,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = sinq.hero,
            contentColor = sinq.onHero,
            border = goldBorder,
            content = body,
        )
    }
}

/** The one thing to do from a [HeroCard]: gold on the green, the width of the card. */
@Composable
fun HeroButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = sinqColors.onHeroGold,
            contentColor = sinqColors.hero,
        ),
    ) { Text(label, textAlign = TextAlign.Center) }
}

/** The app's divider: one weight, one colour, everywhere. */
@Composable
fun SinqDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

// ── Rows ─────────────────────────────────────────────────────────────────────

/**
 * A plain list row: optional leading icon, a title, an optional second line, and
 * whatever belongs at the end. Height comes from the content plus a fixed
 * padding, and a 48dp floor keeps the tap target reachable however short the
 * label is.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val titleColor = if (enabled) MaterialTheme.colorScheme.onBackground
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            // sm, not md: a one-line row is held at 48 dp by heightIn either
            // way, so this only tightens the two-line rows, which are most of
            // ቅንብሮች — 69 dp down to 61.
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                leadingIcon,
                contentDescription = null,
                tint = leadingTint ?: MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(IconSize.medium),
            )
            Spacer(Modifier.width(Spacing.lg))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}

/** A row that leads somewhere. The chevron is the only affordance it needs. */
@Composable
fun NavRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
) {
    ListRow(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        leadingIcon = leadingIcon,
        onClick = onClick,
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(IconSize.medium),
        )
    }
}

/**
 * A setting you turn on or off. The whole row toggles — a 56dp-wide switch is a
 * poor target compared to the full width of the screen — and the switch itself
 * is marked decorative so a screen reader announces the row once, not twice.
 */
@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            // `toggleable`, not `clickable`: it carries the on/off state into the
            // accessibility tree, so TalkBack announces "switch, on" for the row.
            // A plain clickable would have announced a button with no state —
            // which is exactly what silencing the Switch below would have cost.
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(Spacing.md))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

// ── Standardized Interactive Buttons ──────────────────────────────────────────

/**
 * Primary call-to-action button for positive commitments (Save, Continue, Log).
 * Enforces a 48dp minimum touch target, consistent padding, and prominent shape.
 */
@Composable
fun SinqPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = Spacing.xl, vertical = Spacing.sm),
        content = content,
    )
}

/**
 * Soft pill for secondary, independent actions (e.g. "+ Add Habit", "+ Add Vow"):
 * a gold tint behind the words, a 48dp target, an optional leading icon.
 */
@Composable
fun SinqSoftButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val gold = MaterialTheme.colorScheme.secondary
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = gold.copy(alpha = 0.14f),
            contentColor = MaterialTheme.colorScheme.onBackground,
            disabledContainerColor = gold.copy(alpha = 0.06f),
        ),
        contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = gold,
                modifier = Modifier.size(com.sinq.app.ui.theme.IconSize.small),
            )
            Spacer(Modifier.width(Spacing.sm))
        }
        content()
    }
}
/**
 * Liturgical gold & deep green color configuration for Material 3 TimePicker,
 * consistent across bottom sheets and dialogs throughout the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun sinqTimePickerColors(): androidx.compose.material3.TimePickerColors = androidx.compose.material3.TimePickerDefaults.colors(
    clockDialColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    clockDialSelectedContentColor = MaterialTheme.colorScheme.onPrimary,
    clockDialUnselectedContentColor = MaterialTheme.colorScheme.onSurface,
    selectorColor = MaterialTheme.colorScheme.primary,
    timeSelectorSelectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    timeSelectorSelectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    timeSelectorUnselectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    timeSelectorUnselectedContentColor = MaterialTheme.colorScheme.onSurface,
)

/**
 * Standardized Time Picker Dialog matching Sinq's sacred surface aesthetic.
 *
 * Prevents the double-padding and unalignment that happens when TimePicker
 * is placed into an ordinary AlertDialog's text slot. Ensures the clock face
 * is centered, properly padded, and comfortable on all screen widths.
 */
@Composable
fun SinqTimePickerDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit,
) {
    val s = LocalStrings.current
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(Spacing.lg)
                .widthIn(min = 328.dp, max = 360.dp)
                .fillMaxWidth(0.92f),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = Spacing.lg, vertical = Spacing.xl)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Spacing.md),
                )
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    content()
                }
                Spacer(Modifier.height(Spacing.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(s.cancel)
                    }
                    Spacer(Modifier.width(Spacing.sm))
                    SinqPrimaryButton(onClick = onConfirm) {
                        Text(s.save)
                    }
                }
            }
        }
    }
}

/**
 * Semantic button for destructive operations (Delete, Remove).
 * Uses semantic error role coloring for TalkBack and visual warning.
 */
@Composable
fun SinqDestructiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            contentColor = MaterialTheme.colorScheme.error,
        ),
        content = content,
    )
}

/**
 * Standardized stepper increment/decrement button with vector icon and 48dp touch bounds.
 */
@Composable
fun SinqStepperButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            modifier = Modifier.size(com.sinq.app.ui.theme.IconSize.small),
        )
    }
}

// ── Selection ────────────────────────────────────────────────────────────────

/** One edition a reader can be switched to; [short] is what the pill has room for. */
data class EditionOption<T>(val value: T, val label: String, val short: String = label)

/**
 * The edition being read, and the way to another: one pill naming the current
 * one, opening one menu. Every reader with more than one edition uses this, so
 * the control says the same thing wherever it is met.
 */
@Composable
fun <T> EditionMenu(
    options: List<EditionOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val ink = MaterialTheme.colorScheme.onSecondaryContainer
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(
                    onClickLabel = s.translationPickerLabel,
                    role = Role.DropdownList,
                    onClick = { open = true },
                )
                .heightIn(min = 48.dp)
                // The pill is drawn inside its touch area, so it stays light in
                // the bar while the finger still gets the full 48dp.
                .padding(vertical = 6.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = options.firstOrNull { it.value == selected }?.short.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = ink,
                maxLines = 1,
            )
            Icon(
                Icons.Outlined.ArrowDropDown,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(IconSize.small),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                val current = option.value == selected
                DropdownMenuItem(
                    modifier = Modifier.semantics { this.selected = current },
                    text = {
                        Text(
                            option.label,
                            color = if (current) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingIcon = if (current) {
                        {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(IconSize.small),
                            )
                        }
                    } else null,
                    onClick = {
                        open = false
                        if (!current) onSelect(option.value)
                    },
                )
            }
        }
    }
}

/**
 * A door at the foot of a reading: where to go on from here.
 *
 * Chips rather than rows, because a stack of full-width rows made the foot of a
 * short passage longer than the passage, and chips wrap so a third one costs a
 * line only when it needs one.
 *
 * One that stays inside the app is tinted in the page's gold; one that leaves is
 * tinted grey and carries the mark that says so.
 */
@Composable
fun DoorChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    external: Boolean = false,
    /**
     * Grey and muted, for a chip that undoes rather than opens — አቁም
     * beside ካርታው. It is not painted in the error colour: stopping a plan is
     * a decision, not a mistake, and what was read is kept either way.
     */
    quiet: Boolean = false,
) {
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    val plain = external || quiet
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (plain) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f) else gold.copy(alpha = 0.14f),
            )
            .clickable(onClick = onClick)
            .semantics { role = Role.Button }
            // The app's own floor for anything you tap, chip or row alike.
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else gold,
            modifier = Modifier.size(IconSize.small),
        )
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
        if (external) {
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = s.opensOutside,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/**
 * A selectable pill — the ግጻዌ office switcher, a scripture chapter. The fill and
 * the label cross-fade between states so selection reads as a change rather than
 * a repaint, and the row is marked `selected` for screen readers so the state
 * isn't carried by colour alone.
 */
@Composable
fun SelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotion.current
    val background by animateColorAsState(
        targetValue = if (selected) sinqColors.hero else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
        animationSpec = motion.spec(Motion.fast),
        label = "pillBackground",
    )
    val content by animateColorAsState(
        targetValue = if (selected) sinqColors.onHero else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = motion.spec(Motion.fast),
        label = "pillContent",
    )
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(background)
            // `selectable` (not `clickable`) so the selected state reaches
            // TalkBack — it must never be carried by the fill colour alone.
            .selectable(selected = selected, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}

/**
 * One choice out of two to four, all of them in view: a track with the chosen
 * one raised on it. For switching what a page shows — a service, a testament, a
 * language — where [SelectPill] is for filtering a list.
 */
@Composable
fun <T> SwitchBar(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(scheme.onSurface.copy(alpha = 0.07f))
            .padding(Spacing.xs)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            val fill by animateColorAsState(
                targetValue = if (on) sinqColors.hero else Color.Transparent,
                animationSpec = motion.spec(Motion.fast),
                label = "switchFill",
            )
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(fill)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(value) })
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) sinqColors.onHero else scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Related rows in one card, a hairline between each and the next. Each entry of
 * [rows] draws one; leave out a row that does not apply rather than passing an
 * empty one, or its hairline stays behind.
 */
@Composable
fun RowGroup(
    rows: List<@Composable () -> Unit>,
    modifier: Modifier = Modifier,
) {
    if (rows.isEmpty()) return
    SinqCard(modifier, contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)) {
        rows.forEachIndexed { i, row ->
            if (i > 0) SinqDivider()
            row()
        }
    }
}

/** One line of the ⋮ menu. */
data class MenuAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** ⋮ — what a page can do beyond the thing it is for. */
@Composable
fun OverflowMenu(actions: List<MenuAction>) {
    if (actions.isEmpty()) return
    val s = LocalStrings.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = s.moreActions, modifier = Modifier.size(IconSize.medium))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    leadingIcon = { Icon(action.icon, contentDescription = null, modifier = Modifier.size(IconSize.medium)) },
                    onClick = { open = false; action.onClick() },
                )
            }
        }
    }
}

/** A sheet from the bottom: a title, what it is about, and room for the keyboard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SinqSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = Spacing.screen)
                .padding(bottom = Spacing.xxl),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(Spacing.md))
            content()
        }
    }
}

/**
 * One row of a card too long to compose at once: a lazy list draws each row
 * with this, and together they make the one card [RowGroup] would.
 */
@Composable
fun GroupedRow(first: Boolean, last: Boolean, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val top = if (first) 20.dp else 0.dp
    val bottom = if (last) 20.dp else 0.dp
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(top, top, bottom, bottom),
        color = if (scheme.background == Color.Black) scheme.surfaceContainerHighest else scheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = Spacing.lg)) {
            if (!first) SinqDivider()
            content()
        }
    }
}

// ── States ───────────────────────────────────────────────────────────────────

/**
 * Loading. The spinner waits [afterMillis] before appearing: content that
 * resolves in 40ms should look instant, not flash a spinner at the user.
 */
@Composable
fun LoadingPanel(modifier: Modifier = Modifier, afterMillis: Long = 150) {
    val show by produceState(initialValue = false) {
        delay(afterMillis)
        value = true
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (show) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.secondary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/**
 * Nothing here, or something went wrong.
 *
 * [body] is expected to say what happened and what to do about it — and, when
 * an operation failed, whether the user's own data is affected. A stack trace or
 * an error code is never the message.
 */
@Composable
fun StatePanel(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xxl, vertical = Spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(Spacing.lg))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Spacing.md))
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

// ── Chrome ───────────────────────────────────────────────────────────────────

/**
 * The app bar every secondary screen uses: title, an optional second line for
 * context (a date, a chapter), a back arrow, and actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SinqTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    /** A third line, tinted gold — a liturgical season, a feast. */
    accentLine: String? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    titleContent: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val s = LocalStrings.current
    TopAppBar(
        modifier = modifier,
        title = {
            if (titleContent != null) {
                titleContent()
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = if (subtitle == null && accentLine == null) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (accentLine != null) {
                        Text(
                            accentLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = s.back,
                        modifier = Modifier.size(IconSize.medium),
                    )
                }
            }
        },
        actions = actions,
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

/**
 * How every tab begins: its name, a line under it, and its actions, all at one
 * height so that moving between tabs does not move the top of the page.
 */
@Composable
fun TabHeader(
    title: String,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = TabHeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}

/** ቤት leads with the date rather than a title, and holds the same height. */
val TabHeaderHeight = 56.dp

/**
 * ‹ label › — one step back or forward through months, years or weeks.
 *
 * Chevrons and not arrows: an arrow pointing left is Back, and it sat directly
 * under the real one.
 */
@Composable
fun PeriodStepper(
    label: String,
    previousDescription: String,
    nextDescription: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    nextEnabled: Boolean = true,
    previousEnabled: Boolean = true,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SinqStepperButton(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, previousDescription, onPrevious, enabled = previousEnabled)
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            trailing()
        }
        SinqStepperButton(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight, nextDescription, onNext, enabled = nextEnabled,
        )
    }
}

/**
 * The way on to the chapter before and the chapter after.
 *
 * It was two bare text buttons in the muted ink, pushed to the far corners of
 * a full-width row — the least emphatic thing on a page whose whole business is
 * moving through chapters, and the two readers carried a copy each. One pair of
 * doors now, in the same gold-tinted shape as every other door in the app, each
 * naming the chapter it opens rather than saying "next".
 *
 * The pair holds its sides: at the first chapter the ‹ side is empty rather
 * than letting › slide across, so the control does not move under the thumb
 * between one chapter and the next.
 */
@Composable
fun ChapterStepper(
    previousLabel: String?,
    nextLabel: String?,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (onPrevious == null && onNext == null) return
    Row(
        modifier = modifier.fillMaxWidth().padding(top = Spacing.xl),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onPrevious != null && previousLabel != null) {
            StepperHalf(
                label = previousLabel,
                leading = true,
                onClick = onPrevious,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (onNext != null && nextLabel != null) {
            StepperHalf(
                label = nextLabel,
                leading = false,
                onClick = onNext,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun StepperHalf(
    label: String,
    leading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gold = MaterialTheme.colorScheme.secondary
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(gold.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .semantics { role = Role.Button }
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (leading) Arrangement.Start else Arrangement.End,
    ) {
        if (leading) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = null,
                tint = gold,
                modifier = Modifier.size(IconSize.small),
            )
            Spacer(Modifier.width(Spacing.xs))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!leading) {
            Spacer(Modifier.width(Spacing.xs))
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = gold,
                modifier = Modifier.size(IconSize.small),
            )
        }
    }
}
