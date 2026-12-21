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
}
