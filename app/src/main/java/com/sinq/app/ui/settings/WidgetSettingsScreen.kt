package com.sinq.app.ui.settings

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sinq.app.data.DailyQuoteRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.WidgetCards
import com.sinq.app.data.WidgetLook
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SelectPill
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.ToggleRow
import com.sinq.app.ui.strings.AmharicStrings
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.widget.DailyQuoteWidgetProvider
import com.sinq.app.widget.GitsaweWidgetProvider
import com.sinq.app.widget.MementoWidgetProvider
import com.sinq.app.widget.PrayerClockWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

/** ዊጀቶች: how the cards on the phone's home screen look, with the cards themselves to see it on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val saved by SettingsRepository.widgetLook(context).collectAsState(initial = null)
    val look = saved ?: WidgetLook()
    fun change(how: (WidgetLook) -> WidgetLook) { scope.launch { SettingsRepository.changeWidgetLook(context, how) } }
    val row = Modifier.heightIn(min = 56.dp)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(s.widgetsTitle, onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item {
                Cards(saved)
                SectionHeader(s.widgetCardsTitle, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    listOf(
                        WidgetCards.PHONE to s.widgetCardsPhone, WidgetCards.IVORY to s.widgetCardsIvory, WidgetCards.GREEN to s.widgetCardsGreen,
                    ).forEach { (choice, name) -> SelectPill(name, look.cards == choice, { change { it.copy(cards = choice) } }) }
                }
                Text(
                    s.widgetCardsNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.xl),
                )
                RowGroup(
                    listOf(
                        { ToggleRow(s.widgetClockTime, look.clockTime, { on -> change { it.copy(clockTime = on) } }, row) },
                        { ToggleRow(s.widgetGoldMemento, look.goldMemento, { on -> change { it.copy(goldMemento = on) } }, row) },
                    ),
                )
                Text(
                    s.widgetHowTo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Spacing.lg),
                )
            }
        }
    }
}

/** The four cards as the home screen will have them, on a plain wallpaper. Their places stand empty until [look] is read. */
@Composable
private fun Cards(look: WidgetLook?) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Color(0xFF9FB3AB), Color(0xFFC9B99A), Color(0xFF8B8F7C))))
            .padding(Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.widthIn(max = 340.dp)) {
            val wide = maxWidth.value.toInt()
            val half = (wide - 12) / 2
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(look, wide, 150) { context, look -> PrayerClockWidgetProvider.views(context, look, LocalTime.now(), wide, 150) }
                Card(look, wide, 160) { context, look -> GitsaweWidgetProvider().preview(context, look, wide, 160) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(look, half, 150) { context, look -> MementoWidgetProvider.views(context, AmharicStrings.mementoMoriGloss, look, half, 150) }
                    Card(look, half, 150) { context, look ->
                        DailyQuoteWidgetProvider.views(context, DailyQuoteRepository.quoteForBlocking(context, LocalDate.now()), look, half, 150)
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(look: WidgetLook?, width: Int, height: Int, views: (Context, WidgetLook) -> RemoteViews) {
    val context = LocalContext.current
    val card by produceState<RemoteViews?>(null, look, width) { value = look?.let { withContext(Dispatchers.IO) { views(context, it) } } }
    AndroidView(
        factory = { Showcase(it) },
        update = { holder ->
            holder.removeAllViews()
            card?.let { holder.addView(it.apply(holder.context, holder)) }
        },
        modifier = Modifier.size(width.dp, height.dp),
    )
}

/** Holds a card to be looked at: its touch and its description belong to the one on the home screen. */
private class Showcase(context: Context) : FrameLayout(context) {
    init {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true
}
