package com.sinq.app.ui.common

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Rows of a lazy list that are put in order by dragging their handle.
 *
 * The page keeps the order it shows and changes it in [move]; [drop] is where
 * it writes that order down. Rows are known by their list key.
 */
class Reorder internal constructor(
    private val list: LazyListState,
    private val scope: CoroutineScope,
    private val move: () -> (from: Any, to: Any) -> Unit,
    private val drop: () -> () -> Unit,
) {
    var dragging by mutableStateOf<Any?>(null)
        private set
    internal var shift by mutableFloatStateOf(0f)
        private set
    private val keys = mutableSetOf<Any>()

    internal fun know(key: Any) { keys += key }
    internal fun start(key: Any) { dragging = key; shift = 0f }

    internal fun drag(by: Float) {
        val rows = list.layoutInfo.visibleItemsInfo
        val own = rows.firstOrNull { it.key == dragging } ?: return
        shift += by
        val middle = own.offset + shift + own.size / 2f
        val over = rows.firstOrNull { it.key != own.key && it.key in keys && middle >= it.offset && middle <= it.offset + it.size }
        // Crossing the middle of the neighbour, not its edge, or two rows of
        // different heights would trade places back and forth.
        if (over != null && (middle > over.offset + over.size / 2f) == (over.offset > own.offset)) {
            // The list holds its place by its first row; left alone it would
            // follow that row away and the page would jump.
            if (own.index == list.firstVisibleItemIndex || over.index == list.firstVisibleItemIndex) {
                list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            }
            shift += if (over.offset > own.offset) (own.offset - (over.offset + over.size - own.size)).toFloat() else (own.offset - over.offset).toFloat()
            move()(own.key, over.key)
        }
        val top = own.offset + shift
        val edge = when {
            top < list.layoutInfo.viewportStartOffset -> top - list.layoutInfo.viewportStartOffset
            top + own.size > list.layoutInfo.viewportEndOffset -> top + own.size - list.layoutInfo.viewportEndOffset
            else -> 0f
        }
        if (edge != 0f) scope.launch { shift += list.dispatchRawDelta(edge.coerceIn(-24f, 24f)) }
    }

    internal fun end() {
        if (dragging == null) return
        dragging = null
        shift = 0f
        drop()()
    }
}

@Composable
fun rememberReorder(list: LazyListState, move: (from: Any, to: Any) -> Unit, drop: () -> Unit): Reorder {
    val scope = rememberCoroutineScope()
    val latestMove by rememberUpdatedState(move)
    val latestDrop by rememberUpdatedState(drop)
    return remember(list) { Reorder(list, scope, { latestMove }, { latestDrop }) }
}

/** On the whole row. A screen reader is offered the same move, one place at a time. */
@Composable
fun Modifier.reorderable(order: Reorder, key: Any, onUp: (() -> Unit)?, onDown: (() -> Unit)?): Modifier {
    val s = LocalStrings.current
    order.know(key)
    return this
        .zIndex(if (order.dragging == key) 1f else 0f)
        .graphicsLayer {
            if (order.dragging == key) {
                translationY = order.shift
                shadowElevation = 6.dp.toPx()
            }
        }
        .semantics {
            customActions = listOfNotNull(
                onUp?.let { CustomAccessibilityAction(s.moveUp) { it(); true } },
                onDown?.let { CustomAccessibilityAction(s.moveDown) { it(); true } },
            )
        }
}

@Composable
fun DragHandle(order: Reorder, key: Any) {
    val haptics = LocalHapticFeedback.current
    Icon(
        Icons.Outlined.DragIndicator,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clearAndSetSemantics {}
            .pointerInput(order, key) {
                detectDragGestures(
                    onDragStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); order.start(key) },
                    onDragEnd = order::end,
                    onDragCancel = order::end,
                ) { change, amount -> change.consume(); order.drag(amount.y) }
            }
            .size(width = 40.dp, height = 48.dp)
            .wrapContentSize()
            .size(IconSize.medium),
    )
}

/** [items] with [from] put where [to] stands. */
fun <T> List<T>.movedTo(from: T, to: T): List<T> {
    val at = indexOf(to)
    return if (at < 0 || from !in this) this else toMutableList().apply { remove(from); add(at, from) }
}
