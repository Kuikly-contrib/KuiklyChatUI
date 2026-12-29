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

    @Test
    fun historicalCollapseRequiresKnownLatestRunIdAndPreservesIncompleteLatestRun() {
        val incompleteRecords = listOf(
            AgentCardRecord(recordId = "u1", position = 1, kind = AgentCardKind.USER_MESSAGE, body = "hi"),
            AgentCardRecord(
                recordId = "run-1-rec",
                position = 2,
                kind = AgentCardKind.RUN,
                runId = "run-1",
                runState = AgentRunState.ENDED,
                runOutcome = AgentRunOutcome.COMPLETED,
            ),
            AgentCardRecord(
                recordId = "t1",
                position = 3,
                kind = AgentCardKind.TOOL_CALL,
                runId = "run-1",
                title = "Read",
                status = AgentToolStatus.COMPLETED,
            ),
            AgentCardRecord(
                recordId = "a1",
                position = 4,
                kind = AgentCardKind.ASSISTANT_MESSAGE,
                runId = "run-1",
                body = "partial",
                complete = false,
            ),
        )
        // Without lastRunId, an incomplete run must stay expanded (must NOT be force-collapsed).
        val withoutLast = AgentRunTimelineGrouper.group(incompleteRecords)
        assertFalse(withoutLast.groups.single().autoCollapsed)
        assertTrue(withoutLast.groups.single().isExpanded)

        // With a newer lastRunId known, an older run missing an end record collapses by default.
        val oldBoundary = listOf(
            AgentCardRecord(recordId = "u1", position = 1, kind = AgentCardKind.USER_MESSAGE, body = "hi"),
            AgentCardRecord(
                recordId = "t1",
                position = 2,
                kind = AgentCardKind.TOOL_CALL,
                runId = "run-old",
                title = "Read",
                status = AgentToolStatus.COMPLETED,
            ),
        )
        val withNewerLast = AgentRunTimelineGrouper.group(
            records = oldBoundary,
            activeRunId = "run-active",
            lastRunId = "run-latest",
        )
        assertTrue(withNewerLast.groups.single().autoCollapsed)
        assertFalse(withNewerLast.groups.single().isExpanded)
    }

    @Test
    fun trailingReasoningSurfacesToIndexZeroAndStaysInVisibleWindow() {
        val records = buildList {
            add(AgentCardRecord(recordId = "u1", position = 1, kind = AgentCardKind.USER_MESSAGE, body = "go"))
            add(
                AgentCardRecord(
                    recordId = "run-rec",
                    position = 2,
                    kind = AgentCardKind.RUN,
                    runId = "run-1",
                    runState = AgentRunState.ENDED,
                    runOutcome = AgentRunOutcome.COMPLETED,
                ),
            )
            repeat(18) { i ->
                add(
                    AgentCardRecord(
                        recordId = "t-$i",
                        position = (10 + i).toLong(),
                        kind = AgentCardKind.TOOL_CALL,
                        runId = "run-1",
                        title = "Bash",
                        status = AgentToolStatus.COMPLETED,
                    ),
                )
            }
            add(
                AgentCardRecord(
                    recordId = "r-conclusion",
                    position = 50,
                    kind = AgentCardKind.REASONING,
                    runId = "run-1",
                    body = "Final conclusion inside reasoning",
                ),
            )
        }
        val grouped = AgentRunTimelineGrouper.group(records)
        val group = grouped.groups.single()
        assertEquals("r-conclusion", group.processRecords.first().recordId)
        assertEquals(AgentStrings.Default.reasoningOnlyHint, group.processHint)
        assertFalse(group.autoCollapsed)
        assertTrue(group.isExpanded)
        val visibleRows = grouped.rows.filterIsInstance<AgentTimelineDisplayRow.ProcessRecordRow>()
        assertEquals(AgentRunTimelineGrouper.INITIAL_VISIBLE_PROCESS_ITEMS, visibleRows.size)
        assertEquals("r-conclusion", visibleRows.first().record.recordId)
    }

    @Test
    fun cleanAgentToolSummaryHandlesCompletePartialAndLargeEscapedJsonLinearly() {
        assertEquals(
            "git status",
            cleanAgentToolSummary(null, """{"command":"/bin/zsh -lc \"git status\""}"""),
        )
        assertEquals(
            """echo "hello" && ls""",
            cleanAgentToolSummary(null, """{"command":"echo \"hello\" && ls"""),
        )
        // Pathological unclosed JSON with tens of thousands of escaped quotes/backslashes
        // that previously triggered catastrophic backtracking in Kotlin/Native Regex.find.
        val repeatedEscapes = """\"\\""".repeat(15_000)
        val pathological = """{"command":"git diff --stat $repeatedEscapes"""
        val summary = cleanAgentToolSummary(null, pathological)
        assertTrue(summary.startsWith("git diff --stat"))
        assertTrue(summary.length <= 256)
    }
}
