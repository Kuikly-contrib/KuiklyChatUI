package com.tencent.kuiklybase.chat.compose.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentComponentsTest {

    @Test
    fun grouperMergesProcessCardsAndKeepsSubstantiveAnswerLast() {
        val records = listOf(
            AgentCardRecord(
                recordId = "r1-user",
                position = 1,
                kind = AgentCardKind.USER_MESSAGE,
                body = "hello",
            ),
            AgentCardRecord(
                recordId = "r1-think",
                position = 2,
                kind = AgentCardKind.REASONING,
                runId = "run-1",
                body = "thinking...",
                createdAtMs = 1000L,
            ),
            AgentCardRecord(
                recordId = "r1-tool",
                position = 3,
                kind = AgentCardKind.TOOL_CALL,
                runId = "run-1",
                title = "shell",
                status = AgentToolStatus.COMPLETED,
                createdAtMs = 2000L,
            ),
            AgentCardRecord(
                recordId = "r1-ans",
                position = 4,
                kind = AgentCardKind.ASSISTANT_MESSAGE,
                runId = "run-1",
                body = "Final answer here",
                updatedAtMs = 5000L,
            ),
        )

        val grouped = AgentRunTimelineGrouper.group(
            records = records,
            foldState = AgentRunFoldState(),
            hasSubstantiveAssistantContent = { it.body.isNotBlank() },
        )

        assertEquals(1, grouped.groups.size)
        val group = grouped.groups[0]
        assertEquals(2, group.processRecords.size)
        assertEquals("r1-ans", group.finalAnswerRecordId)
        assertEquals(1, group.toolCallCount)
        assertEquals(1, group.reasoningCount)
        assertEquals(4000L, group.durationMs)

        val userRow = grouped.rows[0] as AgentTimelineDisplayRow.UserMessageRow
        assertEquals("r1-user", userRow.record.recordId)
        assertTrue(grouped.rows.any { it is AgentTimelineDisplayRow.AnswerMessageRow && it.record.recordId == "r1-ans" && it.isFinal })
    }

    @Test
    fun grouperToggleFoldUpdatesExpandedAndCollapsedSets() {
        val initial = AgentRunFoldState()
        val expanded = AgentRunTimelineGrouper.toggleFold(initial, "run-1", currentlyExpanded = false)
        assertTrue("run-1" in expanded.manuallyExpandedRuns)
        assertFalse("run-1" in expanded.manuallyCollapsedRuns)

        val collapsed = AgentRunTimelineGrouper.toggleFold(expanded, "run-1", currentlyExpanded = true)
        assertFalse("run-1" in collapsed.manuallyExpandedRuns)
        assertTrue("run-1" in collapsed.manuallyCollapsedRuns)
    }

    @Test
    fun timelineReducerTogglesStateAndDrafts() {
        var state = AgentCardTimelineState()
        state = AgentCardTimelineStateReducer.toggleExpanded(state, "c1")
        assertTrue("c1" in state.expanded)
        state = AgentCardTimelineStateReducer.toggleExpanded(state, "c1")
        assertFalse("c1" in state.expanded)

        state = AgentCardTimelineStateReducer.toggleBodyExpanded(state, "c1")
        assertTrue("c1" in state.expandedBodies)

        state = AgentCardTimelineStateReducer.toggleJsonNode(state, "node-1")
        assertTrue("node-1" in state.expandedJsonNodes)

        val draft = AgentQuestionDraftState(selected = mapOf("q1" to setOf("o1")))
        state = AgentCardTimelineStateReducer.setQuestionDraft(state, "c2", draft)
        assertNotNull(state.drafts["c2"])
        state = AgentCardTimelineStateReducer.clearQuestionDraft(state, "c2")
        assertNull(state.drafts["c2"])
    }

    @Test
    fun agentStringsFormatsPlaceholders() {
        val s = AgentStrings.Default
        assertEquals("3 次工具调用", s.toolCallsMetricFormat(3))
        assertEquals("2 分 5 秒", s.minutesSecondsFormat(2L, 5L))
    }
}
