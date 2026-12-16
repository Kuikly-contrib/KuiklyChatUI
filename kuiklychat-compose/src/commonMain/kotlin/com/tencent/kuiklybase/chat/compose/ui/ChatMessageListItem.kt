package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import com.tencent.kuikly.compose.animation.core.Animatable
import com.tencent.kuikly.compose.animation.core.spring
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUserResolver
import com.tencent.kuiklybase.chat.compose.core.UserCache
import com.tencent.kuiklybase.chat.compose.core.groupStatus
import com.tencent.kuiklybase.chat.compose.core.systemNoticeOrNull

@Composable
internal fun ChatMessageListItem(
    rawMessage: ChatMessage,
    previous: ChatMessage?,
    next: ChatMessage?,
    nowMillis: Long,
    controller: ChatController,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    textRenderConfig: ChatTextRenderConfig,
    mediaRuntime: ChatMediaRuntime,
    rendererRegistry: MessageRendererRegistry,
    userResolution: ChatUserResolutionConfig?,
    userCache: UserCache?,
    latestResolver: State<ChatUserResolver?>?,
    resolverAvailable: Boolean,
    reserveSenderNameSpace: Boolean,
    animateEntrance: Boolean = false,
) {
    // Date-separator resolution does calendar/timezone math; deriving it runs on every
    // (re)composition of a visible row. Key it on the fields that actually affect the answer so
    // large config/theme snapshots are not compared field-by-field for every item.
    val dateLabel = remember(
        previous?.createdAt,
        rawMessage.createdAt,
        nowMillis,
        config.showDateSeparators,
        config.dateTimeFormatter,
        strings,
    ) {
        resolveDateSeparatorLabel(
            previous = previous,
            current = rawMessage,
            config = config,
            strings = strings,
            nowMillis = nowMillis,
        )
    }
    val effectivePrevious = if (
        breaksMessageGroupingAtDateBoundary(previous, rawMessage, config, strings, nowMillis)
    ) {
        null
    } else {
        previous
    }
    val effectiveNext = if (
        next != null && breaksMessageGroupingAtDateBoundary(rawMessage, next, config, strings, nowMillis)
    ) {
        null
    } else {
        next
    }
    val group = remember(rawMessage, effectivePrevious, effectiveNext, config.groupingWindowMillis) {
        rawMessage.groupStatus(
            previous = effectivePrevious,
            next = effectiveNext,
            groupingWindowMillis = config.groupingWindowMillis,
        )
    }
    val customRenderer = rendererRegistry.rendererFor(rawMessage)
    if (customRenderer != null) {
        val message = resolveListMessage(
            rawMessage = rawMessage,
            userResolution = userResolution,
            userCache = userCache,
            latestResolver = latestResolver,
            resolverAvailable = resolverAvailable,
        )
        val rendererContent: @Composable () -> Unit = {
            val messageTap = callbacks.onMessageClick?.let { handler -> { handler(message) } }
            customRenderer.Render(
                message,
                group,
                theme,
                Modifier.chatMessageGestures(
                    message = message,
                    callbacks = callbacks,
                    onTap = messageTap,
                ),
            )
        }
        ChatMessageListItemBody(
            messageId = rawMessage.id,
            dateLabel = dateLabel,
            messageCreatedAt = rawMessage.createdAt,
            theme = theme,
            slots = slots,
            animateEntrance = animateEntrance,
            content = {
                if (slots.messageRowContent != null) {
                    slots.messageRowContent.invoke(message, group, rendererContent)
                } else {
                    ChatMessageRow(
                        message = message,
                        groupStatus = group,
                        controller = controller,
                        theme = theme,
                        strings = strings,
                        config = config,
                        slots = slots,
                        callbacks = callbacks,
                        mediaRuntime = mediaRuntime,
                        content = rendererContent,
                        reserveSenderNameSpace = reserveSenderNameSpace,
                    )
                }
            },
        )
        return
    }

    val builders = slots.message.builders
    val systemNotice = rawMessage.systemNoticeOrNull
    if (systemNotice != null) {
        if (builders.systemMessageBuilder == null && slots.systemMessageContent == null) return
        ChatMessageListItemBody(
            messageId = rawMessage.id,
            dateLabel = dateLabel,
            messageCreatedAt = rawMessage.createdAt,
            theme = theme,
            slots = slots,
            animateEntrance = animateEntrance,
            content = {
                when {
                    builders.systemMessageBuilder != null -> builders.systemMessageBuilder.invoke(rawMessage, systemNotice)
                    slots.systemMessageContent != null -> slots.systemMessageContent.invoke(rawMessage, systemNotice)
                }
            },
        )
        return
    }

    val message = resolveListMessage(
        rawMessage = rawMessage,
        userResolution = userResolution,
        userCache = userCache,
        latestResolver = latestResolver,
        resolverAvailable = resolverAvailable,
    )

    ChatMessageListItemBody(
        messageId = rawMessage.id,
        dateLabel = dateLabel,
        messageCreatedAt = rawMessage.createdAt,
        theme = theme,
        slots = slots,
        animateEntrance = animateEntrance,
        content = {
            if (slots.messageContent != null) {
                slots.messageContent.invoke(message, group)
            } else {
                DefaultChatMessageRow(
                    message = message,
                    groupStatus = group,
                    controller = controller,
                    theme = theme,
                    strings = strings,
                    config = config,
                    slots = slots,
                    callbacks = callbacks,
                    textRenderConfig = textRenderConfig,
                    mediaRuntime = mediaRuntime,
                    reserveSenderNameSpace = reserveSenderNameSpace,
                )
            }
        },
    )
}

