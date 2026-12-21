package com.tencent.kuiklybase.chat.compose.agent

/**
 * Pure reducer that groups Agent timeline records by `runId` and derives
 * auto-collapse / manual-expand states without mutating domain records.
 */
public object AgentRunTimelineGrouper {
    public const val INITIAL_VISIBLE_PROCESS_ITEMS: Int = 12
    public const val FOOTER_COLLAPSE_MIN_ITEMS: Int = 4

    public fun toggleFold(
        state: AgentRunFoldState,
        groupId: String,
        currentlyExpanded: Boolean,
    ): AgentRunFoldState = if (currentlyExpanded) {
        state.copy(
            manuallyCollapsedRuns = state.manuallyCollapsedRuns + groupId,
            manuallyExpandedRuns = state.manuallyExpandedRuns - groupId,
            expandedAllRuns = state.expandedAllRuns - groupId,
        )
    } else {
        state.copy(
            manuallyExpandedRuns = state.manuallyExpandedRuns + groupId,
            manuallyCollapsedRuns = state.manuallyCollapsedRuns - groupId,
        )
    }

    public fun expandAllProcessItems(
        state: AgentRunFoldState,
        groupId: String,
    ): AgentRunFoldState = state.copy(
        expandedAllRuns = state.expandedAllRuns + groupId,
    )

