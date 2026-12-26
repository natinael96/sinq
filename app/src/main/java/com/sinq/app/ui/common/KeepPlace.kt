package com.sinq.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.sinq.app.data.UserDataRepository.ReaderPosition
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Remembers where a long text was left, so opening it again carries on from
 * there. [place] is watched as the reader scrolls and [save] runs once they
 * have rested on it, never on every frame of a fling.
 *
 * Keep [enabled] false until the page has landed where it was opened, or the
 * first frame's top-of-page would overwrite the very place being restored.
 */
@Composable
fun KeepPlace(
    enabled: Boolean,
    key: Any?,
    place: () -> ReaderPosition?,
    save: suspend (ReaderPosition) -> Unit,
) {
    val currentPlace by rememberUpdatedState(place)
    val currentSave by rememberUpdatedState(save)
    LaunchedEffect(enabled, key) {
        if (!enabled) return@LaunchedEffect
        snapshotFlow { currentPlace() }.collectLatest { at ->
            if (at == null) return@collectLatest
            delay(300)
            currentSave(at)
        }
    }
}
