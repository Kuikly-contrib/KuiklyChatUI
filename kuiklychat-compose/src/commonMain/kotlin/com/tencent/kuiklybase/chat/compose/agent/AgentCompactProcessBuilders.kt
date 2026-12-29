package com.tencent.kuiklybase.chat.compose.agent

public fun buildAgentCompactGroupHeader(group: AgentDisplayGroup): AgentCompactHeaderModel {
    val ranked = rankAgentGroupActivities(group.processRecords)
    val isActive = group.state == AgentDisplayRunState.ACTIVE || (
        group.state != AgentDisplayRunState.ENDED && group.processRecords.any {
            it.streaming || it.status == AgentToolStatus.RUNNING || it.status == AgentToolStatus.PENDING
        }
    )
    val trailingNote = group.warning ?: group.processHint
    val isErrorNote = group.outcome == AgentRunOutcome.FAILED
    val isWarningNote = group.warning != null && !isErrorNote

    if (!isActive) {
        if (group.isIntermediateSegment) {
            val title = composeAgentDoneTitle(ranked)
            return AgentCompactHeaderModel(
                isActive = false,
                activity = ranked.firstOrNull() ?: AgentProcessActivity.THINKING,
                expandedTitle = title,
                collapsedDoneTitle = title,
                rollingStatus = null,
                trailingNote = null,
                isErrorNote = false,
                isWarningNote = false,
            )
        }
        val doneActivitySummary = if (ranked.isNotEmpty()) composeAgentDoneTitle(ranked) else null
        val isNormalCompleted = group.warning == null &&
            (group.outcome == AgentRunOutcome.COMPLETED || group.outcome == null)
        val title = if (isNormalCompleted) {
            "已完成"
        } else {
            when {
                group.outcome == AgentRunOutcome.FAILED -> "运行失败"
                group.outcome == AgentRunOutcome.CANCELLED -> "运行已取消"
                group.outcome == AgentRunOutcome.INTERRUPTED -> "运行已中断"
                group.observationLost -> "观测中断"
                group.cancelRequested -> "已请求取消"
                group.outcome == AgentRunOutcome.UNKNOWN -> "结果未知"
                else -> group.warning ?: "已完成"
            }
        }
        val resolvedNote = if (isNormalCompleted) {
            group.processHint ?: doneActivitySummary
        } else {
            if (group.warning != null && group.warning != title) group.warning else doneActivitySummary
        }
        return AgentCompactHeaderModel(
            isActive = false,
            activity = ranked.firstOrNull() ?: AgentProcessActivity.THINKING,
            expandedTitle = title,
            collapsedDoneTitle = title,
            rollingStatus = null,
            trailingNote = resolvedNote,
            isErrorNote = isErrorNote,
            isWarningNote = isWarningNote,
        )
    }

    val liveReasoningIndex = group.processRecords.indexOfLast {
        it.kind == AgentCardKind.REASONING && it.streaming && !it.complete && it.body.isNotBlank()
    }
    val liveReasoning = group.processRecords.getOrNull(liveReasoningIndex)

    val runningToolIndex = group.processRecords.indexOfLast {
        it.kind == AgentCardKind.TOOL_CALL &&
            (it.status == AgentToolStatus.RUNNING || (it.streaming && it.status != AgentToolStatus.PENDING))
    }
    val runningTool = group.processRecords.getOrNull(runningToolIndex)
    if (runningTool != null && runningToolIndex >= liveReasoningIndex) {
        val act = classifyAgentRecordActivity(runningTool) ?: AgentProcessActivity.TOOLS
        val label = act.runningLabel
        val rolling = AgentRollingStatus(
            rollKey = "tool:${runningTool.recordId}:${act.name}",
            activity = act,
            label = label,
            detail = extractAgentToolLiveDetail(runningTool),
        )
        return AgentCompactHeaderModel(true, act, label, "已完成", rolling, trailingNote, isErrorNote, isWarningNote)
    }

    val pendingTool = group.processRecords.lastOrNull {
        it.kind == AgentCardKind.TOOL_CALL && it.status == AgentToolStatus.PENDING
    }
    if (pendingTool != null) {
        val (paraIdx, detail) = liveReasoning?.let { extractAgentLiveReasoningParagraph(it.body) } ?: (-1 to "")
        val rollKey = if (liveReasoning != null) {
            "pending-think:${liveReasoning.recordId}:$paraIdx"
        } else {
            "pending:${pendingTool.recordId}"
        }
        val rolling = AgentRollingStatus(rollKey, AgentProcessActivity.THINKING, "思考中", detail)
        return AgentCompactHeaderModel(true, AgentProcessActivity.THINKING, "思考中", "已完成", rolling, trailingNote, isErrorNote, isWarningNote)
    }

    val rankedKey = ranked.joinToString(",") { it.name }
    val thinkingLabel = if (ranked.isEmpty()) {
        AgentProcessActivity.THINKING.runningLabel
    } else {
        "${composeAgentDoneTitle(ranked)}，正在思考下一步"
    }
    val rolling = if (liveReasoning != null) {
        val (paraIdx, detail) = extractAgentLiveReasoningParagraph(liveReasoning.body)
        AgentRollingStatus("think:$rankedKey:${liveReasoning.recordId}:$paraIdx", AgentProcessActivity.THINKING, thinkingLabel, detail)
    } else {
        AgentRollingStatus("idle:$rankedKey:${group.processRecords.lastOrNull()?.recordId.orEmpty()}", AgentProcessActivity.THINKING, thinkingLabel, "")
    }
    return AgentCompactHeaderModel(true, AgentProcessActivity.THINKING, thinkingLabel, "已完成", rolling, trailingNote, isErrorNote, isWarningNote)
}

