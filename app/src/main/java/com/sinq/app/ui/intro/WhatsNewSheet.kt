package com.sinq.app.ui.intro

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sinq.app.model.Tour
import com.sinq.app.ui.common.LeadCard
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.settings.versionLabel
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing

/** Shown once after an update that has something to see: at most three things, each opening its page. */
@Composable
fun WhatsNewSheet(tour: Tour, onDismiss: () -> Unit, onOpenRoute: (String) -> Unit) {
    val s = LocalStrings.current
    SinqSheet(s.newInThisRelease, onDismiss) {
        LeadCard(kicker = versionLabel(tour.version, s.isAmharic), title = tour.title.pick(s.isAmharic))
        RowGroup(
            tour.pages.filter { it.route != null }.take(3).map { page ->
                { NavRow(page.title.pick(s.isAmharic), { onOpenRoute(page.route!!) }, Modifier.heightIn(min = 56.dp)) }
            },
            Modifier.padding(vertical = Spacing.lg),
        )
        SinqPrimaryButton(onDismiss, Modifier.fillMaxWidth()) { Text(s.ok) }
    }
}
