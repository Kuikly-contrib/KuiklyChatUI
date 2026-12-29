package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.tencent.kuikly.compose.animation.core.LinearEasing
import com.tencent.kuikly.compose.animation.core.RepeatMode
import com.tencent.kuikly.compose.animation.core.animateFloat
import com.tencent.kuikly.compose.animation.core.infiniteRepeatable
import com.tencent.kuikly.compose.animation.core.rememberInfiniteTransition
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.interaction.collectIsPressedAsState
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.text.font.FontFamily
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos

private const val MAX_INLINE_INPUT_CHARS = 1200
private const val MAX_INLINE_OUTPUT_CHARS = 1600
private val COMPACT_IO_CARD_SHAPE = RoundedCornerShape(10.dp)

@Composable
internal fun rememberAgentShimmerState(durationMillis: Int = 1600): State<Float> {
    val transition = rememberInfiniteTransition(label = "agent-compact-shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "agent-compact-shimmer-phase",
    )
}

internal fun agentShimmerWaveIntensity(phase: Float): Float {
    val wave = 0.5f - 0.5f * cos(phase.coerceIn(0f, 1f) * 2f * PI.toFloat())
    return wave * wave
}

internal fun AgentProcessActivity.toAgentGlyph(): AgentGlyph = when (this) {
    AgentProcessActivity.THINKING -> AgentGlyph.SPARKLES
    AgentProcessActivity.COMMANDS -> AgentGlyph.TERMINAL
    AgentProcessActivity.READ,
    AgentProcessActivity.READ_IMAGE,
    -> AgentGlyph.FILE_TEXT
    AgentProcessActivity.SEARCH,
    AgentProcessActivity.WEB_SEARCH,
    AgentProcessActivity.WEB_FETCH,
    -> AgentGlyph.SEARCH
    AgentProcessActivity.WRITE,
    AgentProcessActivity.EDIT,
    -> AgentGlyph.PENCIL
    AgentProcessActivity.CODE -> AgentGlyph.CODE
    AgentProcessActivity.PLAN -> AgentGlyph.LIST_CHECK
    AgentProcessActivity.SUBAGENTS -> AgentGlyph.BOT
    AgentProcessActivity.QUESTIONS -> AgentGlyph.HELP
    AgentProcessActivity.CONTEXT -> AgentGlyph.FILES
    AgentProcessActivity.TOOLS -> AgentGlyph.SPARKLES
}

