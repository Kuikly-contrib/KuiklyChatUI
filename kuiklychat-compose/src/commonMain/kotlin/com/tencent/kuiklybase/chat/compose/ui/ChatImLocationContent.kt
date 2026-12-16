package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.aspectRatio
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatMediaContext
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

@Composable
internal fun LocationPartContent(
    message: ChatMessage,
    location: MessagePart.Location,
    isMine: Boolean,
    theme: ChatTheme,
    strings: ChatStrings,
    slots: ChatSlots,
    mediaRuntime: ChatMediaRuntime,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (slots.message.locationContent != null) {
        slots.message.locationContent.invoke(message, location, isMine, modifier)
        return
    }
    val shape = RoundedCornerShape(theme.bubbleRadiusSmall.dp + 6.dp)
    val bgColor = if (isMine) theme.outgoingBubbleColor else theme.incomingBubbleColor
    val titleColor = if (isMine) theme.outgoingTextColor else theme.incomingTextColor
    val subColor = if (isMine) theme.outgoingTextColor else theme.inkSoftColor
    val title = location.name.ifBlank { strings.im.location }
    val coords = "${formatCoord(location.latitude)}, ${formatCoord(location.longitude)}"
    val subtitle = location.address.ifBlank { coords }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(shape)
            .background(Color(bgColor), shape)
            .border(1.dp, Color(theme.borderColor), shape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = title, onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (location.snapshotUri.isNotBlank()) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                ChatImage(
                    mediaContext = ChatMediaContext.AttachmentPreview(
                        message = message,
                        attachment = MessagePart.Attachment(
                            id = "loc-${message.id}",
                            uri = location.snapshotUri,
                            mimeType = "image/*",
                        ),
                        source = location.snapshotUri,
                    ),
                    contentDescription = title,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    theme = theme,
                    strings = strings,
                    imageContent = slots.imageContent,
                    mediaRuntime = mediaRuntime,
                    errorContent = {},
                )
            }
        }
        Text(
            text = "📍 " + title,
            color = Color(titleColor),
            fontSize = theme.fontSize.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            color = Color(subColor).copy(alpha = if (isMine) 0.85f else 1f),
            fontSize = theme.smallFontSize.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatCoord(value: Double): String {
    val scaled = kotlin.math.round(value * 10000.0) / 10000.0
    return scaled.toString()
}
