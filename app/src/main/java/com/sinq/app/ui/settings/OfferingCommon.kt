package com.sinq.app.ui.settings

import com.sinq.app.ui.strings.LocalStrings
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.Icons
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import com.sinq.app.model.Cents
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Money formatting and entry, shared by the አስራት ledger and the ስዕለት record.
 *
 * Amounts are held as whole minor units ([Cents]) everywhere and only ever
 * become a decimal at the edges — here, on the way to a screen or back from a
 * text field. A tithe is arithmetic somebody checks against their own notes,
 * and floating point would eventually make the app disagree with them.
 */

/** "1,500.00 ብር", or without the currency when none is set. */
fun formatCents(cents: Cents, currency: String): String =
    java.text.DecimalFormat("#,##0.00", java.text.DecimalFormatSymbols(java.util.Locale.US))
        .format(java.math.BigDecimal.valueOf(cents, 2)) + currency.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()

private val COMMA_DECIMAL_REGEX = Regex("""^\d+,\d{1,2}$""")
private val THOUSANDS_REGEX = Regex("""^\d{1,3}(,\d{3})+(\.\d{0,2})?$""")
private val VALID_AMOUNT_REGEX = Regex("""^\d+(\.\d{0,2})?$""")

/**
 * Read a typed amount into minor units, or null if it isn't a number.
 *
 * Tolerant of how people actually type: thousands separators, a stray space,
 * and either a dot or the comma used as a decimal mark in some locales. More
 * than two decimal places or amounts beyond the ledger range are rejected
 * so the value saved always agrees with the value entered.
 */
fun parseAmount(text: String): Cents? {
    val cleaned = text.trim().replace(" ", "")
    val normalized = when {
        COMMA_DECIMAL_REGEX.matches(cleaned) -> cleaned.replace(',', '.')
        THOUSANDS_REGEX.matches(cleaned) -> cleaned.replace(",", "")
        else -> cleaned
    }
    if (!VALID_AMOUNT_REGEX.matches(normalized)) return null
    return runCatching { java.math.BigDecimal(normalized).movePointRight(2).longValueExact() }.getOrNull()
}

/**
 * The dialog behind every "record" button: an amount, a date, and a note.
 *
 * Save stays disabled until the amount parses, so a typo cannot be filed as
 * zero — a zero line in a ledger reads as "I gave nothing that day", which is a
 * different and false claim.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AmountEntryDialog(
    title: String,
    currency: String,
    s: Strings,
    onDismiss: () -> Unit,
    onSave: (amount: Cents, date: LocalDate, note: String) -> Unit,
    amountOptional: Boolean = false,
    initialAmount: Cents = 0,
    initialNote: String = "",
    initialDate: LocalDate = LocalDate.now(),
) {
    var amountText by remember {
        mutableStateOf(if (initialAmount > 0) java.math.BigDecimal.valueOf(initialAmount, 2).toPlainString() else "")
    }
    var note by remember { mutableStateOf(initialNote) }
    var date by remember { mutableStateOf(initialDate) }
    var pickingDate by remember { mutableStateOf(false) }

    val parsed = parseAmount(amountText)
    val valid = if (amountOptional) amountText.isBlank() || (parsed != null && parsed > 0) else parsed != null && parsed > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    singleLine = true,
                    label = { Text(s.amountLabel) },
                    suffix = { Text(currency) },
                    isError = amountText.isNotBlank() && parsed == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.sm))
                ListRow(
                    title = s.dateLabel,
                    subtitle = formatEthiopian(date, s),
                    onClick = { pickingDate = true },
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    singleLine = true,
                    label = { Text(s.noteLabel) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onSave(parsed ?: 0L, date, note.trim()) },
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )

    if (pickingDate) {
        com.sinq.app.ui.common.EthiopianDatePickerDialog(
            initial = date,
            onDismiss = { pickingDate = false },
            onSelect = { date = it; pickingDate = false },
        )
    }
}

/** One figure of a reckoning: a quiet label over the number it names. */
@Composable
fun FigureCell(label: String, value: String, modifier: Modifier = Modifier, emphasis: Boolean = false) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (emphasis) FontWeight.SemiBold else FontWeight.Normal,
            color = if (emphasis) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onBackground
            },
        )
    }
}

/** Two figures side by side, each taking half the width. */
@Composable
fun FigureRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    rightEmphasis: Boolean = false,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        FigureCell(leftLabel, leftValue, Modifier.weight(1f))
        FigureCell(rightLabel, rightValue, Modifier.weight(1f), emphasis = rightEmphasis)
    }
}

/**
 * What can be done to a record, behind one quiet ⋮. Deleting is rare and always
 * asked about again, so it does not need a red button under every line.
 */
@Composable
internal fun RecordMenu(
    onDelete: () -> Unit,
    onEdit: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val s = LocalStrings.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = enabled) {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = s.ledgerActions,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onEdit != null) {
                DropdownMenuItem(
                    text = { Text(s.editPerson) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                    onClick = { open = false; onEdit() },
                )
            }
            DropdownMenuItem(
                text = { Text(s.delete, color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                onClick = { open = false; onDelete() },
            )
        }
    }
}

/** One dated line of a record: what it was, when, and its menu. */
@Composable
internal fun RecordLine(
    title: String,
    detail: String?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            if (!detail.isNullOrBlank()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        RecordMenu(onDelete = onDelete, onEdit = onEdit, enabled = enabled)
    }
}
