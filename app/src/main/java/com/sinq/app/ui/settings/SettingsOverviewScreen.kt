package com.sinq.app.ui.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Church
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sinq.app.data.AlarmAlert
import com.sinq.app.data.Language
import com.sinq.app.data.PrayerLevel
import com.sinq.app.data.ReadingFont
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.ThemeChoice
import com.sinq.app.ui.common.HeroCard
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.theme.sinqColors
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqDivider
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Settings landing page organized into 4 clear category hubs with live status summaries:
 * 1. Appearance & Reading (Theme, Language, Reading font, Text size, Layout)
 * 2. Prayer Rule & Hours (Prayer rule level, Manage hours, Manage habits)
 * 3. Reminders & Daily Quote (Prayer alarms, Daily quote & lockscreen, Nightly nudge)
 * 4. Data, Profile & Backup (Christian name, Backup & Restore)
 * Followed by About & Help.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenReading: () -> Unit,
    onOpenPrayer: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenTutorial: () -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    val primary = MaterialTheme.colorScheme.primary

    var helpSheetOpen by remember { mutableStateOf(false) }

    val theme by SettingsRepository.theme(context).collectAsState(initial = ThemeChoice.LIGHT)
    val language by SettingsRepository.language(context).collectAsState(initial = SettingsRepository.DEFAULT_LANGUAGE)
    val font by SettingsRepository.readingFont(context).collectAsState(initial = ReadingFont.ABYSSINICA)
    val fontStep by SettingsRepository.fontStep(context).collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val prayerLevel by SettingsRepository.prayerLevel(context).collectAsState(initial = PrayerLevel.FULL)
    val alert by SettingsRepository.alarmAlert(context).collectAsState(initial = AlarmAlert.SOUND_VIBRATE)
    val lastBackupAt by SettingsRepository.lastBackupAt(context).collectAsState(initial = 0L)
    val profileName by SettingsRepository.profileName(context).collectAsState(initial = "")
    val christianName by SettingsRepository.christianName(context).collectAsState(initial = "")
    val today by com.sinq.app.ui.common.rememberCurrentDate()
    val schedule by remember(today) { com.sinq.app.data.DaySchedule.observe(context, today) }
        .collectAsState(initial = emptyList())
    val enabledCount = schedule.count { it.today }
    val size = SettingsRepository.FONT_STEPS_SP[fontStep.coerceIn(0, SettingsRepository.FONT_STEPS_SP.lastIndex)]

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
    ) { inner ->
        val bottomBarPadding = com.sinq.app.ui.common.LocalBottomBarPadding.current
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(
                start = Spacing.screen,
                end = Spacing.screen,
                top = Spacing.md,
                bottom = Spacing.md + bottomBarPadding,
            ),
        ) {
            item {
                com.sinq.app.ui.common.TabHeader(title = s.settingsTitle)
                Spacer(Modifier.height(Spacing.xs))

                // Fast 1-tap toggles: Theme & Language in a unified card
                SinqCard(
                    bordered = false,
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ThemePicker(
                        selected = theme,
                        onSelect = { scope.launch { SettingsRepository.setTheme(context, it) } },
                    )
                    Spacer(Modifier.height(Spacing.xs))
                    SinqDivider()
                    Spacer(Modifier.height(Spacing.xs))
                    CompactSegmented(
                        label = s.languageLabel,
                        options = listOf(s.langEnglish, s.langAmharic),
                        selected = if (language == Language.ENGLISH) 0 else 1,
                        onSelect = { index ->
                            val chosen = if (index == 0) Language.ENGLISH else Language.AMHARIC
                            scope.launch { SettingsRepository.setLanguage(context, chosen) }
                        },
                    )
                }

                Spacer(Modifier.height(Spacing.lg))

                // The 4 Category Hubs
                // 1. Appearance & Reading
                SettingsHubCard(
                    title = s.settingsGroupReading,
                    subtitle = "${fontLabel(font)} · ${size}sp",
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    iconTint = gold,
                    iconBackground = gold.copy(alpha = 0.12f),
                    onClick = onOpenReading,
                )
                Spacer(Modifier.height(Spacing.sm))

                // 2. Prayer Rule & Hours
                SettingsHubCard(
                    title = s.prayerSettingsTitle,
                    subtitle = "${prayerLevelLabel(prayerLevel, s)} · ${s.manageHours}",
                    icon = Icons.Outlined.Church,
                    iconTint = primary,
                    iconBackground = primary.copy(alpha = 0.12f),
                    onClick = onOpenPrayer,
                )
                Spacer(Modifier.height(Spacing.sm))

                // 3. Reminders & Daily Quote
                SettingsHubCard(
                    title = "${s.remindersSettingsTitle} · ${s.dailyQuoteChannelName}",
                    subtitle = "${alarmAlertLabel(alert, s)} · ${s.todayLabel}: $enabledCount",
                    icon = Icons.Outlined.NotificationsActive,
                    iconTint = gold,
                    iconBackground = gold.copy(alpha = 0.12f),
                    onClick = onOpenReminders,
                )
                Spacer(Modifier.height(Spacing.sm))

                // 4. Data, Profile & Backup
                val callName = christianName.ifBlank { profileName }.takeIf { it.isNotBlank() }
                val backupText = backupRelativeLabel(lastBackupAt, s)
                SettingsHubCard(
                    title = s.settingsGroupRecords,
                    subtitle = if (callName != null) "$callName · $backupText" else backupText,
                    icon = Icons.Outlined.CloudSync,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    iconBackground = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    onClick = onOpenRecords,
                )

                Spacer(Modifier.height(Spacing.xl))

                // About & Support Section (Consolidated 2-row layout)
                SectionHeader(s.aboutSinq)
                SinqCard(
                    bordered = false,
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    NavRow(
                        title = s.aboutSinq,
                        subtitle = "v${appVersion(context)} · ${s.aboutTagline}",
                        leadingIcon = Icons.Outlined.Info,
                        onClick = onOpenAbout,
                    )
                    SinqDivider()
                    NavRow(
                        title = s.helpAndFeedback,
                        subtitle = s.helpAndFeedbackSubtitle,
                        leadingIcon = Icons.AutoMirrored.Outlined.HelpOutline,
                        onClick = { helpSheetOpen = true },
                    )
                }

                Spacer(Modifier.height(Spacing.xl))
                Text(
                    text = "☩  ስንቅ  ·  v${appVersion(context)}  ☩",
                    style = MaterialTheme.typography.labelSmall,
                    color = gold.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.md))
            }
        }
    }

    if (helpSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { helpSheetOpen = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screen)
                    .padding(bottom = Spacing.xxl),
            ) {
                Text(
                    text = s.helpAndFeedback,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(Spacing.xxs))
                Text(
                    text = s.helpAndFeedbackSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.md))
                SinqCard(
                    bordered = false,
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    NavRow(
                        title = s.whatsNew,
                        subtitle = "v${appVersion(context)}",
                        leadingIcon = Icons.Outlined.NewReleases,
                        onClick = {
                            helpSheetOpen = false
                            onOpenChangelog()
                        },
                    )
                    SinqDivider()
                    NavRow(
                        title = s.userGuide,
                        subtitle = s.userGuideSubtitle,
                        leadingIcon = Icons.Outlined.AutoStories,
                        onClick = {
                            helpSheetOpen = false
                            com.sinq.app.ui.common.openUrl(context, com.sinq.app.ui.common.GUIDE_URL)
                        },
                    )
                    SinqDivider()
                    NavRow(
                        title = s.tutorial,
                        leadingIcon = Icons.AutoMirrored.Outlined.HelpOutline,
                        onClick = {
                            helpSheetOpen = false
                            onOpenTutorial()
                        },
                    )
                    SinqDivider()
                    NavRow(
                        title = s.rateAppTitle,
                        subtitle = s.rateAppSubtitle,
                        leadingIcon = Icons.Outlined.StarOutline,
                        onClick = {
                            helpSheetOpen = false
                            com.sinq.app.ui.common.openPlayStore(context)
                        },
                    )
                    SinqDivider()
                    NavRow(
                        title = s.feedbackTitle,
                        subtitle = s.feedbackSubtitle,
                        leadingIcon = Icons.Outlined.RateReview,
                        onClick = {
                            helpSheetOpen = false
                            com.sinq.app.ui.common.openUrl(context, com.sinq.app.ui.common.FEEDBACK_URL)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsHubCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    onClick: () -> Unit,
) {
    SinqCard(
        bordered = false,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(IconSize.medium),
                )
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(Spacing.xs))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(IconSize.medium),
            )
        }
    }
}

