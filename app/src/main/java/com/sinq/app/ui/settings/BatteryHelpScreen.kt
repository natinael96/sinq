package com.sinq.app.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sinq.app.data.ModesRepository
import com.sinq.app.reminders.ReminderScheduler
import com.sinq.app.ui.common.CollapsibleHeader
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqCard
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.openBatteryOptimizationSettings
import com.sinq.app.ui.common.openNotificationSettings
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing

private enum class OemBrand(vararg val makers: String) {
    TECNO("tecno"),
    INFINIX("infinix"),
    XIAOMI("xiaomi", "redmi", "poco"),
    SAMSUNG("samsung"),
    GENERIC,
}

/** The brand whose settings this phone has, from the name its maker gave it. */
private fun brandOf(manufacturer: String): OemBrand =
    OemBrand.entries.firstOrNull { brand -> brand.makers.any { it in manufacturer.lowercase() } } ?: OemBrand.GENERIC

/** One thing a reminder needs from the phone, and the way to it while it is missing. */
private class Check(val title: String, val done: Boolean, val doneText: String, val body: String, val action: String, val fix: () -> Unit)

/**
 * ማስታወሻ አይሰራም? — what this phone allows, ticked or offered; then the maker's own
 * settings, which no app can read; then an alarm to hear for oneself.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun BatteryHelpScreen(onBack: () -> Unit, onOpenModes: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    // The fixes are all in the phone's settings, so everything is asked again
    // each time the reader comes back from there.
    var visits by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        visits++
        onPauseOrDispose {}
    }
    val modes by ModesRepository.state(context).collectAsState(initial = null)
    val checks = remember(visits, modes, s) {
        listOfNotNull(
            Check(
                s.reminderSetupNotifications, NotificationManagerCompat.from(context).areNotificationsEnabled(),
                s.alarmCheckAllowed, s.reminderSetupNotificationsBody, s.enableAction,
            ) { openNotificationSettings(context) },
            Check(
                s.exactAlarmWarningTitle, ReminderScheduler.canScheduleExact(context),
                s.alarmCheckAllowed, s.exactAlarmWarningBody, s.enableAction,
            ) { openExactAlarmSettings(context) },
            Check(
                s.reminderSetupBattery,
                context.getSystemService(PowerManager::class.java)
                    ?.isIgnoringBatteryOptimizations(context.packageName) ?: true,
                s.alarmCheckAllowed, s.reminderSetupBatteryBody, s.enableAction,
            ) { openBatteryOptimizationSettings(context) },
            modes?.let { state ->
                Check(
                    s.alarmCheckHours, state.activeMode?.entries.orEmpty().any { it.enabled },
                    s.alarmCheckHoursOn, s.noHourWillRingBody, s.noHourWillRingAction, onOpenModes,
                )
            },
        )
    }
    val own = remember { brandOf(Build.MANUFACTURER) }
    var others by rememberSaveable { mutableStateOf(false) }
    var armed by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = s.remindersNotFiringTitle, onBack = onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item(key = "checks") {
                SectionHeader(s.alarmChecksTitle, Modifier.padding(top = Spacing.sm, bottom = Spacing.sm))
                RowGroup(checks.map { check -> { CheckRow(check) } })
            }
            item(key = "own") {
                SectionHeader(
                    // A maker with no steps of its own still has a name.
                    if (own == OemBrand.GENERIC) Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
                    else brandTitle(own, s),
                    Modifier.padding(top = Spacing.xl, bottom = Spacing.sm),
                )
                BrandSteps(own)
            }
            item(key = "test") {
                SectionHeader(s.alarmTestTitle, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                SinqCard {
                    Text(
                        if (armed) s.alarmTestArmed else s.alarmTestBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SinqSoftButton(
                        onClick = {
                            ReminderScheduler.test(context)
                            armed = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(s.alarmTestAction) }
                }
            }
            item(key = "others") {
                CollapsibleHeader(
                    s.otherPhones,
                    expanded = others,
                    onToggle = { others = !others },
                    modifier = Modifier.padding(top = Spacing.xl),
                )
            }
            if (others) {
                items(OemBrand.entries.filter { it != own }) { brand ->
                    SectionHeader(brandTitle(brand, s), Modifier.padding(top = Spacing.md, bottom = Spacing.sm))
                    BrandSteps(brand)
                }
            }
            item(key = "note") {
                Text(
                    s.batteryHelpIntro,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.huge),
                )
            }
        }
    }
}

@Composable
private fun CheckRow(check: Check) {
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (check.done) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = if (check.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(IconSize.medium),
            )
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    check.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    if (check.done) check.doneText else check.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!check.done) {
            Spacer(Modifier.height(Spacing.sm))
            SinqSoftButton(onClick = check.fix, modifier = Modifier.fillMaxWidth()) { Text(check.action) }
        }
    }
}

private fun brandTitle(brand: OemBrand, s: Strings): String = when (brand) {
    OemBrand.TECNO -> s.oemTecnoTitle
    OemBrand.INFINIX -> s.oemInfinixTitle
    OemBrand.XIAOMI -> s.oemXiaomiTitle
    OemBrand.SAMSUNG -> s.oemSamsungTitle
    OemBrand.GENERIC -> s.oemGenericTitle
}

/** A maker's steps, one numbered line each, and the door to where they begin. */
@Composable
private fun BrandSteps(brand: OemBrand) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val steps = when (brand) {
        OemBrand.TECNO -> s.oemTecnoSteps
        OemBrand.INFINIX -> s.oemInfinixSteps
        OemBrand.XIAOMI -> s.oemXiaomiSteps
        OemBrand.SAMSUNG -> s.oemSamsungSteps
        OemBrand.GENERIC -> s.oemGenericSteps
    }.lines()
    SinqCard {
        steps.forEach { step ->
            Row(Modifier.padding(bottom = Spacing.md)) {
                Text(
                    step.substringBefore(' '),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.widthIn(min = 28.dp),
                )
                Text(
                    step.substringAfter(' '),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        SinqSoftButton(
            onClick = { openOemSettings(context, brand) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(s.openSettings) }
    }
}

internal fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onFailure {
            openAppSettings(context)
        }
    } else {
        openAppSettings(context)
    }
}

private fun openOemSettings(context: Context, brand: OemBrand) {
    val success = runCatching {
        val intent = when (brand) {
            OemBrand.XIAOMI -> {
                Intent().setComponent(
                    ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    )
                )
            }
            OemBrand.TECNO, OemBrand.INFINIX -> {
                Intent().setComponent(
                    ComponentName(
                        "com.transsion.phonemaster",
                        "com.transsion.phonemaster.MainActivity"
                    )
                )
            }
            OemBrand.SAMSUNG -> {
                Intent().setComponent(
                    ComponentName(
                        "com.samsung.android.lool",
                        "com.samsung.android.sm.ui.battery.BatteryActivity"
                    )
                )
            }
            OemBrand.GENERIC -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                }
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    if (!success) {
        openAppSettings(context)
    }
}

private fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}
