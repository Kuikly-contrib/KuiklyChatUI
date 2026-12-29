package com.tencent.kuiklybase.chat.compose.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentCompactProcessPresentationTest {
    private fun toolRecord(
        id: String,
        name: String,
        category: AgentToolCategory? = null,
        status: AgentToolStatus = AgentToolStatus.COMPLETED,
        input: String? = null,
        inputSummary: String? = null,
        output: String? = null,
        error: String? = null,
        toolCallId: String? = null,
        streaming: Boolean = false,
        complete: Boolean = status in setOf(AgentToolStatus.COMPLETED, AgentToolStatus.FAILED, AgentToolStatus.CANCELLED),
    ) = AgentCardRecord(
        recordId = id,
        revision = 1,
        position = 1,
        kind = AgentCardKind.TOOL_CALL,
        title = name,
        toolCallId = toolCallId,
        toolName = name,
        category = category,
        status = status,
        input = input,
        inputSummary = inputSummary,
        output = output,
        error = error,
        streaming = streaming,
        complete = complete,
    )

    private fun reasoningRecord(
        id: String,
        body: String,
        streaming: Boolean = false,
    ) = AgentCardRecord(
        recordId = id,
        revision = 1,
        position = 1,
        kind = AgentCardKind.REASONING,
        body = body,
        streaming = streaming,
        complete = !streaming,
    )

    @Test
    fun classifiesToolsRanksActivitiesAndComposesDoneTitle() {
        assertEquals(AgentProcessActivity.READ, classifyAgentRecordActivity(toolRecord("1", "Read")))
        assertEquals(AgentProcessActivity.READ_IMAGE, classifyAgentRecordActivity(toolRecord("1", "read_image")))
        assertEquals(AgentProcessActivity.SEARCH, classifyAgentRecordActivity(toolRecord("1", "grep")))
        assertEquals(AgentProcessActivity.SEARCH, classifyAgentRecordActivity(toolRecord("1", "subagent_inspect")))
        assertEquals(AgentProcessActivity.WRITE, classifyAgentRecordActivity(toolRecord("1", "write")))
        assertEquals(AgentProcessActivity.EDIT, classifyAgentRecordActivity(toolRecord("1", "apply_patch")))
        assertEquals(AgentProcessActivity.COMMANDS, classifyAgentRecordActivity(toolRecord("1", "exec_command")))
        assertEquals(AgentProcessActivity.CODE, classifyAgentRecordActivity(toolRecord("1", "run_code")))
        assertEquals(AgentProcessActivity.WEB_SEARCH, classifyAgentRecordActivity(toolRecord("1", "web_search")))
        assertEquals(AgentProcessActivity.WEB_FETCH, classifyAgentRecordActivity(toolRecord("1", "web_fetch")))
        assertEquals(AgentProcessActivity.SUBAGENTS, classifyAgentRecordActivity(toolRecord("1", "Task")))
        assertEquals(AgentProcessActivity.PLAN, classifyAgentRecordActivity(toolRecord("1", "todo_write")))
        assertEquals(AgentProcessActivity.QUESTIONS, classifyAgentRecordActivity(toolRecord("1", "ask_user_question")))
        assertNull(classifyAgentRecordActivity(reasoningRecord("r1", "thinking")))

        assertEquals("已完成分析", composeAgentDoneTitle(emptyList()))
        assertEquals("已读取文件并搜索代码", composeAgentDoneTitle(listOf(AgentProcessActivity.READ, AgentProcessActivity.SEARCH)))
        assertEquals(
            "执行了命令，已写入文件，已读取文件等",
            composeAgentDoneTitle(
                listOf(
                    AgentProcessActivity.COMMANDS,
                    AgentProcessActivity.WRITE,
                    AgentProcessActivity.READ,
                    AgentProcessActivity.SEARCH,
                ),
            ),
        )
        val records = listOf(
            toolRecord("t1", "bash", toolCallId = "c1"),
            toolRecord("t1-dup", "bash", toolCallId = "c1"),
            toolRecord("t2", "read", toolCallId = "c2"),
            toolRecord("t3", "read", toolCallId = "c3"),
            toolRecord("t4", "grep", toolCallId = "c4"),
        )
        assertEquals(
            listOf(AgentProcessActivity.READ, AgentProcessActivity.COMMANDS, AgentProcessActivity.SEARCH),
            rankAgentGroupActivities(records),
        )
    }

    @Test
    fun extractsToolDetailAndHandlesPathologicalPayloadsLinearly() {
        val shell = toolRecord("t1", "exec_command", input = """{"command":"pnpm test","description":"Run focused tests"}""")
        assertEquals("Run focused tests", extractAgentToolLiveDetail(shell))

        val read = toolRecord("t2", "read", input = """{"path":"fallback.ts","file_path":"src/app.ts"}""")
        assertEquals("src/app.ts", extractAgentToolLiveDetail(read))

        val question = toolRecord(
            "t3",
            "request_user_input",
            input = """{"questions":[{"header":"Scope","question":"Which package?"}]}""",
        )
        assertEquals("Which package?", extractAgentToolLiveDetail(question))

        val longEscaped = "a\\\\".repeat(12_000)
        val truncated = toolRecord("t4", "write", input = """{"file_path":"src/Big.kt","content":"$longEscaped""")
        assertEquals("src/Big.kt", extractAgentToolLiveDetail(truncated))

        val hugeReasoning = "line\n" + " ".repeat(40_000) + "\n\n**Final step** done"
        val (idx, para) = extractAgentLiveReasoningParagraph(hugeReasoning)
        assertTrue(idx > 0)
        assertEquals("Final step done", para)
    }

    @Test
    fun buildsActiveIntermediateAndEndedGroupHeadersCorrectly() {
        val runningTool = toolRecord("t1", "bash", status = AgentToolStatus.RUNNING, streaming = true, input = """{"command":"git status"}""")
        val activeGroup = AgentDisplayGroup(
            groupId = "run-1",
            runId = "run-1",
            state = AgentDisplayRunState.ACTIVE,
            processRecords = listOf(reasoningRecord("r1", "**First**\n\n**Second** step", streaming = true), runningTool),
        )
        val activeHeader = buildAgentCompactGroupHeader(activeGroup)
        assertTrue(activeHeader.isActive)
        assertEquals(AgentProcessActivity.COMMANDS, activeHeader.activity)
        assertEquals("正在运行命令", activeHeader.rollingStatus?.label)
        assertEquals("git status", activeHeader.rollingStatus?.detail)

        val intermediate = buildAgentCompactGroupHeader(
            AgentDisplayGroup(
                groupId = "run-1#seg-0",
                runId = "run-1",
                state = AgentDisplayRunState.ENDED,
                outcome = AgentRunOutcome.COMPLETED,
                processRecords = listOf(toolRecord("t1", "bash")),
                isIntermediateSegment = true,
            ),
        )
        assertFalse(intermediate.isActive)
        assertEquals("执行了命令", intermediate.collapsedDoneTitle)
        assertNull(intermediate.trailingNote)

        val ended = buildAgentCompactGroupHeader(
            AgentDisplayGroup(
                groupId = "run-done",
                runId = "run-done",
                state = AgentDisplayRunState.ENDED,
                outcome = AgentRunOutcome.COMPLETED,
                processRecords = listOf(toolRecord("t1", "bash")),
            ),
        )
        assertFalse(ended.isActive)
        assertEquals("已完成", ended.collapsedDoneTitle)
        assertEquals("执行了命令", ended.trailingNote)

        val reasoning1 = buildAgentCompactGroupHeader(
            activeGroup.copy(processRecords = listOf(reasoningRecord("r1", "**One** a", streaming = true))),
        ).rollingStatus!!
        val reasoning2 = buildAgentCompactGroupHeader(
            activeGroup.copy(processRecords = listOf(reasoningRecord("r1", "**One** a\n\n**Two** b", streaming = true))),
        ).rollingStatus!!
        assertNotEquals(reasoning1.rollKey, reasoning2.rollKey)
    }

    @Test
    fun buildsCompactRowsAndDecodesDshViewCardBodies() {
        val reasoningRow = buildAgentCompactProcessRow(
            reasoningRecord("r1", "**First**\n\n**Second**\nrest", streaming = true),
        )
        assertEquals("思考", reasoningRow.title)
        assertEquals("Second", reasoningRow.summary)

        val fileRow = buildAgentCompactProcessRow(
            AgentCardRecord(
                recordId = "fc1",
                kind = AgentCardKind.FILE_CHANGE,
                title = "src/App.kt",
                insertions = 12,
                deletions = 3,
                diff = "@@ -1 +1 @@",
            ),
        )
        assertEquals("编辑", fileRow.title)
        assertEquals(12, fileRow.insertions)
        assertEquals(3, fileRow.deletions)

        val terminalRecord = toolRecord(
            "t-term",
            "bash",
            output = """{"card":"terminal","output":"BUILD SUCCESSFUL"}""",
        )
        assertEquals("BUILD SUCCESSFUL", decodeAgentToolOutputBody(terminalRecord))

        val readRecord = toolRecord(
            "t-read",
            "read",
            output = """{"card":"read","lines":[{"number":10,"text":"val x = 1"}]}""",
        )
        assertEquals("10\tval x = 1", decodeAgentToolOutputBody(readRecord))

        assertTrue(
            isAgentCompactGroupExpanded(
                AgentDisplayGroup(groupId = "g1", runId = "r1", state = AgentDisplayRunState.ACTIVE),
                AgentRunFoldState(),
                expandWhileActive = true,
            ),
        )
        assertEquals(320f, computeAgentCompactPanelHeightDp(recordCount = 2, hasExpandedDetail = true))
    }
}
