package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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

internal enum class ChatBottomFollowEvent {
    USER_DRAG_AWAY_FROM_BOTTOM,
    USER_SCROLL_SETTLED_AT_BOTTOM,
    USER_SCROLLED_AWAY_FROM_BOTTOM,
    USER_TAP_SCROLL_TO_BOTTOM,
    USER_TRIGGER_LOAD_EARLIER,
    OUTGOING_MESSAGE_SENT,
    CONVERSATION_RESET_BOTTOM,
    CONVERSATION_RESET_TOP,
}

internal fun reduceChatBottomFollow(
    currentlyFollowing: Boolean,
    event: ChatBottomFollowEvent,
): Boolean = when (event) {
    ChatBottomFollowEvent.USER_DRAG_AWAY_FROM_BOTTOM,
    ChatBottomFollowEvent.USER_SCROLLED_AWAY_FROM_BOTTOM,
    ChatBottomFollowEvent.USER_TRIGGER_LOAD_EARLIER,
    ChatBottomFollowEvent.CONVERSATION_RESET_TOP -> false
    ChatBottomFollowEvent.USER_SCROLL_SETTLED_AT_BOTTOM,
    ChatBottomFollowEvent.USER_TAP_SCROLL_TO_BOTTOM,
    ChatBottomFollowEvent.OUTGOING_MESSAGE_SENT,
    ChatBottomFollowEvent.CONVERSATION_RESET_BOTTOM -> true
}

internal data class ChatTailLayoutExtent(
    val totalItemsCount: Int,
    val lastVisibleIndex: Int,
    val lastVisibleBottomPx: Int,
    val viewportEndOffset: Int,
)

internal fun captureChatTailLayoutExtent(listState: LazyListState): ChatTailLayoutExtent? {
    val info = listState.layoutInfo
    val total = info.totalItemsCount
    if (total <= 0 || info.viewportEndOffset <= 0) return null
    val last = info.visibleItemsInfo.lastOrNull() ?: return null
    return ChatTailLayoutExtent(
        totalItemsCount = total,
        lastVisibleIndex = last.index,
        lastVisibleBottomPx = last.offset + last.size,
        viewportEndOffset = info.viewportEndOffset,
    )
}

internal fun needsBottomFollowScroll(
    extent: ChatTailLayoutExtent?,
    thresholdPx: Int = 4,
): Boolean {
    if (extent == null || extent.totalItemsCount <= 0 || extent.viewportEndOffset <= 0) return false
    if (extent.lastVisibleIndex < extent.totalItemsCount - 1) return true
    return remainingScrollDistance(extent.lastVisibleBottomPx, 0, extent.viewportEndOffset) > thresholdPx.coerceAtLeast(0)
}

internal suspend fun scrollLazyListToTrueBottom(
    listState: LazyListState,
    thresholdPx: Int = 4,
    cancelInertia: Boolean = false,
    shouldContinue: () -> Boolean = { true },
) {
    if (!shouldContinue()) return
    if (cancelInertia) {
        // Abort any native UIScrollView / RecyclerView fling deceleration before snapping to bottom.
        listState.stopScroll(MutatePriority.PreventUserInput)
        withFrameNanos { }
    }
    repeat(8) {
        if (!shouldContinue()) return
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
    private var pendingFollow: Boolean = false
    private var programmaticScrollDepth by mutableIntStateOf(0)

    /** Sticky bottom-follow flag: stays true during streaming growth until the user scrolls away. */
    public var isFollowingBottom: Boolean by mutableStateOf(true)
        internal set

    /** True while a library-initiated scroll is in flight so user-scroll observers ignore it. */
    internal val isProgrammaticScrolling: Boolean
        get() = programmaticScrollDepth > 0

    internal fun onBottomFollowEvent(event: ChatBottomFollowEvent) {
        val next = reduceChatBottomFollow(isFollowingBottom, event)
        if (isFollowingBottom != next) {
            isFollowingBottom = next
        }
        if (!next) {
            cancelAutoFollow()
        }
    }

    internal fun cancelAutoFollow() {
        pendingFollow = false
        throttledScrollJob?.cancel()
        throttledScrollJob = null
    }

    internal fun enableFollowAndScrollToBottom() {
        isFollowingBottom = true
        scrollToBottom(force = true)
    }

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
        if (!force && !isFollowingBottom && !isNearBottom(thresholdPx = 48)) return
        if (force) {
            isFollowingBottom = true
        }
        cancelAutoFollow()
        activeScrollJob?.cancel()
        activeScrollJob = scope.launch {
            runProgrammaticScroll { scrollLazyListToTrueBottom(listState, cancelInertia = true) }
        }
    }

    /**
     * Smoothly follows rapid streaming tail growth without dropping frames to stale pre-layout
     * measurements or fighting user touch/scroll gestures.
     */
    internal fun followToBottom(
        minIntervalMs: Long = 32L,
        shouldContinue: () -> Boolean = { isFollowingBottom },
    ) {
        if (!shouldContinue()) return
        pendingFollow = true
        if (throttledScrollJob?.isActive == true) return
        throttledScrollJob = scope.launch {
            while (pendingFollow && shouldContinue()) {
                pendingFollow = false
                withFrameNanos { }
                if (!shouldContinue()) break
                runProgrammaticScroll {
                    scrollLazyListToTrueBottom(
                        listState = listState,
                        thresholdPx = 4,
                        cancelInertia = false,
                        shouldContinue = shouldContinue,
                    )
                }
                if (pendingFollow && minIntervalMs > 0L) {
                    kotlinx.coroutines.delay(minIntervalMs)
                }
            }
        }
    }

    /** Coalesces rapid streaming tail updates to avoid cancelling/restarting scroll loops on every token. */
    internal fun scrollToBottomThrottled(force: Boolean = false, minIntervalMs: Long = 32L) {
        if (!force && !isFollowingBottom && !isNearBottom(thresholdPx = 48)) return
        followToBottom(minIntervalMs = minIntervalMs, shouldContinue = { force || isFollowingBottom })
    }
}
