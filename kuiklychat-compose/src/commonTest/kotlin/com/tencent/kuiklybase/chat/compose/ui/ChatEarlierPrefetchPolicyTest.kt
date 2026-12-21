package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.agent.AgentCardKind
import com.tencent.kuiklybase.chat.compose.agent.AgentCardRecord
import com.tencent.kuiklybase.chat.compose.agent.AgentRunTimelineGrouper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatEarlierPrefetchPolicyTest {
    @Test
    fun fastScrollPositiveNativeOffsetAndTopPullGestureTriggerOnceWithoutSpuriousReset() {
        fun snap(
            index: Int = 0,
            nativeDp: Int = 0,
            inProgress: Boolean = true,
            loading: Boolean = false,
            restoring: Boolean = false,
        ) = ChatEarlierScrollSnapshot(
            firstVisibleIndex = index,
            firstVisibleScrollOffset = 0,
            nativeContentOffsetDp = nativeDp,
            isScrollInProgress = inProgress,
            userScrolledSinceOpen = true,
            initialRevealReady = true,
            hasMoreEarlier = true,
            loadingEarlier = loading,
            loadingInitial = false,
            restoringAnchor = restoring,
            pullToRefreshActive = false,
            messageCount = 20,
        )

        // 1. After fast-scroll busy/restore settles at (0, 0) while Kuikly native offset is still positive
        // (+2400dp), gradual downward pulls (even 2dp per frame) trigger once across cumulative >= 4dp.
        val fastTracker = ChatEarlierPrefetchTracker()
        assertEquals(ChatEarlierPrefetchAction.NONE, fastTracker.onSnapshot(snap(nativeDp = 2400, restoring = true), 16, 2, 120, true))
        assertEquals(ChatEarlierPrefetchAction.NONE, fastTracker.onSnapshot(snap(nativeDp = 2400, restoring = false), 16, 2, 120, true))
        assertEquals(ChatEarlierPrefetchAction.NONE, fastTracker.onSnapshot(snap(nativeDp = 2398), 16, 2, 120, true))
        assertEquals(ChatEarlierPrefetchAction.LOAD_EARLIER, fastTracker.onSnapshot(snap(nativeDp = 2395), 16, 2, 120, true))
        assertEquals(ChatEarlierPrefetchAction.NONE, fastTracker.onSnapshot(snap(nativeDp = 2380), 16, 2, 120, true))

        // 2. Kuikly's single-frame programmatic snap (+2400 -> 0) re-anchors without cascading, then a real
        // negative overscroll pull triggers cleanly.
        val resetTracker = ChatEarlierPrefetchTracker()
        assertEquals(ChatEarlierPrefetchAction.NONE, resetTracker.onSnapshot(snap(nativeDp = 2400), 16, 2, 120, true))
        assertEquals(ChatEarlierPrefetchAction.NONE, resetTracker.onSnapshot(snap(nativeDp = 0), 16, 2, 120, true))
        assertEquals(ChatEarlierPrefetchAction.LOAD_EARLIER, resetTracker.onSnapshot(snap(nativeDp = -6, inProgress = false), 16, 2, 120, true))

        // 3. Re-arming after busy -> idle while still in negative overscroll allows pulling deeper immediately.
        assertEquals(ChatEarlierPrefetchAction.NONE, resetTracker.onSnapshot(snap(nativeDp = -10, loading = true, inProgress = false), 16, 2, 120, true))
        assertEquals(ChatEarlierPrefetchAction.NONE, resetTracker.onSnapshot(snap(nativeDp = -8, loading = false, inProgress = false), 16, 2, 120, true))
        assertEquals(ChatEarlierPrefetchAction.LOAD_EARLIER, resetTracker.onSnapshot(snap(nativeDp = -14, loading = false, inProgress = false), 16, 2, 120, true))

        // 4. Raw top-pull gesture triggers once per downward drag >= 16dp, ignores horizontal/upward motion,
        // and deduplicates against scroll snapshots during the same touch.
        val coordTracker = ChatEarlierPrefetchTracker()
        assertEquals(ChatEarlierPrefetchAction.NONE, coordTracker.onSnapshot(snap(nativeDp = 0, inProgress = false), 16, 2, 120, true))
        val gesture = TopPullGestureTracker()
        coordTracker.onTouchDown()
        assertFalse(gesture.onPointerSample(x = 100f, y = 200f, atAbsoluteTop = true, canLoadEarlier = true, triggerDistancePx = 48f))
        assertFalse(gesture.onPointerSample(x = 170f, y = 250f, atAbsoluteTop = true, canLoadEarlier = true, triggerDistancePx = 48f))
        gesture.reset()
        assertFalse(gesture.onPointerSample(x = 100f, y = 200f, atAbsoluteTop = true, canLoadEarlier = true, triggerDistancePx = 48f))
        assertFalse(gesture.onPointerSample(x = 100f, y = 160f, atAbsoluteTop = true, canLoadEarlier = true, triggerDistancePx = 48f))
        assertFalse(gesture.onPointerSample(x = 100f, y = 190f, atAbsoluteTop = true, canLoadEarlier = true, triggerDistancePx = 48f))
        assertTrue(gesture.onPointerSample(x = 104f, y = 212f, atAbsoluteTop = true, canLoadEarlier = true, triggerDistancePx = 48f))
        assertTrue(coordTracker.tryTriggerFromTopPullGesture())
        assertFalse(gesture.onPointerSample(x = 104f, y = 290f, atAbsoluteTop = true, canLoadEarlier = true, triggerDistancePx = 48f))
        assertEquals(ChatEarlierPrefetchAction.NONE, coordTracker.onSnapshot(snap(nativeDp = -20, inProgress = false), 16, 2, 120, true))
        coordTracker.onTouchEnd()
        gesture.reset()
        coordTracker.onTouchDown()
        assertFalse(gesture.onPointerSample(x = 100f, y = 200f, atAbsoluteTop = true, canLoadEarlier = true, triggerDistancePx = 48f))
        assertTrue(gesture.onPointerSample(x = 100f, y = 260f, atAbsoluteTop = true, canLoadEarlier = true, triggerDistancePx = 48f))
        assertTrue(coordTracker.tryTriggerFromTopPullGesture())
        coordTracker.onTouchEnd()
    }

    @Test
    fun topOverlayZeroFlashAnchoringAndLegacyBucketKeyStayStableOnPrepend() {
        // 1. With topHeaderCount == 0 (messages[0] at lazy index 0), key-based anchoring moves
        // index 0 -> 20 in-frame so manual scrollToItem compensation is skipped (zero flash).
        val zeroHeaderAnchor = LoadEarlierAnchorSnapshot(
            messageKey = "m100",
            firstVisibleLazyIndex = 0,
            scrollOffsetPx = 0,
            viewportTopPx = 0,
        )
        assertFalse(
            shouldUseManualPrependCompensation(
                anchorBeforePrepend = zeroHeaderAnchor,
                topHeaderCount = 0,
                currentFirstVisibleLazyIndex = 20,
                expectedTargetLazyIndex = 20,
            ),
        )
        assertTrue(
            shouldUseManualPrependCompensation(
                anchorBeforePrepend = zeroHeaderAnchor,
                topHeaderCount = 0,
                currentFirstVisibleLazyIndex = 0,
                expectedTargetLazyIndex = 140,
            ),
        )

        // 2. LoadEarlierTopOverlay sits flush above messages[0], follows iOS negative bounce, and hides offscreen.
        assertEquals(
            315,
            computeLoadEarlierOverlayOffsetYPx(
                item0OffsetPx = 0,
                safeTopInsetPx = 315,
                bandHeightPx = 120,
                measuredOverlayHeightPx = 120,
                nativeContentOffsetDp = 0,
                density = 3f,
            ),
        )
        assertEquals(
            405,
            computeLoadEarlierOverlayOffsetYPx(
                item0OffsetPx = 0,
                safeTopInsetPx = 315,
                bandHeightPx = 120,
                measuredOverlayHeightPx = 120,
                nativeContentOffsetDp = -30,
                density = 3f,
            ),
        )
        assertEquals(
            215,
            computeLoadEarlierOverlayOffsetYPx(
                item0OffsetPx = -100,
                safeTopInsetPx = 315,
                bandHeightPx = 120,
                measuredOverlayHeightPx = 120,
                nativeContentOffsetDp = 33,
                density = 3f,
            ),
        )
        assertNull(
            computeLoadEarlierOverlayOffsetYPx(
                item0OffsetPx = null,
                safeTopInsetPx = 315,
                bandHeightPx = 120,
                measuredOverlayHeightPx = 120,
                nativeContentOffsetDp = 0,
                density = 3f,
            ),
        )
        assertNull(
            computeLoadEarlierOverlayOffsetYPx(
                item0OffsetPx = -440,
                safeTopInsetPx = 315,
                bandHeightPx = 120,
                measuredOverlayHeightPx = 120,
                nativeContentOffsetDp = 150,
                density = 3f,
            ),
        )

        // 3. Imported legacy buckets (runId == null) keep a stable groupId when older records prepend.
        val tailOnly = listOf(
            AgentCardRecord(recordId = "tc-50", kind = AgentCardKind.TOOL_CALL, position = 50L, runId = null),
            AgentCardRecord(recordId = "ans-51", kind = AgentCardKind.ASSISTANT_MESSAGE, body = "Done", position = 51L, runId = null),
        )
        val afterPrepend = listOf(
            AgentCardRecord(recordId = "tc-40", kind = AgentCardKind.TOOL_CALL, position = 40L, runId = null),
            AgentCardRecord(recordId = "tc-50", kind = AgentCardKind.TOOL_CALL, position = 50L, runId = null),
            AgentCardRecord(recordId = "ans-51", kind = AgentCardKind.ASSISTANT_MESSAGE, body = "Done", position = 51L, runId = null),
        )
        val groupBefore = AgentRunTimelineGrouper.group(tailOnly).groups.single()
        val groupAfter = AgentRunTimelineGrouper.group(afterPrepend).groups.single()
        assertEquals(groupBefore.groupId, groupAfter.groupId)

        // 4. Cached session with load-earlier callbacks keeps loadEarlierBandDp constant from t=0 so
        // live sub returning hasMoreEarlier=true never shifts visible messages downward by 40dp.
        assertEquals(
            CHAT_LOAD_EARLIER_OVERLAY_HEIGHT_DP,
            resolveLoadEarlierBandDp(
                pullToRefreshActive = false,
                hasLoadEarlierHandler = true,
                hasMoreEarlier = false,
                loadingEarlier = false,
                previouslyReserved = false,
            ),
        )
        assertEquals(
            CHAT_LOAD_EARLIER_OVERLAY_HEIGHT_DP,
            resolveLoadEarlierBandDp(
                pullToRefreshActive = false,
                hasLoadEarlierHandler = true,
                hasMoreEarlier = true,
                loadingEarlier = false,
                previouslyReserved = true,
            ),
        )
        // Non-paginated hosts without load-earlier callbacks reserve 0dp top band.
        assertEquals(
            0f,
            resolveLoadEarlierBandDp(
                pullToRefreshActive = false,
                hasLoadEarlierHandler = false,
                hasMoreEarlier = false,
                loadingEarlier = false,
                previouslyReserved = false,
            ),
        )
    }

    @Test
    fun initialRevealWaitsUntilExpectedLazyItemsAreMeasured() {
        // Stale footer-only layoutInfo (totalItemsCount == 1) after switching from loading -> 20 messages
        // must NOT satisfy readiness; otherwise initial bottom scroll exits early and leaves the list at top.
        assertFalse(
            isInitialRevealLayoutReady(
                totalItemsCount = 1,
                expectedTotalItems = 21,
                viewportEndOffset = 1568,
                visibleItemsNotEmpty = true,
            ),
        )
        assertFalse(
            isInitialRevealLayoutReady(
                totalItemsCount = 21,
                expectedTotalItems = 21,
                viewportEndOffset = 0,
                visibleItemsNotEmpty = true,
            ),
        )
        assertFalse(
            isInitialRevealLayoutReady(
                totalItemsCount = 21,
                expectedTotalItems = 21,
                viewportEndOffset = 1568,
                visibleItemsNotEmpty = false,
            ),
        )
        assertTrue(
            isInitialRevealLayoutReady(
                totalItemsCount = 21,
                expectedTotalItems = 21,
                viewportEndOffset = 1568,
                visibleItemsNotEmpty = true,
            ),
        )
    }
}
