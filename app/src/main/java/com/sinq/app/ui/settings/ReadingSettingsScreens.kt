@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sinq.app.ui.settings

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Remove
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqStepperButton
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Church
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.runtime.CompositionLocalProvider
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.PrayerLevel
import com.sinq.app.data.ThemeChoice
import com.sinq.app.data.HomeHorizonMode
import com.sinq.app.ui.common.AgpeyaBottomBar
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.Tab
import com.sinq.app.ui.common.ToggleRow
import com.sinq.app.ui.theme.LocalMotion
import com.sinq.app.ui.theme.Motion
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField



@Composable
internal fun ReadingFontPicker(
    selected: com.sinq.app.data.ReadingFont,
    onSelect: (com.sinq.app.data.ReadingFont) -> Unit,
) {
    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        FONT_CHOICES.forEach { (choice, name) ->
            val isSel = choice == selected
            androidx.compose.material3.Surface(
                modifier = Modifier.fillMaxWidth().selectable(selected = isSel, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = { onSelect(choice) }),
                shape = MaterialTheme.shapes.medium,
                color = if (isSel) MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isSel) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = FONT_SAMPLE,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = com.sinq.app.ui.theme.readingFontFamily(choice),
                                fontSize = 17.sp,
                                lineHeight = 26.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isSel) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Backup and restore of the things the user can't recover: Journey history,
 * bookmarks, highlights, personal lists, custom hours, modes and settings. Written through the system file picker — the app has
 * no network access, so a backup is simply a file the user keeps.
 *
 * Import shows what the file holds and how much of it is new here BEFORE
 * anything is written, because a restore is not something to discover after
 * the fact.
 */

@Composable
fun ReadingSettingsScreen(onBack: () -> Unit, onOpenFonts: () -> Unit, onOpenCopyFormat: () -> Unit) {
    val context = LocalContext.current
    val action = com.sinq.app.ui.common.rememberUserAction()
    val s = com.sinq.app.ui.strings.LocalStrings.current
    val font by SettingsRepository.readingFont(context).collectAsState(initial = com.sinq.app.data.ReadingFont.ABYSSINICA)
    val step by SettingsRepository.fontStep(context).collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val followSystemFontScale by SettingsRepository.followSystemFontScale(context).collectAsState(initial = false)
    val twoPaneReading by SettingsRepository.twoPaneReading(context).collectAsState(initial = true)
    val lineSpacing by SettingsRepository.readingLineSpacing(context)
        .collectAsState(initial = com.sinq.app.data.ReadingLineSpacing.NORMAL)
    val readingAlignment by SettingsRepository.readingAlignment(context)
        .collectAsState(initial = com.sinq.app.data.ReadingAlignment.JUSTIFIED)
    val keepOn by SettingsRepository.keepScreenOn(context).collectAsState(initial = true)
    val readingMode by SettingsRepository.readingMode(context)
        .collectAsState(initial = com.sinq.app.data.ReadingMode.VERTICAL)
    val misbak by SettingsRepository.misbakLanguage(context)
        .collectAsState(initial = com.sinq.app.data.MisbakLanguage.GEEZ)
    val sinksarpunctuation by SettingsRepository.sinksarPunctuation(context).collectAsState(initial = true)
    val size = SettingsRepository.FONT_STEPS_SP[step.coerceIn(0, SettingsRepository.FONT_STEPS_SP.lastIndex)]
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { com.sinq.app.ui.common.SinqTopBar(s.settingsGroupReading, onBack) },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
        ) {
            item {
                // Sacred Dynamic Manuscript Live Preview
                CompositionLocalProvider(
                    com.sinq.app.ui.theme.LocalReadingFont provides com.sinq.app.ui.theme.readingFontFamily(font),
                    com.sinq.app.ui.theme.LocalReadingLineSpacing provides lineSpacing.multiplier,
                    com.sinq.app.ui.theme.LocalReadingTextAlign provides when (readingAlignment) {
                        com.sinq.app.data.ReadingAlignment.JUSTIFIED -> androidx.compose.ui.text.style.TextAlign.Justify
                        com.sinq.app.data.ReadingAlignment.LEFT -> androidx.compose.ui.text.style.TextAlign.Left
                        com.sinq.app.data.ReadingAlignment.RIGHT -> androidx.compose.ui.text.style.TextAlign.Right
                        com.sinq.app.data.ReadingAlignment.CENTER -> androidx.compose.ui.text.style.TextAlign.Center
                    },
                ) {
                    androidx.compose.material3.Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.large,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(Spacing.lg)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("☩ ", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        if (s.isAmharic) "የንባብ ቅድመ እይታ" else "Live Reading Preview",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                Text(
                                    "${com.sinq.app.ui.settings.fontLabel(font)} · ${size}sp",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(Spacing.sm))
                            Text(
                                if (s.isAmharic)
                                    "አቡነ ዘበሰማያት ይትቀደስ ስምከ፤ ትምጻእ መንግሥትከ፤ ይኩን ፈቃድከ በከመ በሰማይ ከማሁ በምድር። የዕለት እንጀራችንን ስጠን ዛሬ፤"
                                else
                                    "Our Father who art in heaven, hallowed be Thy name. Thy kingdom come, Thy will be done, on earth as it is in heaven. Give us this day our daily bread;",
                                style = com.sinq.app.ui.theme.readingBodyStyle(size),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(Spacing.lg))

                // Group 1: Typography & Formatting
                SectionHeader(if (s.isAmharic) "የፊደልና የቅርጸት ምርጫዎች" else "Typography & Formatting")
                SinqCard(
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
                ) {
                    NavRow(
                        title = s.readingFontTitle,
                        onClick = onOpenFonts,
                        subtitle = com.sinq.app.ui.settings.fontLabel(font),
                        leadingIcon = Icons.Outlined.TextFields,
                    )
                    SinqDivider(modifier = Modifier.padding(vertical = Spacing.xs))

                    // Font size stepper
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(s.fontSizeLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Text("${size}sp", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SinqStepperButton(
                                icon = Icons.Outlined.Remove,
                                contentDescription = null,
                                onClick = { action.run { SettingsRepository.setFontStep(context, step - 1) } },
                                enabled = step > 0,
                            )
                            Spacer(Modifier.width(Spacing.md))
                            SinqStepperButton(
                                icon = Icons.Outlined.Add,
                                contentDescription = null,
                                onClick = { action.run { SettingsRepository.setFontStep(context, step + 1) } },
                                enabled = step < SettingsRepository.FONT_STEPS_SP.lastIndex,
                            )
                        }
                    }
                    SinqDivider(modifier = Modifier.padding(vertical = Spacing.xs))

                    ToggleRow(
                        s.followSystemFontScaleTitle,
                        followSystemFontScale,
                        { action.run { SettingsRepository.setFollowSystemFontScale(context, it) } },
                        subtitle = s.followSystemFontScaleSubtitle,
                    )
                    SinqDivider(modifier = Modifier.padding(vertical = Spacing.xs))

                    ToggleRow(
                        s.twoPaneReadingTitle,
                        twoPaneReading,
                        { action.run { SettingsRepository.setTwoPaneReading(context, it) } },
                        subtitle = s.twoPaneReadingSubtitle,
                    )
                    SinqDivider(modifier = Modifier.padding(vertical = Spacing.xs))

                    // Line spacing
                    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
                        Text(s.lineSpacingLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(Spacing.xs))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            val choices = listOf(
                                com.sinq.app.data.ReadingLineSpacing.COMPACT to s.lineCompact,
                                com.sinq.app.data.ReadingLineSpacing.NORMAL to s.lineNormal,
                                com.sinq.app.data.ReadingLineSpacing.RELAXED to s.lineRelaxed,
                            )
                            choices.forEachIndexed { index, (choice, label) ->
                                SegmentedButton(
                                    selected = lineSpacing == choice,
                                    onClick = { action.run { SettingsRepository.setReadingLineSpacing(context, choice) } },
                                    shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                                    icon = {},
                                ) { Text(label, maxLines = 1) }
                            }
                        }
                    }
                    SinqDivider(modifier = Modifier.padding(vertical = Spacing.xs))

                    // Text Alignment
                    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
                        Text(s.textAlignmentLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(Spacing.xs))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            val choices = listOf(
                                Triple(com.sinq.app.data.ReadingAlignment.JUSTIFIED, Icons.Outlined.FormatAlignJustify, s.alignJustified),
                                Triple(com.sinq.app.data.ReadingAlignment.LEFT, Icons.AutoMirrored.Outlined.FormatAlignLeft, s.alignLeft),
                                Triple(com.sinq.app.data.ReadingAlignment.RIGHT, Icons.AutoMirrored.Outlined.FormatAlignRight, s.alignRight),
                                Triple(com.sinq.app.data.ReadingAlignment.CENTER, Icons.Outlined.FormatAlignCenter, s.alignCenter),
                            )
                            choices.forEachIndexed { index, (choice, icon, description) ->
                                SegmentedButton(
                                    selected = readingAlignment == choice,
                                    onClick = { action.run { SettingsRepository.setReadingAlignment(context, choice) } },
                                    shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                                    icon = {},
                                ) {
                                    Icon(icon, contentDescription = description)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(Spacing.lg))

                // Group 2: Reading Behavior & Display
                SectionHeader(if (s.isAmharic) "የንባብ ባሕርይና ማሳያ" else "Reading Behavior & Display")
                SinqCard(
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
                ) {
                    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
                        Text(
                            if (s.isAmharic) "የገጽ አቀራረብ (ለሰዓታትና ለዳዊት)" else "Page style (Hours & Psalter)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(Spacing.xs))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            val modes = listOf(
                                com.sinq.app.data.ReadingMode.VERTICAL to s.readingModeVertical,
                                com.sinq.app.data.ReadingMode.HORIZONTAL to s.readingModeHorizontal,
                            )
                            modes.forEachIndexed { index, (mode, label) ->
                                SegmentedButton(
                                    selected = readingMode == mode,
                                    onClick = { action.run { SettingsRepository.setReadingMode(context, mode) } },
                                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                                    icon = {},
                                ) { Text(label, maxLines = 1) }
                            }
                        }
                    }
                    SinqDivider(modifier = Modifier.padding(vertical = Spacing.xs))

                    ToggleRow(
                        s.keepScreenOn,
                        keepOn,
                        { action.run { SettingsRepository.setKeepScreenOn(context, it) } },
                        subtitle = s.keepScreenOnDesc,
                    )
                    SinqDivider(modifier = Modifier.padding(vertical = Spacing.xs))

                    ToggleRow(
                        s.sinksarPunctuation,
                        sinksarpunctuation,
                        { action.run { SettingsRepository.setSinksarPunctuation(context, it) } },
                        subtitle = s.sinksarPunctuationDesc,
                    )
                    SinqDivider(modifier = Modifier.padding(vertical = Spacing.xs))

                    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
                        Text(
                            if (s.isAmharic) "የምስባክ ቋንቋ" else "Misbak Language",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(Spacing.xs))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            val langs = listOf(
                                com.sinq.app.data.MisbakLanguage.GEEZ to s.wudaseLangGeez,
                                com.sinq.app.data.MisbakLanguage.AMHARIC to s.wudaseLangAmharic,
                            )
                            langs.forEachIndexed { index, (lang, label) ->
                                SegmentedButton(
                                    selected = misbak == lang,
                                    onClick = { action.run { SettingsRepository.setMisbakLanguage(context, lang) } },
                                    shape = SegmentedButtonDefaults.itemShape(index, langs.size),
                                    icon = {},
                                ) { Text(label, maxLines = 1) }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(Spacing.lg))

                // Group 3: Sharing
                SectionHeader(if (s.isAmharic) "ማጋራት" else "Sharing")
                SinqCard(
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
                ) {
                    NavRow(
                        title = s.copyFormatTitle,
                        subtitle = s.copyFormatSubtitle,
                        onClick = onOpenCopyFormat,
                        leadingIcon = Icons.Outlined.ContentCopy,
                    )
                }

                Spacer(Modifier.height(Spacing.lg))

                // Reset button with icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(
                        enabled = !action.busy,
                        onClick = { action.run { SettingsRepository.resetReadingPresentation(context) } },
                    ) {
                        Icon(
                            Icons.Outlined.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.width(Spacing.xs))
                        Text(
                            if (s.isAmharic) "የንባብ ቅንብሮችን ወደ መጀመሪያው መልስ" else "Reset reader appearance",
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.xl))
            }
        }
    }
}

