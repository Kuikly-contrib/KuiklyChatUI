package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.tencent.kuikly.compose.animation.core.FastOutSlowInEasing
import com.tencent.kuikly.compose.animation.core.animateFloatAsState
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.widthIn
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.draw.shadow
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.geometry.Size
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.graphics.drawscope.Stroke
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import kotlin.math.roundToInt

public data class AgentContextUsageSnapshot(
    val usedTokens: Long? = null,
    val windowTokens: Long? = null,
    val label: String = "",
    val detailText: String = "",
)

private val CONTEXT_RING_GREEN = Color(0xFF16A34A)
private val CONTEXT_RING_YELLOW = Color(0xFFC27803)
private val CONTEXT_RING_BLUE = Color(0xFF2563EB)
private val CONTEXT_POPOVER_SHAPE = RoundedCornerShape(14.dp)

private fun contextFraction(snapshot: AgentContextUsageSnapshot): Float? {
    val window = snapshot.windowTokens?.takeIf { it > 0L } ?: return null
    val used = snapshot.usedTokens ?: return null
    return (used.toDouble() / window.toDouble()).toFloat().coerceIn(0f, 1f)
}

private fun contextPercentInt(snapshot: AgentContextUsageSnapshot): Int? {
    val window = snapshot.windowTokens?.takeIf { it > 0L } ?: return null
    val used = snapshot.usedTokens ?: return null
    return ((used.toDouble() / window.toDouble()) * 100.0 + 0.5).toInt().coerceAtLeast(0)
}

private fun contextFormattedPercent(snapshot: AgentContextUsageSnapshot): String? {
    val window = snapshot.windowTokens?.takeIf { it > 0L } ?: return null
    val used = snapshot.usedTokens ?: return null
    val tenths = ((used.toDouble() / window.toDouble()) * 1000.0).roundToInt().coerceAtLeast(0)
    return if (tenths % 10 == 0) "${tenths / 10}%" else "${tenths / 10}.${tenths % 10}%"
}

private fun contextRingColor(ratioPercent: Int?): Color = when {
    ratioPercent == null -> Color(0xFF6B7280)
    ratioPercent >= 85 -> CONTEXT_RING_BLUE
    ratioPercent >= 60 -> CONTEXT_RING_YELLOW
    else -> CONTEXT_RING_GREEN
}

@Composable
public fun AgentContextUsageRing(
    progress: Float?,
    accentColor: Color,
    size: Dp = 16.dp,
    strokeWidth: Dp = 2.4.dp,
    trackColor: Color = Color(0x22000000),
    modifier: Modifier = Modifier,
) {
    val targetSweep = when {
        progress == null -> 0f
        progress <= 0f -> 0f
        else -> (progress.coerceIn(0f, 1f) * 360f).coerceAtLeast(10f)
    }
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "agent_context_usage_ring",
    )
    Canvas(modifier = modifier.size(size)) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val diameter = (minOf(this.size.width, this.size.height) - strokePx).coerceAtLeast(1f)
        val topLeft = Offset(inset, inset)
        val arcSize = Size(diameter, diameter)
        drawCircle(
            color = trackColor,
            radius = diameter / 2f,
            center = Offset(this.size.width / 2f, this.size.height / 2f),
            style = Stroke(width = strokePx),
        )
        if (animatedSweep > 0f) {
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
public fun AgentContextUsageChip(
    snapshot: AgentContextUsageSnapshot,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    theme: ChatTheme = ChatTheme.Default,
    modifier: Modifier = Modifier,
) {
    val ratioPercent = contextPercentInt(snapshot)
    val ringColor = contextRingColor(ratioPercent)
    val labelColor = when {
        ratioPercent != null -> ringColor
        expanded -> Color(theme.incomingTextColor)
        else -> Color(theme.inkSoftColor)
    }
    val percentText = contextFormattedPercent(snapshot)
    Row(
        modifier = modifier
            .height(36.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleExpanded,
            )
            .padding(horizontal = 4.dp)
            .semantics { contentDescription = "会话上下文 ${snapshot.label}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        AgentContextUsageRing(
            progress = contextFraction(snapshot),
            accentColor = ringColor,
        )
        if (percentText != null) {
            Text(
                text = percentText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
public fun AgentContextUsagePopover(
    snapshot: AgentContextUsageSnapshot,
    onDismiss: () -> Unit,
    theme: ChatTheme = ChatTheme.Default,
    title: String = "上下文使用量",
) {
    val ratioPercent = contextPercentInt(snapshot)
    val ringColor = contextRingColor(ratioPercent)
    val percentText = contextFormattedPercent(snapshot)
    val detailText = snapshot.detailText.ifBlank { snapshot.label }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 210.dp, max = 300.dp)
                .shadow(10.dp, CONTEXT_POPOVER_SHAPE)
                .clip(CONTEXT_POPOVER_SHAPE)
                .background(Color(theme.composerColor), CONTEXT_POPOVER_SHAPE)
                .border(1.dp, Color(theme.borderColor), CONTEXT_POPOVER_SHAPE)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .semantics { contentDescription = "$title $detailText" },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AgentContextUsageRing(
                    progress = contextFraction(snapshot),
                    accentColor = ringColor,
                    size = 18.dp,
                    strokeWidth = 2.4.dp,
                )
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(theme.incomingTextColor),
                    modifier = Modifier.weight(1f),
                )
                if (percentText != null) {
                    Text(
                        text = percentText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ringColor,
                    )
                }
            }
            if (detailText.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = detailText,
                    fontSize = 12.sp,
                    color = Color(theme.placeholderColor),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
