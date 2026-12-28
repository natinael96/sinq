package com.sinq.app.ui.settings

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sinq.app.reminders.ReminderScheduler
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.openNotificationSettings
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing

/** What this phone allows, asked again each time the reader comes back to the app. */
@Composable
internal fun rememberCanRing(exact: Boolean = false): Boolean {
    val context = LocalContext.current
    var visits by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        visits++
        onPauseOrDispose {}
    }
    return remember(visits, exact) { notificationsOn(context) && (!exact || ReminderScheduler.canScheduleExact(context)) }
}

private fun notificationsOn(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled()

/**
 * Asks the phone for what a reminder needs, when one is switched on.
 *
 * Nothing is shown when nothing is missing. Otherwise the reason comes first
 * and each missing thing is one tap; the sheet goes away by itself once all is
 * allowed. የ"በኋላ" keeps the reminder and leaves it unable to ring, which
 * [CannotRingRow] then says on the page.
 */
@Composable
internal fun rememberReminderSetup(
    /** A prayer hour rings to the minute; the quieter reminders may drift. */
    exact: Boolean = false,
): () -> Unit {
    val context = LocalContext.current
    val s = LocalStrings.current
    var open by rememberSaveable { mutableStateOf(false) }
    // Once refused the system no longer shows its own question, so the second
    // tap has to lead to the settings page instead of doing nothing.
    var refused by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> refused = !granted }
    var visits by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        visits++
        onPauseOrDispose {}
    }
    val notifications = remember(visits, refused, open) { notificationsOn(context) }
    val onTime = remember(visits, open) { !exact || ReminderScheduler.canScheduleExact(context) }
    if (open && notifications && onTime) open = false
    if (open) SinqSheet(s.setupOneLeft, onDismiss = { open = false }) {
        Text(s.setupReason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        @Composable
        fun Need(name: String, met: Boolean, fix: () -> Unit) = ListRow(
            name,
            Modifier.heightIn(min = 56.dp),
            leadingIcon = if (met) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            onClick = fix.takeUnless { met },
        ) {
            if (!met) Text(s.allowAction, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        }
        RowGroup(
            listOfNotNull(
                {
                    Need(s.reminderSetupNotifications, notifications) {
                        if (Build.VERSION.SDK_INT >= 33 && !refused) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else openNotificationSettings(context)
                    }
                },
                if (exact) {
                    { Need(s.exactAlarmWarningTitle, onTime) { openExactAlarmSettings(context) } }
                } else null,
            ),
            Modifier.padding(vertical = Spacing.lg),
        )
        SinqSoftButton(onClick = { open = false }, modifier = Modifier.fillMaxWidth()) { Text(s.laterAction) }
    }
    return { open = !notificationsOn(context) || (exact && !ReminderScheduler.canScheduleExact(context)) }
}

/** Stands on a page only while it has a reminder switched on that the phone will not let ring. */
@Composable
internal fun CannotRingRow(anyOn: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val s = LocalStrings.current
    if (!anyOn || rememberCanRing()) return
    RowGroup(
        listOf {
            ListRow(
                s.cannotRing, subtitle = s.cannotRingBody,
                leadingIcon = Icons.Outlined.NotificationsOff, leadingTint = MaterialTheme.colorScheme.error,
                onClick = { openNotificationSettings(context) },
            )
        },
        modifier,
    )
}