@Composable
private fun ChatMessageListItemBody(
    messageId: String,
    dateLabel: String?,
    messageCreatedAt: Long,
    theme: ChatTheme,
    slots: ChatSlots,
    animateEntrance: Boolean = false,
    content: @Composable () -> Unit,
) {
    val entrance = remember(messageId) { Animatable(if (animateEntrance) 0f else 1f) }
    LaunchedEffect(messageId, animateEntrance) {
        if (animateEntrance && entrance.value < 1f) {
            entrance.animateTo(1f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 400f))
        }
    }
    val animModifier = if (animateEntrance) {
        Modifier.graphicsLayer {
            val p = entrance.value.coerceIn(0f, 1.15f)
            translationY = (1f - p) * 48f
            alpha = p.coerceIn(0f, 1f)
            val s = 0.90f + 0.10f * p
            scaleX = s
            scaleY = s
        }
    } else {
        Modifier
    }
    Column(modifier = Modifier.fillMaxWidth().then(animModifier)) {
        val im = LocalChatIm.current
        if (im != null && im.firstUnreadMessageId == messageId) ChatImUnreadDivider(im.strings.newMessages, theme)
        if (dateLabel != null) {
            ChatMessageDateHeader(
                label = dateLabel,
                theme = theme,
                slots = slots,
                timestampMillis = messageCreatedAt,
            )
        }
        content()
    }
}

@Composable
private fun resolveListMessage(
    rawMessage: ChatMessage,
    userResolution: ChatUserResolutionConfig?,
    userCache: UserCache?,
    latestResolver: State<ChatUserResolver?>?,
    resolverAvailable: Boolean,
): ChatMessage {
    if (
        userResolution != null &&
        userCache != null &&
        latestResolver != null
    ) {
        return rememberResolvedMessage(
            message = rawMessage,
            cache = userCache,
            namespace = userResolution.cacheNamespace,
            latestResolver = latestResolver,
            resolverAvailable = resolverAvailable,
        )
    }
    return rawMessage
}

@Composable
internal fun rememberNewTailEntranceIds(
    controller: ChatController,
    conversationKey: String,
    messages: List<ChatMessage>,
    initialRevealReady: Boolean,
): Set<String> {
    val knownMessageIds = remember(controller, conversationKey) { HashSet<String>() }
    val animatedNewIds = remember(controller, conversationKey) { HashSet<String>() }
    val seeded = remember(controller, conversationKey) { booleanArrayOf(false) }
    if (initialRevealReady) {
        if (!seeded[0]) {
            knownMessageIds.addAll(messages.map { it.id })
            seeded[0] = true
        } else {
            val tail = messages.lastOrNull()
            if (tail != null && tail.id !in knownMessageIds) {
                animatedNewIds.add(tail.id)
            }
            knownMessageIds.addAll(messages.map { it.id })
        }
    }
    return animatedNewIds
}
