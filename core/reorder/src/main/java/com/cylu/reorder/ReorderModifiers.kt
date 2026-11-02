package com.cylu.reorder

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex

fun Modifier.dragHandle(
    state: ReorderableLazyListState,
    key: Any,
): Modifier =
    pointerInput(state, key) {
        detectDragGestures(
            onDragStart = {
                state.onDragStart(key)
            },
            onDrag = { change, dragAmount ->
                change.consume()
                state.onDrag(dragAmount.y)
            },
            onDragEnd = {
                state.onDragEnd()
            },
            onDragCancel = {
                state.onDragEnd()
            }
        )
    }

fun Modifier.draggableItem(
    state: ReorderableLazyListState,
    key: Any,
): Modifier {
    val isDragging = state.currentKey == key
    return this
        .zIndex(if (isDragging) 1f else 0f)
        .graphicsLayer { translationY = state.translationOf(key) }
}