@Composable
internal fun AgentCompactActivityIcon(
    activity: AgentProcessActivity,
    tint: Color,
    animated: Boolean = false,
    activityIcon: (@Composable (AgentProcessActivity, Color, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.size(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (activityIcon != null) {
            activityIcon(activity, tint, animated)
        } else {
            AgentGlyphIcon(glyph = activity.toAgentGlyph(), tint = tint, size = 14.dp)
        }
    }
}

@Composable
internal fun AgentCompactProcessRow(
    record: AgentCardRecord,
    timelineState: AgentCardTimelineState,
    interactive: Boolean,
    theme: AgentCardTheme,
    strings: AgentStrings,
    onAction: (AgentCardAction) -> Unit,
    activityIcon: (@Composable (AgentProcessActivity, Color, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val model = remember(record) { buildAgentCompactProcessRow(record) }
    val open = record.recordId in timelineState.expanded && model.expandable
    val bodyExpanded = record.recordId in timelineState.expandedBodies

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cardBackground = if (pressed && interactive && model.expandable) theme.surfaceMuted else theme.surface
    val iconColor = when {
        model.isError -> theme.failed
        model.isStopped -> theme.warning
        model.isRunning -> theme.accent
        else -> theme.inkSoft
    }
    val summaryColor = when {
        model.isError -> theme.failed
        model.isStopped -> theme.warning
        else -> theme.muted
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(theme.shape)
            .background(cardBackground, theme.shape)
            .border(1.dp, if (model.isError) theme.failed else theme.line, theme.shape)
            .then(
                if (interactive && model.expandable) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onAction(AgentCardAction.ToggleDisclosure(record.recordId)) },
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AgentCompactActivityIcon(
                activity = model.activity,
                tint = iconColor,
                animated = model.isRunning,
                activityIcon = activityIcon,
                modifier = Modifier.padding(end = 7.dp),
            )
            Text(
                text = model.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = theme.ink,
                maxLines = 1,
                modifier = if (model.summary.isBlank()) Modifier.weight(1f) else Modifier,
            )
            if (model.summary.isNotBlank()) {
                Text(
                    text = model.summary,
                    fontSize = 11.sp,
                    color = summaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
            }
            val ins = model.insertions
            val del = model.deletions
            if (ins != null || del != null) {
                Row(
                    modifier = Modifier.padding(start = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (ins != null) {
                        Text("+$ins", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = theme.success, maxLines = 1)
                    }
                    if (del != null) {
                        Text("-$del", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = theme.failed, maxLines = 1)
                    }
                }
            }
            when {
                model.isRunning -> CompactRunningBadge(theme = theme, label = strings.running, modifier = Modifier.padding(start = 6.dp))
                model.isError -> Text(strings.failed, fontSize = 11.sp, color = theme.failed, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
                model.isStopped -> Text(strings.cancelled, fontSize = 11.sp, color = theme.muted, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
            }
            if (model.expandable) {
                AgentGlyphIcon(
                    glyph = AgentGlyph.CHEVRON_RIGHT,
                    tint = theme.muted,
                    size = 13.dp,
                    modifier = Modifier.padding(start = 6.dp).graphicsLayer { rotationZ = if (open) 90f else 0f },
                )
            }
        }

        if (open) {
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(theme.line))
            CompactProcessRowDetail(
                record = record,
                isError = model.isError,
                bodyExpanded = bodyExpanded,
                theme = theme,
                strings = strings,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun CompactRunningBadge(theme: AgentCardTheme, label: String, modifier: Modifier = Modifier) {
    val shimmerState = rememberAgentShimmerState(durationMillis = 1600)
    Text(
        text = label,
        fontSize = 11.sp,
        color = theme.selection,
        maxLines = 1,
        modifier = modifier.graphicsLayer {
            alpha = 0.68f + 0.32f * agentShimmerWaveIntensity(shimmerState.value)
        },
    )
}

@Composable
private fun CompactProcessRowDetail(
    record: AgentCardRecord,
    isError: Boolean,
    bodyExpanded: Boolean,
    theme: AgentCardTheme,
    strings: AgentStrings,
    onAction: (AgentCardAction) -> Unit,
) {
    val hasTruncated = record.incomplete || record.oversized
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        when (record.kind) {
            AgentCardKind.REASONING -> {
                val masked = remember(record.body) { AgentCredentialMasker.mask(record.body.trim()) }
                val isCapped = masked.length > MAX_INLINE_OUTPUT_CHARS
                val shown = if (isCapped && !bodyExpanded) masked.take(MAX_INLINE_OUTPUT_CHARS).trimEnd() + "…" else masked
                if (shown.isNotBlank()) {
                    Text(shown, fontSize = 13.sp, lineHeight = 19.sp, color = theme.inkSoft)
                }
                CompactDetailFooterActions(record.recordId, isCapped, bodyExpanded, hasTruncated, theme, strings, onAction)
            }
            AgentCardKind.TOOL_CALL -> {
                val maskedInput = remember(record.input) {
                    record.input?.trim()?.takeIf { it.isNotEmpty() }?.let(AgentCredentialMasker::mask).orEmpty()
                }
                val rawOutput = remember(record) { decodeAgentToolOutputBody(record).trim() }
                val maskedOutput = remember(rawOutput) {
                    if (rawOutput.isNotEmpty()) AgentCredentialMasker.mask(rawOutput) else ""
                }
                val inputCapped = maskedInput.length > MAX_INLINE_INPUT_CHARS
                val outputCapped = maskedOutput.length > MAX_INLINE_OUTPUT_CHARS
                val shownInput = if (inputCapped && !bodyExpanded) maskedInput.take(MAX_INLINE_INPUT_CHARS).trimEnd() + "…" else maskedInput
                val shownOutput = if (outputCapped && !bodyExpanded) maskedOutput.take(MAX_INLINE_OUTPUT_CHARS).trimEnd() + "…" else maskedOutput
                if (shownInput.isNotEmpty() || shownOutput.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(COMPACT_IO_CARD_SHAPE)
                            .background(theme.surfaceMuted)
                            .border(0.5.dp, theme.line, COMPACT_IO_CARD_SHAPE),
                    ) {
                        if (shownInput.isNotEmpty()) {
                            CompactIoSection("输入", shownInput, theme.inkSoft, theme.muted)
                        }
                        if (shownInput.isNotEmpty() && shownOutput.isNotEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(theme.line))
                        }
                        if (shownOutput.isNotEmpty()) {
                            CompactIoSection(if (isError) "错误" else "输出", shownOutput, if (isError) theme.failed else theme.inkSoft, theme.muted)
                        }
                    }
                }
                CompactDetailFooterActions(record.recordId, inputCapped || outputCapped, bodyExpanded, hasTruncated, theme, strings, onAction)
            }
            AgentCardKind.PLAN -> {
                if (record.planEntries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        record.planEntries.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(modifier = Modifier.padding(top = 3.dp).size(13.dp), contentAlignment = Alignment.Center) {
                                    when (entry.status) {
                                        AgentPlanEntryStatus.COMPLETED -> AgentGlyphIcon(AgentGlyph.CHECK, theme.success, 12.dp)
                                        AgentPlanEntryStatus.IN_PROGRESS -> AgentRunningSpinner(theme.accent, 12.dp)
                                        AgentPlanEntryStatus.PENDING -> Box(
                                            modifier = Modifier.size(10.dp).clip(CircleShape).border(1.2.dp, theme.muted, CircleShape),
                                        )
                                    }
                                }
                                Text(entry.text, fontSize = 13.sp, lineHeight = 19.sp, color = theme.inkSoft, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else if (record.body.isNotBlank()) {
                    Text(AgentCredentialMasker.mask(record.body.trim()), fontSize = 13.sp, lineHeight = 19.sp, color = theme.inkSoft)
                }
                CompactDetailFooterActions(record.recordId, false, bodyExpanded, hasTruncated, theme, strings, onAction)
            }
            else -> {
                val rawText = record.diff?.takeIf { it.isNotBlank() } ?: record.body
                val masked = remember(rawText) { AgentCredentialMasker.mask(rawText.trim()) }
                val isCapped = masked.length > MAX_INLINE_OUTPUT_CHARS
                val shown = if (isCapped && !bodyExpanded) masked.take(MAX_INLINE_OUTPUT_CHARS).trimEnd() + "…" else masked
                if (shown.isNotBlank()) {
                    Text(shown, fontSize = 13.sp, lineHeight = 19.sp, color = if (isError) theme.failed else theme.inkSoft)
                }
                CompactDetailFooterActions(record.recordId, isCapped, bodyExpanded, hasTruncated, theme, strings, onAction)
            }
        }
    }
}

@Composable
private fun CompactIoSection(label: String, content: String, textColor: Color, mutedColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, fontSize = 11.5.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace, color = mutedColor, modifier = Modifier.width(28.dp))
        Text(content, fontSize = 12.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace, color = textColor, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CompactDetailFooterActions(
    recordId: String,
    isCapped: Boolean,
    bodyExpanded: Boolean,
    hasTruncated: Boolean,
    theme: AgentCardTheme,
    strings: AgentStrings,
    onAction: (AgentCardAction) -> Unit,
) {
    if (!isCapped && !hasTruncated) return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (isCapped) {
            Text(
                text = if (bodyExpanded) strings.collapse else strings.expandAll,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = theme.accent,
                modifier = Modifier.clickable { onAction(AgentCardAction.ToggleBody(recordId)) }.padding(vertical = 2.dp),
            )
        }
        if (hasTruncated) {
            Text(
                text = "加载完整内容",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = theme.accent,
                modifier = Modifier.clickable { onAction(AgentCardAction.FetchFullRecord(recordId)) }.padding(vertical = 2.dp),
            )
        }
    }
}