    public fun group(
        records: List<AgentCardRecord>,
        activeRunId: String? = null,
        lastRunId: String? = null,
        lastRunOutcome: String = "",
        foldState: AgentRunFoldState = AgentRunFoldState(),
        strings: AgentStrings = AgentStrings.Default,
        hasSubstantiveAssistantContent: (AgentCardRecord) -> Boolean = { it.body.isNotBlank() },
        normalizeBucketItems: (List<AgentCardRecord>) -> List<AgentCardRecord> = { it },
    ): AgentGroupedTimeline {
        if (records.isEmpty()) return AgentGroupedTimeline()

        val sorted = records.sortedWith(
            compareBy<AgentCardRecord> { if (it.position >= 0) 0 else 1 }
                .thenBy { if (it.position >= 0) it.position else Long.MAX_VALUE },
        )

        val runIdsWithItems = sorted.mapNotNullTo(hashSetOf()) { rec ->
            if (rec.kind != AgentCardKind.RUN && rec.kind != AgentCardKind.USER_MESSAGE) {
                rec.runId?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
        }

        val entries = mutableListOf<TimelineEntry>()
        val bucketsByRunId = linkedMapOf<String, MutableBucket>()
        val runMetaById = linkedMapOf<String, AgentCardRecord>()
        val pendingNotableRuns = mutableListOf<AgentCardRecord>()
        var openLegacyBucket: MutableBucket? = null

        fun materializeRunBucket(rec: AgentCardRecord, runId: String) {
            if (bucketsByRunId[runId] != null) return
            val bucket = MutableBucket(
                groupId = runId,
                runId = runId,
                startPosition = rec.position,
                runRecord = rec,
            )
            bucketsByRunId[runId] = bucket
            entries += TimelineEntry.RunBucket(bucket)
        }

        for (rec in sorted) {
            if (rec.kind == AgentCardKind.USER_MESSAGE) {
                openLegacyBucket = null
                entries += TimelineEntry.UserMessage(rec)
                if (pendingNotableRuns.isNotEmpty()) {
                    pendingNotableRuns.forEach { pendingRun ->
                        pendingRun.runId?.trim()?.takeIf { it.isNotEmpty() }?.let { pendingRunId ->
                            materializeRunBucket(pendingRun, pendingRunId)
                        }
                    }
                    pendingNotableRuns.clear()
                }
                continue
            }

            val runId = rec.runId?.trim()?.takeIf { it.isNotEmpty() }
            if (rec.kind == AgentCardKind.RUN && runId != null) {
                runMetaById[runId] = rec
                bucketsByRunId[runId]?.runRecord = rec
                val hasNotableRunState = rec.observationLost ||
                    rec.cancelRequested ||
                    rec.runOutcome in setOf(
                        AgentRunOutcome.FAILED,
                        AgentRunOutcome.CANCELLED,
                        AgentRunOutcome.INTERRUPTED,
                        AgentRunOutcome.UNKNOWN,
                    )
                if (hasNotableRunState && bucketsByRunId[runId] == null && runId !in runIdsWithItems) {
                    if (entries.lastOrNull() is TimelineEntry.UserMessage) {
                        materializeRunBucket(rec, runId)
                    } else {
                        pendingNotableRuns += rec
                    }
                }
                continue
            }

            if (runId != null) {
                openLegacyBucket = null
                val bucket = bucketsByRunId.getOrPut(runId) {
                    MutableBucket(
                        groupId = runId,
                        runId = runId,
                        startPosition = rec.position,
                        runRecord = runMetaById[runId],
                    ).also { created -> entries += TimelineEntry.RunBucket(created) }
                }
                bucket.items += rec
            } else {
                val bucket = openLegacyBucket ?: MutableBucket(
                    groupId = "legacy.${rec.recordId}",
                    runId = null,
                    startPosition = rec.position,
                ).also { created ->
                    openLegacyBucket = created
                    entries += TimelineEntry.RunBucket(created)
                }
                if (rec.kind == AgentCardKind.RUN) bucket.runRecord = rec else bucket.items += rec
                // Key legacy buckets on their newest record so prepending older history ahead
                // of an imported run preserves the LazyColumn item key without flashing.
                bucket.groupId = "legacy.${bucket.items.lastOrNull()?.recordId ?: bucket.runRecord?.recordId ?: rec.recordId}"
            }
        }

        if (pendingNotableRuns.isNotEmpty()) {
            pendingNotableRuns.forEach { pendingRun ->
                pendingRun.runId?.trim()?.takeIf { it.isNotEmpty() }?.let { pendingRunId ->
                    materializeRunBucket(pendingRun, pendingRunId)
                }
            }
            pendingNotableRuns.clear()
        }

        val groups = mutableListOf<AgentDisplayGroup>()
        val rows = mutableListOf<AgentTimelineDisplayRow>()

        entries.forEachIndexed { index, entry ->
            when (entry) {
                is TimelineEntry.UserMessage -> rows += AgentTimelineDisplayRow.UserMessageRow(entry.record)
                is TimelineEntry.RunBucket -> {
                    val bucket = entry.bucket
                    val hasNextUserOrRun = entries.drop(index + 1).any { next ->
                        next is TimelineEntry.UserMessage || next is TimelineEntry.RunBucket
                    }
                    val runRecord = bucket.runRecord ?: bucket.runId?.let { runMetaById[it] }
                    val state = resolveRunState(bucket.runId, runRecord, activeRunId)
                    val outcome = runRecord?.runOutcome
                        ?: if (bucket.runId != null && bucket.runId == lastRunId) parseRunOutcome(lastRunOutcome) else null
                    val observationLost = runRecord?.observationLost == true
                    val cancelRequested = runRecord?.cancelRequested == true
                    val warning = resolveWarning(observationLost, state, outcome, runRecord, cancelRequested, strings)

                    val bucketItems = normalizeBucketItems(bucket.items)
                    val lastProcessStepIndex = bucketItems.indexOfLast { rec ->
                        rec.kind in setOf(
                            AgentCardKind.TOOL_CALL,
                            AgentCardKind.REASONING,
                            AgentCardKind.FILE_CHANGE,
                            AgentCardKind.PLAN,
                        )
                    }
                    val substantiveAssistantIds = bucketItems
                        .filter { rec ->
                            rec.kind == AgentCardKind.ASSISTANT_MESSAGE && (
                                rec.streaming || !rec.complete || rec.incomplete || rec.oversized ||
                                    hasSubstantiveAssistantContent(rec)
                                )
                        }
                        .mapTo(hashSetOf()) { it.recordId }
                    val latestTrailingAssistant = bucketItems
                        .drop(lastProcessStepIndex + 1)
                        .lastOrNull {
                            it.kind == AgentCardKind.ASSISTANT_MESSAGE && it.recordId in substantiveAssistantIds
                        }
                    val finalAnswerRecordId = latestTrailingAssistant?.takeIf { it.complete }?.recordId
                    val visibleAnswerIds = when (foldState.foldedReplies) {
                        AgentFoldedReplies.ALL -> substantiveAssistantIds
                        AgentFoldedReplies.FINAL -> setOfNotNull(latestTrailingAssistant?.recordId)
                    }

                    val hasPendingInteraction = bucketItems.any {
                        it.kind == AgentCardKind.INTERACTION &&
                            it.interaction?.state in setOf(AgentInteractionState.PENDING, AgentInteractionState.CONTINUED)
                    }

                    val processRecords = bucketItems.filter { rec ->
                        when (rec.kind) {
                            AgentCardKind.ASSISTANT_MESSAGE ->
                                rec.recordId in substantiveAssistantIds && rec.recordId !in visibleAnswerIds
                            AgentCardKind.ARTIFACT, AgentCardKind.INTERACTION, AgentCardKind.USER_MESSAGE, AgentCardKind.RUN -> false
                            else -> true
                        }
                    }
                    val answerRecords = bucketItems.filter { rec ->
                        (rec.kind == AgentCardKind.ASSISTANT_MESSAGE && rec.recordId in visibleAnswerIds) ||
                            rec.kind == AgentCardKind.ARTIFACT
                    }

                    val eligibleTiming = when (foldState.foldTiming) {
                        AgentFoldTiming.COMPLETION -> true
                        AgentFoldTiming.NEXT_INPUT -> hasNextUserOrRun
                    }
                    val hasAbnormalState = observationLost || cancelRequested || outcome in setOf(
                        AgentRunOutcome.FAILED, AgentRunOutcome.CANCELLED,
                        AgentRunOutcome.INTERRUPTED, AgentRunOutcome.UNKNOWN,
                    )
                    val isHistoricalSuperseded = hasNextUserOrRun && state != AgentDisplayRunState.ACTIVE
                    val autoCollapsed = processRecords.isNotEmpty() &&
                        !hasPendingInteraction &&
                        foldState.viewMode != AgentFoldViewMode.VERBOSE &&
                        (
                            (isHistoricalSuperseded && !hasAbnormalState) || (
                                state == AgentDisplayRunState.ENDED &&
                                    outcome == AgentRunOutcome.COMPLETED &&
                                    !hasAbnormalState &&
                                    finalAnswerRecordId != null &&
                                    eligibleTiming
                                )
                            )

                    val isExpanded = when {
                        bucket.groupId in foldState.manuallyExpandedRuns -> true
                        bucket.groupId in foldState.manuallyCollapsedRuns -> false
                        else -> !autoCollapsed
                    }

                    val startedAtMs = runRecord?.startedAtMs ?: runRecord?.createdAtMs
                        ?: bucket.items.mapNotNull { it.createdAtMs }.minOrNull()
                    val durationMs = resolveDurationMs(runRecord, bucket.items, startedAtMs)

                    val group = AgentDisplayGroup(
                        groupId = bucket.groupId,
                        runId = bucket.runId,
                        startPosition = bucket.startPosition,
                        state = state,
                        outcome = outcome,
                        observationLost = observationLost,
                        cancelRequested = cancelRequested,
                        processRecords = processRecords,
                        answerRecordIds = answerRecords.map { it.recordId },
                        finalAnswerRecordId = finalAnswerRecordId,
                        warning = warning,
                        autoCollapsed = autoCollapsed,
                        isExpanded = isExpanded,
                        toolCallCount = processRecords.count { it.kind == AgentCardKind.TOOL_CALL },
                        reasoningCount = processRecords.count { it.kind == AgentCardKind.REASONING },
                        fileChangeCount = processRecords.count { it.kind == AgentCardKind.FILE_CHANGE },
                        planCount = processRecords.count { it.kind == AgentCardKind.PLAN },
                        noticeCount = processRecords.count { it.kind == AgentCardKind.NOTICE },
                        startedAtMs = startedAtMs,
                        durationMs = durationMs,
                    )
                        .surfaceTrailingReasoning(strings)
                        .enforceHistoricalCollapse(
                            allRecords = sorted,
                            activeRunId = activeRunId,
                            lastRunId = lastRunId,
                            foldState = foldState,
                        )
                    groups += group

                    if (group.processRecords.isNotEmpty() || group.warning != null) {
                        rows += AgentTimelineDisplayRow.ProcessGroupHeaderRow(group)
                    }
                    if (group.isExpanded && group.processRecords.isNotEmpty()) {
                        val showAll = group.groupId in foldState.expandedAllRuns ||
                            group.processRecords.size <= INITIAL_VISIBLE_PROCESS_ITEMS
                        val showTail = state == AgentDisplayRunState.ACTIVE ||
                            (finalAnswerRecordId == null && group.processHint == null)
                        val visibleProcess = when {
                            showAll -> group.processRecords
                            showTail -> group.processRecords.takeLast(INITIAL_VISIBLE_PROCESS_ITEMS)
                            else -> group.processRecords.take(INITIAL_VISIBLE_PROCESS_ITEMS)
                        }
                        val hiddenCount = (group.processRecords.size - visibleProcess.size).coerceAtLeast(0)
                        visibleProcess.forEach { rec ->
                            rows += AgentTimelineDisplayRow.ProcessRecordRow(group.groupId, rec)
                        }
                        if (hiddenCount > 0 || (state != AgentDisplayRunState.ACTIVE && group.processRecords.size >= FOOTER_COLLAPSE_MIN_ITEMS)) {
                            rows += AgentTimelineDisplayRow.ProcessGroupFooterRow(group, hiddenCount)
                        }
                    }
                    answerRecords.forEach { rec ->
                        rows += AgentTimelineDisplayRow.AnswerMessageRow(
                            groupId = group.groupId,
                            record = rec,
                            isFinal = rec.recordId == finalAnswerRecordId,
                        )
                    }
                }
            }
        }

        return AgentGroupedTimeline(groups = groups, rows = rows)
    }

    private fun resolveRunState(
        runId: String?,
        runRecord: AgentCardRecord?,
        activeRunId: String?,
    ): AgentDisplayRunState = when {
        runId == null -> AgentDisplayRunState.UNKNOWN
        runRecord?.runState == AgentRunState.ACTIVE -> AgentDisplayRunState.ACTIVE
        runRecord?.runState == AgentRunState.ENDED -> AgentDisplayRunState.ENDED
        runId == activeRunId -> AgentDisplayRunState.ACTIVE
        else -> AgentDisplayRunState.UNKNOWN
    }

    private fun resolveWarning(
        observationLost: Boolean,
        state: AgentDisplayRunState,
        outcome: AgentRunOutcome?,
        runRecord: AgentCardRecord?,
        cancelRequested: Boolean,
        strings: AgentStrings,
    ): String? = when {
        observationLost -> strings.observationLostWarning
        state == AgentDisplayRunState.ENDED -> when (outcome) {
            AgentRunOutcome.FAILED -> runRecord?.nativeReason?.takeIf { it.isNotBlank() } ?: strings.runFailedWarning
            AgentRunOutcome.CANCELLED -> strings.runCancelledWarning
            AgentRunOutcome.INTERRUPTED -> strings.runInterruptedWarning
            AgentRunOutcome.UNKNOWN, null -> strings.runUnknownWarning
            AgentRunOutcome.COMPLETED -> if (cancelRequested) strings.cancelRequestedWarning else null
        }
        cancelRequested -> strings.cancellingWarning
        else -> null
    }

    private fun resolveDurationMs(
        runRecord: AgentCardRecord?,
        items: List<AgentCardRecord>,
        startedAtMs: Long?,
    ): Long? = when {
        runRecord?.startedAtMs != null && runRecord.endedAtMs != null ->
            (runRecord.endedAtMs - runRecord.startedAtMs).coerceAtLeast(0L)
        else -> {
            val end = runRecord?.endedAtMs
                ?: items.mapNotNull { it.updatedAtMs ?: it.createdAtMs }.maxOrNull()
            if (startedAtMs != null && end != null && end >= startedAtMs) end - startedAtMs
            else items.mapNotNull { it.durationMs }.takeIf { it.isNotEmpty() }?.sum()
        }
    }

    private fun parseRunOutcome(raw: String): AgentRunOutcome? =
        raw.trim().takeIf { it.isNotEmpty() }?.let { value ->
            runCatching { AgentRunOutcome.valueOf(value.uppercase()) }.getOrNull()
        }

    private class MutableBucket(
        var groupId: String,
        val runId: String?,
        val startPosition: Long,
        var runRecord: AgentCardRecord? = null,
        val items: MutableList<AgentCardRecord> = mutableListOf(),
    )

    private sealed class TimelineEntry {
        data class UserMessage(val record: AgentCardRecord) : TimelineEntry()
        data class RunBucket(val bucket: MutableBucket) : TimelineEntry()
    }
}