public fun buildAgentCompactProcessRow(record: AgentCardRecord): AgentCompactRowModel {
    val isRunning = record.streaming || record.status == AgentToolStatus.RUNNING || record.status == AgentToolStatus.PENDING
    val isError = record.status == AgentToolStatus.FAILED || (record.kind == AgentCardKind.NOTICE && record.level == "error")
    val isStopped = record.status == AgentToolStatus.CANCELLED
    val hasTruncated = record.incomplete || record.oversized

    return when (record.kind) {
        AgentCardKind.REASONING -> AgentCompactRowModel(
            recordId = record.recordId,
            activity = AgentProcessActivity.THINKING,
            title = "思考",
            summary = extractAgentRowReasoningPreview(record.body, record.streaming),
            isRunning = isRunning,
            expandable = record.body.isNotBlank() || hasTruncated,
        )
        AgentCardKind.TOOL_CALL -> {
            val activity = classifyAgentRecordActivity(record) ?: AgentProcessActivity.TOOLS
            val summary = if (isError && !record.error.isNullOrBlank()) {
                normalizeAgentDetail(firstNonBlankLineLinear(record.error))
            } else {
                extractAgentToolLiveDetail(record)
            }
            val expandable = !record.input.isNullOrBlank() || !record.output.isNullOrBlank() ||
                !record.diff.isNullOrBlank() || !record.error.isNullOrBlank() || hasTruncated
            AgentCompactRowModel(
                recordId = record.recordId,
                activity = activity,
                title = compactToolRowTitle(record, activity),
                summary = summary,
                insertions = record.insertions,
                deletions = record.deletions,
                isRunning = isRunning,
                isError = isError,
                isStopped = isStopped,
                expandable = expandable,
            )
        }
        AgentCardKind.FILE_CHANGE -> AgentCompactRowModel(
            recordId = record.recordId,
            activity = AgentProcessActivity.EDIT,
            title = "编辑",
            summary = normalizeAgentDetail(record.title.ifBlank { "文件变更" }),
            insertions = record.insertions,
            deletions = record.deletions,
            isRunning = isRunning,
            expandable = !record.diff.isNullOrBlank() || record.body.isNotBlank() || hasTruncated,
        )
        AgentCardKind.PLAN -> {
            val entries = record.planEntries
            val done = entries.count { it.status == AgentPlanEntryStatus.COMPLETED }
            val activeText = entries.firstOrNull { it.status == AgentPlanEntryStatus.IN_PROGRESS }?.text.orEmpty()
            val summary = if (entries.isNotEmpty()) {
                val base = "$done/${entries.size} 已完成"
                if (activeText.isNotBlank()) normalizeAgentDetail("$base · $activeText") else base
            } else {
                normalizeAgentDetail(firstNonBlankLineLinear(record.body))
            }
            AgentCompactRowModel(
                recordId = record.recordId,
                activity = AgentProcessActivity.PLAN,
                title = "计划",
                summary = summary,
                isRunning = isRunning,
                expandable = entries.isNotEmpty() || record.body.isNotBlank() || hasTruncated,
            )
        }
        AgentCardKind.ARTIFACT -> AgentCompactRowModel(
            recordId = record.recordId,
            activity = AgentProcessActivity.TOOLS,
            title = "文件产物",
            summary = normalizeAgentDetail(record.title.ifBlank { record.body }),
            expandable = record.body.isNotBlank() || hasTruncated,
        )
        AgentCardKind.NOTICE -> AgentCompactRowModel(
            recordId = record.recordId,
            activity = AgentProcessActivity.CONTEXT,
            title = record.title.ifBlank { "通知" },
            summary = normalizeAgentDetail(firstNonBlankLineLinear(record.body)),
            isError = isError,
            isStopped = record.level == "warning",
            expandable = record.body.isNotBlank() || hasTruncated,
        )
        AgentCardKind.ASSISTANT_MESSAGE -> AgentCompactRowModel(
            recordId = record.recordId,
            activity = AgentProcessActivity.THINKING,
            title = "过程回复",
            summary = normalizeAgentDetail(firstNonBlankLineLinear(record.body)),
            isRunning = isRunning,
            expandable = record.body.isNotBlank() || hasTruncated,
        )
        else -> AgentCompactRowModel(
            recordId = record.recordId,
            activity = AgentProcessActivity.TOOLS,
            title = record.title.ifBlank { "过程" },
            summary = normalizeAgentDetail(firstNonBlankLineLinear(record.body)),
            isRunning = isRunning,
            isError = isError,
            isStopped = isStopped,
            expandable = record.body.isNotBlank() || hasTruncated,
        )
    }
}

