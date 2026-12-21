package com.tencent.kuiklybase.chat.compose.agent

/**
 * Surfaces a trailing non-blank reasoning block when a completed run has no final assistant answer,
 * placing it at index 0 of [AgentDisplayGroup.processRecords] with an explanatory [AgentDisplayGroup.processHint].
 */
internal fun AgentDisplayGroup.surfaceTrailingReasoning(strings: AgentStrings): AgentDisplayGroup {
    if (state != AgentDisplayRunState.ENDED || finalAnswerRecordId != null || warning != null) return this
    val last = processRecords.lastOrNull() ?: return this
    if (last.kind != AgentCardKind.REASONING || last.body.isBlank()) return this
    val lastProcess = processRecords.indexOfLast {
        it.kind == AgentCardKind.REASONING ||
            it.kind == AgentCardKind.TOOL_CALL ||
            it.kind == AgentCardKind.FILE_CHANGE ||
            it.kind == AgentCardKind.PLAN
    }
    if (lastProcess >= 0 && processRecords.subList(lastProcess + 1, processRecords.size)
            .any { it.kind == AgentCardKind.ASSISTANT_MESSAGE }
    ) {
        return this
    }
    val surfaced = processRecords.toMutableList().also { ordered ->
        ordered.removeAt(ordered.lastIndex)
        ordered.add(0, last)
    }
    return copy(processRecords = surfaced, processHint = strings.reasoningOnlyHint)
}

/**
 * Historical runs loaded on pagination boundaries may temporarily lack a terminal run record or
 * final answer. When clearly not the active or latest run and free of abnormal warnings/pending
 * interactions, collapse them initially so subsequent pages do not jolt from expanded to collapsed.
 */
internal fun AgentDisplayGroup.enforceHistoricalCollapse(
    allRecords: List<AgentCardRecord>,
    activeRunId: String?,
    lastRunId: String?,
    foldState: AgentRunFoldState,
): AgentDisplayGroup {
    if (autoCollapsed || processRecords.isEmpty()) return this
    if (foldState.viewMode == AgentFoldViewMode.VERBOSE) return this
    if (state == AgentDisplayRunState.ACTIVE || warning != null || observationLost || cancelRequested) return this
    if (lastRunId.isNullOrBlank()) return this
    val rid = runId?.takeIf { it.isNotBlank() } ?: return this
    if (rid == activeRunId || rid == lastRunId) return this
    val abnormal = outcome in setOf(
        AgentRunOutcome.FAILED,
        AgentRunOutcome.CANCELLED,
        AgentRunOutcome.INTERRUPTED,
        AgentRunOutcome.UNKNOWN,
    )
    if (abnormal) return this
    val hasPending = allRecords.any { rec ->
        rec.runId == rid &&
            rec.kind == AgentCardKind.INTERACTION &&
            rec.interaction?.state in setOf(AgentInteractionState.PENDING, AgentInteractionState.CONTINUED)
    }
    if (hasPending) return this
    val isExpanded = when {
        groupId in foldState.manuallyExpandedRuns -> true
        groupId in foldState.manuallyCollapsedRuns -> false
        else -> false
    }
    return copy(autoCollapsed = true, isExpanded = isExpanded)
}
