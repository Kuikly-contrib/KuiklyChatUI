package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp

@Composable
public fun AgentSessionCard(
    record: AgentCardRecord,
    modifier: Modifier = Modifier,
    theme: AgentCardTheme = AgentCardTheme.Default,
    strings: AgentStrings = AgentStrings.Default,
    interactive: Boolean = true,
    timelineState: AgentCardTimelineState = AgentCardTimelineState(),
    onAction: (AgentCardAction) -> Unit = {},
    onToggleExpanded: (String) -> Unit = { onAction(AgentCardAction.ToggleDisclosure(it)) },
    onToggleBody: (String) -> Unit = { onAction(AgentCardAction.ToggleBody(it)) },
    onToggleJsonNode: (String) -> Unit = { onAction(AgentCardAction.ToggleJsonNode(it)) },
    onDraftChange: (AgentQuestionDraftState) -> Unit = {},
) {
    when (record.kind) {
        AgentCardKind.TOOL_CALL -> AgentToolCard(
            record = record, modifier = modifier, theme = theme, strings = strings, interactive = interactive,
            state = timelineState, onAction = onAction,
            onToggleExpanded = onToggleExpanded, onToggleBody = onToggleBody, onToggleJsonNode = onToggleJsonNode,
        )
        AgentCardKind.REASONING -> AgentReasoningCard(
            record = record, modifier = modifier, theme = theme, strings = strings, interactive = interactive,
            state = timelineState, onAction = onAction, onToggleExpanded = onToggleExpanded, onToggleBody = onToggleBody,
        )
        AgentCardKind.PLAN -> AgentPlanCard(record, modifier, theme, strings)
        AgentCardKind.FILE_CHANGE -> AgentFileChangeCard(record, modifier, theme, strings, onAction)
        AgentCardKind.ARTIFACT -> AgentArtifactCard(record, modifier, theme, strings)
        AgentCardKind.NOTICE -> AgentNoticeCard(record, modifier, theme)
        AgentCardKind.RUN -> AgentRunCard(record, modifier, theme)
        AgentCardKind.INTERACTION -> AgentInteractionCard(
            record = record, modifier = modifier, theme = theme, strings = strings,
            draft = timelineState.drafts[record.recordId] ?: AgentQuestionDraftState(),
            onDraftChange = onDraftChange, onAction = onAction,
        )
        AgentCardKind.UNSUPPORTED -> AgentUnsupportedCard(record, modifier, theme, strings)
        AgentCardKind.USER_MESSAGE -> AgentPlainMessageCard(record, modifier, theme, strings, onAction)
        AgentCardKind.ASSISTANT_MESSAGE -> AgentIntermediateReplyCard(
            record = record, modifier = modifier, theme = theme, strings = strings, interactive = interactive,
            state = timelineState, onAction = onAction, onToggleExpanded = onToggleExpanded, onToggleBody = onToggleBody,
        )
    }
}

@Composable
private fun AgentCardFrame(
    title: String,
    badge: String = "",
    theme: AgentCardTheme,
    modifier: Modifier = Modifier,
    leadingGlyph: AgentGlyph? = null,
    leadingTint: Color = theme.inkSoft,
    surface: Color = theme.surface,
    border: Color = theme.line,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(theme.shape)
            .background(surface, theme.shape)
            .border(1.dp, border, theme.shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingGlyph != null) {
                AgentGlyphIcon(leadingGlyph, leadingTint, 14.dp)
                Spacer(Modifier.size(7.dp))
            }
            Text(
                text = title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                color = theme.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (badge.isNotBlank()) {
                Spacer(Modifier.size(8.dp))
                Text(badge, fontSize = 11.sp, color = theme.muted, maxLines = 1)
            }
        }
        content()
    }
}

