package com.sinq.app.ui.journal

import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.theme.IconSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Checkbox
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.sinq.app.ui.common.SinqPrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.sinq.app.data.JournalLock
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.strings.Strings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/** The shortest passphrase worth calling one. */
internal const val MIN_PASSPHRASE = 4

/** One passphrase field: hidden until asked for, its fault named beneath it. */
@Composable
private fun PassphraseField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    error: String?,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
) {
    val s = LocalStrings.current
    var shown by remember { mutableStateOf(false) }
    Column {
        SoftField(
            value, onChange, label, modifier.fillMaxWidth(), leadingIcon = null, isError = error != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                IconButton(onClick = { shown = !shown }) {
                    Icon(
                        if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        if (shown) s.hidePassphrase else s.showPassphrase,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
        if (error != null) Text(
            error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(start = Spacing.md, top = Spacing.xs).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** The field and the check behind it, wherever the existing passphrase is asked for. */
@Composable
private fun PassphraseCheck(act: String, modifier: Modifier = Modifier, onVerified: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val focus = remember { FocusRequester() }
    var passphrase by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    fun check() {
        if (passphrase.isEmpty() || verifying) return
        scope.launch {
            verifying = true
            try { if (JournalLock.verify(context, passphrase)) onVerified() else wrong = true }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { wrong = true }
            finally { verifying = false }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        PassphraseField(
            passphrase, { passphrase = it; wrong = false }, s.passphraseLabel, if (wrong) s.passphraseWrong else null,
            Modifier.focusRequester(focus), onDone = ::check,
        )
        SinqPrimaryButton(onClick = ::check, enabled = passphrase.isNotEmpty() && !verifying, modifier = Modifier.fillMaxWidth()) { Text(act) }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/**
 * Stands in front of the journal until the passphrase is given.
 *
 * The caller owns a foreground-only session; backgrounding the app
 * re-locks every private route. Nothing about the unlocked state is persisted, because a
 * "remember me" flag would quietly turn the lock into decoration.
 */
@Composable
fun JournalLockGate(s: Strings, onUnlocked: () -> Unit) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Spacing.screen),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(IconSize.large))
        Text(
            s.journalLockPrompt, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xl),
        )
        PassphraseCheck(s.unlockAction, onVerified = onUnlocked)
    }
}

/**
 * Set or change the passphrase.
 *
 * The no-recovery warning comes before the fields, not in a help page: this is
 * the only point where the person can still decide to pick something they will
 * remember.
 */
@Composable
fun PassphraseSheet(onDismiss: () -> Unit, onSet: (String) -> Unit) {
    val s = LocalStrings.current
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var understood by remember { mutableStateOf(false) }
    SinqSheet(s.journalSetPassphrase, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(s.passphraseNoRecovery, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            PassphraseField(
                passphrase, { passphrase = it }, s.passphraseLabel,
                s.passphraseTooShort.takeIf { passphrase.isNotEmpty() && passphrase.length < MIN_PASSPHRASE },
            )
            PassphraseField(
                confirm, { confirm = it }, s.passphraseConfirmLabel,
                s.passphraseMismatch.takeIf { confirm.isNotEmpty() && confirm != passphrase },
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(understood, role = Role.Checkbox) { understood = it },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(understood, onCheckedChange = null)
                Text(
                    s.passphraseUnderstood, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = Spacing.md),
                )
            }
            SinqPrimaryButton(
                onClick = { onSet(passphrase) },
                enabled = understood && passphrase.length >= MIN_PASSPHRASE && confirm == passphrase,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(s.save) }
        }
    }
}

/**
 * Asks for the existing passphrase before an action that hands the journal to
 * something outside it — today, only the export.
 */
@Composable
fun PassphrasePrompt(title: String, body: String? = null, onDismiss: () -> Unit, onVerified: () -> Unit) {
    val s = LocalStrings.current
    SinqSheet(title, onDismiss = onDismiss) {
        if (body != null) Text(
            body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = Spacing.lg),
        )
        PassphraseCheck(s.continueAction, onVerified = onVerified)
    }
}
