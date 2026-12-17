package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.agentcard.parseInlineMarkdown
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import com.tencent.kuiklybase.chat.compose.core.TextPartDisplayMode
import com.tencent.kuiklybase.chat.compose.core.resolveTextPartDisplayMode
import com.tencent.kuiklybase.chat.compose.markdown.ChatMarkdownView

private const val STREAMING_CURSOR = " \u258E"

@Composable
internal fun TextPartContent(
    message: ChatMessage,
    part: MessagePart.Text,
    isMine: Boolean,
    theme: ChatTheme,
    textRenderConfig: ChatTextRenderConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    modifier: Modifier = Modifier,
) {
    slots.textPartContent?.invoke(message, part, isMine) ?: run {
        DefaultTextPartContent(
            message = message,
            part = part,
            isMine = isMine,
            theme = theme,
            textRenderConfig = textRenderConfig,
            slots = slots,
            callbacks = callbacks,
            modifier = modifier,
        )
    }
}

@Composable
private fun DefaultTextPartContent(
    message: ChatMessage,
    part: MessagePart.Text,
    isMine: Boolean,
    theme: ChatTheme,
    textRenderConfig: ChatTextRenderConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    modifier: Modifier = Modifier,
) {
    val textColor = if (isMine) theme.outgoingTextColor else theme.incomingTextColor
    val displayMode =
        resolveTextPartDisplayMode(
            format = part.format,
            status = message.status,
            config = textRenderConfig,
        )
    when (displayMode) {
        TextPartDisplayMode.PLAIN -> {
            val im = LocalChatIm.current
            if (im != null) {
                ChatImRichText(message, part.value, textColor, theme, im, callbacks, modifier)
                return
            }
            PlainTextPart(
                text = part.value,
                textColor = textColor,
                theme = theme,
                modifier = modifier,
            )
        }
        TextPartDisplayMode.PLAIN_WITH_CURSOR -> {
            PlainTextPart(
                text = part.value + STREAMING_CURSOR,
                textColor = textColor,
                theme = theme,
                modifier = modifier,
            )
        }
        TextPartDisplayMode.MARKDOWN -> {
            val isStreaming = message.status == MessageStatus.STREAMING
            if (isStreaming || hasBlockMarkdownSyntax(part.value)) {
                val latestLinkHandler = rememberUpdatedState(callbacks.onLinkClick)
                val latestCopyHandler = rememberUpdatedState(callbacks.onCopyToClipboard)
                val latestMessage = rememberUpdatedState(message)
                ChatMarkdownView(
                    content = part.value,
                    isMine = isMine,
                    theme = theme,
                    onLinkClick = { url ->
                        latestLinkHandler.value?.invoke(latestMessage.value, url)
                    },
                    isStreaming = isStreaming,
                    messageId = message.id,
                    onCopyCode = if (callbacks.onCopyToClipboard != null) {
                        { code -> latestCopyHandler.value?.invoke(code) }
                    } else null,
                    customBlocks = slots.markdownCustomBlocks,
                    modifier = modifier,
                )
            } else {
                val annotated = remember(part.value) { parseInlineMarkdown(part.value) }
                Text(
                    text = annotated,
                    color = Color(textColor),
                    fontSize = theme.fontSize.sp,
                    modifier = modifier,
                )
            }
        }
    }
}

@Composable
private fun PlainTextPart(
    text: String,
    textColor: Long,
    theme: ChatTheme,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = Color(textColor),
        fontSize = theme.fontSize.sp,
        modifier = modifier,
    )
}
