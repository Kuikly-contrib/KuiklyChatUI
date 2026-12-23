package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.foundation.MutatePriority
import com.tencent.kuikly.compose.foundation.gestures.stopScroll
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal const val CHAT_LIST_LOAD_EARLIER_KEY = "__load_earlier__"
internal const val CHAT_LIST_PULL_REFRESH_KEY = "pull_to_refresh"
internal const val CHAT_LIST_FOOTER_KEY = "__chat_footer__"

/** Load-earlier / top-spacer header occupies lazy index 0 (or 1 with pull-to-refresh); messages start after headers. */
internal fun chatMessageLazyIndex(messageIndex: Int, headerCount: Int = 1): Int = messageIndex + headerCount

public fun remainingScrollDistance(
    lastVisibleOffset: Int,
    lastVisibleSize: Int,
    viewportEndOffset: Int,
): Int = (lastVisibleOffset + lastVisibleSize - viewportEndOffset).coerceAtLeast(0)

public fun isNearBottomByRemaining(remainingPx: Int, thresholdPx: Int): Boolean =
    remainingPx <= thresholdPx.coerceAtLeast(0)

public fun isNearBottomOfLazyItems(
    lastVisibleIndex: Int,
    totalItemsCount: Int,
    lastVisibleOffset: Int = 0,
    lastVisibleSize: Int = 0,
    viewportEndOffset: Int = 0,
    thresholdPx: Int = 0,
): Boolean {
    if (totalItemsCount <= 0) return true
    if (lastVisibleIndex < totalItemsCount - 2) return false
    return isNearBottomByRemaining(
        remainingScrollDistance(lastVisibleOffset, lastVisibleSize, viewportEndOffset),
        thresholdPx,
    )
}

public fun firstVisibleMessageKey(visibleKeys: List<Any?>, messages: List<String>): String? {
    val messageIds = messages.toHashSet()
    return visibleKeys.filterIsInstance<String>().firstOrNull { it in messageIds }
}

public fun lazyIndexOfMessageKey(
    messages: List<String>,
    key: String?,
    headerCount: Int = 1,
): Int? {
    if (key == null) return null
    val messageIndex = messages.indexOf(key)
    if (messageIndex < 0) return null
    return chatMessageLazyIndex(messageIndex, headerCount)
}

internal sealed class ChatEndScrollAction {
    data class JumpTo(val index: Int) : ChatEndScrollAction()
    data class Adjust(val index: Int, val scrollOffset: Int) : ChatEndScrollAction()
}

/**
 * Computes the next scroll step to bring a Kuikly `LazyColumn` to its true bottom edge.
 * Kuikly's `scrollToItem(last)` pins the item's top, so when the tail item is already visible
 * but extends past [viewportEndOffset], we advance `firstVisibleItemScrollOffset` by the overflow.
 */
internal fun nextChatEndScroll(
    totalItemsCount: Int,
    firstVisibleIndex: Int,
    firstVisibleScrollOffset: Int,
    lastVisibleIndex: Int,
    lastVisibleOffset: Int,
    lastVisibleSize: Int,
    viewportEndOffset: Int,
    thresholdPx: Int = 4,
): ChatEndScrollAction? {
    if (totalItemsCount <= 0) return null
    val lastIndex = totalItemsCount - 1
    if (lastVisibleIndex < 0) return ChatEndScrollAction.JumpTo(lastIndex)
    val remaining = lastVisibleOffset + lastVisibleSize - viewportEndOffset
    if (lastVisibleIndex >= lastIndex - 1) {
        if (lastVisibleIndex == lastIndex && remaining <= thresholdPx) return null
        val delta = if (remaining > thresholdPx) remaining else viewportEndOffset.coerceAtLeast(1) / 3
        return ChatEndScrollAction.Adjust(
            index = firstVisibleIndex.coerceIn(0, lastIndex),
            scrollOffset = firstVisibleScrollOffset + delta.coerceAtLeast(1),
        )
    }
    return ChatEndScrollAction.JumpTo(lastIndex)
}

