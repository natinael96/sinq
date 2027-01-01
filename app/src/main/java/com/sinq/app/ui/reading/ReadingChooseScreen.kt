package com.sinq.app.ui.reading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sinq.app.data.ReadingPlanRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.model.ReadingPlanContent
import com.sinq.app.model.ReadingPlanState
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Choosing a plan to keep, beside any already kept.
 *
 * A comparison rather than an alert: plans
 * differ only in what a day costs, so the cost is what the cards lead with —
 * measured in verses, which is the unit they are packed in, and the minutes
 * those verses imply.
 *
 * A plan that would duplicate one already kept is shown with the reason rather
 * than hidden. The year and the six months are the same chapters at two speeds; የዳዊት ንባብ beside a Bible plan is not a duplicate but a second
 * rhythm through the psalms, and each keeps its own count.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ReadingChooseScreen(onBack: () -> Unit, onStarted: () -> Unit, onOpenRoute: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val today by com.sinq.app.ui.common.rememberCurrentDate()
    val action = com.sinq.app.ui.common.rememberUserAction()
    var pending by remember { mutableStateOf<com.sinq.app.model.ReadingPlan?>(null) }
    val contentLoad = com.sinq.app.ui.common.rememberContentLoad { ReadingPlanRepository.content(context) }
    val bookNames by produceState(emptyMap<String, String>()) {
        value = runCatching { com.sinq.app.data.ScriptureRepository.bookNames(context) }.getOrDefault(emptyMap())
    }
    val content = contentLoad.value ?: ReadingPlanContent()
    if (com.sinq.app.ui.common.contentLoadScreen(contentLoad, s.readingChoose, onBack, content.plans.isEmpty())) return
    val stateLoad = com.sinq.app.ui.common.rememberFlowLoad { ReadingPlanRepository.state(context) }
    if (com.sinq.app.ui.common.contentLoadScreen(stateLoad, s.readingTitle, onBack)) return
    val state = stateLoad.value ?: return

    pending?.let { plan ->
        StartSheet(plan, bookNames, onDismiss = { pending = null }, onAdjust = { pending = null; onOpenRoute(ownPlanRoute(plan.id)) }, onStart = {
            pending = null
            action.run {
                ReadingPlanRepository.start(context, plan.id, today)
                com.sinq.app.reminders.ReadingReminderScheduler.sync(context, SettingsRepository.readingReminder(context).first())
                onStarted()
            }
        })
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = s.readingChoose, onBack = onBack) },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item {
                Text(
                    s.readingIntro,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.sm))
            }
            planChoices(content, state, s, onMake = { onOpenRoute(ownPlanRoute()) }, onAdjust = { onOpenRoute(ownPlanRoute(it.id)) }) { if (!action.busy) pending = it }
            item {
                Text(
                    s.readingPsalterAlongside,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.huge))
            }
        }
    }
}
