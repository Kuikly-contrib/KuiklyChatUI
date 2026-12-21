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
    fun scrollbarMovesAtUniformPixelVelocityAcrossShortAndTallMessagesAndScalesWithViewHeight() {
        assertNull(
            computeChatScrollbarMetrics(
                totalItemsCount = 2,
                viewportHeightPx = 900,
                visibleItems = listOf(
                    ChatScrollbarVisibleItem(0, 0, 200, key = "m0"),
                    ChatScrollbarVisibleItem(1, 200, 300, key = "m1"),
                ),
                trackHeightPx = 600f,
                minThumbHeightPx = 40f,
            ),
        )

        // Build a mixed-height conversation: short 100px user bubbles and a tall 2400px AI reply.
        val heights = listOf(100, 100, 100, 2400, 100, 100, 100, 100)
        val keys = heights.indices.map { "msg-$it" }
        val totalHeight = heights.sum() // 3100px
        val viewport = 800
        val maxScroll = (totalHeight - viewport).toFloat() // 2300px
        val tracker = ChatScrollbarHeightTracker()
        // Seed measured heights as if the list has been scrolled through once.
        tracker.recordVisibleItems(
            heights.mapIndexed { idx, h -> ChatScrollbarVisibleItem(idx, 0, h, key = keys[idx]) },
            itemKeyAt = { keys.getOrNull(it) },
        )

        fun visibleAt(scrollY: Int): List<ChatScrollbarVisibleItem> {
            val out = mutableListOf<ChatScrollbarVisibleItem>()
            var top = -scrollY
            heights.forEachIndexed { idx, h ->
                val bottom = top + h
                if (bottom > 0 && top < viewport) {
                    out += ChatScrollbarVisibleItem(index = idx, offset = top, size = h, key = keys[idx])
                }
                top = bottom
            }
            return out
        }

        // Scroll 100px across short items (scrollY 0 -> 100) vs 100px inside the 2400px tall item (scrollY 800 -> 900).
        val at0 = tracker.compute(heights.size, viewport, visibleAt(0), 600f, 40f, 270f, itemKeyAt = { keys.getOrNull(it) })!!
        val at100 = tracker.compute(heights.size, viewport, visibleAt(100), 600f, 40f, 270f, itemKeyAt = { keys.getOrNull(it) })!!
        val at800 = tracker.compute(heights.size, viewport, visibleAt(800), 600f, 40f, 270f, itemKeyAt = { keys.getOrNull(it) })!!
        val at900 = tracker.compute(heights.size, viewport, visibleAt(900), 600f, 40f, 270f, itemKeyAt = { keys.getOrNull(it) })!!
        val atBottom = tracker.compute(heights.size, viewport, visibleAt(totalHeight - viewport), 600f, 40f, 270f, itemKeyAt = { keys.getOrNull(it) })!!

        assertEquals(0f, at0.progress, 0.0001f)
        assertEquals(1f, atBottom.progress, 0.0001f)
        val deltaShort = at100.progress - at0.progress
        val deltaTall = at900.progress - at800.progress
        val expectedStep = 100f / maxScroll
        assertEquals(expectedStep, deltaShort, 0.001f)
        assertEquals(expectedStep, deltaTall, 0.001f)
        assertEquals(deltaShort, deltaTall, 0.001f)

        // Thumb height reflects real total view height (shorter total view height -> taller thumb for the same item count).
        val shortListTracker = ChatScrollbarHeightTracker()
        val shortHeights = List(8) { 200 } // 1600px total -> viewport/total = 0.5 -> clamped to maxThumb 270
        shortListTracker.recordVisibleItems(
            shortHeights.mapIndexed { idx, h -> ChatScrollbarVisibleItem(idx, 0, h, key = "s-$idx") },
            itemKeyAt = { "s-$it" },
        )
        val shortThumb = shortListTracker.compute(
            totalItemsCount = 8,
            viewportHeightPx = 800,
            visibleItems = listOf(
                ChatScrollbarVisibleItem(0, 0, 200, key = "s-0"),
                ChatScrollbarVisibleItem(1, 200, 200, key = "s-1"),
                ChatScrollbarVisibleItem(2, 400, 200, key = "s-2"),
                ChatScrollbarVisibleItem(3, 600, 200, key = "s-3"),
            ),
            trackHeightPx = 600f,
            minThumbHeightPx = 40f,
            maxThumbHeightPx = 270f,
            itemKeyAt = { "s-$it" },
        )!!
        assertTrue(shortThumb.thumbHeightPx > at0.thumbHeightPx)

        // Scrolling UP into a previously unmeasured 2400px item stays strictly monotonic with zero backward jump.
        val discoveryTracker = ChatScrollbarHeightTracker(defaultItemHeightPx = 150f)
        val startBottom = discoveryTracker.compute(
            totalItemsCount = 20,
            viewportHeightPx = 800,
            visibleItems = listOf(
                ChatScrollbarVisibleItem(18, 0, 600, key = "d-18"),
                ChatScrollbarVisibleItem(19, 600, 200, key = "d-19"),
            ),
            trackHeightPx = 600f,
            minThumbHeightPx = 40f,
            itemKeyAt = { "d-$it" },
        )!!
        assertEquals(1f, startBottom.progress, 0.0001f)
        val discoverTallUp = discoveryTracker.compute(
            totalItemsCount = 20,
            viewportHeightPx = 800,
            visibleItems = listOf(
                ChatScrollbarVisibleItem(17, -2200, 2400, key = "d-17"),
                ChatScrollbarVisibleItem(18, 200, 600, key = "d-18"),
            ),
            trackHeightPx = 600f,
            minThumbHeightPx = 40f,
            itemKeyAt = { "d-$it" },
        )!!
        assertTrue(discoverTallUp.progress < startBottom.progress)
        val continueUpInsideTall = discoveryTracker.compute(
            totalItemsCount = 20,
            viewportHeightPx = 800,
            visibleItems = listOf(
                ChatScrollbarVisibleItem(17, -1800, 2400, key = "d-17"),
                ChatScrollbarVisibleItem(18, 600, 600, key = "d-18"),
            ),
            trackHeightPx = 600f,
            minThumbHeightPx = 40f,
            itemKeyAt = { "d-$it" },
        )!!
        assertTrue(continueUpInsideTall.progress < discoverTallUp.progress)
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
