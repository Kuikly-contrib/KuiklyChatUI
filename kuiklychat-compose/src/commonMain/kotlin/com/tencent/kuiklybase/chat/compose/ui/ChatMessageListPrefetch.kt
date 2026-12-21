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
import com.tencent.kuikly.compose.extension.contentOffset
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.input.pointer.PointerEventPass
import com.tencent.kuikly.compose.ui.input.pointer.PointerId
import com.tencent.kuikly.compose.ui.input.pointer.changedToUpIgnoreConsumed
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuiklybase.chat.compose.core.ChatClock
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

private const val OFFSCREEN_PREFETCH_WARMUP_DELAY_MS = 350L
private const val DISPLAY_CLOCK_TICK_MS = 60_000L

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
    tracker: ChatEarlierPrefetchTracker,
    initialRevealReady: Boolean,
    hasMoreEarlier: Boolean,
    messageCount: Int,
    effectiveLoadingEarlier: Boolean,
    effectiveLoadingInitial: Boolean,
    isRestoringPrependAnchor: Boolean,
    pullToRefreshActive: Boolean,
    userScrolledSinceOpen: Boolean,
    topOffsetThresholdPx: Int,
    config: ChatScreenConfig,
    onPrefetchEarlier: () -> Unit,
    onLoadEarlier: () -> Unit,
) {
    val latestPrefetch by rememberUpdatedState(onPrefetchEarlier)
    val latestLoad by rememberUpdatedState(onLoadEarlier)
    val latestInitialRevealReady by rememberUpdatedState(initialRevealReady)
    val latestHasMore by rememberUpdatedState(hasMoreEarlier)
    val latestLoadingEarlier by rememberUpdatedState(effectiveLoadingEarlier)
    val latestLoadingInitial by rememberUpdatedState(effectiveLoadingInitial)
    val latestRestoringAnchor by rememberUpdatedState(isRestoringPrependAnchor)
    val latestPullToRefresh by rememberUpdatedState(pullToRefreshActive)
    val latestUserScrolled by rememberUpdatedState(userScrolledSinceOpen)
    val latestMessageCount by rememberUpdatedState(messageCount)
    val latestTopThresholdPx by rememberUpdatedState(topOffsetThresholdPx.coerceAtLeast(0))
    val latestConfig by rememberUpdatedState(config)

    // Warm up one off-screen history page shortly after the initial viewport settles.
    LaunchedEffect(conversationKey, initialRevealReady, hasMoreEarlier, effectiveLoadingInitial, messageCount > 0) {
        if (!initialRevealReady || !hasMoreEarlier || effectiveLoadingInitial || messageCount <= 0) {
            return@LaunchedEffect
        }
        delay(OFFSCREEN_PREFETCH_WARMUP_DELAY_MS)
        latestPrefetch()
    }

    LaunchedEffect(listState, controller, conversationKey) {
        snapshotFlow {
            ChatEarlierScrollSnapshot(
                firstVisibleIndex = listState.firstVisibleItemIndex,
                firstVisibleScrollOffset = listState.firstVisibleItemScrollOffset,
                nativeContentOffsetDp = listState.contentOffset,
                isScrollInProgress = listState.isScrollInProgress,
                userScrolledSinceOpen = latestUserScrolled,
                initialRevealReady = latestInitialRevealReady,
                hasMoreEarlier = latestHasMore,
                loadingEarlier = latestLoadingEarlier,
                loadingInitial = latestLoadingInitial,
                restoringAnchor = latestRestoringAnchor,
                pullToRefreshActive = latestPullToRefresh,
                messageCount = latestMessageCount,
            )
        }.distinctUntilChanged().collect { snap ->
            val cfg = latestConfig
            when (
                tracker.onSnapshot(
                    snapshot = snap,
                    prefetchThreshold = cfg.prefetchEarlierIndexThreshold,
                    immediateThreshold = cfg.immediateMountIndexThreshold,
                    loadEarlierThresholdPx = latestTopThresholdPx,
                    deferDuringScroll = cfg.deferPrependDuringScroll,
                )
            ) {
                ChatEarlierPrefetchAction.PREFETCH_ONLY -> latestPrefetch()
                ChatEarlierPrefetchAction.LOAD_EARLIER -> latestLoad()
                ChatEarlierPrefetchAction.NONE -> Unit
            }
        }
    }
}

