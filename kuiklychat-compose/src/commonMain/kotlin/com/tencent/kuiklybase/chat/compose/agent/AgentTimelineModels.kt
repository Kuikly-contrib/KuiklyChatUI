package com.tencent.kuiklybase.chat.compose.agent

public enum class AgentCardKind {
    USER_MESSAGE,
    ASSISTANT_MESSAGE,
    REASONING,
    TOOL_CALL,
    PLAN,
    FILE_CHANGE,
    ARTIFACT,
    NOTICE,
    RUN,
    INTERACTION,
    UNSUPPORTED,
}

public enum class AgentRunState { ACTIVE, ENDED }

public enum class AgentRunOutcome { COMPLETED, CANCELLED, FAILED, INTERRUPTED, UNKNOWN }

public enum class AgentToolCategory { SHELL, EDIT, READ, SEARCH, WEB, AGENT, SKILL, OTHER }

public enum class AgentToolStatus { PENDING, RUNNING, COMPLETED, FAILED, CANCELLED }

public enum class AgentPlanEntryStatus { PENDING, IN_PROGRESS, COMPLETED }

public data class AgentPlanEntry(
    val text: String,
    val status: AgentPlanEntryStatus,
)

public data class AgentCardRecord(
    val recordId: String,
    val revision: Long = 0L,
    val position: Long = 0L,
    val kind: AgentCardKind,
    val title: String = "",
    val body: String = "",
    val category: AgentToolCategory? = null,
    val status: AgentToolStatus? = null,
    val toolCallId: String? = null,
    val toolName: String? = null,
    val inputSummary: String? = null,
    val input: String? = null,
    val output: String? = null,
    val diff: String? = null,
    val error: String? = null,
    val planEntries: List<AgentPlanEntry> = emptyList(),
    val insertions: Int? = null,
    val deletions: Int? = null,
    val level: String? = null,
    val code: String? = null,
    val runId: String? = null,
    val runState: AgentRunState? = null,
    val runOutcome: AgentRunOutcome? = null,
    val observationLost: Boolean = false,
    val cancelRequested: Boolean = false,
    val interaction: AgentInteractionData? = null,
    val incomplete: Boolean = false,
    val oversized: Boolean = false,
    val complete: Boolean = true,
    val streaming: Boolean = false,
    val nativeReason: String? = null,
    val createdAtMs: Long? = null,
    val updatedAtMs: Long? = null,
    val startedAtMs: Long? = null,
    val endedAtMs: Long? = null,
    val durationMs: Long? = null,
)

public enum class AgentInteractionKind { APPROVAL, QUESTION }

public enum class AgentInteractionState { PENDING, CONTINUED, RESOLVED, EXPIRED, CANCELLED }

public data class AgentApprovalOption(
    val optionId: String,
    val label: String,
    val kind: String = "",
    val note: String? = null,
    val disabled: Boolean = false,
)

public data class AgentQuestionOption(
    val optionId: String,
    val label: String,
    val description: String = "",
)

public data class AgentQuestionItem(
    val questionId: String,
    val text: String,
    val header: String = "",
    val multiSelect: Boolean = false,
    val allowFreeform: Boolean = false,
    val options: List<AgentQuestionOption> = emptyList(),
)

public data class AgentInteractionData(
    val interactionId: String,
    val kind: AgentInteractionKind,
    val title: String,
    val detail: String = "",
    val state: AgentInteractionState = AgentInteractionState.PENDING,
    val toolName: String = "",
    val inputSummary: String = "",
    val approvalOptions: List<AgentApprovalOption> = emptyList(),
    val questions: List<AgentQuestionItem> = emptyList(),
    val resolutionSummary: String? = null,
)

public data class AgentQuestionAnswer(
    val questionId: String,
    val optionIds: List<String>,
    val freeform: String? = null,
)

public data class AgentInteractionAnswer(
    val optionId: String? = null,
    val answers: List<AgentQuestionAnswer> = emptyList(),
)

public data class AgentQuestionDraftState(
    val selected: Map<String, Set<String>> = emptyMap(),
    val freeform: Map<String, String> = emptyMap(),
    val skipped: Set<String> = emptySet(),
)

public data class AgentCardTimelineState(
    val expanded: Set<String> = emptySet(),
    val expandedBodies: Set<String> = emptySet(),
    val expandedJsonNodes: Set<String> = emptySet(),
    val drafts: Map<String, AgentQuestionDraftState> = emptyMap(),
)

public sealed interface AgentCardAction {
    public data class ToggleDisclosure(val recordId: String) : AgentCardAction
    public data class ToggleBody(val recordId: String) : AgentCardAction
    public data class ToggleJsonNode(val nodeId: String) : AgentCardAction
    public data class FetchFullRecord(val recordId: String) : AgentCardAction
    public data class RespondInteraction(
        val recordId: String,
        val interactionId: String,
        val answer: AgentInteractionAnswer,
    ) : AgentCardAction
}

public enum class AgentFoldTiming {
    COMPLETION,
    NEXT_INPUT,
}

public enum class AgentFoldedReplies {
    FINAL,
    ALL,
}

public enum class AgentFoldViewMode {
    COMPACT,
    STANDARD,
    DETAILED,
    VERBOSE,
}

public enum class AgentDisplayRunState { ACTIVE, ENDED, UNKNOWN }

public data class AgentRunFoldState(
    val manuallyExpandedRuns: Set<String> = emptySet(),
    val manuallyCollapsedRuns: Set<String> = emptySet(),
    val expandedAllRuns: Set<String> = emptySet(),
    val foldTiming: AgentFoldTiming = AgentFoldTiming.COMPLETION,
    val foldedReplies: AgentFoldedReplies = AgentFoldedReplies.FINAL,
    val viewMode: AgentFoldViewMode = AgentFoldViewMode.STANDARD,
)

public data class AgentDisplayGroup(
    val groupId: String,
    val runId: String?,
    val startPosition: Long = 0L,
    val state: AgentDisplayRunState,
    val outcome: AgentRunOutcome? = null,
    val observationLost: Boolean = false,
    val cancelRequested: Boolean = false,
    val processRecords: List<AgentCardRecord> = emptyList(),
    val answerRecordIds: List<String> = emptyList(),
    val finalAnswerRecordId: String? = null,
    val warning: String? = null,
    val autoCollapsed: Boolean = false,
    val isExpanded: Boolean = true,
    val toolCallCount: Int = 0,
    val reasoningCount: Int = 0,
    val fileChangeCount: Int = 0,
    val planCount: Int = 0,
    val noticeCount: Int = 0,
    val startedAtMs: Long? = null,
    val durationMs: Long? = null,
    val processHint: String? = null,
    val isIntermediateSegment: Boolean = false,
)

public sealed class AgentTimelineDisplayRow {
    public data class UserMessageRow(val record: AgentCardRecord) : AgentTimelineDisplayRow()
    public data class ProcessGroupHeaderRow(val group: AgentDisplayGroup) : AgentTimelineDisplayRow()
    public data class ProcessRecordRow(val groupId: String, val record: AgentCardRecord) : AgentTimelineDisplayRow()
    public data class ProcessGroupFooterRow(val group: AgentDisplayGroup, val hiddenCount: Int) : AgentTimelineDisplayRow()
    public data class AnswerMessageRow(
        val groupId: String,
        val record: AgentCardRecord,
        val isFinal: Boolean,
    ) : AgentTimelineDisplayRow()
}

public data class AgentGroupedTimeline(
    val groups: List<AgentDisplayGroup> = emptyList(),
    val rows: List<AgentTimelineDisplayRow> = emptyList(),
)
