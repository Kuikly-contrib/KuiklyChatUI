package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuiklybase.chat.compose.core.ChatClock
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

private const val OFFSCREEN_PREFETCH_WARMUP_DELAY_MS = 350L
private const val DISPLAY_CLOCK_TICK_MS = 60_000L

/**
 * Pure decision helper for forward-layout LazyColumn earlier-history mounting.
 *
 * - Strictly requires active upward movement (or a prior upward entry into the prefetch zone)
 *   so restarting the effect after a prepend or pausing at index 0 never cascades across all pages.
 * - Blocks all triggers while [isRestoringAnchor] is true so the viewport settles back on the
 *   pre-prepend message before another page can be requested.
 * - When [deferDuringScroll] is true and the list is scrolling, mounting waits until scroll
 *   settles unless the viewport is within [immediateThreshold] of the top edge or at absolute top.
 */
internal fun shouldTriggerEarlierMount(
    firstVisibleItemIndex: Int,
    previousFirstVisibleItemIndex: Int,
    firstVisibleScrollOffset: Int = 0,
    previousFirstVisibleScrollOffset: Int = firstVisibleScrollOffset,
    loadEarlierThresholdPx: Int = 120,
    userScrolledSinceOpen: Boolean,
    hasMoreEarlier: Boolean,
    loadingEarlier: Boolean,
    isLoadingInitial: Boolean,
    isRestoringAnchor: Boolean = false,
    messageCount: Int,
    prefetchThreshold: Int,
    immediateThreshold: Int,
    isScrollInProgress: Boolean,
    scrolledUpNearTop: Boolean,
    deferDuringScroll: Boolean,
): Boolean {
    if (!userScrolledSinceOpen || !hasMoreEarlier || loadingEarlier || isLoadingInitial ||
        isRestoringAnchor || messageCount <= 0
    ) {
        return false
    }
    val movedUp = firstVisibleItemIndex < previousFirstVisibleItemIndex ||
        (firstVisibleItemIndex == previousFirstVisibleItemIndex &&
            firstVisibleScrollOffset < previousFirstVisibleScrollOffset)
    val atAbsoluteTop = firstVisibleItemIndex == 0 &&
        firstVisibleScrollOffset <= loadEarlierThresholdPx.coerceAtLeast(0)
    if (atAbsoluteTop && (movedUp || scrolledUpNearTop)) {
        return true
    }
    if (firstVisibleItemIndex > prefetchThreshold.coerceAtLeast(0)) return false
    if (!deferDuringScroll) {
        return movedUp
    }
    return if (isScrollInProgress) {
        firstVisibleItemIndex <= immediateThreshold.coerceAtLeast(0) && movedUp
    } else {
        scrolledUpNearTop && firstVisibleItemIndex <= previousFirstVisibleItemIndex
    }
}

/**
 * Minute-granularity clock state decoupled from [messages.size] so appending or prepending messages
 * does not invalidate every visible message row.
 */
@Composable
internal fun rememberChatDisplayClockMillis(
    clock: ChatClock,
    enabled: Boolean,
): State<Long> {
    val state = remember(clock) { mutableLongStateOf(clock.nowMillis()) }
    LaunchedEffect(clock, enabled) {
        if (!enabled) return@LaunchedEffect
        state.longValue = clock.nowMillis()
        while (true) {
            delay(DISPLAY_CLOCK_TICK_MS)
            state.longValue = clock.nowMillis()
        }
    }
    return state
}