/** The installed versionName, straight from the package — never a hardcoded copy. */
private fun appVersion(context: android.content.Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull() ?: ""

private fun alarmAlertLabel(alert: AlarmAlert, s: com.sinq.app.ui.strings.Strings): String = when (alert) {
    AlarmAlert.SOUND_VIBRATE -> s.alertSoundVibrate
    AlarmAlert.SOUND_ONLY -> s.alertSoundOnly
    AlarmAlert.VIBRATE_ONLY -> s.alertVibrateOnly
    AlarmAlert.SILENT -> s.alertSilent
}

/**
 * Four themes, two by two, each shown in its own colours. In one row beside
 * their label the longer names ("Vigil Black", "የስልኩ ምርጫ") had nowhere to go.
 */
@Composable
private fun ThemePicker(selected: ThemeChoice, onSelect: (ThemeChoice) -> Unit) {
    val s = LocalStrings.current
    Text(s.appearance, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(Spacing.xs))
    ThemeChoice.entries.chunked(2).forEach { pair ->
        Row(
            Modifier.fillMaxWidth().padding(bottom = Spacing.xs).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            pair.forEach { choice ->
                val current = choice == selected
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.small)
                        .border(
                            if (current) 2.dp else 1.dp,
                            if (current) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.shapes.small,
                        )
                        .selectable(selected = current, role = Role.RadioButton, onClick = { onSelect(choice) })
                        .heightIn(min = 48.dp)
                        .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    val (left, right) = com.sinq.app.ui.theme.themeSample(choice)
                    Row(
                        Modifier.size(22.dp).clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                    ) {
                        Box(Modifier.weight(1f).fillMaxHeight().background(left))
                        Box(Modifier.weight(1f).fillMaxHeight().background(right))
                    }
                    Text(
                        when (choice) {
                            ThemeChoice.SYSTEM -> s.themeSystem
                            ThemeChoice.LIGHT -> s.themeLight
                            ThemeChoice.DARK -> s.themeDark
                            ThemeChoice.VIGIL_BLACK -> s.themeVigilBlack
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSegmented(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    if (LocalDensity.current.fontScale <= 1.5f) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                options.forEachIndexed { index, text ->
                    SegmentedButton(
                        selected = selected == index,
                        onClick = { onSelect(index) },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        icon = {},
                    ) { Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                }
            }
        }
        return
    }
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.xs))
        options.forEachIndexed { index, text ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onSelect(index) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.RadioButton(selected == index, onClick = { onSelect(index) })
                Text(text, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

internal fun fontLabel(font: ReadingFont): String = when (font) {
    ReadingFont.ABYSSINICA -> "Abyssinica SIL"
    ReadingFont.ABAY_LIGHT -> "Ethiopic Abay Light"
    ReadingFont.BELA_BEREKA -> "Bela Bereka"
    ReadingFont.ZEMENAY -> "Zemenay"
    ReadingFont.ABBA_GARIMA -> "Abba Garima"
}

internal fun prayerLevelLabel(level: PrayerLevel, s: com.sinq.app.ui.strings.Strings): String = if (s === com.sinq.app.ui.strings.EnglishStrings) when (level) {
    PrayerLevel.PSALM_50 -> "Psalm 50"
    PrayerLevel.BEGINNING -> "Beginning"
    PrayerLevel.GROWTH -> "Growth"
    PrayerLevel.STEADFAST -> "Steadfast"
    PrayerLevel.FULL -> "Full"
} else when (level) {
    PrayerLevel.PSALM_50 -> "መዝሙር ፶"
    PrayerLevel.BEGINNING -> "መጀመሪያ"
    PrayerLevel.GROWTH -> "እድገት"
    PrayerLevel.STEADFAST -> "ጽናት"
    PrayerLevel.FULL -> "ሙሉ"
}

internal fun prayerLevelDetail(level: PrayerLevel, s: com.sinq.app.ui.strings.Strings): String = when (level) {
    PrayerLevel.PSALM_50 -> s.prayerLevelPsalm50Description
    PrayerLevel.BEGINNING -> s.prayerLevelBeginningDescription
    PrayerLevel.GROWTH -> s.prayerLevelGrowthDescription
    PrayerLevel.STEADFAST -> s.prayerLevelSteadfastDescription
    PrayerLevel.FULL -> s.prayerLevelFullDescription
}

private fun backupRelativeLabel(epochMillis: Long, s: com.sinq.app.ui.strings.Strings): String {
    if (epochMillis <= 0L) return s.noBackupYet
    val saved = java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val days = java.time.temporal.ChronoUnit.DAYS.between(saved, java.time.LocalDate.now())
    return when (days) {
        0L -> s.backedUpToday
        1L -> s.backedUpYesterday
        else -> s.backedUpDays(days)
    }
}