@Composable
private fun AgentCardBody(text: String, theme: AgentCardTheme, maxLines: Int = 6) {
    if (text.isBlank()) return
    Spacer(Modifier.size(6.dp))
    Text(
        text = text, fontSize = 12.sp, color = theme.inkSoft,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AgentToolCard(
    record: AgentCardRecord,
    modifier: Modifier,
    theme: AgentCardTheme,
    strings: AgentStrings,
    interactive: Boolean,
    state: AgentCardTimelineState,
    onAction: (AgentCardAction) -> Unit,
    onToggleExpanded: (String) -> Unit,
    onToggleBody: (String) -> Unit,
    onToggleJsonNode: (String) -> Unit,
) {
    val category = record.category ?: AgentToolCategory.OTHER
    val open = interactive && record.recordId in state.expanded
    val status = when (record.status) {
        AgentToolStatus.RUNNING, AgentToolStatus.PENDING -> strings.running
        AgentToolStatus.FAILED -> strings.failed
        AgentToolStatus.CANCELLED -> strings.cancelled
        AgentToolStatus.COMPLETED -> strings.completed
        null -> ""
    }
    val cleanSummary = remember(record.inputSummary, record.input, category) {
        val formatted = AgentCredentialMasker.mask(cleanAgentToolSummary(record.inputSummary, record.input))
        listOfNotNull(
            if (category == AgentToolCategory.SKILL) "Skill" else null,
            formatted.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    }
    val (resolvedBody, jsonNodes) = if (open) {
        remember(record.recordId, record.revision, record.input, record.output, record.diff, record.incomplete) {
            val rawBody = buildAgentToolBody(record)
            val body = AgentCredentialMasker.mask(rawBody)
            val plainBody = listOfNotNull(
                cleanSummary.takeIf { it.isNotBlank() },
                body.takeIf { it.isNotBlank() },
                if (record.incomplete) strings.incompleteHint else null,
            ).joinToString("\n\n")
            val jsonText = if (record.incomplete) null else pickAgentToolJsonText(record)?.let(AgentCredentialMasker::mask)
            val parsedNodes = jsonText?.let(AgentJsonTree::parse).orEmpty()
            val jsonRoot = parsedNodes.firstOrNull()?.label.orEmpty()
            val displayBody = if (parsedNodes.isNotEmpty()) "JSON · $jsonRoot" else plainBody
            displayBody to parsedNodes
        }
    } else {
        "" to emptyList()
    }
    val glyph = toolCategoryGlyph(category)
    AgentDisclosureCard(
        title = record.title.ifBlank { strings.toolDefaultTitle },
        summary = cleanSummary,
        body = resolvedBody,
        open = open,
        onToggle = { onToggleExpanded(record.recordId) },
        modifier = modifier,
        theme = theme,
        interactive = interactive,
        error = record.status == AgentToolStatus.FAILED,
        status = status,
        bodyExpanded = open && record.recordId in state.expandedBodies,
        onToggleBody = { onToggleBody(record.recordId) },
        jsonNodes = jsonNodes,
        expandedJsonNodes = if (open) state.expandedJsonNodes else emptySet(),
        onToggleJsonNode = onToggleJsonNode,
        strings = strings,
        leadingIcon = {
            AgentGlyphIcon(glyph, if (record.status == AgentToolStatus.FAILED) theme.failed else theme.inkSoft, 14.dp)
        },
    )
    if (open && record.incomplete) {
        AgentIncompleteRecordAction(record.recordId, theme, strings, onAction)
    }
}

@Composable
private fun AgentReasoningCard(
    record: AgentCardRecord,
    modifier: Modifier,
    theme: AgentCardTheme,
    strings: AgentStrings,
    interactive: Boolean,
    state: AgentCardTimelineState,
    onAction: (AgentCardAction) -> Unit,
    onToggleExpanded: (String) -> Unit,
    onToggleBody: (String) -> Unit,
) {
    val open = interactive && record.recordId in state.expanded
    val summary = remember(record.body, record.streaming, strings) {
        extractAgentReasoningSummary(record.body, streaming = record.streaming, strings = strings)
    }
    val body = if (open) {
        remember(record.body, record.incomplete, strings) {
            listOfNotNull(
                record.body.trim().takeIf { it.isNotBlank() },
                if (record.incomplete) strings.incompleteHint else null,
            ).joinToString("\n\n").ifBlank { strings.thinkingPlaceholder }
        }
    } else ""
    AgentDisclosureCard(
        title = strings.thinkingTitle, summary = summary, body = body, open = open,
        onToggle = { onToggleExpanded(record.recordId) }, modifier = modifier, theme = theme,
        interactive = interactive, status = if (record.streaming) strings.running else strings.completed,
        bodyExpanded = open && record.recordId in state.expandedBodies,
        onToggleBody = { onToggleBody(record.recordId) },
        strings = strings,
        leadingIcon = { AgentGlyphIcon(AgentGlyph.SPARKLES, theme.inkSoft, 14.dp) },
    )
    if (open && record.incomplete) AgentIncompleteRecordAction(record.recordId, theme, strings, onAction)
}

@Composable
private fun AgentIntermediateReplyCard(
    record: AgentCardRecord,
    modifier: Modifier,
    theme: AgentCardTheme,
    strings: AgentStrings,
    interactive: Boolean,
    state: AgentCardTimelineState,
    onAction: (AgentCardAction) -> Unit,
    onToggleExpanded: (String) -> Unit,
    onToggleBody: (String) -> Unit,
) {
    val open = interactive && record.recordId in state.expanded
    val cleaned = remember(record.body) { record.body.trim() }
    val summary = remember(cleaned) { cleaned.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty() }
    val body = if (open) {
        listOfNotNull(
            cleaned.takeIf { it.isNotBlank() },
            if (record.incomplete) strings.incompleteHint else null,
        ).joinToString("\n\n")
    } else ""
    AgentDisclosureCard(
        title = strings.stageNoteTitle, summary = summary, body = body, open = open,
        onToggle = { onToggleExpanded(record.recordId) }, modifier = modifier, theme = theme,
        interactive = interactive, status = if (record.streaming) strings.running else strings.completed,
        bodyExpanded = open && record.recordId in state.expandedBodies,
        onToggleBody = { onToggleBody(record.recordId) },
        strings = strings,
        leadingIcon = { AgentGlyphIcon(AgentGlyph.MESSAGE_SQUARE, theme.inkSoft, 14.dp) },
    )
    if (open && record.incomplete) AgentIncompleteRecordAction(record.recordId, theme, strings, onAction)
}

@Composable
private fun AgentIncompleteRecordAction(recordId: String, theme: AgentCardTheme, strings: AgentStrings, onAction: (AgentCardAction) -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
            .clickable { onAction(AgentCardAction.FetchFullRecord(recordId)) },
    ) {
        Text(strings.viewFullRecord, fontSize = 11.sp, color = theme.accent)
    }
}

@Composable
private fun AgentPlanCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme, strings: AgentStrings) {
    AgentCardFrame(
        title = strings.planTitle,
        badge = "${record.planEntries.count { it.status == AgentPlanEntryStatus.COMPLETED }}/${record.planEntries.size}",
        theme = theme, modifier = modifier, leadingGlyph = AgentGlyph.LIST_CHECK,
    ) {
        Spacer(Modifier.size(4.dp))
        record.planEntries.forEach { entry ->
            Row(modifier = Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                when (entry.status) {
                    AgentPlanEntryStatus.COMPLETED -> AgentGlyphIcon(AgentGlyph.CHECK, theme.success, 13.dp)
                    AgentPlanEntryStatus.IN_PROGRESS -> AgentGlyphIcon(AgentGlyph.CLOCK, theme.accent, 13.dp)
                    AgentPlanEntryStatus.PENDING -> AgentGlyphIcon(AgentGlyph.SQUARE, theme.muted, 12.dp)
                }
                Spacer(Modifier.size(8.dp))
                Text(entry.text, fontSize = 12.sp, color = theme.inkSoft)
            }
        }
    }
}

@Composable
private fun AgentFileChangeCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme, strings: AgentStrings, onAction: (AgentCardAction) -> Unit) {
    val stats = listOfNotNull(record.insertions?.let { "+$it" }, record.deletions?.let { "-$it" }).joinToString("  ")
    AgentCardFrame(
        title = record.title, badge = stats.ifBlank { strings.fileChangeBadge }, theme = theme,
        modifier = modifier, leadingGlyph = AgentGlyph.FILES,
    ) {
        if (record.incomplete) {
            Spacer(Modifier.size(6.dp))
            Text(
                strings.incompleteCompactHint, fontSize = 11.sp, color = theme.accent,
                modifier = Modifier.clickable { onAction(AgentCardAction.FetchFullRecord(record.recordId)) },
            )
        }
    }
}

