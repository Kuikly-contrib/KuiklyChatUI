package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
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
    onTouchActiveChanged: (Boolean) -> Unit = {},
    onUserDragDirection: (awayFromBottom: Boolean) -> Unit = {},
): Modifier {
    val latestTracker by rememberUpdatedState(tracker)
    val latestThresholdPx by rememberUpdatedState(loadEarlierThresholdPx.coerceAtLeast(0))
    val latestCanLoadEarlier by rememberUpdatedState(canLoadEarlier)
    val latestDismissKeyboard by rememberUpdatedState(onDismissKeyboard)
    val latestTopPullLoad by rememberUpdatedState(onTopPullLoadEarlier)
    val latestUserDrag by rememberUpdatedState(onUserDrag)
    val latestTouchActiveChanged by rememberUpdatedState(onTouchActiveChanged)
    val latestUserDragDirection by rememberUpdatedState(onUserDragDirection)
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val triggerDistancePx = CHAT_TOP_PULL_GESTURE_DP * density
    val dragSlopPx = 8f * density
    return pointerInput(listState, triggerDistancePx) {
        val gestureTracker = TopPullGestureTracker()
        awaitPointerEventScope {
            var activeId: PointerId? = null
            var downPos = Offset.Zero
            var lastDirectionAnchorY = 0f
            var sawRealDown = false
            var reportedDrag = false
            fun finishGesture() {
                if (activeId != null) {
                    activeId = null
                    sawRealDown = false
                    reportedDrag = false
                    gestureTracker.reset()
                    latestTracker.onTouchEnd()
                    latestTouchActiveChanged(false)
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
                            lastDirectionAnchorY = change.position.y
                            sawRealDown = !change.previousPressed
                            reportedDrag = false
                            gestureTracker.reset()
                            latestTracker.onTouchDown()
                            latestTouchActiveChanged(true)
                        } else {
                            if (!reportedDrag && kotlin.math.abs(change.position.y - downPos.y) > dragSlopPx) {
                                reportedDrag = true
                                latestUserDrag()
                            }
                            val stepDy = change.position.y - lastDirectionAnchorY
                            if (stepDy > dragSlopPx) {
                                // Finger moves down -> pulling older content into view (scrolling away from bottom).
                                lastDirectionAnchorY = change.position.y
                                latestUserDragDirection(true)
                            } else if (stepDy < -dragSlopPx) {
                                // Finger moves up -> scrolling down toward the bottom.
                                lastDirectionAnchorY = change.position.y
                                latestUserDragDirection(false)
                            }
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
