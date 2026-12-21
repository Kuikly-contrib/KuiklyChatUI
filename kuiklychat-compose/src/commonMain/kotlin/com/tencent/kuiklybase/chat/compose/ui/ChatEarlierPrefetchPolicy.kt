package com.tencent.kuiklybase.chat.compose.ui

import kotlin.math.abs

internal const val CHAT_TOP_PULL_TRIGGER_DP = 4
internal const val CHAT_TOP_PULL_GESTURE_DP = 16f
internal const val NATIVE_OFFSET_RESET_JUMP_DP = 120

internal enum class ChatEarlierPrefetchAction {
    NONE,
    PREFETCH_ONLY,
    LOAD_EARLIER,
}

internal data class ChatEarlierScrollSnapshot(
    val firstVisibleIndex: Int,
    val firstVisibleScrollOffset: Int,
    val nativeContentOffsetDp: Int = 0,
    val isScrollInProgress: Boolean,
    val userScrolledSinceOpen: Boolean,
    val initialRevealReady: Boolean,
    val hasMoreEarlier: Boolean,
    val loadingEarlier: Boolean,
    val loadingInitial: Boolean,
    val restoringAnchor: Boolean,
    val pullToRefreshActive: Boolean,
    val messageCount: Int,
)

/**
 * Pure decision helper for forward-layout LazyColumn earlier-history mounting.
 *
 * - Strictly requires active upward movement (or a prior upward entry into the prefetch zone)
 *   so restarting or pausing at index 0 never cascades across all pages.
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
 * Stateful, single-observer scroll tracker for [ChatEarlierPrefetchEffect].
 *
 * - Observes `nativeContentOffsetDp` in addition to Compose index/offset so iOS UIScrollView
 *   top overscroll pulls (`contentOffset < 0`, where Kuikly short-circuits `kuiklyOnScroll`)
 *   and fast-scroll downward pulls while Kuikly's virtual native offset is still positive
 *   immediately trigger loading.
 * - Coordinates with the raw pointer top-pull gesture observer via [onTouchDown]/[onTouchEnd]
 *   and [tryTriggerFromTopPullGesture] so each user pull fires at most once across both paths.
 * - Only enters the post-busy re-sync guard when an actual load or anchor restoration occurred,
 *   avoiding swallowed arrivals at `(0, 0)` after 0ms off-screen buffer mounts.
 */
internal class ChatEarlierPrefetchTracker {
    private var initialized: Boolean = false
    private var wasBusy: Boolean = false
    private var previousFirstVisible: Int = 0
    private var previousScrollOffset: Int = 0
    private var previousNativeContentOffsetDp: Int = 0
    private var previousInProgress: Boolean = false
    private var previousUserScrolled: Boolean = false
    private var scrolledUpNearTop: Boolean = false
    private var topPullAnchorNativeOffsetDp: Int? = null
    private var pullTriggeredForCurrentNativePull: Boolean = false
    private var activeTouchInProgress: Boolean = false
    private var loadTriggeredDuringActiveTouch: Boolean = false

    internal fun onTouchDown() {
        activeTouchInProgress = true
        loadTriggeredDuringActiveTouch = false
    }

    internal fun onTouchEnd() {
        activeTouchInProgress = false
        loadTriggeredDuringActiveTouch = false
    }

    internal fun tryTriggerFromTopPullGesture(): Boolean {
        if (loadTriggeredDuringActiveTouch) return false
        loadTriggeredDuringActiveTouch = true
        pullTriggeredForCurrentNativePull = true
        scrolledUpNearTop = false
        return true
    }

