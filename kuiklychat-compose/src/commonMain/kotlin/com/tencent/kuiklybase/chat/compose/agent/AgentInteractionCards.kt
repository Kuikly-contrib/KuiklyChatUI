package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.material3.TextField
import com.tencent.kuikly.compose.material3.TextFieldDefaults
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.TextStyle
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp

@Composable
public fun AgentInteractionCard(
    record: AgentCardRecord,
    modifier: Modifier = Modifier,
    theme: AgentCardTheme = AgentCardTheme.Default,
    strings: AgentStrings = AgentStrings.Default,
    draft: AgentQuestionDraftState = AgentQuestionDraftState(),
    onDraftChange: (AgentQuestionDraftState) -> Unit = {},
    onAction: (AgentCardAction) -> Unit = {},
) {
    val interaction = record.interaction ?: return
    val actionable = interaction.state == AgentInteractionState.PENDING ||
        interaction.state == AgentInteractionState.CONTINUED
    val incomplete = record.incomplete
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(theme.shape)
            .background(theme.surface, theme.shape)
            .border(1.dp, theme.line, theme.shape)
            .padding(12.dp),
    ) {
        Text(
            text = if (interaction.kind == AgentInteractionKind.APPROVAL) strings.waitingApproval else strings.waitingQuestion,
            fontSize = 10.sp,
            color = theme.warning,
        )
        Spacer(Modifier.size(5.dp))
        Text(interaction.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = theme.ink)
        if (interaction.detail.isNotBlank()) {
            Spacer(Modifier.size(6.dp))
            Text(interaction.detail, fontSize = 12.sp, color = theme.inkSoft, maxLines = 4)
        }
        if (incomplete) {
            Spacer(Modifier.size(8.dp))
            Text(
                text = strings.incompleteInteractionHint,
                fontSize = 11.sp,
                color = theme.failed,
                modifier = Modifier
                    .semantics { contentDescription = strings.incompleteInteractionHint }
                    .clickable { onAction(AgentCardAction.FetchFullRecord(record.recordId)) },
            )
        }
        when (interaction.kind) {
            AgentInteractionKind.APPROVAL -> ApprovalOptionsBlock(
                record = record,
                interaction = interaction,
                actionable = actionable && !incomplete,
                theme = theme,
                onAction = onAction,
            )
            AgentInteractionKind.QUESTION -> QuestionDraftBlock(
                record = record,
                interaction = interaction,
                actionable = actionable && !incomplete,
                theme = theme,
                strings = strings,
                draft = draft,
                onDraftChange = onDraftChange,
                onAction = onAction,
            )
        }
        if (!actionable) {
            Spacer(Modifier.size(8.dp))
            Text(
                text = interaction.resolutionSummary ?: strings.interactionEnded,
                fontSize = 11.sp,
                color = theme.muted,
            )
        }
    }
}