@Composable
private fun AgentNoticeCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme) {
    val level = record.level?.lowercase().orEmpty()
    val surface = when (level) { "error" -> theme.failedSurface; "warning" -> theme.warningSurface; else -> theme.surface }
    val border = when (level) { "error" -> theme.failed; "warning" -> theme.warning; else -> theme.line }
    AgentCardFrame(
        title = record.title, badge = record.code.orEmpty(), theme = theme, modifier = modifier,
        leadingGlyph = if (level == "error") AgentGlyph.ERROR else AgentGlyph.SPARKLES,
        leadingTint = if (level == "error") theme.failed else theme.inkSoft,
        surface = surface, border = border,
    ) { AgentCardBody(record.body, theme) }
}

@Composable
private fun AgentRunCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme) {
    val state = record.runState ?: AgentRunState.ACTIVE
    val outcome = record.runOutcome
    val (surface, border) = when {
        outcome == AgentRunOutcome.FAILED || outcome == AgentRunOutcome.INTERRUPTED -> theme.failedSurface to theme.failed
        outcome == AgentRunOutcome.COMPLETED || outcome == AgentRunOutcome.CANCELLED -> theme.successSurface to theme.success
        state == AgentRunState.ACTIVE -> theme.runningSurface to theme.accent
        else -> theme.warningSurface to theme.warning
    }
    AgentCardFrame(
        title = record.title, badge = record.runId?.takeIf { it.isNotBlank() }.orEmpty(),
        theme = theme, modifier = modifier, surface = surface, border = border,
    ) { AgentCardBody(record.body, theme) }
}