    internal fun onSnapshot(
        snapshot: ChatEarlierScrollSnapshot,
        prefetchThreshold: Int,
        immediateThreshold: Int,
        loadEarlierThresholdPx: Int,
        deferDuringScroll: Boolean,
    ): ChatEarlierPrefetchAction {
        val threshold = prefetchThreshold.coerceAtLeast(0)
        val immediate = immediateThreshold.coerceAtLeast(0)
        val topOffsetThreshold = loadEarlierThresholdPx.coerceAtLeast(0)
        val atAbsoluteTop = snapshot.firstVisibleIndex == 0 &&
            snapshot.firstVisibleScrollOffset <= topOffsetThreshold
        val busy = snapshot.pullToRefreshActive ||
            !snapshot.initialRevealReady ||
            !snapshot.hasMoreEarlier ||
            snapshot.loadingEarlier ||
            snapshot.loadingInitial ||
            snapshot.restoringAnchor ||
            snapshot.messageCount <= 0

        if (!initialized) {
            initialized = true
            wasBusy = busy
            syncBaseline(snapshot)
            resetTopPullAnchor(snapshot, atAbsoluteTop)
            scrolledUpNearTop = false
            return ChatEarlierPrefetchAction.NONE
        }
        if (busy) {
            wasBusy = true
            syncBaseline(snapshot)
            resetTopPullAnchor(snapshot, atAbsoluteTop)
            scrolledUpNearTop = false
            return ChatEarlierPrefetchAction.NONE
        }
        if (wasBusy) {
            wasBusy = false
            syncBaseline(snapshot)
            resetTopPullAnchor(snapshot, atAbsoluteTop)
            scrolledUpNearTop = false
            return ChatEarlierPrefetchAction.NONE
        }
        if (!snapshot.userScrolledSinceOpen) {
            syncBaseline(snapshot)
            resetTopPullAnchor(snapshot, atAbsoluteTop)
            scrolledUpNearTop = false
            return ChatEarlierPrefetchAction.NONE
        }

        val programmaticResetToZero = atAbsoluteTop &&
            snapshot.nativeContentOffsetDp == 0 &&
            previousNativeContentOffsetDp >= NATIVE_OFFSET_RESET_JUMP_DP
        updateTopPullAnchor(snapshot, atAbsoluteTop, programmaticResetToZero)

        val movedUp = snapshot.firstVisibleIndex < previousFirstVisible ||
            (snapshot.firstVisibleIndex == previousFirstVisible &&
                snapshot.firstVisibleScrollOffset < previousScrollOffset)
        val blockedByCurrentTouch = activeTouchInProgress && loadTriggeredDuringActiveTouch
        val freshUserDragAtTop = atAbsoluteTop &&
            !blockedByCurrentTouch &&
            snapshot.isScrollInProgress &&
            (!previousInProgress || !previousUserScrolled)
        val nativePullDeltaDp = (topPullAnchorNativeOffsetDp ?: snapshot.nativeContentOffsetDp) -
            snapshot.nativeContentOffsetDp
        val nativeOffsetDecreased = snapshot.nativeContentOffsetDp < previousNativeContentOffsetDp
        // On iOS, pulling down while already at top drives native contentOffset negative while
        // Kuikly Compose skips kuiklyOnScroll (keeping isScrollInProgress == false).
        val pullingPastTopOnNativeOverscroll = atAbsoluteTop &&
            !blockedByCurrentTouch &&
            !pullTriggeredForCurrentNativePull &&
            snapshot.nativeContentOffsetDp <= -CHAT_TOP_PULL_TRIGGER_DP &&
            nativePullDeltaDp >= CHAT_TOP_PULL_TRIGGER_DP &&
            nativeOffsetDecreased
        // During fast upward scrolling, Compose can hit (0, 0) while Kuikly's expanded native
        // contentOffset is still positive and decreasing before the delayed reset to 0 runs.
        val pullingAtTopOnPositiveNativeOffset = atAbsoluteTop &&
            !blockedByCurrentTouch &&
            !pullTriggeredForCurrentNativePull &&
            !programmaticResetToZero &&
            snapshot.isScrollInProgress &&
            snapshot.nativeContentOffsetDp >= 0 &&
            nativePullDeltaDp >= CHAT_TOP_PULL_TRIGGER_DP &&
            nativeOffsetDecreased
        val pullingAtTopViaNativeOffset = pullingPastTopOnNativeOverscroll || pullingAtTopOnPositiveNativeOffset

        var action = ChatEarlierPrefetchAction.NONE
        if (movedUp && snapshot.firstVisibleIndex <= threshold) {
            scrolledUpNearTop = true
            action = ChatEarlierPrefetchAction.PREFETCH_ONLY
        } else if (snapshot.firstVisibleIndex > threshold) {
            scrolledUpNearTop = false
        }

        val shouldMount = (atAbsoluteTop && (movedUp || scrolledUpNearTop || freshUserDragAtTop || pullingAtTopViaNativeOffset)) ||
            shouldTriggerEarlierMount(
                firstVisibleItemIndex = snapshot.firstVisibleIndex,
                previousFirstVisibleItemIndex = previousFirstVisible,
                firstVisibleScrollOffset = snapshot.firstVisibleScrollOffset,
                previousFirstVisibleScrollOffset = previousScrollOffset,
                loadEarlierThresholdPx = topOffsetThreshold,
                userScrolledSinceOpen = true,
                hasMoreEarlier = true,
                loadingEarlier = false,
                isLoadingInitial = false,
                isRestoringAnchor = false,
                messageCount = snapshot.messageCount,
                prefetchThreshold = threshold,
                immediateThreshold = immediate,
                isScrollInProgress = snapshot.isScrollInProgress,
                scrolledUpNearTop = scrolledUpNearTop,
                deferDuringScroll = deferDuringScroll,
            )

        syncBaseline(snapshot)
        if (shouldMount) {
            scrolledUpNearTop = false
            if (activeTouchInProgress) {
                loadTriggeredDuringActiveTouch = true
            }
            if (pullingAtTopViaNativeOffset || atAbsoluteTop) {
                pullTriggeredForCurrentNativePull = true
            }
            return ChatEarlierPrefetchAction.LOAD_EARLIER
        }
        return action
    }

