package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatMediaContext
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

@Composable
internal fun ImageAttachmentContent(
    message: ChatMessage,
    attachment: MessagePart.Attachment,
    isMine: Boolean,
    theme: ChatTheme,
    strings: ChatStrings,
    slots: ChatSlots,
    mediaRuntime: ChatMediaRuntime,
    imageOnly: Boolean = false,
    isFirstAttachment: Boolean = true,
    compactTileSizeDp: Float? = null,
    modifier: Modifier = Modifier,
) {
    val displaySource = attachmentDisplaySource(attachment)
    val topPadding = if (imageOnly && isFirstAttachment) 0.dp else 4.dp
    val (widthDp, heightDp) = if (compactTileSizeDp != null) {
        compactTileSizeDp to compactTileSizeDp
    } else {
        boundedImageSizeDp(attachment.width, attachment.height)
    }
    val imageModifier = Modifier
        .size(widthDp.dp, heightDp.dp)
        .then(
            if (imageOnly && compactTileSizeDp == null) {
                Modifier
            } else {
                Modifier.clip(RoundedCornerShape(theme.bubbleRadiusSmall.dp))
            }
        )
    val progress = LocalChatIm.current?.uploadProgress?.get(attachment.id)
        ?: LocalChatIm.current?.uploadProgress?.get(message.id)
    Box(
        modifier = modifier
            .padding(top = topPadding),
    ) {
        ChatImage(
            mediaContext = ChatMediaContext.AttachmentPreview(
                message = message,
                attachment = attachment,
                source = displaySource,
            ),
            contentDescription = attachment.name.ifEmpty { null },
            modifier = imageModifier,
            theme = theme,
            strings = strings,
            imageContent = slots.imageContent,
            mediaRuntime = mediaRuntime,
            errorContent = {
                ChatImageErrorPlaceholder(theme = theme, strings = strings)
            },
        )
        if (progress != null && progress < 1f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0x66000000), RoundedCornerShape(theme.bubbleRadiusSmall.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    color = Color.White,
                    fontSize = theme.fontSize.sp,
                )
            }
        }
    }
}

internal fun attachmentAspectRatio(width: Int?, height: Int?): Float {
    if (width != null && height != null && width > 0 && height > 0) {
        return (width.toFloat() / height.toFloat()).coerceIn(0.5f, 2.2f)
    }
    return 4f / 3f
}

internal fun boundedImageSizeDp(
    width: Int?,
    height: Int?,
    maxWidthDp: Float = 188f,
    maxHeightDp: Float = 200f,
): Pair<Float, Float> {
    val ratio = attachmentAspectRatio(width, height)
    val wAtMaxH = maxHeightDp * ratio
    val (rawW, rawH) = if (wAtMaxH <= maxWidthDp) {
        wAtMaxH to maxHeightDp
    } else {
        maxWidthDp to (maxWidthDp / ratio)
    }
    return rawW.coerceIn(96f, maxWidthDp) to rawH.coerceIn(84f, maxHeightDp)
}