internal suspend fun scrollLazyListToTrueBottom(
    listState: LazyListState,
    thresholdPx: Int = 4,
    cancelInertia: Boolean = false,
) {
    if (cancelInertia) {
        // Abort any native UIScrollView / RecyclerView fling deceleration before snapping to bottom.
        listState.stopScroll(MutatePriority.PreventUserInput)
        withFrameNanos { }
    }
    repeat(8) {
        val info = listState.layoutInfo
        val total = info.totalItemsCount
        if (total <= 0) return
        val last = info.visibleItemsInfo.lastOrNull()
        val action = nextChatEndScroll(
            totalItemsCount = total,
            firstVisibleIndex = listState.firstVisibleItemIndex,
            firstVisibleScrollOffset = listState.firstVisibleItemScrollOffset,
            lastVisibleIndex = last?.index ?: -1,
            lastVisibleOffset = last?.offset ?: 0,
            lastVisibleSize = last?.size ?: 0,
            viewportEndOffset = info.viewportEndOffset,
            thresholdPx = thresholdPx,
        )
        when (action) {
            null -> {
                if (cancelInertia) {
                    listState.stopScroll(MutatePriority.PreventUserInput)
                }
                return
            }
            is ChatEndScrollAction.JumpTo -> listState.scrollToItem(action.index)
            is ChatEndScrollAction.Adjust -> listState.scrollToItem(action.index, action.scrollOffset)
        }
        withFrameNanos { }
    }
    if (cancelInertia) {
        listState.stopScroll(MutatePriority.PreventUserInput)
    }
}

/** Wraps [LazyListState] with chat-specific scroll behavior. */
public class ChatListScrollState(
    public val listState: LazyListState,
    private val scope: CoroutineScope,
) {
    private var activeScrollJob: Job? = null
    private var throttledScrollJob: Job? = null
    private var programmaticScrollDepth by mutableIntStateOf(0)

    /** True while a library-initiated scroll is in flight so user-scroll observers ignore it. */
    internal val isProgrammaticScrolling: Boolean
        get() = programmaticScrollDepth > 0

    internal suspend inline fun <T> runProgrammaticScroll(block: () -> T): T {
        programmaticScrollDepth += 1
        return try {
            block()
        } finally {
            programmaticScrollDepth = (programmaticScrollDepth - 1).coerceAtLeast(0)
        }
    }

    public fun isNearBottom(thresholdPx: Int = 0): Boolean {
        val info = listState.layoutInfo
        val lastVisible = info.visibleItemsInfo.lastOrNull() ?: return info.totalItemsCount <= 0
        return isNearBottomOfLazyItems(
            lastVisibleIndex = lastVisible.index,
            totalItemsCount = info.totalItemsCount,
            lastVisibleOffset = lastVisible.offset,
            lastVisibleSize = lastVisible.size,
            viewportEndOffset = info.viewportEndOffset,
            thresholdPx = thresholdPx,
        )
    }

    public fun scrollToBottom(force: Boolean = false) {
        if (!force && !isNearBottom(thresholdPx = 48)) return
        throttledScrollJob?.cancel()
        throttledScrollJob = null
        activeScrollJob?.cancel()
        activeScrollJob = scope.launch {
            runProgrammaticScroll { scrollLazyListToTrueBottom(listState, cancelInertia = true) }
        }
    }

    /** Coalesces rapid streaming tail updates to avoid cancelling/restarting scroll loops on every token. */
    internal fun scrollToBottomThrottled(force: Boolean = false, minIntervalMs: Long = 64L) {
        if (!force && !isNearBottom(thresholdPx = 48)) return
        if (isNearBottom(thresholdPx = 4)) return
        if (throttledScrollJob?.isActive == true) return
        throttledScrollJob = scope.launch {
            if (minIntervalMs > 0L) kotlinx.coroutines.delay(minIntervalMs)
            runProgrammaticScroll { scrollLazyListToTrueBottom(listState) }
        }
    }
}
