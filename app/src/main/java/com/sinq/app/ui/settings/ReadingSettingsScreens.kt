@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sinq.app.ui.settings

import com.sinq.app.ui.theme.sinqColors
import com.sinq.app.ui.theme.readingFontFamily
import com.sinq.app.ui.theme.readingBodyStyle
import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.theme.LocalReadingTextAlign
import com.sinq.app.ui.theme.LocalReadingLineSpacing
import com.sinq.app.ui.theme.LocalReadingFont
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.rememberUndo
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.Sharing
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.PassageFormat
import com.sinq.app.ui.common.Passage
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.FontRow
import com.sinq.app.ui.common.CopyFormat
import com.sinq.app.ui.common.CollapsibleHeader
import com.sinq.app.data.UserDataRepository
import com.sinq.app.data.ScriptureRepository
import com.sinq.app.data.ReadingMode
import com.sinq.app.data.ReadingLineSpacing
import com.sinq.app.data.ReadingFont
import com.sinq.app.data.ReadingAlignment
import com.sinq.app.data.MisbakLanguage
import com.sinq.app.data.HighlightRepository
import com.sinq.app.data.Citation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.produceState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Remove
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqStepperButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.runtime.CompositionLocalProvider
import com.sinq.app.ui.common.SinqCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import com.sinq.app.data.SettingsRepository
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.ToggleRow
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch



