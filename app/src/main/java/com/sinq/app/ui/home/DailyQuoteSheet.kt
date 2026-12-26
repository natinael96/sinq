package com.sinq.app.ui.home

import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.common.formatEthiopianShort
import com.sinq.app.ui.common.PeriodStepper
import com.sinq.app.ui.common.Passage
import com.sinq.app.ui.common.ManuscriptCardPreviewSheet
import com.sinq.app.ui.common.CopyFormat
import com.sinq.app.model.plainText
import com.sinq.app.model.author
import com.sinq.app.data.DailyQuoteRepository
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import java.time.LocalDate
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
            // Header Row: Badge & Actions (Bookmark, Close)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(gold.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "☩ ${s.dailyQuoteChannelName}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = gold,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
                ) {
                    IconButton(onClick = toggle, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = s.bookmarkAction,
                            tint = if (bookmarked) gold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(IconSize.small),
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = s.dismiss,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(IconSize.small),
                        )
                    }
                }
            }

            val back = daysBack
            if (today != null && dated) {
                if (back != null) {
                    PeriodStepper(
                        label = if (back == 0) s.todayLabel else formatEthiopianShort(today.minusDays(back.toLong()), s),
                        previousDescription = s.previousDay,
                        nextDescription = s.nextDay,
                        onPrevious = { turnTo(back + 1) },
                        onNext = { turnTo(back - 1) },
                        previousEnabled = back < DAYS_BACK,
                        nextEnabled = back > 0,
                    )
                } else {
                    TextButton(onClick = { turnTo(0) }) { Text(s.todaysSaying) }
                }
            }
            Spacer(Modifier.height(Spacing.xs))

            // Author name & Saying Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shown.author(s.isAmharic),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (shown.authorEn.isNotBlank() && shown.authorAm.isNotBlank()) {
                        Text(
                            text = shown.author(!s.isAmharic),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val numeral = shown.sayingNumberGeez
                if (!numeral.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = gold.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = s.sayingNumber(numeral, shown.sayingNumber),
                            style = MaterialTheme.typography.labelSmall,
                            color = gold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.md))

            // Quote Box
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            ) {
                // Each saying starts from its first word, however far the last was read.
                key(shown.quoteId) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(Spacing.md),
                    ) {
                        val annotated = rememberAnnotatedQuote(
                            rawQuote = shown.quote.trim(),
                            textColor = MaterialTheme.colorScheme.onSurface,
                            glossColor = gold,
                        )
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodyLarge.inReadingFont().copy(lineHeight = 28.sp),
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        val sectionLabel = shown.sectionGeez ?: shown.section ?: ""
                        Text(
                            text = if (sectionLabel.isNotBlank()) "Apophthegmata Patrum · $sectionLabel" else "Apophthegmata Patrum · የአበው ምክር",
                            style = MaterialTheme.typography.labelSmall,
                            color = gold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = s.sayingsSource,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.lg))

            if (today != null) {
                TextButton(
                    onClick = {
                        scope.launch {
                            shown = DailyQuoteRepository.randomQuoteExcluding(context, shown)
                            daysBack = null
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Outlined.Shuffle, contentDescription = null, modifier = Modifier.size(IconSize.small))
                    Spacer(Modifier.width(Spacing.xs))
                    Text(s.anotherSaying)
                }
            }

            // Action Buttons: Share & Journal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                OutlinedButton(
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
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(IconSize.small),
                    )
                    Spacer(Modifier.width(Spacing.xs))
                    Text(s.shareAction)
                }

                Button(
                    onClick = {
                        onDismiss()
                        onReflectInJournal(shown)
                    },
                    modifier = Modifier.weight(1.3f),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold,
                        contentColor = MaterialTheme.colorScheme.background,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(IconSize.small),
                    )
                    Spacer(Modifier.width(Spacing.xs))
                    Text(
                        text = s.writeAboutThis,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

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
