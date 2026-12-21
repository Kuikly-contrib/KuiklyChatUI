package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.agent.AgentCardKind
import com.tencent.kuiklybase.chat.compose.agent.AgentCardRecord
import com.tencent.kuiklybase.chat.compose.agent.AgentRunOutcome
import com.tencent.kuiklybase.chat.compose.agent.AgentRunState
import com.tencent.kuiklybase.chat.compose.agent.AgentRunTimelineGrouper
import com.tencent.kuiklybase.chat.compose.agent.AgentStrings
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.TextFormat
import com.tencent.kuiklybase.chat.compose.markdown.chatMarkdownStyle
import com.tencent.kuiklybase.chat.compose.markdown.isChatMarkdownDarkSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatScrollAndSelectionUpgradeTest {
    private val bot = ChatUser("bot", "Assistant")

    @Test
    fun anchorStrategyTrustsBuiltInKeyAnchorWhenAboveHeaderAndFallsBackOnHeader() {
        val keyedAnchor = LoadEarlierAnchorSnapshot(
            messageKey = "m10",
            firstVisibleLazyIndex = 5,
            scrollOffsetPx = 24,
            viewportTopPx = 0,
        )
        assertFalse(
            shouldUseManualPrependCompensation(
                anchorBeforePrepend = keyedAnchor,
                topHeaderCount = 1,
                currentFirstVisibleLazyIndex = 105,
                expectedTargetLazyIndex = 105,
            ),
        )
        assertTrue(
            shouldUseManualPrependCompensation(
                anchorBeforePrepend = keyedAnchor,
                topHeaderCount = 1,
                currentFirstVisibleLazyIndex = 5,
                expectedTargetLazyIndex = 105,
            ),
        )
        val headerAnchor = keyedAnchor.copy(firstVisibleLazyIndex = 0)
        assertTrue(
            shouldUseManualPrependCompensation(
                anchorBeforePrepend = headerAnchor,
                topHeaderCount = 1,
                currentFirstVisibleLazyIndex = 101,
                expectedTargetLazyIndex = 101,
            ),
        )
    }

    @Test
    fun earlierMountDefersMidListFlingAndMountsOnIdleOrNearTopEdge() {
        assertFalse(
            shouldTriggerEarlierMount(
                firstVisibleItemIndex = 10,
                previousFirstVisibleItemIndex = 12,
                userScrolledSinceOpen = true,
                hasMoreEarlier = true,
                loadingEarlier = false,
                isLoadingInitial = false,
                messageCount = 40,
                prefetchThreshold = 16,
                immediateThreshold = 2,
                isScrollInProgress = true,
                scrolledUpNearTop = true,
                deferDuringScroll = true,
            ),
        )
        assertTrue(
            shouldTriggerEarlierMount(
                firstVisibleItemIndex = 10,
                previousFirstVisibleItemIndex = 10,
                userScrolledSinceOpen = true,
                hasMoreEarlier = true,
                loadingEarlier = false,
                isLoadingInitial = false,
                messageCount = 40,
                prefetchThreshold = 16,
                immediateThreshold = 2,
                isScrollInProgress = false,
                scrolledUpNearTop = true,
                deferDuringScroll = true,
            ),
        )
        assertTrue(
            shouldTriggerEarlierMount(
                firstVisibleItemIndex = 2,
                previousFirstVisibleItemIndex = 3,
                userScrolledSinceOpen = true,
                hasMoreEarlier = true,
                loadingEarlier = false,
                isLoadingInitial = false,
                messageCount = 40,
                prefetchThreshold = 16,
                immediateThreshold = 2,
                isScrollInProgress = true,
                scrolledUpNearTop = true,
                deferDuringScroll = true,
            ),
        )
    }

    @Test
    fun scrollbarKeepsStableHeightAndMonotonicProgressAcrossVariableHeightItems() {
        assertNull(
            computeChatScrollbarMetrics(
                totalItemsCount = 2,
                viewportHeightPx = 900,
                visibleItems = listOf(
                    ChatScrollbarVisibleItem(0, 0, 200),
                    ChatScrollbarVisibleItem(1, 200, 300),
                ),
                trackHeightPx = 600f,
                minThumbHeightPx = 40f,
            ),
        )
        val first = computeChatScrollbarMetrics(
            totalItemsCount = 50,
            viewportHeightPx = 800,
            visibleItems = listOf(
                ChatScrollbarVisibleItem(8, -10, 90),
                ChatScrollbarVisibleItem(9, 80, 90),
            ),
            trackHeightPx = 600f,
            minThumbHeightPx = 40f,
            maxThumbHeightPx = 96f,
        )
        val tall = computeChatScrollbarMetrics(
            totalItemsCount = 50,
            viewportHeightPx = 800,
            visibleItems = listOf(
                ChatScrollbarVisibleItem(10, -200, 1800),
            ),
            trackHeightPx = 600f,
            minThumbHeightPx = 40f,
            maxThumbHeightPx = 96f,
        )
        val deeper = computeChatScrollbarMetrics(
            totalItemsCount = 50,
            viewportHeightPx = 800,
            visibleItems = listOf(
                ChatScrollbarVisibleItem(10, -700, 1800),
            ),
            trackHeightPx = 600f,
            minThumbHeightPx = 40f,
            maxThumbHeightPx = 96f,
        )
        assertNotNull(first)
        assertNotNull(tall)
        assertNotNull(deeper)
        assertEquals(first.thumbHeightPx, tall.thumbHeightPx)
        assertEquals(tall.thumbHeightPx, deeper.thumbHeightPx)
        assertTrue(tall.progress > first.progress)
        assertTrue(deeper.progress > tall.progress)
    }

    @Test
    fun blockPickerSplitsMarkdownParagraphsAndCodeAndClampsCopyCardBounds() {
        val message = ChatMessage(
            id = "m1",
            author = bot,
            parts = listOf(
                MessagePart.Text(
                    value = "Intro paragraph.\n\n```kotlin\nval x = 1\n```\n\nClosing note.",
                    format = TextFormat.MARKDOWN,
                ),
            ),
        )
        val blocks = splitMessageSelectionBlocks(message)
        assertEquals(3, blocks.size)
        assertEquals(ChatTextSelectionBlockKind.CODE, blocks[1].kind)
        assertTrue(shouldUseBlockPickerSheet(ChatTextSelectionMode.AUTO, "short", blocks))
        assertFalse(shouldUseBlockPickerSheet(ChatTextSelectionMode.NATIVE_HANDLE, "short", blocks))

        var sel = ChatTextBlockSelection().tap(0, blocks.size)
        sel = sel.tap(2, blocks.size)
        assertEquals("Intro paragraph.\n\nval x = 1\n\nClosing note.", extractSelectedBlockText(blocks, sel))

        val clamped = chatSelectionCopyCardBoundsPx(
            anchorXPx = 180f,
            anchorTopPx = 1200f,
            anchorHeightPx = 900f,
            containerWidthPx = 400f,
            containerHeightPx = 600f,
            density = 1f,
            topSafeInsetDp = 40f,
        )
        assertTrue(clamped.topPx >= 48f)
        assertTrue(clamped.bottomPx <= 592f)
    }

    @Test
    fun markdownThemeAdaptsCodeAndTableSurfacesInDarkMode() {
        val darkTheme = ChatTheme(
            backgroundColor = 0xFF11141A,
            incomingTextColor = 0xFFF1F5F9,
            outgoingTextColor = 0xFFFFFFFF,
        )
        val lightTheme = ChatTheme.Default
        assertTrue(isChatMarkdownDarkSurface(darkTheme, isMine = false))
        assertFalse(isChatMarkdownDarkSurface(lightTheme, isMine = false))
        val darkStyle = chatMarkdownStyle(darkTheme, isMine = false)
        val lightStyle = chatMarkdownStyle(lightTheme, isMine = false)
        assertNotEquals(lightStyle.colors.codeBackground, darkStyle.colors.codeBackground)
        assertNotEquals(lightStyle.colors.tableBackground, darkStyle.colors.tableBackground)
    }

    @Test
    fun timelineGrouperCollapsesHistoricalBoundaryRunAndSurfacesTrailingReasoning() {
        val records = listOf(
            AgentCardRecord(
                recordId = "old-tool",
                kind = AgentCardKind.TOOL_CALL,
                position = 1L,
                runId = "run-old",
                title = "read",
            ),
            AgentCardRecord(
                recordId = "latest-run",
                kind = AgentCardKind.RUN,
                position = 2L,
                runId = "run-latest",
                runState = AgentRunState.ENDED,
                runOutcome = AgentRunOutcome.COMPLETED,
            ),
            AgentCardRecord(
                recordId = "latest-tool",
                kind = AgentCardKind.TOOL_CALL,
                position = 3L,
                runId = "run-latest",
                title = "grep",
            ),
            AgentCardRecord(
                recordId = "latest-reasoning",
                kind = AgentCardKind.REASONING,
                position = 4L,
                runId = "run-latest",
                body = "Final conclusion inside reasoning.",
            ),
        )
        val timeline = AgentRunTimelineGrouper.group(
            records = records,
            activeRunId = null,
            lastRunId = "run-latest",
            strings = AgentStrings.Default,
        )
        val oldGroup = timeline.groups.first { it.groupId == "run-old" }
        assertTrue(oldGroup.autoCollapsed)
        assertFalse(oldGroup.isExpanded)

        val latestGroup = timeline.groups.first { it.groupId == "run-latest" }
        assertEquals("latest-reasoning", latestGroup.processRecords.first().recordId)
        assertEquals(AgentStrings.Default.reasoningOnlyHint, latestGroup.processHint)
    }
}