    private fun resetTopPullAnchor(snapshot: ChatEarlierScrollSnapshot, atAbsoluteTop: Boolean) {
        topPullAnchorNativeOffsetDp = if (atAbsoluteTop) snapshot.nativeContentOffsetDp else null
        pullTriggeredForCurrentNativePull = false
    }

    private fun updateTopPullAnchor(
        snapshot: ChatEarlierScrollSnapshot,
        atAbsoluteTop: Boolean,
        programmaticResetToZero: Boolean,
    ) {
        if (!atAbsoluteTop) {
            topPullAnchorNativeOffsetDp = null
            pullTriggeredForCurrentNativePull = false
            return
        }
        if (programmaticResetToZero) {
            topPullAnchorNativeOffsetDp = 0
            pullTriggeredForCurrentNativePull = false
            return
        }
        if (snapshot.nativeContentOffsetDp >= 0 && previousNativeContentOffsetDp < 0) {
            topPullAnchorNativeOffsetDp = snapshot.nativeContentOffsetDp
            pullTriggeredForCurrentNativePull = false
            return
        }
        val currentAnchor = topPullAnchorNativeOffsetDp
        if (currentAnchor == null) {
            topPullAnchorNativeOffsetDp = maxOf(previousNativeContentOffsetDp, snapshot.nativeContentOffsetDp)
        } else if (snapshot.nativeContentOffsetDp > currentAnchor) {
            if (snapshot.nativeContentOffsetDp >= 0 ||
                (snapshot.nativeContentOffsetDp - previousNativeContentOffsetDp) >= CHAT_TOP_PULL_TRIGGER_DP
            ) {
                pullTriggeredForCurrentNativePull = false
            }
            topPullAnchorNativeOffsetDp = snapshot.nativeContentOffsetDp
        }
    }

    private fun syncBaseline(snapshot: ChatEarlierScrollSnapshot) {
        previousFirstVisible = snapshot.firstVisibleIndex
        previousScrollOffset = snapshot.firstVisibleScrollOffset
        previousNativeContentOffsetDp = snapshot.nativeContentOffsetDp
        previousInProgress = snapshot.isScrollInProgress
        previousUserScrolled = snapshot.userScrolledSinceOpen
    }
}

/**
 * Pure downward-drag tracker at the top of a forward-layout message list.
 * Bypasses platform scroll-offset filtering by observing raw non-consuming pointer movement
 * once the viewport is already at the top edge and eligible to load an earlier page.
 */
internal class TopPullGestureTracker {
    private var eligibleAnchorX: Float = Float.NaN
    private var eligibleAnchorY: Float = Float.NaN
    private var triggeredInGesture: Boolean = false

    internal fun reset() {
        eligibleAnchorX = Float.NaN
        eligibleAnchorY = Float.NaN
        triggeredInGesture = false
    }

    internal fun onPointerSample(
        x: Float,
        y: Float,
        atAbsoluteTop: Boolean,
        canLoadEarlier: Boolean,
        triggerDistancePx: Float,
    ): Boolean {
        if (triggeredInGesture) return false
        if (!atAbsoluteTop || !canLoadEarlier) {
            eligibleAnchorX = Float.NaN
            eligibleAnchorY = Float.NaN
            return false
        }
        if (eligibleAnchorY.isNaN()) {
            eligibleAnchorX = x
            eligibleAnchorY = y
            return false
        }
        if (y < eligibleAnchorY) {
            eligibleAnchorX = x
            eligibleAnchorY = y
            return false
        }
        val dy = y - eligibleAnchorY
        val dx = abs(x - eligibleAnchorX)
        if (dy >= triggerDistancePx && dy > dx * 1.5f) {
            triggeredInGesture = true
            return true
        }
        return false
    }
}
