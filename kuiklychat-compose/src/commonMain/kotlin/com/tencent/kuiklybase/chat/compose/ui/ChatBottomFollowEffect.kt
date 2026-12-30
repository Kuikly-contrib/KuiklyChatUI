package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

internal class ChatBottomFollowBridge(
    val onTouchActiveChanged: (Boolean) -> Unit,
    val onUserDragDirection: (awayFromBottom: Boolean) -> Unit,
    val onTriggerLoadEarlier: () -> Unit,
)

/**
 * Coordinates sticky-bottom streaming auto-follow for [ChatMessageList]:
 * - Keeps following layout growth (streaming Markdown lines, expanding process cards above
 *   trailing spinners, or composer/queue tray height changes) while sticky-bottom is active.
 * - Immediately pauses on user touch and detaches when the user drags/scrolls away from bottom,
 *   never fighting upward reads during high-frequency streaming.
 * - Cleanly re-attaches when the user scrolls back to bottom, sends a new message, or taps
 *   the jump-to-bottom button.
 */
@Composable
internal fun rememberChatBottomFollowBridge(
    controller: ChatController,
    conversationKey: String,
    listState: LazyListState,
    scrollState: ChatListScrollState,
    messages: List<ChatMessage>,
    tailSignature: Any?,
    initialRevealReady: Boolean,
    effectiveLoadingInitial: Boolean,
    initialScrollPosition: ChatInitialScrollPosition,
    safeTopInsetDp: Float,
    loadEarlierBandDp: Float,
): ChatBottomFollowBridge {
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val detachFollowThresholdPx = (56f * density).roundToInt()
    val reattachFollowThresholdPx = (36f * density).roundToInt()
    var userTouching by remember(controller, conversationKey) { mutableStateOf(false) }
    var draggedAwayInTouch by remember(controller, conversationKey) { mutableStateOf(false) }
    var lastRevealedTailSignature by remember(controller, conversationKey) { mutableStateOf<Any?>(null) }
    var observedInitialReveal by remember(controller, conversationKey) { mutableStateOf(false) }
    val latestInitialRevealReady by rememberUpdatedState(initialRevealReady)
    val latestMessageCount by rememberUpdatedState(messages.size)
    val canContinueAutoFollow: () -> Boolean = {
        latestInitialRevealReady &&
            scrollState.isFollowingBottom &&
            !userTouching &&
            (!listState.isScrollInProgress || scrollState.isProgrammaticScrolling)
    }

    LaunchedEffect(controller, conversationKey, initialScrollPosition) {
        scrollState.onBottomFollowEvent(
            if (initialScrollPosition == ChatInitialScrollPosition.TOP) {
                ChatBottomFollowEvent.CONVERSATION_RESET_TOP
            } else {
                ChatBottomFollowEvent.CONVERSATION_RESET_BOTTOM
            },
        )
    }

    LaunchedEffect(effectiveLoadingInitial, initialScrollPosition) {
        if (effectiveLoadingInitial && initialScrollPosition != ChatInitialScrollPosition.TOP) {
            scrollState.onBottomFollowEvent(ChatBottomFollowEvent.CONVERSATION_RESET_BOTTOM)
        }
    }

    LaunchedEffect(tailSignature, initialRevealReady) {
        if (!initialRevealReady) {
            observedInitialReveal = false
            return@LaunchedEffect
        }
        if (!observedInitialReveal) {
            observedInitialReveal = true
            lastRevealedTailSignature = tailSignature
            return@LaunchedEffect
        }
        if (tailSignature == lastRevealedTailSignature) return@LaunchedEffect
        lastRevealedTailSignature = tailSignature
        val lastMessage = messages.lastOrNull()
        if (messages.isNotEmpty()) {
            val isOutgoingTail = lastMessage != null &&
                (lastMessage.outgoing || lastMessage.author.id == controller.currentUser.id)
            if (isOutgoingTail) {
                draggedAwayInTouch = false
                withFrameNanos { }
                scrollState.enableFollowAndScrollToBottom()
            } else if (scrollState.isFollowingBottom && !userTouching) {
                scrollState.followToBottom(shouldContinue = canContinueAutoFollow)
            }
        }
    }

    LaunchedEffect(safeTopInsetDp, loadEarlierBandDp) {
        if (initialRevealReady && scrollState.isFollowingBottom && !userTouching && messages.isNotEmpty()) {
            withFrameNanos { }
            scrollState.followToBottom(shouldContinue = canContinueAutoFollow)
        }
    }

    LaunchedEffect(listState, controller, conversationKey, detachFollowThresholdPx, reattachFollowThresholdPx) {
        var wasUserScrolling = false
        snapshotFlow {
            Triple(
                listState.isScrollInProgress,
                scrollState.isProgrammaticScrolling,
                scrollState.isNearBottom(thresholdPx = reattachFollowThresholdPx),
            )
        }.distinctUntilChanged().collect { (scrolling, programmatic, nearForReattach) ->
            if (!latestInitialRevealReady) return@collect
            if (scrolling && !programmatic) {
                wasUserScrolling = true
                if (!scrollState.isNearBottom(thresholdPx = detachFollowThresholdPx)) {
                    scrollState.onBottomFollowEvent(ChatBottomFollowEvent.USER_SCROLLED_AWAY_FROM_BOTTOM)
                }
            } else if (!scrolling && wasUserScrolling) {
                wasUserScrolling = false
                if (nearForReattach && !draggedAwayInTouch) {
                    scrollState.onBottomFollowEvent(ChatBottomFollowEvent.USER_SCROLL_SETTLED_AT_BOTTOM)
                } else if (!scrollState.isNearBottom(thresholdPx = detachFollowThresholdPx)) {
                    scrollState.onBottomFollowEvent(ChatBottomFollowEvent.USER_SCROLLED_AWAY_FROM_BOTTOM)
                }
            }
        }
    }

    LaunchedEffect(listState, controller, conversationKey) {
        snapshotFlow {
            if (!latestInitialRevealReady ||
                !scrollState.isFollowingBottom ||
                userTouching ||
                scrollState.isProgrammaticScrolling ||
                listState.isScrollInProgress ||
                latestMessageCount <= 0
            ) {
                null
            } else {
                captureChatTailLayoutExtent(listState)
            }
        }.distinctUntilChanged().collect { extent ->
            if (extent != null && needsBottomFollowScroll(extent, thresholdPx = 4)) {
                scrollState.followToBottom(shouldContinue = canContinueAutoFollow)
            }
        }
    }

    return ChatBottomFollowBridge(
        onTouchActiveChanged = { active ->
            userTouching = active
            if (active) {
                draggedAwayInTouch = false
                scrollState.cancelAutoFollow()
            } else if (
                latestInitialRevealReady &&
                !listState.isScrollInProgress &&
                !draggedAwayInTouch &&
                scrollState.isNearBottom(thresholdPx = reattachFollowThresholdPx)
            ) {
                scrollState.onBottomFollowEvent(ChatBottomFollowEvent.USER_SCROLL_SETTLED_AT_BOTTOM)
            }
        },
        onUserDragDirection = { awayFromBottom ->
            draggedAwayInTouch = awayFromBottom
            if (awayFromBottom && latestInitialRevealReady) {
                scrollState.onBottomFollowEvent(ChatBottomFollowEvent.USER_DRAG_AWAY_FROM_BOTTOM)
            }
        },
        onTriggerLoadEarlier = {
            scrollState.onBottomFollowEvent(ChatBottomFollowEvent.USER_TRIGGER_LOAD_EARLIER)
        },
    )
}
