package com.tencent.kuiklybase.chat.compose.agent

public object AgentCardTimelineStateReducer {
    public fun toggleExpanded(state: AgentCardTimelineState, key: String): AgentCardTimelineState =
        state.copy(expanded = toggle(state.expanded, key))

    public fun toggleBodyExpanded(state: AgentCardTimelineState, key: String): AgentCardTimelineState =
        state.copy(expandedBodies = toggle(state.expandedBodies, key))

    public fun toggleJsonNode(state: AgentCardTimelineState, key: String): AgentCardTimelineState =
        state.copy(expandedJsonNodes = toggle(state.expandedJsonNodes, key))

    public fun setQuestionDraft(
        state: AgentCardTimelineState,
        interactionId: String,
        draft: AgentQuestionDraftState,
    ): AgentCardTimelineState = state.copy(drafts = state.drafts + (interactionId to draft))

    public fun clearQuestionDraft(
        state: AgentCardTimelineState,
        interactionId: String,
    ): AgentCardTimelineState = state.copy(drafts = state.drafts - interactionId)

    private fun toggle(values: Set<String>, key: String): Set<String> =
        if (key in values) values - key else values + key
}