/**
 * Non-consuming pointer observer for [ChatMessageList]:
 * - Dismisses the keyboard on short taps without consuming child click gestures.
 * - Detects deliberate downward pull gestures when the list is already at the top edge,
 *   guaranteeing earlier-history loading even when native scroll-view offset callbacks are
 *   suppressed or a native `touchDown` is skipped during bounce/deceleration on iOS.
 */
@Composable
internal fun Modifier.chatMessageListPointerObserver(
    listState: LazyListState,
    tracker: ChatEarlierPrefetchTracker,
    loadEarlierThresholdPx: Int,
    canLoadEarlier: Boolean,
    onDismissKeyboard: () -> Unit,
    onTopPullLoadEarlier: () -> Unit,
    onUserDrag: () -> Unit = {},
): Modifier {
    val latestTracker by rememberUpdatedState(tracker)
    val latestThresholdPx by rememberUpdatedState(loadEarlierThresholdPx.coerceAtLeast(0))
    val latestCanLoadEarlier by rememberUpdatedState(canLoadEarlier)
    val latestDismissKeyboard by rememberUpdatedState(onDismissKeyboard)
    val latestTopPullLoad by rememberUpdatedState(onTopPullLoadEarlier)
    val latestUserDrag by rememberUpdatedState(onUserDrag)
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val triggerDistancePx = CHAT_TOP_PULL_GESTURE_DP * density
    return pointerInput(listState, triggerDistancePx) {
        val gestureTracker = TopPullGestureTracker()
        awaitPointerEventScope {
            var activeId: PointerId? = null
            var downPos = Offset.Zero
            var sawRealDown = false
            var reportedDrag = false
            fun finishGesture() {
                if (activeId != null) {
                    activeId = null
                    sawRealDown = false
                    reportedDrag = false
                    gestureTracker.reset()
                    latestTracker.onTouchEnd()
                }
            }
            try {
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val tracked = activeId?.let { id -> event.changes.firstOrNull { it.id == id } }
                    val change = tracked ?: event.changes.firstOrNull { it.pressed } ?: event.changes.firstOrNull()
                    if (change == null) {
                        finishGesture()
                        continue
                    }
                    if (change.pressed) {
                        val atTop = listState.firstVisibleItemIndex == 0 &&
                            listState.firstVisibleItemScrollOffset <= latestThresholdPx
                        if (activeId != change.id) {
                            finishGesture()
                            activeId = change.id
                            downPos = change.position
                            sawRealDown = !change.previousPressed
                            reportedDrag = false
                            gestureTracker.reset()
                            latestTracker.onTouchDown()
                        } else if (!reportedDrag && kotlin.math.abs(change.position.y - downPos.y) > 24f) {
                            reportedDrag = true
                            latestUserDrag()
                        }
                        if (gestureTracker.onPointerSample(
                                x = change.position.x,
                                y = change.position.y,
                                atAbsoluteTop = atTop,
                                canLoadEarlier = latestCanLoadEarlier,
                                triggerDistancePx = triggerDistancePx,
                            ) && latestTracker.tryTriggerFromTopPullGesture()
                        ) {
                            latestTopPullLoad()
                        }
                    } else if (activeId == change.id) {
                        if (sawRealDown && change.changedToUpIgnoreConsumed() &&
                            (change.position - downPos).getDistance() < 24f
                        ) {
                            latestDismissKeyboard()
                        }
                        finishGesture()
                    }
                }
            } finally {
                finishGesture()
            }
        }
    }
}

internal fun isInitialRevealLayoutReady(
    totalItemsCount: Int,
    expectedTotalItems: Int,
    viewportEndOffset: Int,
    visibleItemsNotEmpty: Boolean,
): Boolean = totalItemsCount >= expectedTotalItems.coerceAtLeast(1) &&
    viewportEndOffset > 0 &&
    visibleItemsNotEmpty

