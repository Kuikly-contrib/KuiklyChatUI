package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp

@Composable
internal fun AgentNoticeCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme) {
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
internal fun AgentRunCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme) {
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
internal fun AgentArtifactCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme, strings: AgentStrings) {
    AgentCardFrame(
        title = record.title.ifBlank { strings.artifactDefaultTitle }, badge = strings.artifactBadge,
        theme = theme, modifier = modifier, leadingGlyph = AgentGlyph.FILE_TEXT,
    ) { AgentCardBody(record.body, theme) }
}

@Composable
internal fun AgentUnsupportedCard(record: AgentCardRecord, modifier: Modifier, theme: AgentCardTheme, strings: AgentStrings) {
    AgentCardFrame(title = record.title.ifBlank { strings.unsupportedTitle }, theme = theme, modifier = modifier) {
        AgentCardBody(record.body, theme)
    }
}

@Composable
internal fun AgentPlainMessageCard(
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
