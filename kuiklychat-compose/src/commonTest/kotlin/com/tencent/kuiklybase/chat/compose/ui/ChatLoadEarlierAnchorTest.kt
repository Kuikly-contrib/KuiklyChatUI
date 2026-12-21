package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatLoadEarlierAnchorTest {
    private val bot = ChatUser("bot", "Assistant")

    @Test
    fun earlierMountNeverCascadesAtTopWithoutActiveUpwardMovementOrDuringAnchorRestore() {
        // Stationary at (0, 0) on effect restart after prepend must stay idle and avoid loading all pages.
        assertFalse(
            shouldTriggerEarlierMount(
                firstVisibleItemIndex = 0,
                previousFirstVisibleItemIndex = 0,
                firstVisibleScrollOffset = 0,
                previousFirstVisibleScrollOffset = 0,
                userScrolledSinceOpen = true,
                hasMoreEarlier = true,
                loadingEarlier = false,
                isLoadingInitial = false,
                messageCount = 140,
                prefetchThreshold = 16,
                immediateThreshold = 2,
                isScrollInProgress = false,
                scrolledUpNearTop = false,
                deferDuringScroll = true,
            ),
        )
        // Must stay idle while prepend anchor restoration is running.
        assertFalse(
            shouldTriggerEarlierMount(
                firstVisibleItemIndex = 0,
                previousFirstVisibleItemIndex = 2,
                firstVisibleScrollOffset = 0,
                previousFirstVisibleScrollOffset = 100,
                userScrolledSinceOpen = true,
                hasMoreEarlier = true,
                loadingEarlier = false,
                isLoadingInitial = false,
                isRestoringAnchor = true,
                messageCount = 140,
                prefetchThreshold = 16,
                immediateThreshold = 2,
                isScrollInProgress = true,
                scrolledUpNearTop = true,
                deferDuringScroll = true,
            ),
        )
        // Active upward scroll reaching top (0, 0) triggers a single page load.
        assertTrue(
            shouldTriggerEarlierMount(
                firstVisibleItemIndex = 0,
                previousFirstVisibleItemIndex = 1,
                firstVisibleScrollOffset = 0,
                previousFirstVisibleScrollOffset = 40,
                userScrolledSinceOpen = true,
                hasMoreEarlier = true,
                loadingEarlier = false,
                isLoadingInitial = false,
                messageCount = 140,
                prefetchThreshold = 16,
                immediateThreshold = 2,
                isScrollInProgress = true,
                scrolledUpNearTop = true,
                deferDuringScroll = true,
            ),
        )
        // Upward drag inside item 0 reducing scrollOffset into loadEarlierThresholdPx also triggers once.
        assertTrue(
            shouldTriggerEarlierMount(
                firstVisibleItemIndex = 0,
                previousFirstVisibleItemIndex = 0,
                firstVisibleScrollOffset = 60,
                previousFirstVisibleScrollOffset = 180,
                loadEarlierThresholdPx = 120,
                userScrolledSinceOpen = true,
                hasMoreEarlier = true,
                loadingEarlier = false,
                isLoadingInitial = false,
                messageCount = 140,
                prefetchThreshold = 16,
                immediateThreshold = 2,
                isScrollInProgress = true,
                scrolledUpNearTop = false,
                deferDuringScroll = true,
            ),
        )
    }

    @Test
    fun anchorSelectionIgnoresNewlyPrependedMessagesAndPreservesPrePrependMessage() {
        val committedPrePrependIds = setOf("m100", "m101", "m102")
        // Post-prepend layout showing __load_earlier__ and newly prepended m0 must be ignored when
        // filtered against pre-prepend committed ids so m0 can never overwrite the pre-prepend anchor.
        val postPrependVisible = listOf(
            AnchorVisibleCandidate(key = CHAT_LIST_LOAD_EARLIER_KEY, offset = 0),
            AnchorVisibleCandidate(key = "m0", offset = 300),
            AnchorVisibleCandidate(key = "m1", offset = 460),
        )
        assertNull(
            selectAnchorFromVisibleItems(
                visibleItems = postPrependVisible,
                firstVisibleLazyIndex = 0,
                allowedMessageIds = committedPrePrependIds,
            ),
        )

        val prePrependVisible = listOf(
            AnchorVisibleCandidate(key = CHAT_LIST_LOAD_EARLIER_KEY, offset = 0),
            AnchorVisibleCandidate(key = "m100", offset = 380),
            AnchorVisibleCandidate(key = "m101", offset = 520),
        )
        val anchor = selectAnchorFromVisibleItems(
            visibleItems = prePrependVisible,
            firstVisibleLazyIndex = 0,
            allowedMessageIds = committedPrePrependIds,
        )
        assertNotNull(anchor)
        assertEquals("m100", anchor.messageKey)
        assertEquals(0, anchor.scrollOffsetPx)
        assertEquals(380, anchor.viewportTopPx)
        assertEquals(0, anchor.firstVisibleLazyIndex)

        val expanded = listOf("m0", "m1", "m100", "m101", "m102").map { id ->
            ChatMessage(id = id, author = bot, parts = listOf(MessagePart.Text(id)))
        }
        assertTrue(
            isHeadPrependTransition(
                previousFirstId = "m100",
                previousCount = 3,
                previousAnchorKey = "m100",
                previousAnchorLazyIndex = 1,
                topHeaderCount = 1,
                messages = expanded,
            ),
        )
    }

    @Test
    fun prefetchTrackerLoadsOnFirstFlickToTopAndReArmsWithoutCascadingAfterRestore() {
        val tracker = ChatEarlierPrefetchTracker()
        fun snap(
            index: Int,
            offset: Int = 0,
            inProgress: Boolean = false,
            userScrolled: Boolean = true,
            loading: Boolean = false,
            restoring: Boolean = false,
            count: Int = 10,
        ) = ChatEarlierScrollSnapshot(
            firstVisibleIndex = index,
            firstVisibleScrollOffset = offset,
            isScrollInProgress = inProgress,
            userScrolledSinceOpen = userScrolled,
            initialRevealReady = true,
            hasMoreEarlier = true,
            loadingEarlier = loading,
            loadingInitial = false,
            restoringAnchor = restoring,
            pullToRefreshActive = false,
            messageCount = count,
        )

        // 1. Open short 10-row session at bottom (index = 4), user has not scrolled yet.
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            tracker.onSnapshot(snap(index = 4, userScrolled = false), 16, 2, 120, true),
        )
        // 2. First flick arrives at (0, 0) right as userScrolledSinceOpen flips true (even if inProgress arrived 1 frame earlier).
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            tracker.onSnapshot(snap(index = 0, inProgress = true, userScrolled = false), 16, 2, 120, true),
        )
        assertEquals(
            ChatEarlierPrefetchAction.LOAD_EARLIER,
            tracker.onSnapshot(snap(index = 0, inProgress = true, userScrolled = true), 16, 2, 120, true),
        )
        // 3. Loading + anchor restoration runs, moving viewport back to index = 10; settling must NOT cascade Page 2.
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            tracker.onSnapshot(snap(index = 0, loading = true, count = 10), 16, 2, 120, true),
        )
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            tracker.onSnapshot(snap(index = 10, restoring = true, count = 20), 16, 2, 120, true),
        )
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            tracker.onSnapshot(snap(index = 10, restoring = false, count = 20), 16, 2, 120, true),
        )
        // 4. Subsequent upward drag from 10 -> 0 triggers Page 2 cleanly.
        assertEquals(
            ChatEarlierPrefetchAction.LOAD_EARLIER,
            tracker.onSnapshot(snap(index = 0, inProgress = true, count = 20), 16, 2, 120, true),
        )
        // 5. If a request failed and user is idle at (0, 0), starting a fresh drag at top triggers retry immediately.
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            tracker.onSnapshot(snap(index = 0, inProgress = false, loading = false, count = 20), 16, 2, 120, true),
        )
        assertEquals(
            ChatEarlierPrefetchAction.LOAD_EARLIER,
            tracker.onSnapshot(snap(index = 0, inProgress = true, loading = false, count = 20), 16, 2, 120, true),
        )

        // 6. On iOS, pulling down at top drives nativeContentOffsetDp < 0 while isScrollInProgress stays false.
        val iosTracker = ChatEarlierPrefetchTracker()
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            iosTracker.onSnapshot(
                snap(index = 0, inProgress = false, count = 10).copy(nativeContentOffsetDp = 0),
                16, 2, 120, true,
            ),
        )
        assertEquals(
            ChatEarlierPrefetchAction.LOAD_EARLIER,
            iosTracker.onSnapshot(
                snap(index = 0, inProgress = false, count = 10).copy(nativeContentOffsetDp = -12),
                16, 2, 120, true,
            ),
        )
        // Continuing the same overscroll pull deeper (-12 -> -30) does NOT fire a duplicate load before release.
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            iosTracker.onSnapshot(
                snap(index = 0, inProgress = false, count = 10).copy(nativeContentOffsetDp = -30),
                16, 2, 120, true,
            ),
        )
        // Releasing back to 0 re-arms overscroll pull so a subsequent pull triggers cleanly.
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            iosTracker.onSnapshot(
                snap(index = 0, inProgress = false, count = 10).copy(nativeContentOffsetDp = 0),
                16, 2, 120, true,
            ),
        )
        assertEquals(
            ChatEarlierPrefetchAction.LOAD_EARLIER,
            iosTracker.onSnapshot(
                snap(index = 0, inProgress = false, count = 10).copy(nativeContentOffsetDp = -10),
                16, 2, 120, true,
            ),
        )

        // 7. A 0ms off-screen buffer mount at index 2 that collapses into an existing run (no loading/restoring)
        // must NOT swallow the subsequent arrival at index 0.
        val zeroMsTracker = ChatEarlierPrefetchTracker()
        assertEquals(
            ChatEarlierPrefetchAction.NONE,
            zeroMsTracker.onSnapshot(snap(index = 5, inProgress = true, count = 10), 16, 2, 120, true),
        )
        assertEquals(
            ChatEarlierPrefetchAction.LOAD_EARLIER,
            zeroMsTracker.onSnapshot(snap(index = 2, inProgress = true, count = 10), 16, 2, 120, true),
        )
        assertEquals(
            ChatEarlierPrefetchAction.LOAD_EARLIER,
            zeroMsTracker.onSnapshot(snap(index = 0, inProgress = true, count = 10), 16, 2, 120, true),
        )
    }
}
