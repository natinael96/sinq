package com.sinq.app.ui.devotion

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.PaddingValues
import com.sinq.app.data.KidaseRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.model.KidaseLine
import com.sinq.app.model.KidaseText
import com.sinq.app.ui.books.Rubrication
import com.sinq.app.ui.common.ReaderAwake
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.contentLoadScreen
import com.sinq.app.ui.common.rememberContentLoad
import com.sinq.app.ui.common.rubricated
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.readingBodyStyle
import com.sinq.app.ui.theme.sinqColors
import kotlinx.coroutines.launch

/** Where the prayers stand in ቅዳሴ ዘሐዋርያት: the book's own numbers, the same in both editions. */
internal const val COMMUNION_TEXT = "apostles"
internal val BEFORE_RECEIVING = 110..112
internal val AFTER_RECEIVING = 117..118

/** The passages numbered [numbers], each as its rubric (if it opens with one) and its prayer. */
internal fun communionPrayer(text: KidaseText, numbers: IntRange): List<Pair<String, String>> =
    text.sections.flatMap { it.lines }.filter { it.n in numbers }.map(::parted)

private fun parted(line: KidaseLine): Pair<String, String> {
    val end = line.red.firstOrNull()?.takeIf { it.first() == 0 }?.last() ?: 0
    return line.text.take(end).trim() to line.text.drop(end).trim()
}

/** What is prayed before receiving Holy Communion and after, out of the Missal itself. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunionPrayerScreen(after: Boolean, onBack: () -> Unit) {
    ReaderAwake()
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val fontStep by SettingsRepository.fontStep(context).collectAsState(initial = SettingsRepository.DEFAULT_FONT_STEP)
    val body = readingBodyStyle(SettingsRepository.FONT_STEPS_SP[fontStep.coerceIn(0, SettingsRepository.FONT_STEPS_SP.lastIndex)])
    val stored by SettingsRepository.readerEdition(context, "kidase").collectAsState(initial = null)
    val edition = stored?.ifEmpty { KidaseRepository.AMHARIC }
    var received by rememberSaveable { mutableStateOf(after) }
    val load = rememberContentLoad(edition) { edition?.let { KidaseRepository.text(context, COMMUNION_TEXT, it) } }
    if (contentLoadScreen(load, s.communionPrayerTitle, onBack)) return
    val text = load.value ?: return

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(s.communionPrayerTitle, onBack, actions = {
                val geez = edition == KidaseRepository.GEEZ
                TextButton(onClick = {
                    scope.launch {
                        SettingsRepository.setReaderEdition(context, "kidase", if (geez) KidaseRepository.AMHARIC else KidaseRepository.GEEZ)
                    }
                }) { Text(if (geez) s.wudaseLangAmharic else s.wudaseLangGeez, color = MaterialTheme.colorScheme.secondary) }
            })
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            SwitchBar(
                options = listOf(false to s.communionBefore, true to s.communionAfter),
                selected = received,
                onSelect = { received = it },
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.sm),
            )
            androidx.compose.runtime.key(received) {
                ReadingColumn(PaddingValues(), rememberLazyListState()) {
                    communionPrayer(text, if (received) AFTER_RECEIVING else BEFORE_RECEIVING).forEach { (rubric, prayer) ->
                        if (rubric.isNotEmpty()) item {
                            Text(rubric, style = body.copy(fontSize = body.fontSize * 0.85f), color = sinqColors.arke, modifier = Modifier.padding(top = Spacing.sm))
                        }
                        item {
                            Text(
                                rubricated(prayer, Rubrication.Scope.GENERAL),
                                style = body,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(vertical = Spacing.sm),
                            )
                        }
                    }
                    item {
                        Text(
                            s.communionSource,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Spacing.md),
                        )
                    }
                }
            }
        }
    }
}
