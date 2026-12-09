package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.wrapContentWidth
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessageGroupStatus
import com.tencent.kuiklybase.chat.compose.core.MessagePart

@Composable
internal fun TextBubbleContent(
    message: ChatMessage,
    groupStatus: MessageGroupStatus,
    isMine: Boolean,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    textRenderConfig: ChatTextRenderConfig = ChatTextRenderConfig.Default,
    mediaRuntime: ChatMediaRuntime,
    modifier: Modifier = Modifier
) {
    val bubbleColor = if (isMine) theme.outgoingBubbleColor else theme.incomingBubbleColor
    val textColor = if (isMine) theme.outgoingTextColor else theme.incomingTextColor
    val shape = groupedBubbleShape(
        groupStatus = groupStatus,
        isMine = isMine,
        largeRadius = theme.bubbleRadius.dp,
        smallRadius = theme.bubbleRadiusSmall.dp
    )
    val showInsideTime = config.timeAndStatusPosition == TimeAndStatusPosition.INSIDE_BUBBLE &&
        shouldShowTimeAndStatus(groupStatus, config)
    val statusLabel = statusLabel(message.status, strings)
    val bubbleAccessibility = buildString {
        append(if (isMine) strings.sending else (message.author.name.ifEmpty { "assistant" }))
        append(": ")
        append(message.text.ifEmpty { strings.attachmentFallbackName })
        statusLabel?.let {
            append(", ")
            append(it)
        }
    }
    val isAgentBubbleFree = config.messageLayoutStyle == ChatMessageLayoutStyle.AGENT_ASSISTANT && !isMine
    val imageOnly = isImageOnlyMessage(message)
    val hasAttachments = message.parts.any { it is MessagePart.Attachment }
    val messageTap = if (!hasAttachments) {
        callbacks.onMessageClick?.let { handler -> { handler(message) } }
    } else {
        null
    }
    val bubbleModifier = modifier
        .then(if (isAgentBubbleFree) Modifier else Modifier.clip(shape))
        .then(
            if (imageOnly || isAgentBubbleFree) {
                Modifier
            } else {
                Modifier.background(Color(bubbleColor))
            }
        )
        .then(
            if (hasAttachments) {
                Modifier
            } else {
                Modifier.chatMessageGestures(
                    message = message,
                    callbacks = callbacks,
                    onTap = messageTap,
                    accessibilityLabel = bubbleAccessibility,
                )
            }
        )
        .then(
            when {
                imageOnly -> Modifier
                isAgentBubbleFree -> Modifier.padding(vertical = 2.dp)
                else -> Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            }
        )

    Column(modifier = bubbleModifier.wrapContentWidth()) {
        message.parts.forEachIndexed { index, part ->
            when (part) {
                is MessagePart.Text -> {
                    val textGestureModifier = if (hasAttachments && messageLongPressEnabled(callbacks)) {
                        Modifier.chatMessageGestures(
                            message = message,
                            callbacks = callbacks,
                            onTap = null,
                            accessibilityLabel = bubbleAccessibility,
                        )
                    } else {
                        Modifier
                    }
                    val selectionState = LocalChatSelectionState.current
                    Column(modifier = textGestureModifier) {
                        if (selectionState.enabled) {
                            ChatPlatformSelectionContainer(
                                selectionColor = Color(theme.selectionColor),
                                isSelecting = selectionState.selectingMessageId == message.id,
                                onSelectionReady = { handle -> selectionState.onSelectionReady(message.id, handle) },
                                onSelectionCancel = selectionState.onSelectionCancel,
                            ) {
                                TextPartContent(
                                    message = message,
                                    part = part,
                                    isMine = isMine,
                                    theme = theme,
                                    textRenderConfig = textRenderConfig,
                                    slots = slots,
                                    callbacks = callbacks,
                                )
                            }
                        } else {
                            TextPartContent(
                                message = message,
                                part = part,
                                isMine = isMine,
                                theme = theme,
                                textRenderConfig = textRenderConfig,
                                slots = slots,
                                callbacks = callbacks,
                            )
                        }
                    }
                }
                is MessagePart.Attachment -> {
                    val onClick = callbacks.onAttachmentClick?.let { handler ->
                        { handler(message, part) }
                    }
                    val attachmentIndex = message.parts.take(index + 1)
                        .count { it is MessagePart.Attachment }
                    AttachmentContent(
                        message = message,
                        attachment = part,
                        partIndex = index,
                        isMine = isMine,
                        theme = theme,
                        strings = strings,
                        slots = slots,
                        callbacks = callbacks,
                        mediaRuntime = mediaRuntime,
                        onClick = onClick,
                        imageOnly = imageOnly,
                        isFirstAttachment = attachmentIndex == 1,
                    )
                }
                is MessagePart.Custom -> Text(
                    text = part.payload["text"].orEmpty().ifEmpty { part.type },
                    color = Color(textColor),
                    fontSize = theme.fontSize.sp
                )
                is MessagePart.AgentCardContent -> Text(
                    text = "[${part.card::class.simpleName ?: "AgentCard"}]",
                    color = Color(textColor),
                    fontSize = theme.fontSize.sp
                )
                is MessagePart.SystemNotice -> Text(
                    text = part.text,
                    color = Color(textColor),
                    fontSize = theme.fontSize.sp
                )
            }
        }
        if (showInsideTime) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MessageTimeAndStatus(
                    message = message,
                    isMine = isMine,
                    theme = theme,
                    strings = strings,
                    config = config,
                    modifier = Modifier
                )
            }
        }
    }
}