/** ንባብ: a page that does not move while the choices under it change what it shows. */
@Composable
fun ReadingSettingsScreen(onBack: () -> Unit, onOpenFonts: () -> Unit, onOpenCopyFormat: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val undo = rememberUndo()
    val s = LocalStrings.current
    val font by SettingsRepository.readingFont(context).collectAsState(initial = ReadingFont.ABYSSINICA)
    val steps = SettingsRepository.FONT_STEPS_SP
    val step by SettingsRepository.fontStep(context).collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val followSystem by SettingsRepository.followSystemFontScale(context).collectAsState(initial = false)
    val twoPane by SettingsRepository.twoPaneReading(context).collectAsState(initial = true)
    val spacing by SettingsRepository.readingLineSpacing(context).collectAsState(initial = ReadingLineSpacing.NORMAL)
    val alignment by SettingsRepository.readingAlignment(context).collectAsState(initial = ReadingAlignment.LEFT)
    val keepOn by SettingsRepository.keepScreenOn(context).collectAsState(initial = true)
    val mode by SettingsRepository.readingMode(context).collectAsState(initial = ReadingMode.VERTICAL)
    val misbak by SettingsRepository.misbakLanguage(context).collectAsState(initial = MisbakLanguage.GEEZ)
    val dots by SettingsRepository.sinksarPunctuation(context).collectAsState(initial = true)
    val size = steps[step.coerceIn(steps.indices)]
    var more by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    fun set(action: suspend () -> Unit) { scope.launch { action() } }

    val spacings = listOf(
        ReadingLineSpacing.COMPACT to s.lineCompact,
        ReadingLineSpacing.NORMAL to s.lineNormal,
        ReadingLineSpacing.RELAXED to s.lineRelaxed,
    )
    val alignments = listOf(
        ReadingAlignment.LEFT to s.alignLeft,
        ReadingAlignment.JUSTIFIED to s.alignJustified,
        ReadingAlignment.CENTER to s.alignCenter,
        ReadingAlignment.RIGHT to s.alignRight,
    )
    val sample = @Composable { gap: ReadingLineSpacing, align: ReadingAlignment, sp: Int, modifier: Modifier ->
        CompositionLocalProvider(
            LocalReadingFont provides readingFontFamily(font),
            LocalReadingLineSpacing provides gap.multiplier,
            LocalReadingTextAlign provides align.textAlign(),
        ) {
            Text(
                s.readingPreviewText,
                style = readingBodyStyle(sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = modifier.fillMaxWidth(),
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = {
            SinqTopBar(
                s.settingsGroupReading, onBack,
                actions = {
                    OverflowMenu(
                        listOf(
                            MenuAction(s.resetReader, Icons.Outlined.RestartAlt) {
                                var restore: suspend () -> Unit = {}
                                undo.run(s.resetReaderDone, undo = { restore() }) { restore = SettingsRepository.resetReadingPresentation(context) }
                            },
                        ),
                    )
                },
            )
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner), horizontalAlignment = Alignment.CenterHorizontally) {
            SinqCard(
                Modifier.widthIn(max = 640.dp).padding(horizontal = Spacing.screen, vertical = Spacing.xs),
                contentPadding = PaddingValues(Spacing.lg),
            ) { sample(spacing, alignment, size, Modifier) }
            LazyColumn(
                Modifier.weight(1f).widthIn(max = 640.dp),
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxl),
            ) {
                item(key = "type") {
                    SectionHeader(s.typographyHeader, Modifier.padding(top = Spacing.lg, bottom = Spacing.sm))
                    RowGroup(
                        listOf(
                            { NavRow(s.readingFontTitle, onOpenFonts, subtitle = fontLabel(font)) },
                            {
                                ListRow(s.fontSizeLabel) {
                                    SinqStepperButton(Icons.Outlined.Remove, s.textSmaller, { set { SettingsRepository.setFontStep(context, step - 1) } }, enabled = step > 0)
                                    Text(s.numeral(size), style = MaterialTheme.typography.titleMedium)
                                    SinqStepperButton(Icons.Outlined.Add, s.textLarger, { set { SettingsRepository.setFontStep(context, step + 1) } }, enabled = step < steps.lastIndex)
                                }
                            },
                            { ValueRow(s.lineSpacingLabel, spacings.first { it.first == spacing }.second) { choosing = "spacing" } },
                        ),
                    )
                    SectionHeader(s.whileReading, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                    RowGroup(
                        listOf(
                            {
                                ToggleRow(s.pageByPage, mode == ReadingMode.HORIZONTAL, {
                                    set { SettingsRepository.setReadingMode(context, if (it) ReadingMode.HORIZONTAL else ReadingMode.VERTICAL) }
                                })
                            },
                            { ToggleRow(s.keepScreenOn, keepOn, { set { SettingsRepository.setKeepScreenOn(context, it) } }) },
                        ),
                    )
                    RowGroup(
                        listOf { NavRow(s.copyFormatTitle, onOpenCopyFormat, subtitle = s.copyFormatSubtitle, leadingIcon = Icons.Outlined.ContentCopy) },
                        Modifier.padding(top = Spacing.xl),
                    )
                    CollapsibleHeader(s.moreChoices, more, { more = !more }, Modifier.padding(top = Spacing.lg))
                    if (more) RowGroup(
                        listOf(
                            { ValueRow(s.textAlignmentLabel, alignments.first { it.first == alignment }.second) { choosing = "alignment" } },
                            {
                                ToggleRow(s.followSystemFontScaleTitle, followSystem, { set { SettingsRepository.setFollowSystemFontScale(context, it) } }, subtitle = s.followSystemFontScaleSubtitle)
                            },
                            {
                                ToggleRow(s.twoPaneReadingTitle, twoPane, { set { SettingsRepository.setTwoPaneReading(context, it) } }, subtitle = s.twoPaneReadingSubtitle)
                            },
                            {
                                ToggleRow(s.sinksarPunctuation, dots, { set { SettingsRepository.setSinksarPunctuation(context, it) } }, subtitle = s.sinksarPunctuationDesc)
                            },
                            {
                                Column(Modifier.padding(vertical = Spacing.md)) {
                                    Text(s.misbakLanguageTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                    SwitchBar(
                                        options = listOf(MisbakLanguage.GEEZ to s.wudaseLangGeez, MisbakLanguage.AMHARIC to s.wudaseLangAmharic),
                                        selected = misbak,
                                        onSelect = { set { SettingsRepository.setMisbakLanguage(context, it) } },
                                        modifier = Modifier.padding(top = Spacing.sm),
                                    )
                                }
                            },
                        ),
                    )
                }
            }
        }
    }

    // Each choice is shown doing what it does, on the same words.
    @Composable
    fun Choice(label: String, chosen: Boolean, picture: @Composable () -> Unit, onPick: () -> Unit) = Column(
        Modifier.fillMaxWidth().selectable(selected = chosen, onClick = onPick).padding(vertical = Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f))
            if (chosen) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(IconSize.medium))
        }
        picture()
    }
    if (choosing == "spacing") SinqSheet(s.lineSpacingLabel, onDismiss = { choosing = null }) {
        RowGroup(
            spacings.map { (value, label) ->
                { Choice(label, value == spacing, { sample(value, alignment, 16, Modifier) }) { set { SettingsRepository.setReadingLineSpacing(context, value) } } }
            },
        )
    }
    if (choosing == "alignment") SinqSheet(s.textAlignmentLabel, onDismiss = { choosing = null }) {
        RowGroup(
            alignments.map { (value, label) ->
                { Choice(label, value == alignment, { sample(spacing, value, 16, Modifier) }) { set { SettingsRepository.setReadingAlignment(context, value) } } }
            },
        )
    }
}

