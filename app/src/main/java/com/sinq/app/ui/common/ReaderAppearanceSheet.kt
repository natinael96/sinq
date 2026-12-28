package com.sinq.app.ui.common

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.data.ReadingFont
import com.sinq.app.data.ReadingLineSpacing
import com.sinq.app.data.ReadingMode
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.ThemeChoice
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.settings.fontLabel
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.readingFontFamily
import kotlinx.coroutines.launch

internal fun themeName(choice: ThemeChoice, s: Strings): String = when (choice) {
    ThemeChoice.SYSTEM -> s.themeSystem
    ThemeChoice.LIGHT -> s.themeLight
    ThemeChoice.DARK -> s.themeDark
    ThemeChoice.VIGIL_BLACK -> s.themeVigilBlack
}

/**
 * How the text looks, the same sheet in every reader. It never takes more than
 * half the screen and does not dim what is behind it, because the page being
 * read is its preview: every choice is made there as it is tapped.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderAppearanceSheet(
    readingMode: ReadingMode? = null,
    onToggleReadingMode: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val steps = SettingsRepository.FONT_STEPS_SP
    val step by SettingsRepository.fontStep(context).collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val spacing by SettingsRepository.readingLineSpacing(context).collectAsState(initial = ReadingLineSpacing.NORMAL)
    val theme by SettingsRepository.theme(context).collectAsState(initial = ThemeChoice.SYSTEM)
    val font by SettingsRepository.readingFont(context).collectAsState(initial = ReadingFont.ABYSSINICA)
    var fontsOpen by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        scrimColor = Color.Transparent,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.5f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(s.fontSizeLabel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                SinqStepperButton(Icons.Outlined.Remove, s.textSmaller, {
                    scope.launch { SettingsRepository.setFontStep(context, step - 1) }
                }, enabled = step > 0)
                Text(geezNumeral(steps[step.coerceIn(steps.indices)]), style = MaterialTheme.typography.titleMedium)
                SinqStepperButton(Icons.Outlined.Add, s.textLarger, {
                    scope.launch { SettingsRepository.setFontStep(context, step + 1) }
                }, enabled = step < steps.lastIndex)
            }
            SwitchBar(
                options = listOf(
                    ReadingLineSpacing.COMPACT to s.lineCompact,
                    ReadingLineSpacing.NORMAL to s.lineNormal,
                    ReadingLineSpacing.RELAXED to s.lineRelaxed,
                ),
                selected = spacing,
                onSelect = { scope.launch { SettingsRepository.setReadingLineSpacing(context, it) } },
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                listOf(ThemeChoice.LIGHT, ThemeChoice.DARK, ThemeChoice.VIGIL_BLACK, ThemeChoice.SYSTEM).forEach { choice ->
                    SelectPill(themeName(choice, s), selected = choice == theme, onClick = {
                        scope.launch { SettingsRepository.setTheme(context, choice) }
                    })
                }
            }
            RowGroup(
                buildList {
                    add {
                        ListRow(s.fontFamilyLabel, subtitle = fontLabel(font), onClick = { fontsOpen = !fontsOpen }) {
                            Icon(
                                if (fontsOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(IconSize.medium),
                            )
                        }
                    }
                    if (fontsOpen) ReadingFont.entries.forEach { choice ->
                        add {
                            FontRow(choice, choice == font) {
                                scope.launch { SettingsRepository.setReadingFont(context, choice) }
                            }
                        }
                    }
                    if (readingMode != null && onToggleReadingMode != null) add {
                        ToggleRow(s.pageByPage, readingMode == ReadingMode.HORIZONTAL, { onToggleReadingMode() })
                    }
                },
            )
        }
    }
}

/** A reading font, shown by what it is for: the sample is the row and the name stands under it. */
@Composable
fun FontRow(font: ReadingFont, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .selectable(selected = selected, onClick = onClick)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "አቡነ ዘበሰማያት",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = readingFontFamily(font)),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(Spacing.xxs))
            Text(fontLabel(font), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(IconSize.medium))
        }
    }
}
