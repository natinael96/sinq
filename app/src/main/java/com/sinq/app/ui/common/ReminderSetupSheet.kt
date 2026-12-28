package com.sinq.app.ui.common

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing

/**
 * Bottom sheet guiding the user to grant notification permissions and exempt
 * the app from aggressive battery optimizations so alarms fire reliably.
 */
@Composable
fun ReminderSetupSheet(
    notificationsReady: Boolean,
    batteryReady: Boolean,
    onEnableNotifications: () -> Unit,
    onReviewBattery: () -> Unit,
    onNotNow: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    SinqSheet(s.setupOneLeft, onDismiss) {
        Text(s.setupReason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        @Composable
        fun Need(name: String, body: String, met: Boolean, fix: () -> Unit) = ListRow(
            name,
            Modifier.heightIn(min = 56.dp),
            subtitle = body.takeUnless { met },
            leadingIcon = if (met) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            onClick = fix.takeUnless { met },
        ) {
            if (!met) Text(s.allowAction, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        }
        RowGroup(
            listOf(
                { Need(s.reminderSetupNotifications, s.reminderSetupNotificationsBody, notificationsReady, onEnableNotifications) },
                { Need(s.reminderSetupBattery, s.reminderSetupBatteryBody, batteryReady, onReviewBattery) },
            ),
            Modifier.padding(vertical = Spacing.lg),
        )
        SinqSoftButton(onNotNow, Modifier.fillMaxWidth()) { Text(s.laterAction) }
    }
}
