package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.BoxWithConstraints
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.layout.widthIn
import com.tencent.kuikly.compose.foundation.layout.wrapContentWidth
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessageGroupStatus
import com.tencent.kuiklybase.chat.compose.core.MessageStatus

@Composable
internal fun ChatMessageRow(
    message: ChatMessage,
    groupStatus: MessageGroupStatus,
    controller: ChatController,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    textRenderConfig: ChatTextRenderConfig = ChatTextRenderConfig.Default,
    mediaRuntime: ChatMediaRuntime,
    content: @Composable () -> Unit,
    reserveSenderNameSpace: Boolean = false,
) {
    val isMine = message.outgoing || message.author.id == controller.currentUser.id
    val showAvatar = shouldShowAvatar(groupStatus, config.showAvatar, config.hideAvatarWhenGrouped)
    val reserveAvatarSpace = shouldReserveAvatarSpace(
        groupStatus,
        config.showAvatar,
        config.hideAvatarWhenGrouped,
    )
    val avatarSize = config.avatarSizeDp.dp
    val avatarInset = avatarSize + 8.dp
    val showName = config.showSenderName && !isMine &&
        (groupStatus == MessageGroupStatus.SINGLE || groupStatus == MessageGroupStatus.FIRST)
    val avatarClick = callbacks.onAvatarClick?.let { handler -> { handler(message.author) } }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = messageRowTopPadding(groupStatus),
                start = theme.contentPadding.dp,
                end = theme.contentPadding.dp,
            ),
    ) {
        val leftAvatarInset = if (!isMine && (showAvatar || reserveAvatarSpace)) avatarInset else 0.dp
        val rightAvatarInset = if (isMine && (showAvatar || reserveAvatarSpace)) avatarInset else 0.dp
        val availableWidth = maxWidth - leftAvatarInset - rightAvatarInset
        val isAgentFullWidth = config.messageLayoutStyle == ChatMessageLayoutStyle.AGENT_ASSISTANT && !isMine
        val bubbleMaxWidth = if (isAgentFullWidth) availableWidth else availableWidth * config.bubbleMaxWidthRatio

        val bubbleColumnAlign = if (isMine) Alignment.End else Alignment.Start

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (!isMine && showAvatar) {
                ChatAvatar(
                    user = message.author,
                    theme = theme,
                    strings = strings,
                    size = avatarSize,
                    onClick = avatarClick,
                    modifier = Modifier.padding(end = 8.dp),
                    avatarContent = slots.avatarContent,
                    imageContent = slots.imageContent,
                    mediaRuntime = mediaRuntime,
                )
            } else if (!isMine && reserveAvatarSpace) {
                Spacer(modifier = Modifier.width(avatarInset))
            }

            Column(
                modifier = Modifier
                    .widthIn(max = bubbleMaxWidth)
                    .wrapContentWidth(align = bubbleColumnAlign),
                horizontalAlignment = bubbleColumnAlign,
            ) {
                if (showName) {
                    if (message.author.name.isNotEmpty()) {
                        Text(
                            text = message.author.name,
                            color = Color(theme.placeholderColor),
                            fontSize = theme.smallFontSize.sp,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    } else if (reserveSenderNameSpace) {
                        Text(
                            text = "",
                            color = Color(theme.placeholderColor),
                            fontSize = theme.smallFontSize.sp,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.wrapContentWidth(align = bubbleColumnAlign),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                ) {
                    content()
                    if (config.showStatus && message.status == MessageStatus.FAILED) {
                        ChatPressableText(
                            enabled = true,
                            onClick = {
                                callbacks.onRetryClick?.invoke(message)
                                    ?: controller.dispatch(ChatIntent.RetryMessage(message.id))
                            },
                            modifier = Modifier.padding(start = 8.dp),
                            onClickLabel = strings.retry,
                        ) { _ ->
                            Text(
                                text = strings.retry,
                                color = Color(theme.errorColor),
                                fontSize = theme.smallFontSize.sp,
                            )
                        }
                        if (callbacks.onRestoreDraftClick != null) {
                            ChatPressableText(
                                enabled = true,
                                onClick = { callbacks.onRestoreDraftClick.invoke(message) },
                                modifier = Modifier.padding(start = 8.dp),
                                onClickLabel = strings.restoreDraft,
                            ) { _ ->
                                Text(
                                    text = strings.restoreDraft,
                                    color = Color(theme.accentColor),
                                    fontSize = theme.smallFontSize.sp,
                                )
                            }
                        }
                    }
                }

                if (config.timeAndStatusPosition == TimeAndStatusPosition.BELOW_BUBBLE &&
                    shouldShowTimeAndStatus(groupStatus, config)
                ) {
                    if (slots.timeAndStatusContent != null) {
                        slots.timeAndStatusContent.invoke(message, isMine)
                    } else {
                        MessageTimeAndStatus(
                            message = message,
                            isMine = isMine,
                            theme = theme,
                            strings = strings,
                            config = config,
                            modifier = Modifier.align(if (isMine) Alignment.End else Alignment.Start),
                        )
                    }
                }
            }

            if (isMine && showAvatar) {
                ChatAvatar(
                    user = message.author,
                    theme = theme,
                    strings = strings,
                    size = avatarSize,
                    onClick = avatarClick,
                    modifier = Modifier.padding(start = 8.dp),
                    avatarContent = slots.avatarContent,
                    imageContent = slots.imageContent,
                    mediaRuntime = mediaRuntime,
                )
            } else if (isMine && reserveAvatarSpace) {
                Spacer(modifier = Modifier.width(avatarInset))
            }
        }
    }
}

@Composable
internal fun DefaultChatMessageRow(
    message: ChatMessage,
    groupStatus: MessageGroupStatus,
    controller: ChatController,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    textRenderConfig: ChatTextRenderConfig = ChatTextRenderConfig.Default,
    mediaRuntime: ChatMediaRuntime,
    reserveSenderNameSpace: Boolean = false,
) {
    val rowContent: @Composable () -> Unit = {
        TextBubbleContent(
            message = message,
            groupStatus = groupStatus,
            isMine = message.outgoing || message.author.id == controller.currentUser.id,
            theme = theme,
            strings = strings,
            config = config,
            slots = slots,
            callbacks = callbacks,
            textRenderConfig = textRenderConfig,
            mediaRuntime = mediaRuntime,
        )
    }

    if (slots.messageRowContent != null) {
        slots.messageRowContent.invoke(message, groupStatus, rowContent)
    } else {
        ChatMessageRow(
            message = message,
            groupStatus = groupStatus,
            controller = controller,
            theme = theme,
            strings = strings,
            config = config,
            slots = slots,
            callbacks = callbacks,
            mediaRuntime = mediaRuntime,
            content = rowContent,
            reserveSenderNameSpace = reserveSenderNameSpace,
        )
    }
}
