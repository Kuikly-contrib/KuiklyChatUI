package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.animation.core.animateFloatAsState
import com.tencent.kuikly.compose.animation.core.spring
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.layout.widthIn
import com.tencent.kuikly.compose.foundation.layout.wrapContentWidth
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.platform.LocalConfiguration
import com.tencent.kuikly.compose.ui.platform.LocalDensity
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
import com.tencent.kuiklybase.chat.compose.core.containsSystemNotice
import com.tencent.kuiklybase.chat.compose.core.regenerateMessage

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
    val im = LocalChatIm.current
    val isMine = message.outgoing || message.author.id == controller.currentUser.id
    val receiptLabel = if (im != null && isMine && message.status == MessageStatus.SENT) {
        chatImReceiptLabel(message, controller.currentUser.id, im.strings)
    } else {
        null
    }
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
    val inSelection = im?.isSelectionMode == true && !message.isDeleted
    val isSelected = inSelection && message.id in im.selectedMessageIds
    val swipeEnabled = im != null && im.enableSwipeToReply && !im.isSelectionMode &&
        !message.isDeleted && message.status == MessageStatus.SENT
    val density = LocalDensity.current
    val swipeTriggerPx = with(density) { 56.dp.toPx() }
    val swipeMaxPx = with(density) { 80.dp.toPx() }
    var swipeOffsetX by remember(message.id) { mutableFloatStateOf(0f) }
    val animatedSwipeX by animateFloatAsState(
        targetValue = swipeOffsetX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "swipe-to-reply",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (inSelection) {
                    Modifier.clickable { im.onToggleSelect(message.id) }
                } else {
                    Modifier
                }
            ),
    ) {
        slots.message.headerContent?.invoke(message)
        val maxWidth = LocalConfiguration.current.screenWidthDp.dp
        val leftAvatarInset = if (!isMine && (showAvatar || reserveAvatarSpace)) avatarInset else 0.dp
        val rightAvatarInset = if (isMine && (showAvatar || reserveAvatarSpace)) avatarInset else 0.dp
        val selectionInset = if (inSelection) 32.dp else 0.dp
        val horizontalPadding = (theme.contentPadding * 2).dp
        val availableWidth = (maxWidth - horizontalPadding - leftAvatarInset - rightAvatarInset - selectionInset)
            .coerceAtLeast(120.dp)
        val isAgentFullWidth = config.messageLayoutStyle == ChatMessageLayoutStyle.AGENT_ASSISTANT && !isMine
        val bubbleMaxWidth = if (isAgentFullWidth) availableWidth else availableWidth * config.bubbleMaxWidthRatio

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .swipeToReplyGesture(
                    key = message.id,
                    enabled = swipeEnabled,
                    triggerPx = swipeTriggerPx,
                    maxOffsetPx = swipeMaxPx,
                    onOffsetChange = { swipeOffsetX = it },
                    onTriggerReply = { im?.onReply(message) },
                )
                .padding(
                    top = messageRowTopPadding(groupStatus),
                    start = theme.contentPadding.dp,
                    end = theme.contentPadding.dp,
                ),
        ) {
        SwipeReplyIndicator(
            offsetX = animatedSwipeX,
            triggerPx = swipeTriggerPx,
            accentColor = Color(theme.accentColor),
            surfaceColor = Color(theme.surfaceMutedColor),
            modifier = Modifier.align(Alignment.CenterStart),
        )

        val bubbleColumnAlign = if (isMine) Alignment.End else Alignment.Start

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = animatedSwipeX },
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (inSelection) {
                Box(
                    modifier = Modifier
                        .padding(end = 10.dp, bottom = 6.dp)
                        .size(22.dp)
                        .background(
                            if (isSelected) Color(theme.accentColor) else Color.Transparent,
                            CircleShape,
                        )
                        .border(
                            1.5.dp,
                            Color(if (isSelected) theme.accentColor else theme.placeholderColor),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Text("✓", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
            slots.message.leadingContent?.invoke(message)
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
                slots.message.topContent?.invoke(message)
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

                val bubbleContent: @Composable () -> Unit = {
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
                }
                if (im != null) {
                    ChatImMessageBody(message, theme, im, isMine, slots.message.quoteContent, bubbleContent)
                    ChatImMessageFooter(message, theme, im)
                } else {
                    bubbleContent()
                }
                val aiActions = callbacks.aiActions
                if (aiActions != null && !isMine && !message.isDeleted && !message.containsSystemNotice) {
                    val citations = aiActions.citationsForMessage(message)
                    if (citations.isNotEmpty()) {
                        ChatAiCitationsStrip(
                            message = message,
                            citations = citations,
                            theme = theme,
                            onCitationClick = { citation ->
                                val handler = aiActions.onCitationClick
                                if (handler != null) {
                                    handler(message, citation)
                                } else if (citation.url.isNotBlank()) {
                                    callbacks.onLinkClick?.invoke(message, citation.url)
                                }
                            },
                        )
                    }
                    if (aiActions.showActionBar &&
                        (message.status == MessageStatus.SENT || message.status == MessageStatus.STREAMING_PARTIAL)
                    ) {
                        val copyText = extractChatMessageCopyText(message)
                        val copyHandler = when {
                            aiActions.onCopy != null -> ({ aiActions.onCopy.invoke(message) })
                            callbacks.onCopyToClipboard != null && copyText.isNotBlank() -> ({
                                callbacks.onCopyToClipboard.invoke(copyText)
                            })
                            else -> null
                        }
                        val regenHandler = aiActions.onRegenerate?.let { handler -> { handler(message) } }
                            ?: { controller.regenerateMessage(message.id); Unit }
                        ChatAiReplyActionBar(
                            message = message,
                            theme = theme,
                            strings = strings,
                            actions = aiActions,
                            onCopy = copyHandler,
                            onRegenerate = regenHandler,
                        )
                    }
                }

                if (config.timeAndStatusPosition == TimeAndStatusPosition.BELOW_BUBBLE &&
                    (shouldShowTimeAndStatus(groupStatus, config) || (config.showStatus && receiptLabel != null))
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
                            readLabel = receiptLabel,
                            modifier = Modifier.align(if (isMine) Alignment.End else Alignment.Start),
                        )
                    }
                }
                slots.message.bottomContent?.invoke(message)
            }
            slots.message.trailingContent?.invoke(message)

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
