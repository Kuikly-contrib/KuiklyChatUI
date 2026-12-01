package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.alpha
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

internal val AGENT_ACTION_SIZE = 36.dp
internal val AGENT_CARD_SHAPE = RoundedCornerShape(22.dp)
internal val AGENT_CHIP_SHAPE = RoundedCornerShape(11.dp)
internal val AGENT_CHIP_BG = Color(0xFFF3F4F6)
internal val AGENT_CHIP_BORDER = Color(0xFFE5E7EB)

@Composable
internal fun AgentComposerToolbar(
    hasAttachments: Boolean,
    inputEnabled: Boolean,
    isPickingAttachment: Boolean,
    canSend: Boolean,
    isGenerating: Boolean,
    theme: ChatTheme,
    slots: ChatSlots,
    glassEnabled: Boolean,
    onPickClick: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    val toolbarLeading = slots.composerToolbarLeadingContent ?: slots.composerLeadingContent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (hasAttachments) {
                if (slots.attachmentButtonContent != null) {
                    slots.attachmentButtonContent.invoke(isPickingAttachment, onPickClick)
                } else {
                    val chipBg = if (glassEnabled) Color(0x18000000) else AGENT_CHIP_BG
                    val chipBorder = if (glassEnabled) Color(0x1F000000) else AGENT_CHIP_BORDER
                    Box(
                        modifier = Modifier
                            .size(AGENT_ACTION_SIZE)
                            .clip(AGENT_CHIP_SHAPE)
                            .background(chipBg, AGENT_CHIP_SHAPE)
                            .border(1.dp, chipBorder, AGENT_CHIP_SHAPE)
                            .clickable(enabled = inputEnabled && !isPickingAttachment, onClick = onPickClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Normal,
                            color = Color(if (inputEnabled) theme.incomingTextColor else theme.placeholderColor),
                        )
                    }
                }
            }
            if (toolbarLeading != null) {
                val swallowWhenDisabled = if (inputEnabled) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .alpha(if (inputEnabled) 1f else 0.42f)
                        .then(swallowWhenDisabled),
                ) {
                    toolbarLeading()
                }
            }
        }
        slots.composerToolbarTrailingContent?.invoke()
        if (slots.composerTrailingContent != null) {
            slots.composerTrailingContent.invoke(canSend || isGenerating) {
                if (canSend) onSend() else if (isGenerating) onStop()
            }
        } else {
            AgentComposerActionButton(
                canSend = canSend,
                isGenerating = isGenerating,
                theme = theme,
                glassEnabled = glassEnabled,
                onSend = onSend,
                onStop = onStop,
            )
        }
    }
}

@Composable
internal fun AgentComposerActionButton(
    canSend: Boolean,
    isGenerating: Boolean,
    theme: ChatTheme,
    glassEnabled: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    when {
        canSend -> {
            Box(
                modifier = Modifier
                    .size(AGENT_ACTION_SIZE)
                    .clip(CircleShape)
                    .background(Color(theme.accentColor))
                    .clickable(onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                AgentArrowUpMark(color = Color.White)
            }
        }
        isGenerating -> {
            Box(
                modifier = Modifier
                    .size(AGENT_ACTION_SIZE)
                    .clip(CircleShape)
                    .background(Color(theme.accentColor))
                    .clickable(onClick = onStop),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(Color.White, RoundedCornerShape(2.5.dp)),
                )
            }
        }
        else -> {
            val idleBg = if (glassEnabled) Color(0x22000000) else AGENT_CHIP_BORDER
            Box(
                modifier = Modifier
                    .size(AGENT_ACTION_SIZE)
                    .clip(CircleShape)
                    .background(idleBg),
                contentAlignment = Alignment.Center,
            ) {
                AgentArrowUpMark(color = Color(theme.placeholderColor))
            }
        }
    }
}

@Composable
private fun AgentArrowUpMark(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val scale = minOf(size.width, size.height) / 24f
        val stroke = 2.2f * scale
        drawLine(
            color = color,
            start = Offset(5f * scale, 12f * scale),
            end = Offset(12f * scale, 5f * scale),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(12f * scale, 5f * scale),
            end = Offset(19f * scale, 12f * scale),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(12f * scale, 19f * scale),
            end = Offset(12f * scale, 5f * scale),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