@Composable
internal fun ChatEarlierPrefetchEffect(
    listState: LazyListState,
    controller: ChatController,
    conversationKey: String,
    initialRevealReady: Boolean,
    hasMoreEarlier: Boolean,
    messageCount: Int,
    oldestMessageId: String?,
    effectiveLoadingEarlier: Boolean,
    effectiveLoadingInitial: Boolean,
    isRestoringPrependAnchor: Boolean,
    pullToRefreshActive: Boolean,
    userScrolledSinceOpen: Boolean,
    config: ChatScreenConfig,
    onPrefetchEarlier: () -> Unit,
    onLoadEarlier: () -> Unit,
) {
    val latestPrefetch by rememberUpdatedState(onPrefetchEarlier)
    val latestLoad by rememberUpdatedState(onLoadEarlier)
    var lastTriggeredOldestId by remember(controller, conversationKey) { mutableStateOf<String?>(null) }

    // Warm up one off-screen history page shortly after the initial viewport settles.
    LaunchedEffect(conversationKey, initialRevealReady, hasMoreEarlier, effectiveLoadingInitial, messageCount > 0) {
        if (!initialRevealReady || !hasMoreEarlier || effectiveLoadingInitial || messageCount <= 0) {
            return@LaunchedEffect
        }
        delay(OFFSCREEN_PREFETCH_WARMUP_DELAY_MS)
        latestPrefetch()
    }

    LaunchedEffect(
        listState,
        controller,
        conversationKey,
        initialRevealReady,
        hasMoreEarlier,
        messageCount,
        oldestMessageId,
        effectiveLoadingEarlier,
        effectiveLoadingInitial,
        isRestoringPrependAnchor,
        pullToRefreshActive,
        userScrolledSinceOpen,
        config.prefetchEarlierIndexThreshold,
        config.immediateMountIndexThreshold,
        config.deferPrependDuringScroll,
        config.loadEarlierThresholdPx,
    ) {
        if (pullToRefreshActive || !initialRevealReady || !hasMoreEarlier ||
            effectiveLoadingEarlier || effectiveLoadingInitial || isRestoringPrependAnchor || messageCount <= 0
        ) {
            return@LaunchedEffect
        }
        var previousFirstVisible = listState.firstVisibleItemIndex
        var previousScrollOffset = listState.firstVisibleItemScrollOffset
        var scrolledUpNearTop = false
        var observedInitialPosition = false
        val threshold = config.prefetchEarlierIndexThreshold.coerceAtLeast(0)
        snapshotFlow {
            Triple(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                listState.isScrollInProgress,
            )
        }.distinctUntilChanged().collect { (firstVisible, scrollOffset, inProgress) ->
            if (!observedInitialPosition) {
                observedInitialPosition = true
                previousFirstVisible = firstVisible
                previousScrollOffset = scrollOffset
                if (firstVisible > threshold) {
                    lastTriggeredOldestId = null
                }
                return@collect
            }
            val movedUp = firstVisible < previousFirstVisible ||
                (firstVisible == previousFirstVisible && scrollOffset < previousScrollOffset)
            if (movedUp && firstVisible <= threshold) {
                scrolledUpNearTop = true
                latestPrefetch()
            } else if (firstVisible > threshold) {
                scrolledUpNearTop = false
                lastTriggeredOldestId = null
            }
            val alreadyTriggeredThisFrontier = oldestMessageId != null && oldestMessageId == lastTriggeredOldestId
            val shouldMount = !alreadyTriggeredThisFrontier && shouldTriggerEarlierMount(
                firstVisibleItemIndex = firstVisible,
                previousFirstVisibleItemIndex = previousFirstVisible,
                firstVisibleScrollOffset = scrollOffset,
                previousFirstVisibleScrollOffset = previousScrollOffset,
                loadEarlierThresholdPx = config.loadEarlierThresholdPx,
                userScrolledSinceOpen = userScrolledSinceOpen,
                hasMoreEarlier = hasMoreEarlier,
                loadingEarlier = effectiveLoadingEarlier,
                isLoadingInitial = effectiveLoadingInitial,
                isRestoringAnchor = isRestoringPrependAnchor,
                messageCount = messageCount,
                prefetchThreshold = threshold,
                immediateThreshold = config.immediateMountIndexThreshold,
                isScrollInProgress = inProgress,
                scrolledUpNearTop = scrolledUpNearTop,
                deferDuringScroll = config.deferPrependDuringScroll,
            )
            previousFirstVisible = firstVisible
            previousScrollOffset = scrollOffset
            if (shouldMount) {
                scrolledUpNearTop = false
                lastTriggeredOldestId = oldestMessageId
                latestLoad()
            }
        }
    }
}

internal data class ChatInitialRevealState(
    val initialRevealReady: Boolean,
    val hasScrolledInitialBottom: Boolean,
    val userScrolledSinceOpen: Boolean,
)

