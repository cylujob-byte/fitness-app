package com.cylu.reorder

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ReorderableLazyListState(
    val listState: LazyListState,
    private val scope: CoroutineScope,
    private val onMove: (from: Any, to: Any) -> Unit, // 通知外部做交換
    private val canMove: (from: Any, to: Any) -> Boolean, // 詢問外部這兩個可否交換
    private val onDragStopped: (key: Any) -> Unit, // 放手時通知外部
) {
    var currentKey: Any? by mutableStateOf(null)
        private set

    var draggingOffset: Float by mutableFloatStateOf(0f)
        private set

    private var scrollJob: Job? = null

    private var startOffset = 0 // 開始拖曳時這個 item 的上緣
    private var requestedFrom = -1 // 上次要求交換時這個 item 在哪格

    // 尋找某一個 item 的位置
    private fun itemInfo(key: Any?): LazyListItemInfo? {
        return listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
    }

    fun onDragStart(key: Any) {
        currentKey = key
        draggingOffset = 0f
        startOffset = itemInfo(key)?.offset ?: 0
        requestedFrom = -1
    }

    fun onDrag(deltaY: Float) {
        draggingOffset += deltaY

        checkSwap()
        startAutoScroll()
    }

    fun onDragEnd() {
        val key = currentKey
        currentKey = null
        draggingOffset = 0f
        scrollJob?.cancel()
        if (key != null) onDragStopped(key)
    }

    fun translationOf(key: Any): Float {
        if (key != currentKey) return 0f
        val now = itemInfo(key)?.offset ?: return 0f // 現在排的位置的上緣

        return startOffset + draggingOffset - now // 開始拖曳時 item 的上緣 + 拖曳距離 - 現在排的位置 = 要移動多少
    }

    private fun checkSwap() {
        val dragged = itemInfo(currentKey) ?: return
        if (dragged.index == requestedFrom) return // 同一幀內被呼叫多次時，畫面還沒排好，會換過去又換回來

        val top = startOffset + draggingOffset // 開始拖曳時 item 上緣 + 拖曳距離 = 拖曳 item 目前看起來上緣的位置
        val bottom = top + dragged.size // 看起來的上緣 + 格子高度 = 拖曳 item 目前看起來下緣的位置

        val items = listState.layoutInfo.visibleItemsInfo

        // 如果目前拖曳 item 看起來上緣 比 現在排的格子 的上緣 大 (表示在現在排的格子下方)
        val target = if (top > dragged.offset) {
            items.firstOrNull {
                it.index == dragged.index + 1 // 往下找
            }?.takeIf {

                // 目前拖曳 item 看起來下緣的位置 比 下一個 item 的中線 (下一個 item 的上緣 + 一半的高度) 大，是的話就是與下一個交換
                bottom > it.offset + it.size / 2
            }

            // 比 現在排的格子 小或相等 (表示在現在排的格子上方，或剛好重疊)
        } else {
            items.firstOrNull {
                it.index == dragged.index - 1 // 往上找
            }?.takeIf {

                // 目前拖曳 item 看起來上緣的位置 比 上一個 item 的中線 (上一個 item 的上緣 + 一半的高度) 小，是的話就是與上一個交換
                top < it.offset + it.size / 2
            }
        } ?: return

        // 不能交換的話就 return
        if (!canMove(dragged.key, target.key)) return

        requestedFrom = dragged.index // 記錄在哪一個說要交換
        onMove(dragged.key, target.key) // 請外部做交換
    }

    private fun startAutoScroll() {
        if (scrollJob?.isActive == true) return // 已經捲動的話不要再開新的 Job
        scrollJob = scope.launch {
            while (currentKey != null) { // 只要還在拖曳就不要停，鬆手就變成 null
                val speed = autoScrollSpeed()
                if (speed == 0f) break // 離開感應區

                val consumed = listState.scrollBy(speed) // 滾動列表 speed px
                if (consumed == 0f) break // 當滾動到底，consumed 會給 0

                withFrameNanos {  }
                checkSwap()
            }
        }
    }

    // viewportStartOffset & viewportEndOffset 是 LazyColumn 看得到的範圍的上下界
    private fun autoScrollSpeed(): Float {
        val dragged = itemInfo(currentKey) ?: return 0f

        val top = startOffset + draggingOffset
        val bottom = top + dragged.size

        val zone = dragged.size.toFloat() // 感應高度：一個 item 高度
        val start = listState.layoutInfo.viewportStartOffset + zone // 上方感應區的下界
        val end = listState.layoutInfo.viewportEndOffset - zone // 下方感應區的上界

        val depth = when {
            bottom > end -> (bottom - end) / zone // 現在拖曳的 item 下緣 超過 下方感應區，計算超過感應區幾列高
            top < start -> (top - start) / zone // 現在拖曳的 item 上緣 超過 上方感應區，計算超過感應區幾列高
            else -> 0f
        }

        return depth.coerceIn(-1f, 1f) * MAX_SPEED
    }

    private companion object {
        const val MAX_SPEED = 20f   // 每一幀最多捲幾 px
    }
}

@Composable
fun rememberReorderableLazyListState(
    listState: LazyListState,
    onMove: (from: Any, to: Any) -> Unit,
    canMove: (from: Any, to: Any) -> Boolean,
    onDragStopped: (key: Any) -> Unit = {}
): ReorderableLazyListState {
    val currentOnMove by rememberUpdatedState(onMove)
    val currentCanMove by rememberUpdatedState(canMove)
    val currentDragStopped by rememberUpdatedState(onDragStopped)
    val scope = rememberCoroutineScope()

    return remember(listState, scope) {
        ReorderableLazyListState(
            listState,
            scope,
            { f, t -> currentOnMove(f, t) },
            { f, t -> currentCanMove(f, t) },
            { currentDragStopped(it) }
        )
    }
}