private fun ReadingAlignment.textAlign(): TextAlign = when (this) {
    ReadingAlignment.JUSTIFIED -> TextAlign.Justify
    ReadingAlignment.LEFT -> TextAlign.Left
    ReadingAlignment.RIGHT -> TextAlign.Right
    ReadingAlignment.CENTER -> TextAlign.Center
}

/** A setting whose present value stands at the end of its row; a tap opens the choices. */
@Composable
internal fun ValueRow(title: String, value: String, modifier: Modifier = Modifier, subtitle: String? = null, onClick: () -> Unit) {
    ListRow(title, modifier.heightIn(min = 56.dp), subtitle = subtitle, onClick = onClick) {
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
    }
}

/**
 * ቅዳና አጋራ — what travels with a verse when it leaves.
 *
 * Olive Tree and Logos both make this the reader's choice and remember it. A
 * live sample stands above the switches, taken from what was last read, so
 * they are read against the thing they change rather than their own labels.
 */
@Composable
fun CopyFormatScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val format by SettingsRepository.copyFormat(context).collectAsState(initial = CopyFormat())
    val names by SettingsRepository.highlightNames(context).collectAsState(initial = emptyMap())
    var naming by rememberSaveable { mutableStateOf(false) }
    val sample by produceState(
        Passage(
            verses = listOf(38 to "ወደ ቤትም ሲገቡ ማርታ የምትባል አንዲት ሴት በቤቷ ተቀበለችው።"),
            citation = "የሉቃስ ወንጌል ፲፥፴፰",
            edition = s.amharicEdition,
        ),
    ) { lastReadPassage(context, s)?.let { value = it } }
    fun set(next: CopyFormat) { scope.launch { SettingsRepository.setCopyFormat(context, next) } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(s.copyFormatTitle, onBack) },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner), horizontalAlignment = Alignment.CenterHorizontally) {
            SinqCard(
                Modifier.widthIn(max = 640.dp).padding(horizontal = Spacing.screen, vertical = Spacing.xs),
                onClick = { Sharing.copy(context, PassageFormat.text(sample, format), s) },
                contentPadding = PaddingValues(Spacing.lg),
            ) {
                Text(
                    PassageFormat.text(sample, format),
                    style = MaterialTheme.typography.bodyLarge.inReadingFont(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    s.tapToCopy,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
            }
            LazyColumn(
                Modifier.weight(1f).widthIn(max = 640.dp),
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxl),
            ) {
                item {
                    SectionHeader(s.goesWithVerse, Modifier.padding(top = Spacing.lg, bottom = Spacing.sm))
                    RowGroup(
                        listOf(
                            { ToggleRow(s.copyVerseNumbers, format.verseNumbers, { set(format.copy(verseNumbers = it)) }) },
                            { ToggleRow(s.copyReference, format.reference, { set(format.copy(reference = it)) }) },
                            { ToggleRow(s.copyEdition, format.edition, { set(format.copy(edition = it)) }, subtitle = s.amharicEdition) },
                            { ToggleRow(s.copyAppAttribution, format.appAttribution, { set(format.copy(appAttribution = it)) }, subtitle = s.copyAppAttributionSubtitle) },
                        ),
                    )
                    Text(
                        s.copySignatureNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.sm),
                    )
                    RowGroup(
                        listOf {
                            NavRow(
                                s.highlightNamesTitle, { naming = true },
                                subtitle = HighlightRepository.COLOR_KEYS.joinToString("፣ ") { key -> names[key]?.takeIf { it.isNotBlank() } ?: s.highlightColor(key) },
                                leadingIcon = Icons.Outlined.Palette,
                            )
                        },
                        Modifier.padding(top = Spacing.md),
                    )
                }
            }
        }
    }
    if (naming) HighlightNamesSheet { naming = false }
}