@Composable
private fun AgentArtifactCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme, strings: AgentStrings) {
    AgentCardFrame(
        title = record.title.ifBlank { strings.artifactDefaultTitle }, badge = strings.artifactBadge,
        theme = theme, modifier = modifier, leadingGlyph = AgentGlyph.FILE_TEXT,
    ) { AgentCardBody(record.body, theme) }
}

@Composable
private fun AgentUnsupportedCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme, strings: AgentStrings) {
    AgentCardFrame(title = record.title.ifBlank { strings.unsupportedTitle }, theme = theme, modifier = modifier) {
        AgentCardBody(record.body, theme)
    }
}

@Composable
private fun AgentPlainMessageCard(
    record: AgentCardRecord,
    modifier: Modifier,
    theme: AgentCardTheme,
    strings: AgentStrings,
    onAction: (AgentCardAction) -> Unit,
) {
    AgentCardFrame(title = strings.userLabel, theme = theme, modifier = modifier, surface = theme.surface) {
        if (record.body.isNotBlank()) AgentCardBody(record.body, theme, maxLines = Int.MAX_VALUE)
        if (record.incomplete) {
            Spacer(Modifier.size(6.dp))
            Text(
                strings.incompleteCompactHint, fontSize = 11.sp, color = theme.accent,
                modifier = Modifier.clickable { onAction(AgentCardAction.FetchFullRecord(record.recordId)) },
            )
        }
    }
}
