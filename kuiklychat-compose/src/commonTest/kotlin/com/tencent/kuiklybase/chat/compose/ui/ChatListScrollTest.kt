package com.tencent.kuiklybase.chat.compose.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatListScrollTest {
    @Test
    fun nearBottomWhenListIsEmpty() {
        assertTrue(isNearBottomOfLazyItems(lastVisibleIndex = 0, totalItemsCount = 0))
    }

    @Test
    fun nearBottomWhenLastItemsVisible() {
        assertTrue(
            isNearBottomOfLazyItems(
                lastVisibleIndex = 9,
                totalItemsCount = 10,
                lastVisibleOffset = 700,
                lastVisibleSize = 80,
                viewportEndOffset = 780,
            )
        )
    }

    @Test
    fun notNearBottomWhenReadingHistory() {
        assertFalse(
            isNearBottomOfLazyItems(
                lastVisibleIndex = 2,
                totalItemsCount = 20,
            )
        )
    }

    @Test
    fun remainingDistanceUsesViewportEnd() {
        assertEquals(40, remainingScrollDistance(700, 120, 780))
        assertTrue(isNearBottomByRemaining(40, 48))
        assertFalse(isNearBottomByRemaining(80, 48))
    }

    @Test
    fun messageKeyMapsToLazyIndexAfterHeader() {
        assertEquals(3, lazyIndexOfMessageKey(listOf("a", "b", "c"), "c"))
        assertNull(lazyIndexOfMessageKey(listOf("a", "b"), "missing"))
        assertEquals("b", firstVisibleMessageKey(listOf(CHAT_LIST_LOAD_EARLIER_KEY, "b"), listOf("a", "b")))
    }

    @Test
    fun bottomLayoutSettledRequiresConsecutiveTrueBottomSnapshots() {
        val atTrueBottom = ChatBottomSettleSnapshot(
            totalItemsCount = 12,
            lastVisibleIndex = 11,
            lastVisibleBottomPx = 780,
            viewportEndOffset = 780,
        )
        assertFalse(isChatBottomLayoutSettled(previous = null, current = atTrueBottom, expectedTotalItems = 12))
        assertTrue(isChatBottomLayoutSettled(previous = atTrueBottom, current = atTrueBottom, expectedTotalItems = 12))

        val growingTail = atTrueBottom.copy(lastVisibleBottomPx = 790)
        assertFalse(isChatBottomLayoutSettled(previous = atTrueBottom, current = growingTail, expectedTotalItems = 12))

        val footerNotYetVisible = atTrueBottom.copy(lastVisibleIndex = 10)
        assertFalse(
            isChatBottomLayoutSettled(
                previous = footerNotYetVisible,
                current = footerNotYetVisible,
                expectedTotalItems = 12,
            )
        )

        val overflowingBottom = atTrueBottom.copy(lastVisibleBottomPx = 840)
        assertFalse(
            isChatBottomLayoutSettled(
                previous = overflowingBottom,
                current = overflowingBottom,
                expectedTotalItems = 12,
                thresholdPx = 16,
            )
        )

        assertFalse(
            isChatBottomLayoutSettled(
                previous = atTrueBottom,
                current = atTrueBottom,
                expectedTotalItems = 15,
            )
        )
    }

    @Test
    fun initialCoverVisualSelectsSolidVeilForCachedAndSkeletonForInitialLoad() {
        assertEquals(
            ChatInitialCoverVisual.SKELETON,
            resolveChatInitialCoverVisual(initialRevealReady = false, showSkeleton = true, fadeAlpha = 1f),
        )
        assertEquals(
            ChatInitialCoverVisual.SOLID_VEIL,
            resolveChatInitialCoverVisual(initialRevealReady = false, showSkeleton = false, fadeAlpha = 1f),
        )
        assertEquals(
            ChatInitialCoverVisual.SOLID_VEIL,
            resolveChatInitialCoverVisual(initialRevealReady = true, showSkeleton = false, fadeAlpha = 0.5f),
        )
        assertEquals(
            ChatInitialCoverVisual.SKELETON,
            resolveChatInitialCoverVisual(initialRevealReady = true, showSkeleton = true, fadeAlpha = 0.5f),
        )
        assertEquals(
            ChatInitialCoverVisual.HIDDEN,
            resolveChatInitialCoverVisual(initialRevealReady = true, showSkeleton = false, fadeAlpha = 0.0f),
        )
        assertEquals(
            ChatInitialCoverVisual.HIDDEN,
            resolveChatInitialCoverVisual(initialRevealReady = true, showSkeleton = true, fadeAlpha = 0.01f),
        )
    }

    @Test
    fun bottomFollowStateDetachesOnUserScrollAndReattachesOnBottomOrSend() {
        var following = true
        following = reduceChatBottomFollow(following, ChatBottomFollowEvent.USER_DRAG_AWAY_FROM_BOTTOM)
        assertFalse(following)

        following = reduceChatBottomFollow(following, ChatBottomFollowEvent.USER_SCROLL_SETTLED_AT_BOTTOM)
        assertTrue(following)

        following = reduceChatBottomFollow(following, ChatBottomFollowEvent.USER_SCROLLED_AWAY_FROM_BOTTOM)
        assertFalse(following)

        following = reduceChatBottomFollow(following, ChatBottomFollowEvent.OUTGOING_MESSAGE_SENT)
        assertTrue(following)

        following = reduceChatBottomFollow(following, ChatBottomFollowEvent.USER_TRIGGER_LOAD_EARLIER)
        assertFalse(following)

        following = reduceChatBottomFollow(following, ChatBottomFollowEvent.USER_TAP_SCROLL_TO_BOTTOM)
        assertTrue(following)

        following = reduceChatBottomFollow(following, ChatBottomFollowEvent.CONVERSATION_RESET_TOP)
        assertFalse(following)

        following = reduceChatBottomFollow(following, ChatBottomFollowEvent.CONVERSATION_RESET_BOTTOM)
        assertTrue(following)
    }

    @Test
    fun needsBottomFollowScrollDetectsStreamingOverflowAndHiddenFooter() {
        assertFalse(needsBottomFollowScroll(null))
        // Already pinned at bottom within 4px threshold
        assertFalse(
            needsBottomFollowScroll(
                ChatTailLayoutExtent(
                    totalItemsCount = 10,
                    lastVisibleIndex = 9,
                    lastVisibleBottomPx = 784,
                    viewportEndOffset = 780,
                ),
                thresholdPx = 4,
            ),
        )
        // Streaming text wraps a new line (+84px): must trigger follow scroll
        assertTrue(
            needsBottomFollowScroll(
                ChatTailLayoutExtent(
                    totalItemsCount = 10,
                    lastVisibleIndex = 9,
                    lastVisibleBottomPx = 864,
                    viewportEndOffset = 780,
                ),
                thresholdPx = 4,
            ),
        )
        // Process card or multi-line chunk pushes footer spacer off viewport: must trigger follow scroll
        assertTrue(
            needsBottomFollowScroll(
                ChatTailLayoutExtent(
                    totalItemsCount = 10,
                    lastVisibleIndex = 8,
                    lastVisibleBottomPx = 770,
                    viewportEndOffset = 780,
                ),
                thresholdPx = 4,
            ),
        )
    }
}