@Composable
private fun ApprovalOptionsBlock(
    record: AgentCardRecord,
    interaction: AgentInteractionData,
    actionable: Boolean,
    theme: AgentCardTheme,
    onAction: (AgentCardAction) -> Unit,
) {
    if (interaction.toolName.isNotBlank() || interaction.inputSummary.isNotBlank()) {
        Spacer(Modifier.size(8.dp))
        Text(
            text = listOf(interaction.toolName, interaction.inputSummary).filter { it.isNotBlank() }.joinToString(" · "),
            fontSize = 11.sp,
            color = theme.muted,
        )
    }
    Spacer(Modifier.size(8.dp))
    interaction.approvalOptions.forEach { option ->
        val disabled = option.disabled || !actionable
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp)
                .clip(theme.shape)
                .background(if (disabled) theme.disabled else theme.surfaceMuted, theme.shape)
                .semantics {
                    contentDescription = listOfNotNull(option.label, option.note).joinToString(" ")
                }
                .clickable(enabled = !disabled) {
                    onAction(
                        AgentCardAction.RespondInteraction(
                            recordId = record.recordId,
                            interactionId = interaction.interactionId,
                            answer = AgentInteractionAnswer(optionId = option.optionId),
                        ),
                    )
                }
                .padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(option.label, fontSize = 12.sp, color = theme.ink)
                option.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(
                        text = note,
                        fontSize = 10.sp,
                        color = if (option.disabled) theme.failed else theme.muted,
                        lineHeight = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuestionDraftBlock(
    record: AgentCardRecord,
    interaction: AgentInteractionData,
    actionable: Boolean,
    theme: AgentCardTheme,
    strings: AgentStrings,
    draft: AgentQuestionDraftState,
    onDraftChange: (AgentQuestionDraftState) -> Unit,
    onAction: (AgentCardAction) -> Unit,
) {
    val answer = if (actionable) AgentQuestionDraftReducer.buildAnswer(interaction, draft) else null
    interaction.questions.forEachIndexed { index, question ->
        QuestionItemBlock(
            question = question,
            index = index,
            total = interaction.questions.size,
            draft = draft,
            enabled = actionable,
            theme = theme,
            strings = strings,
            onToggle = { optionId ->
                onDraftChange(AgentQuestionDraftReducer.toggle(draft, question.questionId, optionId, question.multiSelect))
            },
            onFreeform = { value ->
                onDraftChange(AgentQuestionDraftReducer.setFreeform(draft, question.questionId, value))
            },
            onSkip = { skipped ->
                onDraftChange(AgentQuestionDraftReducer.setSkipped(draft, question.questionId, skipped))
            },
        )
    }
    Spacer(Modifier.size(10.dp))
    val submitLabel = if (answer == null) strings.completeQuestionsHint else strings.submitAnswer
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(theme.shape)
            .background(if (answer == null) theme.disabled else theme.accent, theme.shape)
            .semantics { contentDescription = submitLabel }
            .clickable(enabled = answer != null) {
                if (answer != null) {
                    onAction(
                        AgentCardAction.RespondInteraction(
                            recordId = record.recordId,
                            interactionId = interaction.interactionId,
                            answer = answer,
                        ),
                    )
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = submitLabel,
            fontSize = 12.sp,
            color = if (answer == null) theme.muted else theme.accentForeground,
        )
    }
}

@Composable
private fun QuestionItemBlock(
    question: AgentQuestionItem,
    index: Int,
    total: Int,
    draft: AgentQuestionDraftState,
    enabled: Boolean,
    theme: AgentCardTheme,
    strings: AgentStrings,
    onToggle: (String) -> Unit,
    onFreeform: (String) -> Unit,
    onSkip: (Boolean) -> Unit,
) {
    Spacer(Modifier.size(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = question.header.ifBlank { strings.questionDefaultHeader },
            modifier = Modifier.weight(1f),
            fontSize = 10.sp,
            color = theme.muted,
        )
        Text("${index + 1}/$total", fontSize = 10.sp, color = theme.muted)
    }
    Text(question.text, fontSize = 12.sp, color = theme.ink)
    val selected = draft.selected[question.questionId].orEmpty()
    val skipped = question.questionId in draft.skipped
    question.options.forEach { option ->
        val checked = option.optionId in selected
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp)
                .clip(theme.shape)
                .background(if (checked) theme.warningSurface else theme.surfaceMuted, theme.shape)
                .border(1.dp, if (checked) theme.warning else theme.line, theme.shape)
                .semantics {
                    contentDescription = listOfNotNull(option.label, option.description.takeIf { it.isNotBlank() }).joinToString(" ")
                }
                .clickable(enabled = enabled && !skipped) { onToggle(option.optionId) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("${if (checked) "●" else "○"}  ${option.label}", fontSize = 12.sp, color = theme.ink, lineHeight = 16.sp)
                if (option.description.isNotBlank()) {
                    Text(option.description, fontSize = 10.sp, color = theme.muted, lineHeight = 14.sp)
                }
            }
        }
    }
    Spacer(Modifier.size(6.dp))
    val skipText = if (skipped) strings.restoreQuestion else strings.skipQuestion
    Text(
        text = skipText,
        fontSize = 10.sp,
        color = theme.accent,
        modifier = Modifier
            .semantics { contentDescription = skipText }
            .clickable(enabled = enabled) { onSkip(!skipped) },
    )
    if (skipped) {
        Text(strings.skippedHint, fontSize = 10.sp, color = theme.muted)
    }
    if (question.allowFreeform) {
        Spacer(Modifier.size(6.dp))
        TextField(
            value = draft.freeform[question.questionId].orEmpty(),
            onValueChange = onFreeform,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            placeholder = { Text(strings.freeformPlaceholder, fontSize = 11.sp, color = theme.muted) },
            textStyle = TextStyle(fontSize = 12.sp, color = theme.ink),
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = theme.surfaceMuted,
                unfocusedContainerColor = theme.surfaceMuted,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }
}
