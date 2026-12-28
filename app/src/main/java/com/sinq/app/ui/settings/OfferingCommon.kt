package com.sinq.app.ui.settings

import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.ConfirmSheet
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.Icons
import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.RowGroup
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.sinq.app.model.Cents
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.formatEthiopian
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import java.time.LocalDate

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

/** The same amount without its ".00", where it is read rather than reckoned. */
internal fun shortCents(cents: Cents, currency: String): String = formatCents(cents, currency).replace(".00", "")

/**
 * What is behind every "record" button: an amount, a date, and a note.
 *
 * Save stays off until the amount parses, so a typo cannot be filed as zero —
 * a zero line in a ledger reads as "I gave nothing that day", which is a
 * different and false claim.
 */
@Composable
fun AmountSheet(
    title: String,
    currency: String,
    s: Strings,
    onDismiss: () -> Unit,
    /** A vow of prayer or fasting is kept without a figure; its record is the date alone. */
    withAmount: Boolean = true,
    initialAmount: Cents = 0,
    initialNote: String = "",
    initialDate: LocalDate = LocalDate.now(),
    onDelete: (() -> Unit)? = null,
    onSave: (amount: Cents, date: LocalDate, note: String) -> Unit,
) {
    var amountText by rememberSaveable {
        mutableStateOf(if (initialAmount > 0) java.math.BigDecimal.valueOf(initialAmount, 2).toPlainString().removeSuffix(".00") else "")
    }
    var note by rememberSaveable { mutableStateOf(initialNote) }
    var day by rememberSaveable { mutableLongStateOf(initialDate.toEpochDay()) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(day)
    val parsed = parseAmount(amountText)
    val focus = remember { FocusRequester() }

    SinqSheet(title, onDismiss) {
        if (withAmount) {
            BasicTextField(
                value = amountText,
                onValueChange = { amountText = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.displaySmall.copy(
                    color = if (amountText.isNotBlank() && parsed == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.lg).focusRequester(focus)
                    .semantics { contentDescription = s.amountLabel },
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.Center) {
                        if (amountText.isEmpty()) Text("0", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.outline)
                        field()
                    }
                },
            )
            Text(
                currency,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.md),
            )
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        }
        RowGroup(listOf { ListRow(s.dateLabel, Modifier.heightIn(min = 56.dp), subtitle = formatEthiopian(date, s), onClick = { pickingDate = true }) })
        SoftField(note, { note = it }, s.noteLabel, Modifier.fillMaxWidth().padding(vertical = Spacing.md), leadingIcon = null)
        SinqPrimaryButton(
            onClick = { onSave(parsed ?: 0L, date, note.trim()) },
            enabled = !withAmount || (parsed != null && parsed > 0),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(s.save) }
        if (onDelete != null) TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
            Text(s.delete, color = MaterialTheme.colorScheme.error)
        }
    }
    if (pickingDate) com.sinq.app.ui.common.EthiopianDatePickerDialog(
        initial = date,
        onDismiss = { pickingDate = false },
        onSelect = { day = it.toEpochDay(); pickingDate = false },
    )
}

/** One dated line of a record. */
internal class RecordLine(val id: String, val title: String, val detail: String)

/** The dated lines inside a vow's or a ቀኖና's sheet, each with its own way out, asked first. */
@Composable
internal fun RecordGroup(title: String, lines: List<RecordLine>, onDelete: (String) -> Unit) {
    val s = LocalStrings.current
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    SectionHeader(title, Modifier.padding(top = Spacing.lg, bottom = Spacing.sm))
    RowGroup(
        lines.map { line ->
            {
                ListRow(line.title, subtitle = line.detail.ifBlank { null }) {
                    IconButton(onClick = { deleting = line.id }) {
                        Icon(Icons.Outlined.DeleteOutline, s.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(IconSize.medium))
                    }
                }
            }
        },
    )
    lines.firstOrNull { it.id == deleting }?.let { line ->
        ConfirmSheet(line.title, s.deleteEntryConfirm, s.delete, onDismiss = { deleting = null }) { onDelete(line.id) }
    }
}
