package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.tencent.kuikly.compose.animation.core.LinearEasing
import com.tencent.kuikly.compose.animation.core.RepeatMode
import com.tencent.kuikly.compose.animation.core.animateFloat
import com.tencent.kuikly.compose.animation.core.infiniteRepeatable
import com.tencent.kuikly.compose.animation.core.rememberInfiniteTransition
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.interaction.collectIsPressedAsState
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.geometry.Size
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.graphics.drawscope.Stroke
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp

private const val COLLAPSED_LINES = 8

@Composable
public fun AgentDisclosureCard(
    title: String,
    summary: String,
    body: String,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    theme: AgentCardTheme = AgentCardTheme.Default,
    interactive: Boolean = true,
    error: Boolean = false,
    status: String = "",
    bodyExpanded: Boolean = false,
    onToggleBody: () -> Unit = {},
    jsonNodes: List<AgentJsonTreeNode> = emptyList(),
    expandedJsonNodes: Set<String> = emptySet(),
    onToggleJsonNode: (String) -> Unit = {},
    strings: AgentStrings = AgentStrings.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cardBackground = if (pressed && interactive) theme.surfaceMuted else theme.surface
    val cardA11yLabel = listOfNotNull(
        title.takeIf { it.isNotBlank() },
        summary.takeIf { it.isNotBlank() },
        status.takeIf { it.isNotBlank() },
        if (open) strings.collapse else strings.expandAll,
    ).joinToString(" ")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(theme.shape)
            .background(cardBackground, theme.shape)
            .border(1.dp, if (error) theme.failed else theme.line, theme.shape)
            .semantics { contentDescription = cardA11yLabel }
            .let {
                if (interactive) {
                    it.clickable(interactionSource = interactionSource, indication = null, onClick = onToggle)
                } else {
                    it
                }
            }
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Box(modifier = Modifier.padding(end = 7.dp)) { leadingIcon() }
            }
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = theme.ink,
                maxLines = 1,
                modifier = if (summary.isBlank()) Modifier.weight(1f) else Modifier,
            )
            if (summary.isNotBlank()) {
                Text(
                    text = summary,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                    fontSize = 11.sp,
                    color = if (error) theme.failed else theme.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val hasBadge = error || status == strings.failed || status == strings.running || status == strings.cancelled
            if (hasBadge) {
                AgentCardStatusBadge(
                    status = status,
                    error = error,
                    theme = theme,
                    strings = strings,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            AgentGlyphIcon(
                glyph = AgentGlyph.CHEVRON_RIGHT,
                tint = theme.muted,
                size = 13.dp,
                modifier = Modifier.padding(start = 6.dp).graphicsLayer {
                    rotationZ = if (open) 90f else 0f
                },
            )
        }
        if (open) {
            val json = if (jsonNodes.isEmpty()) null else jsonNodes
            val (lineCount, shown) = remember(body, bodyExpanded, json != null) {
                if (json != null) {
                    1 to body
                } else {
                    val lines = body.lineSequence().toList()
                    if (bodyExpanded || lines.size <= COLLAPSED_LINES) {
                        lines.size to body
                    } else {
                        val head = (COLLAPSED_LINES + 1) / 2
                        val tail = COLLAPSED_LINES - head
                        val collapsed = lines.take(head) +
                            listOf(strings.hiddenLinesFormat(lines.size - COLLAPSED_LINES)) +
                            lines.takeLast(tail)
                        lines.size to collapsed.joinToString("\n")
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(theme.surfaceMuted, theme.innerShape)
                    .padding(10.dp),
            ) {
                if (json != null) {
                    AgentJsonTreeView(nodes = json, expanded = expandedJsonNodes, theme = theme, onToggle = onToggleJsonNode)
                } else {
                    Text(
                        text = shown.ifBlank { strings.noOutput },
                        fontSize = 11.sp,
                        color = if (error) theme.failed else theme.inkSoft,
                        lineHeight = 16.sp,
                    )
                }
            }
            if (json == null && lineCount > COLLAPSED_LINES) {
                val toggleText = if (bodyExpanded) strings.collapse else strings.expandAll
                Text(
                    text = toggleText,
                    fontSize = 11.sp,
                    color = theme.accent,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .semantics { contentDescription = toggleText }
                        .clickable(enabled = interactive, onClick = onToggleBody),
                )
            }
        }
    }
}

@Composable
public fun AgentJsonTreeView(
    nodes: List<AgentJsonTreeNode>,
    expanded: Set<String>,
    theme: AgentCardTheme = AgentCardTheme.Default,
    onToggle: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        nodes.forEach { node -> AgentJsonNodeRow(node, expanded, theme, onToggle) }
    }
}

@Composable
private fun AgentJsonNodeRow(
    node: AgentJsonTreeNode,
    expanded: Set<String>,
    theme: AgentCardTheme,
    onToggle: (String) -> Unit,
) {
    val open = node.id in expanded
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (node.depth * 10).dp, top = 2.dp, bottom = 2.dp)
            .let { if (node.children.isNotEmpty()) it.clickable { onToggle(node.id) } else it },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (node.children.isEmpty()) {
            Text("·", fontSize = 11.sp, color = theme.muted, modifier = Modifier.padding(end = 5.dp))
        } else {
            AgentGlyphIcon(
                glyph = AgentGlyph.CHEVRON_RIGHT,
                tint = theme.muted,
                size = 11.dp,
                modifier = Modifier.padding(end = 5.dp).graphicsLayer { rotationZ = if (open) 90f else 0f },
            )
        }
        Text(node.label, fontSize = 11.sp, color = theme.ink, modifier = Modifier.padding(end = 6.dp))
        Text(node.preview, fontSize = 10.sp, color = theme.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (open) {
        node.children.forEach { child -> AgentJsonNodeRow(child, expanded, theme, onToggle) }
    }
}

@Composable
internal fun AgentCardStatusBadge(
    status: String,
    error: Boolean,
    theme: AgentCardTheme,
    strings: AgentStrings = AgentStrings.Default,
    modifier: Modifier = Modifier,
) {
    when {
        error || status == strings.failed -> {
            Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
                AgentGlyphIcon(AgentGlyph.ERROR, theme.failed, 13.dp, Modifier.padding(end = 4.dp))
                Text(strings.failed, fontSize = 11.sp, color = theme.failed)
            }
        }
        status == strings.running -> {
            Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
                AgentRunningSpinner(
                    color = theme.selection,
                    size = 12.dp,
                    modifier = Modifier.padding(end = 5.dp),
                )
                Text(strings.running, fontSize = 11.sp, color = theme.selection)
            }
        }
        status == strings.cancelled -> {
            Text(strings.cancelled, fontSize = 11.sp, color = theme.muted, modifier = modifier)
        }
    }
}

@Composable
internal fun AgentRunningSpinner(
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "agent_running_spinner")
    val angleState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "agent_running_spinner_angle",
    )
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = angleState.value },
    ) {
        val strokeWidthPx = 2.dp.toPx()
        val inset = strokeWidthPx / 2f + 0.5.dp.toPx()
        val arcSize = (minOf(this.size.width, this.size.height) - inset * 2f).coerceAtLeast(1f)
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(arcSize, arcSize),
            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round),
        )
    }
}