/**
 * Single authoritative initial scroll & reveal controller for [ChatMessageList].
 * Cancels programmatic bottom-scrolling immediately once the user touches or scrolls the list.
 */
@Composable
internal fun rememberChatInitialRevealState(
    controller: ChatController,
    conversationKey: String,
    listState: LazyListState,
    scrollState: ChatListScrollState,
    messages: List<ChatMessage>,
    effectiveLoadingInitial: Boolean,
    initialScrollPosition: ChatInitialScrollPosition,
): ChatInitialRevealState {
    val hasInitialContent = messages.isNotEmpty()
    val stayAtTop = initialScrollPosition == ChatInitialScrollPosition.TOP
    var initialRevealReady by remember(controller, conversationKey) {
        mutableStateOf(stayAtTop || (!effectiveLoadingInitial && !hasInitialContent && conversationKey.isBlank()))
    }
    var hasScrolledInitialBottom by remember(controller, conversationKey) { mutableStateOf(stayAtTop) }
    var userScrolledSinceOpen by remember(controller, conversationKey) { mutableStateOf(false) }
    var programmaticScrolling by remember(controller, conversationKey) { mutableStateOf(false) }
    val latestMessageCount by rememberUpdatedState(messages.size)

    LaunchedEffect(listState, controller, conversationKey) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling && !programmaticScrolling) {
                    userScrolledSinceOpen = true
                }
            }
    }

    LaunchedEffect(effectiveLoadingInitial) {
        if (effectiveLoadingInitial && !stayAtTop) {
            initialRevealReady = false
            hasScrolledInitialBottom = false
        }
    }

    val lastMessageId = messages.lastOrNull()?.id
    LaunchedEffect(controller, conversationKey, effectiveLoadingInitial, messages.size, lastMessageId, stayAtTop) {
        if (stayAtTop || effectiveLoadingInitial) return@LaunchedEffect
        if (messages.isEmpty()) {
            if (!initialRevealReady) {
                if (conversationKey.isNotBlank()) delay(140)
                withFrameNanos { }
                if (!effectiveLoadingInitial && latestMessageCount == 0) initialRevealReady = true
            }
            return@LaunchedEffect
        }
        if ((initialRevealReady && hasScrolledInitialBottom) || userScrolledSinceOpen) {
            initialRevealReady = true
            return@LaunchedEffect
        }
        var readyAttempts = 0
        while (readyAttempts < 16) {
            val info = listState.layoutInfo
            if (info.totalItemsCount > 0 && info.viewportEndOffset > 0 && info.visibleItemsInfo.isNotEmpty()) break
            readyAttempts++
            withFrameNanos { }
        }
        if (userScrolledSinceOpen) {
            initialRevealReady = true
            return@LaunchedEffect
        }
        programmaticScrolling = true
        try {
            scrollLazyListToTrueBottom(listState, thresholdPx = 16)
            if (!userScrolledSinceOpen && !scrollState.isNearBottom(thresholdPx = 16)) {
                delay(48)
                if (!userScrolledSinceOpen && !effectiveLoadingInitial) {
                    scrollLazyListToTrueBottom(listState, thresholdPx = 16)
                }
            }
        } finally {
            programmaticScrolling = false
        }
        if (!effectiveLoadingInitial) {
            hasScrolledInitialBottom = true
            initialRevealReady = true
        }
    }

    LaunchedEffect(controller, conversationKey, effectiveLoadingInitial, stayAtTop) {
        if (stayAtTop || initialRevealReady || effectiveLoadingInitial) return@LaunchedEffect
        delay(1200)
        if (!initialRevealReady && !effectiveLoadingInitial) {
            if (latestMessageCount > 0 && !userScrolledSinceOpen) {
                programmaticScrolling = true
                try {
                    scrollLazyListToTrueBottom(listState, thresholdPx = 16)
                } finally {
                    programmaticScrolling = false
                }
                hasScrolledInitialBottom = true
            }
            initialRevealReady = true
        }
    }

    return ChatInitialRevealState(
        initialRevealReady = initialRevealReady,
        hasScrolledInitialBottom = hasScrolledInitialBottom,
        userScrolledSinceOpen = userScrolledSinceOpen,
    )
}