/** The verse the reader was last at, set as it would be shared. */
private suspend fun lastReadPassage(context: android.content.Context, s: com.sinq.app.ui.strings.Strings): Passage? = runCatching {
    val at = UserDataRepository.readerPosition(context, UserDataRepository.LAST_SCRIPTURE) ?: return null
    if (at.sectionId == "psalms") {
        val text = ScriptureRepository.psalms(context, geez = false).find { it.number == at.index }?.verses?.firstOrNull() ?: return null
        return Passage(verses = listOf(1 to text), citation = Citation.of(s.psalmName, at.index, 1, 1), edition = s.amharicEdition)
    }
    val verse = at.offset.coerceAtLeast(1)
    val text = ScriptureRepository.passage(context, at.sectionId, at.index, verse, verse)?.firstOrNull()?.text ?: return null
    val name = ScriptureRepository.bookNames(context)[at.sectionId] ?: return null
    Passage(verses = listOf(verse to text), citation = Citation.of(name, at.index, verse, verse), edition = s.amharicEdition)
}.getOrNull()

/** What each highlight colour is called. Written as it is typed; empty goes back to the colour's own name. */
@Composable
internal fun HighlightNamesSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val stored by SettingsRepository.highlightNames(context).collectAsState(initial = null)
    SinqSheet(s.highlightNamesTitle, onDismiss = onDismiss) {
        val names = stored ?: return@SinqSheet
        HighlightRepository.COLOR_KEYS.forEach { key ->
            var text by rememberSaveable(key) { mutableStateOf(names[key].orEmpty()) }
            Row(Modifier.fillMaxWidth().padding(bottom = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).background(sinqColors.highlight(key).copy(alpha = 1f), CircleShape))
                Spacer(Modifier.width(Spacing.md))
                SoftField(
                    text,
                    { text = it; scope.launch { SettingsRepository.setHighlightName(context, key, it) } },
                    s.highlightColor(key), Modifier.weight(1f), leadingIcon = null,
                )
            }
        }
        SinqPrimaryButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(s.doneLabel) }
    }
}

/** የንባብ ፊደል: the sample is the row, and a tap changes it at once. */
@Composable
fun ReadingFontScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val selected by SettingsRepository.readingFont(context).collectAsState(initial = ReadingFont.ABYSSINICA)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(s.readingFontTitle, onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item {
                RowGroup(
                    ReadingFont.entries.map { font ->
                        { FontRow(font, font == selected) { scope.launch { SettingsRepository.setReadingFont(context, font) } } }
                    },
                    Modifier.padding(top = Spacing.xs),
                )
                Text(
                    s.fontReadingOnly,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.md),
                )
            }
        }
    }
}
