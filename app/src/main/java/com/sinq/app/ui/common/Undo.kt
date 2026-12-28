package com.sinq.app.ui.common

import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val UNDO_MILLIS = 6_000

/**
 * Removing without being asked first: it is done, and can be taken back.
 *
 * The offer stands six seconds, or longer where the phone is set to give more
 * time to act. Put [host] in the page's `snackbarHost`.
 */
class Undo internal constructor(
    val host: SnackbarHostState,
    private val scope: CoroutineScope,
    private val label: String,
    private val millis: Long,
) {
    /** Does [action] at once, then offers [undo] under [message]. */
    fun run(message: String, undo: suspend () -> Unit, action: suspend () -> Unit): Job = scope.launch {
        action()
        // The latest removal is the one to take back; an older offer steps aside.
        host.currentSnackbarData?.dismiss()
        val answer = withTimeoutOrNull(millis) {
            host.showSnackbar(message, label, duration = SnackbarDuration.Indefinite)
        }
        if (answer == SnackbarResult.ActionPerformed) undo()
    }
}

@Composable
fun rememberUndo(): Undo {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val label = LocalStrings.current.undoAction
    return remember(scope, label) {
        val asked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)
                ?.getRecommendedTimeoutMillis(UNDO_MILLIS, AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS)
        } else null
        Undo(SnackbarHostState(), scope, label, (asked ?: UNDO_MILLIS).toLong())
    }
}

/** A row that is swept aside to remove it; a screen reader is given the act by name. */
@Composable
fun SwipeToRemove(onRemove: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    val s = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    val remove by rememberUpdatedState(onRemove)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                remove()
            }
            // The list takes the row away; the row itself always comes back, so
            // that an undone removal does not return already swept aside.
            false
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier.semantics(mergeDescendants = false) {
            customActions = listOf(CustomAccessibilityAction(s.removeAction) { remove(); true })
        },
        enableDismissFromStartToEnd = false,
        gesturesEnabled = enabled,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = Spacing.lg),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(IconSize.medium),
                )
            }
        },
    ) { Box(Modifier.background(groupedCardColor())) { content() } }
}