internal data class ChatInitialRevealState(
    val initialRevealReady: Boolean,
    val hasScrolledInitialBottom: Boolean,
    val userScrolledSinceOpen: Boolean,
    val markUserScrolled: () -> Unit = {},
)

/**
 * Single authoritative initial scroll & reveal controller for [ChatMessageList].
 * Waits until all expected lazy items are measured (avoiding stale footer-only layouts),
 * isolates programmatic scrolls from user-scroll detection, and cancels auto-scrolling
 * immediately once the user drags or scrolls the revealed list.
 */
@Composable
internal fun rememberChatInitialRevealState(
    controller: ChatController,
    conversationKey: String,
    listState: LazyListState,
    scrollState: ChatListScrollState,
    messages: List<ChatMessage>,
    expectedTotalItems: Int,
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
    val latestMessageCount by rememberUpdatedState(messages.size)
    val latestInitialRevealReady by rememberUpdatedState(initialRevealReady)

    LaunchedEffect(listState, controller, conversationKey) {
        snapshotFlow {
            !scrollState.isProgrammaticScrolling &&
                (listState.isScrollInProgress || listState.contentOffset < 0)
        }.distinctUntilChanged().collect { userScrolling ->
            if (userScrolling && latestInitialRevealReady) {
                userScrolledSinceOpen = true
            }
        }
    }

    LaunchedEffect(effectiveLoadingInitial) {
        if (effectiveLoadingInitial && !stayAtTop) {
            initialRevealReady = false
            hasScrolledInitialBottom = false
            userScrolledSinceOpen = false
        }
    }

    val lastMessageId = messages.lastOrNull()?.id
    LaunchedEffect(
        listState, controller, conversationKey, effectiveLoadingInitial,
        messages.size, lastMessageId, expectedTotalItems, stayAtTop,
    ) {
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
        var layoutReady = false
        while (readyAttempts < 24) {
            val info = listState.layoutInfo
            layoutReady = isInitialRevealLayoutReady(
                totalItemsCount = info.totalItemsCount,
                expectedTotalItems = expectedTotalItems,
                viewportEndOffset = info.viewportEndOffset,
                visibleItemsNotEmpty = info.visibleItemsInfo.isNotEmpty(),
            )
            if (layoutReady) break
            readyAttempts++
            withFrameNanos { }
        }
        if (!layoutReady) return@LaunchedEffect
        if (userScrolledSinceOpen) {
            initialRevealReady = true
            return@LaunchedEffect
        }
        scrollState.runProgrammaticScroll {
            scrollLazyListToTrueBottom(listState, thresholdPx = 16)
            withFrameNanos { }
            if (!userScrolledSinceOpen && !effectiveLoadingInitial && !scrollState.isNearBottom(thresholdPx = 16)) {
                scrollLazyListToTrueBottom(listState, thresholdPx = 16)
            }
            if (!userScrolledSinceOpen && !effectiveLoadingInitial && !scrollState.isNearBottom(thresholdPx = 16)) {
                delay(48)
                if (!userScrolledSinceOpen && !effectiveLoadingInitial) {
                    scrollLazyListToTrueBottom(listState, thresholdPx = 16)
                }
            }
        }
        if (!effectiveLoadingInitial && listState.layoutInfo.totalItemsCount >= expectedTotalItems) {
            hasScrolledInitialBottom = true
            initialRevealReady = true
        }
    }

    LaunchedEffect(listState, controller, conversationKey, effectiveLoadingInitial, stayAtTop) {
        if (stayAtTop || initialRevealReady || effectiveLoadingInitial) return@LaunchedEffect
        delay(1200)
        if (!initialRevealReady && !effectiveLoadingInitial) {
            if (latestMessageCount > 0 && !userScrolledSinceOpen) {
                scrollState.runProgrammaticScroll {
                    scrollLazyListToTrueBottom(listState, thresholdPx = 16)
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
        markUserScrolled = { if (latestInitialRevealReady) userScrolledSinceOpen = true },
    )
}