private fun compactToolRowTitle(record: AgentCardRecord, activity: AgentProcessActivity): String {
    val name = (record.toolName ?: record.title).trim().lowercase()
    return when {
        name == "grep" -> "搜索文件内容"
        name == "glob" || name == "ls" -> "查找文件"
        name == "read_image" -> "读取图片"
        name == "write" -> "写入"
        name == "edit" || name == "apply_patch" || name == "multiedit" || name == "notebookedit" -> "编辑"
        name == "web_search" || name == "websearch" -> "网页搜索"
        name == "web_fetch" || name == "webfetch" -> "网页获取"
        record.category == AgentToolCategory.SKILL || name.contains("skill") -> "加载技能"
        else -> when (activity) {
            AgentProcessActivity.COMMANDS -> "运行命令"
            AgentProcessActivity.READ -> "读取"
            AgentProcessActivity.READ_IMAGE -> "读取图片"
            AgentProcessActivity.SEARCH -> "搜索"
            AgentProcessActivity.WRITE -> "写入"
            AgentProcessActivity.EDIT -> "编辑"
            AgentProcessActivity.CODE -> "运行代码"
            AgentProcessActivity.WEB_SEARCH -> "网页搜索"
            AgentProcessActivity.WEB_FETCH -> "网页获取"
            AgentProcessActivity.SUBAGENTS -> "子智能体"
            AgentProcessActivity.PLAN -> "计划"
            AgentProcessActivity.QUESTIONS -> "提问"
            AgentProcessActivity.CONTEXT -> "上下文"
            AgentProcessActivity.THINKING -> "思考"
            AgentProcessActivity.TOOLS -> record.toolName?.takeIf { it.isNotBlank() } ?: "工具调用"
        }
    }
}