/**
 * ቅዳና አጋራ — what travels with a verse when it leaves.
 *
 * Olive Tree and Logos both make this the reader's choice and remember it. A
 * live sample sits at the top, so the switches are read against the thing they
 * change rather than against their own labels.
 */
@Composable
fun CopyFormatScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = com.sinq.app.ui.strings.LocalStrings.current
    val format by SettingsRepository.copyFormat(context)
        .collectAsState(initial = com.sinq.app.ui.common.CopyFormat())
    val names by SettingsRepository.highlightNames(context).collectAsState(initial = emptyMap())
    var editing by remember { mutableStateOf<String?>(null) }

    val sample = com.sinq.app.ui.common.Passage(
        verses = listOf(38 to "ወደ ቤትም ሲገቡ ማርታ የምትባል አንዲት ሴት በቤቷ ተቀበለችው።"),
        citation = "የሉቃስ ወንጌል ፲፥፴፰",
        edition = s.amharicEdition,
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { com.sinq.app.ui.common.SinqTopBar(s.copyFormatTitle, onBack) },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
        ) {
            item {
                SinqCard(contentPadding = PaddingValues(16.dp), accented = true) {
                    Text(
                        com.sinq.app.ui.common.PassageFormat.text(sample, format),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
                SectionHeader(if (s.isAmharic) "የቅዳና አጋራ አማራጮች" else "Format Options")
                SinqCard(contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                    ToggleRow(
                        s.copyVerseNumbers,
                        format.verseNumbers,
                        { scope.launch { SettingsRepository.setCopyFormat(context, format.copy(verseNumbers = it)) } },
                    )
                    SinqDivider()
                    ToggleRow(
                        s.copyReference,
                        format.reference,
                        { scope.launch { SettingsRepository.setCopyFormat(context, format.copy(reference = it)) } },
                    )
                    SinqDivider()
                    ToggleRow(
                        s.copyEdition,
                        format.edition,
                        { scope.launch { SettingsRepository.setCopyFormat(context, format.copy(edition = it)) } },
                        subtitle = s.amharicEdition,
                    )
                    SinqDivider()
                    ToggleRow(
                        s.copyAppAttribution,
                        format.appAttribution,
                        { scope.launch { SettingsRepository.setCopyFormat(context, format.copy(appAttribution = it)) } },
                        subtitle = s.copyAppAttributionSubtitle,
                    )
                }
                Text(
                    s.copySignatureNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                )
                Spacer(Modifier.height(Spacing.lg))
                SectionHeader(s.highlightNamesTitle)
                SinqCard(contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                    val colorKeys = com.sinq.app.data.HighlightRepository.COLOR_KEYS
                    colorKeys.forEachIndexed { index, key ->
                        if (index > 0) SinqDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(24.dp).background(
                                    com.sinq.app.ui.theme.sinqColors.highlight(key),
                                    CircleShape,
                                )
                            )
                            Spacer(Modifier.width(Spacing.md))
                            NavRow(
                                title = names[key]?.takeIf { it.isNotBlank() } ?: s.highlightColor(key),
                                subtitle = s.highlightColor(key),
                                onClick = { editing = key },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.xl))
            }
        }
    }

    val editKey = editing
    if (editKey != null) {
        var text by remember(editKey) { mutableStateOf(names[editKey].orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(s.highlightColor(editKey)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text(s.highlightNameFor) },
                )
            },
            confirmButton = {
                SinqPrimaryButton(onClick = {
                    scope.launch { SettingsRepository.setHighlightName(context, editKey, text) }
                    editing = null
                }) { Text(s.save) }
            },
            dismissButton = { Row {
                TextButton(onClick = { scope.launch { SettingsRepository.setHighlightName(context, editKey, ""); editing = null } }) { Text(s.resetLayout) }
                TextButton(onClick = { editing = null }) { Text(s.cancel) }
            } },
        )
    }
}

/** Prayer content and structure, without notification behavior. */

@Composable
fun ReadingFontScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = com.sinq.app.ui.strings.LocalStrings.current
    val selected by SettingsRepository.readingFont(context).collectAsState(initial = com.sinq.app.data.ReadingFont.ABYSSINICA)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { com.sinq.app.ui.common.SinqTopBar(s.readingFontTitle, onBack) },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.screen, vertical = Spacing.md)) {
            ReadingFontPicker(selected) { scope.launch { SettingsRepository.setReadingFont(context, it) } }
        }
    }
}

/**
 * The day as it will actually be experienced.
 *
 * Six notification channels and two lists of custom reminders each arm
 * themselves behind their own switch, and until now no screen showed the
 * result — so a reminder set inside quiet hours was armed, silent, and
 * indistinguishable from one that worked. Every row here is derived from
 * settings that already exist; nothing on this page arms anything new.
 */
