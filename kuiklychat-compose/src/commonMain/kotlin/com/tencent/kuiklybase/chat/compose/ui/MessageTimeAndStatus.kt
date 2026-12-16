package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.Path
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.graphics.StrokeJoin
import com.tencent.kuikly.compose.ui.graphics.drawscope.Stroke
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessageGroupStatus
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import com.tencent.kuiklybase.chat.compose.core.UtcChatDateTimeFormatter

public enum class TimeAndStatusPosition {
    BELOW_BUBBLE,
    INSIDE_BUBBLE
}

/** Legacy UTC helper; prefer [ChatScreenConfig.dateTimeFormatter]. */
public fun formatMessageTime(timestamp: Long, pattern: String = "HH:mm"): String =
    UtcChatDateTimeFormatter.formatMessageTime(timestamp, pattern)

public fun statusLabel(status: MessageStatus, strings: ChatStrings): String? = sharedStatusLabel(status, strings).takeIf { it.isNotEmpty() }

/** Shared copy for both UIs; FAILED maps to retry at the action layer. */
internal fun sharedStatusLabel(status: MessageStatus, strings: ChatStrings): String = when (status) {
    MessageStatus.SENDING -> strings.sending
    MessageStatus.STREAMING -> strings.streaming
    MessageStatus.STREAMING_PARTIAL -> strings.partial
    MessageStatus.CANCELLED -> strings.cancelled
    MessageStatus.FAILED -> strings.retry
    MessageStatus.SENT -> ""
}

public fun shouldShowTimeAndStatus(
    groupStatus: MessageGroupStatus,
    config: ChatScreenConfig,
): Boolean = shouldShowGroupedRowChrome(
    groupStatus = groupStatus,
    enabled = config.showTime || config.showStatus,
    hideWhenGrouped = config.hideTimeWhenGrouped,
)

@Composable
internal fun MessageTimeAndStatus(
    message: ChatMessage,
    isMine: Boolean,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    modifier: Modifier = Modifier,
    readLabel: String? = null,
) {
    if (!config.showTime && !config.showStatus) return
    val timeText = if (config.showTime) {
        config.dateTimeFormatter.formatMessageTime(message.createdAt, config.timeFormat)
    } else {
        ""
    }
    val statusText = if (!config.showStatus) null else if (isMine && message.status == MessageStatus.SENT) {
        readLabel
    } else statusLabel(message.status, strings)
    if (timeText.isEmpty() && statusText == null) return

    if (isMine && message.status == MessageStatus.SENT && readLabel != null) {
        val isRead = readLabel != strings.im.delivered
        Row(
            modifier = modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (timeText.isNotEmpty()) {
                Text(
                    text = timeText,
                    color = Color(theme.timeTextColor),
                    fontSize = theme.smallFontSize.sp,
                )
            }
            ReceiptCheckIcon(
                isRead = isRead,
                color = Color(0xFF16A34A),
                modifier = Modifier.size(14.dp),
            )
        }
        return
    }

    val label = when {
        timeText.isNotEmpty() && statusText != null -> "$timeText · $statusText"
        timeText.isNotEmpty() -> timeText
        else -> statusText.orEmpty()
    }

    Row(
        modifier = modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(theme.timeTextColor),
            fontSize = theme.smallFontSize.sp
        )
    }
}

/** Lucide `check` / `check-check` paths drawn directly so tint renders reliably on all targets. */
@Composable
private fun ReceiptCheckIcon(
    isRead: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (isRead) {
            drawPath(
                Path().apply {
                    moveTo(18f * sx, 6f * sy)
                    lineTo(7f * sx, 17f * sy)
                    lineTo(2f * sx, 12f * sy)
                },
                color,
                style = stroke,
            )
            drawPath(
                Path().apply {
                    moveTo(22f * sx, 10f * sy)
                    lineTo(14.5f * sx, 17.5f * sy)
                    lineTo(13f * sx, 16f * sy)
                },
                color,
                style = stroke,
            )
        } else {
            drawPath(
                Path().apply {
                    moveTo(20f * sx, 6f * sy)
                    lineTo(9f * sx, 17f * sy)
                    lineTo(4f * sx, 12f * sy)
                },
                color,
                style = stroke,
            )
        }
    }
}
