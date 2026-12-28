package com.sinq.app.ui.home

import com.sinq.app.ui.common.SinqStepperButton
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.Sharing
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.ContentCopy
import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.common.Passage
import com.sinq.app.ui.common.ManuscriptCardPreviewSheet
import com.sinq.app.ui.common.CopyFormat
import com.sinq.app.model.plainText
import com.sinq.app.model.author
import com.sinq.app.data.DailyQuoteRepository
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import java.time.LocalDate
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sinq.app.data.UserDataRepository
import com.sinq.app.model.DailyQuote
import com.sinq.app.model.toBookmark
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/** How far back the sheet will turn: a missed week, not an archive. The hub is that. */
private const val DAYS_BACK = 30

/** Past this a card's type is too small to read, so the words travel as text. */
private const val CARD_MAX_CHARS = 600

/**
 * One saying for contemplation, to keep, share or write about.
 *
 * Opened for the day it also turns back through the days before it, for the
 * morning that was missed, and offers another Father's word when the day's own
 * does not speak. [today] null shows [quote] alone, as a bookmark does.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyQuoteSheet(
    quote: DailyQuote,
    onDismiss: () -> Unit,
    onReflectInJournal: (DailyQuote) -> Unit,
    today: LocalDate? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary

    var shown by remember(quote) { mutableStateOf(quote) }
    // Null while the saying on show belongs to no day in reach.
    var daysBack by remember(quote) { mutableStateOf<Int?>(null) }
    var dated by remember(quote) { mutableStateOf(false) }
    LaunchedEffect(quote, today) {
        if (today != null) {
            daysBack = (0..DAYS_BACK).firstOrNull {
                DailyQuoteRepository.quoteFor(context, today.minusDays(it.toLong())).quoteId == quote.quoteId
            }
            dated = true
        }
    }
    fun turnTo(back: Int) {
        val day = today ?: return
        scope.launch {
            shown = DailyQuoteRepository.quoteFor(context, day.minusDays(back.toLong()))
            daysBack = back
        }
    }

    val bookmarks by UserDataRepository.bookmarks(context).collectAsState(initial = emptyList())
    val bookmarked = remember(bookmarks, shown.quoteId) {
        bookmarks.any { it.hourId == "daily_quote" && it.sectionId == shown.quoteId }
    }
    val toggle: () -> Unit = {
        scope.launch {
            UserDataRepository.toggleBookmark(context, shown.toBookmark(s.dailyQuoteChannelName))
        }
    }

    var card by remember { mutableStateOf<Passage?>(null) }
    card?.let {
        ManuscriptCardPreviewSheet(
            passage = it,
            format = CopyFormat(verseNumbers = false),
            onDismiss = { card = null },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Spacing.screen)
                .padding(bottom = Spacing.lg),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (daysBack == 0) s.dailyQuoteTitle + " · " + s.todayLabel else s.dailyQuoteChannelName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { Sharing.copy(context, quoteText(shown, s), s) }) {
                    Icon(Icons.Outlined.ContentCopy, s.copyAction, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(IconSize.medium))
                }
                SaveIcon(bookmarked) { toggle() }
            }

            // The words scroll; what can be done with them stays below.
            key(shown.quoteId) {
                Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = Spacing.md)) {
                    SayingText(shown.quote, MaterialTheme.typography.titleLarge.inReadingFont().copy(fontWeight = FontWeight.Normal, lineHeight = 34.sp))
                    Text(
                        shown.byline(s),
                        style = MaterialTheme.typography.titleSmall,
                        color = gold,
                        modifier = Modifier.padding(top = Spacing.md),
                    )
                    Text(s.sayingsSource, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SinqPrimaryButton(
                    onClick = {
                        if (shown.plainText().length <= CARD_MAX_CHARS) {
                            card = Passage(
                                verses = listOf(null to "«${shown.plainText()}»"),
                                citation = shown.author(s.isAmharic),
                            )
                        } else {
                            shareQuote(context, shown, s)
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(s.shareAction) }
                SinqSoftButton(
                    onClick = { onDismiss(); onReflectInJournal(shown) },
                    modifier = Modifier.weight(1f),
                ) { Text(s.noteAction) }
            }
            if (today != null && dated) {
                val back = daysBack
                Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    SinqStepperButton(
                        Icons.AutoMirrored.Outlined.KeyboardArrowLeft, s.previousDay, { turnTo((back ?: -1) + 1) },
                        enabled = back == null || back < DAYS_BACK,
                    )
                    TextButton(
                        onClick = {
                            scope.launch {
                                shown = DailyQuoteRepository.randomQuoteExcluding(context, shown)
                                daysBack = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            when (back) {
                                null, 0 -> s.anotherSaying
                                else -> "${formatEthiopianShort(today.minusDays(back.toLong()), s)} · ${s.anotherSaying}"
                            },
                        )
                    }
                    SinqStepperButton(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight, s.nextDay, { turnTo((back ?: 1) - 1) },
                        enabled = back != 0,
                    )
                }
            }
        }
    }
}

private fun quoteText(quote: DailyQuote, s: com.sinq.app.ui.strings.Strings): String =
    "«${quote.plainText()}»\n— ${quote.byline(s)}"

private fun shareQuote(context: Context, quote: DailyQuote, s: com.sinq.app.ui.strings.Strings) {
    val author = quote.author(s.isAmharic)
    val title = s.desertFatherWisdomTitle
    val source = s.sayingsCredit
    val text = "«${quote.plainText()}»\n\n— $author ($title)\n$source\n\nስንቅ (Sinq)"
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, text)
        type = "text/plain"
    }
    context.startActivity(Intent.createChooser(sendIntent, null))
}
