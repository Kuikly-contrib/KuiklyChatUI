@file:Suppress("DEPRECATION")

package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

@Composable
internal fun AttachmentContent(
    message: ChatMessage,
    attachment: MessagePart.Attachment,
    partIndex: Int,
    isMine: Boolean,
    theme: ChatTheme,
    strings: ChatStrings,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    mediaRuntime: ChatMediaRuntime,
    onClick: (() -> Unit)?,
    imageOnly: Boolean = false,
    isFirstAttachment: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val gestureModifier = modifier.chatMessageGestures(
        message = message,
        callbacks = callbacks,
        onTap = onClick,
        enableLongPress = true,
    )
    val clickHandler = onClick ?: {}
    val builders = slots.message.builders
    val typedBuilder = when (attachmentBuilderKind(attachment.mimeType)) {
        ChatAttachmentBuilderKind.IMAGE -> builders.imageMessageBuilder
        ChatAttachmentBuilderKind.VIDEO -> builders.videoMessageBuilder
        ChatAttachmentBuilderKind.AUDIO -> builders.audioMessageBuilder
        ChatAttachmentBuilderKind.FILE -> builders.fileMessageBuilder
    }
    if (typedBuilder != null) {
        typedBuilder.invoke(message, attachment, isMine, gestureModifier, clickHandler)
        return
    }
    if (slots.attachmentContent != null) {
        slots.attachmentContent.invoke(message, attachment, isMine, gestureModifier, clickHandler)
        return
    }
    // Flyer-style core dispatch: uninjected media/file builders render empty.
}
