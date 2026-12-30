@file:Suppress("DEPRECATION")

package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

/**
 * Flyer-style per-type message builders.
 *
 * Core handles outer row chrome (avatar, gestures, time/status, reactions, reply/pin) plus
 * built-in text, system notice, and unsupported fallbacks. Image, file, video, audio, and
 * location parts render empty unless the host injects the corresponding builder (or uses
 * [ChatDefaultMessageBuilders]).
 */
@Deprecated(
    message = "Prefer ChatSlots.messageRowContent (plus textPartContent / attachmentContent / systemMessageContent) for unified message customization.",
    level = DeprecationLevel.WARNING,
)
public data class ChatMessageBuilders(
    val textMessageBuilder: (
        @Composable (
            message: ChatMessage,
            part: MessagePart.Text,
            isMine: Boolean,
            modifier: Modifier,
        ) -> Unit
    )? = null,
    val textStreamMessageBuilder: (
        @Composable (
            message: ChatMessage,
            part: MessagePart.TextStream,
            isMine: Boolean,
            modifier: Modifier,
        ) -> Unit
    )? = null,
    val imageMessageBuilder: (
        @Composable (
            message: ChatMessage,
            attachment: MessagePart.Attachment,
            isMine: Boolean,
            modifier: Modifier,
            onClick: () -> Unit,
        ) -> Unit
    )? = null,
    val fileMessageBuilder: (
        @Composable (
            message: ChatMessage,
            attachment: MessagePart.Attachment,
            isMine: Boolean,
            modifier: Modifier,
            onClick: () -> Unit,
        ) -> Unit
    )? = null,
    val videoMessageBuilder: (
        @Composable (
            message: ChatMessage,
            attachment: MessagePart.Attachment,
            isMine: Boolean,
            modifier: Modifier,
            onClick: () -> Unit,
        ) -> Unit
    )? = null,
    val audioMessageBuilder: (
        @Composable (
            message: ChatMessage,
            attachment: MessagePart.Attachment,
            isMine: Boolean,
            modifier: Modifier,
            onClick: () -> Unit,
        ) -> Unit
    )? = null,
    val locationMessageBuilder: (
        @Composable (
            message: ChatMessage,
            location: MessagePart.Location,
            isMine: Boolean,
            modifier: Modifier,
            onClick: () -> Unit,
        ) -> Unit
    )? = null,
    val systemMessageBuilder: (
        @Composable (
            message: ChatMessage,
            notice: MessagePart.SystemNotice,
        ) -> Unit
    )? = null,
    val customMessageBuilder: (
        @Composable (
            message: ChatMessage,
            part: MessagePart.Custom,
            isMine: Boolean,
            modifier: Modifier,
        ) -> Unit
    )? = null,
    val unsupportedMessageBuilder: (
        @Composable (
            message: ChatMessage,
            isMine: Boolean,
        ) -> Unit
    )? = null,
) {
    public companion object {
        public val Empty: ChatMessageBuilders = ChatMessageBuilders()
    }
}

internal enum class ChatAttachmentBuilderKind {
    IMAGE,
    VIDEO,
    AUDIO,
    FILE,
}

internal fun attachmentBuilderKind(mimeType: String): ChatAttachmentBuilderKind = when {
    isImageMimeType(mimeType) -> ChatAttachmentBuilderKind.IMAGE
    isVideoMimeType(mimeType) -> ChatAttachmentBuilderKind.VIDEO
    isAudioMimeType(mimeType) -> ChatAttachmentBuilderKind.AUDIO
    else -> ChatAttachmentBuilderKind.FILE
}

@Suppress("DEPRECATION")
internal fun hasRenderablePart(part: MessagePart, slots: ChatSlots): Boolean {
    val builders = slots.message.builders
    return when (part) {
        is MessagePart.Text -> true
        is MessagePart.TextStream -> true
        is MessagePart.SystemNotice -> builders.systemMessageBuilder != null || slots.systemMessageContent != null
        is MessagePart.Custom -> true
        is MessagePart.AgentCardContent -> true
        is MessagePart.Unsupported -> true
        is MessagePart.Location -> builders.locationMessageBuilder != null || slots.message.locationContent != null
        is MessagePart.Attachment -> {
            if (slots.attachmentContent != null) return true
            when (attachmentBuilderKind(part.mimeType)) {
                ChatAttachmentBuilderKind.IMAGE -> builders.imageMessageBuilder != null
                ChatAttachmentBuilderKind.VIDEO -> builders.videoMessageBuilder != null
                ChatAttachmentBuilderKind.AUDIO -> builders.audioMessageBuilder != null
                ChatAttachmentBuilderKind.FILE -> builders.fileMessageBuilder != null
            }
        }
    }
}

internal data class ChatRenderEnv(
    val theme: ChatTheme,
    val strings: ChatStrings,
    val slots: ChatSlots,
    val mediaRuntime: ChatMediaRuntime,
)

internal val LocalChatRenderEnv = compositionLocalOf<ChatRenderEnv?> { null }
