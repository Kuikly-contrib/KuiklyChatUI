package com.tencent.kuiklybase.chat.compose.agent

public object AgentQuestionDraftReducer {
    public fun toggle(
        draft: AgentQuestionDraftState,
        questionId: String,
        optionId: String,
        multiSelect: Boolean,
    ): AgentQuestionDraftState {
        val current = draft.selected[questionId].orEmpty()
        val next = if (multiSelect) {
            if (optionId in current) current - optionId else current + optionId
        } else {
            if (optionId in current) emptySet() else setOf(optionId)
        }
        return draft.copy(
            selected = draft.selected + (questionId to next),
            skipped = draft.skipped - questionId,
        )
    }

    public fun setFreeform(
        draft: AgentQuestionDraftState,
        questionId: String,
        value: String,
    ): AgentQuestionDraftState = draft.copy(
        freeform = draft.freeform + (questionId to value),
        skipped = if (value.isNotBlank()) draft.skipped - questionId else draft.skipped,
    )

    public fun setSkipped(
        draft: AgentQuestionDraftState,
        questionId: String,
        skipped: Boolean,
    ): AgentQuestionDraftState = draft.copy(
        skipped = if (skipped) draft.skipped + questionId else draft.skipped - questionId,
    )

    public fun buildAnswer(
        interaction: AgentInteractionData,
        draft: AgentQuestionDraftState,
    ): AgentInteractionAnswer? {
        if (interaction.state != AgentInteractionState.PENDING &&
            interaction.state != AgentInteractionState.CONTINUED
        ) return null
        if (interaction.questions.isEmpty()) return null
        val answers = interaction.questions.map { q ->
            if (q.questionId in draft.skipped) {
                AgentQuestionAnswer(questionId = q.questionId, optionIds = emptyList(), freeform = null)
            } else {
                val chosen = draft.selected[q.questionId].orEmpty().toList()
                val text = draft.freeform[q.questionId]?.trim()?.takeIf { it.isNotEmpty() }
                if (chosen.isEmpty() && text == null) return null
                if (text != null && !q.allowFreeform) return null
                if (chosen.size > 1 && !q.multiSelect) return null
                if (chosen.any { id -> q.options.none { it.optionId == id } }) return null
                AgentQuestionAnswer(questionId = q.questionId, optionIds = chosen, freeform = text)
            }
        }
        return AgentInteractionAnswer(answers = answers)
    }
}
