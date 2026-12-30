package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

/**
 * Optional built-in media and location builders for hosts that want default UI without
 * implementing their own [ChatMessageBuilders].
 */
@Suppress("DEPRECATION")
@Deprecated(
    message = "Prefer ChatSlots.messageRowContent / attachmentContent / systemMessageContent instead of ChatMessageBuilders.",
    level = DeprecationLevel.WARNING,
)
public object ChatDefaultMessageBuilders {

    @Composable
    public fun Image(
        message: ChatMessage,
        attachment: MessagePart.Attachment,
        isMine: Boolean,
        modifier: Modifier,
    ) {
        val env = LocalChatRenderEnv.current ?: return
        ImageAttachmentContent(
            message = message,
            attachment = attachment,
            isMine = isMine,
            theme = env.theme,
            strings = env.strings,
            slots = env.slots,
            mediaRuntime = env.mediaRuntime,
            imageOnly = isImageOnlyMessage(message),
            isFirstAttachment = message.parts.filterIsInstance<MessagePart.Attachment>().firstOrNull()?.id == attachment.id,
            modifier = modifier,
        )
    }

    @Composable
    public fun File(
        attachment: MessagePart.Attachment,
        isMine: Boolean,
        modifier: Modifier,
    ) {
        val theme = LocalChatRenderEnv.current?.theme ?: ChatTheme.Default
        FileAttachmentContent(
            attachment = attachment,
            isMine = isMine,
            theme = theme,
            modifier = modifier,
        )
    }

    @Composable
    public fun Video(
        message: ChatMessage,
        attachment: MessagePart.Attachment,
        isMine: Boolean,
        modifier: Modifier,
    ) {
        val env = LocalChatRenderEnv.current ?: return
        val im = LocalChatIm.current ?: return
        ChatImMediaAttachment(
            message = message,
            attachment = attachment,
            isMine = isMine,
            theme = env.theme,
            strings = env.strings,
            im = im,
            slots = env.slots,
            mediaRuntime = env.mediaRuntime,
            modifier = modifier,
        )
    }

    @Composable
    public fun Audio(
        message: ChatMessage,
        attachment: MessagePart.Attachment,
        isMine: Boolean,
        modifier: Modifier,
    ) {
        val env = LocalChatRenderEnv.current ?: return
        val im = LocalChatIm.current ?: return
        ChatImMediaAttachment(
            message = message,
            attachment = attachment,
            isMine = isMine,
            theme = env.theme,
            strings = env.strings,
            im = im,
            slots = env.slots,
            mediaRuntime = env.mediaRuntime,
            modifier = modifier,
        )
    }

    @Composable
    public fun Location(
        message: ChatMessage,
        location: MessagePart.Location,
        isMine: Boolean,
        modifier: Modifier,
        onClick: () -> Unit,
    ) {
        val env = LocalChatRenderEnv.current ?: return
        LocationPartContent(
            message = message,
            location = location,
            isMine = isMine,
            theme = env.theme,
            strings = env.strings,
            slots = env.slots,
            mediaRuntime = env.mediaRuntime,
            onClick = onClick,
            modifier = modifier,
        )
    }

    @Composable
    public fun System(
        message: ChatMessage,
        notice: MessagePart.SystemNotice,
    ) {
        val theme = LocalChatRenderEnv.current?.theme ?: ChatTheme.Default
        SystemMessageContent(
            message = message,
            notice = notice,
            theme = theme,
        )
    }

    /** Official ready-to-use builders matching Flyer's image, file, and system packages. */
    public fun standard(): ChatMessageBuilders = ChatMessageBuilders(
        imageMessageBuilder = { message, attachment, isMine, modifier, _ ->
            Image(message = message, attachment = attachment, isMine = isMine, modifier = modifier)
        },
        fileMessageBuilder = { _, attachment, isMine, modifier, _ ->
            File(attachment = attachment, isMine = isMine, modifier = modifier)
        },
        systemMessageBuilder = { message, notice ->
            System(message = message, notice = notice)
        },
    )

    /** Convenience preset injecting standard builders plus reference video, audio, and location cards. */
    public fun all(): ChatMessageBuilders = standard().copy(
        videoMessageBuilder = { message, attachment, isMine, modifier, _ ->
            Video(message = message, attachment = attachment, isMine = isMine, modifier = modifier)
        },
        audioMessageBuilder = { message, attachment, isMine, modifier, _ ->
            Audio(message = message, attachment = attachment, isMine = isMine, modifier = modifier)
        },
        locationMessageBuilder = { message, location, isMine, modifier, onClick ->
            Location(message = message, location = location, isMine = isMine, modifier = modifier, onClick = onClick)
        },
    )
}
