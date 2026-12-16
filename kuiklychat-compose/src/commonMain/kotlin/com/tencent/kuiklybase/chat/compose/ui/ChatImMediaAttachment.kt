package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.tencent.kuikly.compose.animation.core.LinearEasing
import com.tencent.kuikly.compose.animation.core.RepeatMode
import com.tencent.kuikly.compose.animation.core.animateFloat
import com.tencent.kuikly.compose.animation.core.infiniteRepeatable
import com.tencent.kuikly.compose.animation.core.rememberInfiniteTransition
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.aspectRatio
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.layout.widthIn
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.geometry.CornerRadius
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.geometry.Size
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.Path
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import com.tencent.kuiklybase.chat.compose.core.ChatMediaContext
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

/** Voice and video cards; playback is delegated to ChatCallbacks.onAttachmentClick. */
@Composable
internal fun ChatImMediaAttachment(
    message: ChatMessage,
    attachment: MessagePart.Attachment,
    isMine: Boolean,
    theme: ChatTheme,
    strings: ChatStrings,
    im: ChatImContext,
    slots: ChatSlots,
    mediaRuntime: ChatMediaRuntime,
    modifier: Modifier,
) {
    val rawDurationMillis = attachment.durationMillis ?: im.actions.attachmentDurationMillis(attachment)
    val duration = rawDurationMillis?.let(::formatMediaDuration)
    val textColor = Color(if (isMine) theme.outgoingTextColor else theme.incomingTextColor)
    if (isAudioMimeType(attachment.mimeType)) {
        val player = im.audioPlayer
        val audioState = player?.state?.collectAsState()?.value
        val isCurrent = audioState?.activeAttachmentId == attachment.id
        val isPlaying = isCurrent && audioState?.isPlaying == true
        val totalMs = (if (isCurrent && (audioState?.durationMillis ?: 0L) > 0L) audioState?.durationMillis else rawDurationMillis) ?: 0L
        val progress = if (isCurrent && totalMs > 0L) {
            ((audioState?.positionMillis ?: 0L).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val seconds = (totalMs / 1000).toInt()
        val displayTime = if (isCurrent && (audioState?.positionMillis ?: 0L) > 0L) {
            formatMediaDuration(audioState?.positionMillis ?: 0L)
        } else {
            duration
        }
        Row(
            modifier.padding(top = 4.dp)
                .widthIn(min = (128 + seconds.coerceAtMost(60) * 2).dp)
                .background(
                    Color(if (isMine) theme.outgoingBubbleColor else theme.incomingBubbleColor),
                    RoundedCornerShape(theme.bubbleRadius.dp),
                )
                .then(
                    if (player != null) {
                        Modifier.clickable(onClickLabel = if (isPlaying) im.strings.pause else im.strings.play) {
                            player.togglePlay(message, attachment)
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VoicePlayPauseButton(isPlaying = isPlaying, isMine = isMine, theme = theme)
            AudioWaveformBars(progress = progress, isPlaying = isPlaying, activeColor = textColor)
            Text(
                listOfNotNull(im.strings.voice.takeIf { displayTime == null }, displayTime).joinToString(" "),
                color = textColor,
                fontSize = theme.smallFontSize.sp,
            )
        }
        return
    }
    val preview = attachment.previewUri.trim()
    Box(
        modifier.padding(top = 4.dp).fillMaxWidth().aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(theme.bubbleRadiusSmall.dp + 6.dp)).background(Color(0xFF111827)),
        contentAlignment = Alignment.Center,
    ) {
        if (preview.isNotEmpty()) {
            ChatImage(
                mediaContext = ChatMediaContext.AttachmentPreview(message, attachment, preview),
                contentDescription = attachment.name.ifEmpty { im.strings.video },
                modifier = Modifier.fillMaxSize(), theme = theme, strings = strings,
                imageContent = slots.imageContent, mediaRuntime = mediaRuntime, errorContent = {},
            )
        }
        Box(Modifier.size(48.dp).background(Color(0x99000000), CircleShape), contentAlignment = Alignment.Center) {
            PlayTriangleIcon(color = Color.White, size = 20.dp)
        }
        Column(Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.End) {
            Box(Modifier.weight(1f)) {}
            if (duration != null) {
                Text(duration, color = Color.White, fontSize = theme.smallFontSize.sp,
                    modifier = Modifier.background(Color(0x99000000), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp))
            }
        }
    }
}

@Composable
private fun VoicePlayPauseButton(isPlaying: Boolean, isMine: Boolean, theme: ChatTheme) {
    val containerColor = if (isMine) {
        Color.White.copy(alpha = 0.2f)
    } else {
        Color(theme.accentColor).copy(alpha = 0.12f)
    }
    val iconColor = if (isMine) {
        Color(theme.outgoingTextColor)
    } else {
        Color(theme.accentColor)
    }
    Box(
        modifier = Modifier.size(28.dp).background(containerColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (isPlaying) {
            PauseBarsIcon(color = iconColor, size = 13.dp)
        } else {
            PlayTriangleIcon(color = iconColor, size = 13.dp)
        }
    }
}

@Composable
private fun PlayTriangleIcon(color: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.50f)
            lineTo(w * 0.24f, h * 0.86f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
private fun PauseBarsIcon(color: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barWidth = w * 0.24f
        val barHeight = h * 0.68f
        val top = (h - barHeight) / 2f
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.20f, top),
            size = Size(barWidth, barHeight),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.56f, top),
            size = Size(barWidth, barHeight),
            cornerRadius = radius,
        )
    }
}

@Composable
private fun AudioWaveformBars(progress: Float, isPlaying: Boolean, activeColor: Color) {
    val baseHeights = listOf(8f, 14f, 10f, 18f, 12f, 16f, 9f, 15f, 11f, 13f, 8f, 12f)
    val phase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "voice-waveform")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "voice-waveform-phase",
        ).value
    } else {
        0f
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        baseHeights.forEachIndexed { index, baseH ->
            val animatedHeight = if (isPlaying) {
                val wave = sin(phase * 2.0 * PI + index * 0.65).toFloat()
                (baseH * (0.72f + 0.38f * ((wave + 1f) * 0.5f))).coerceIn(5f, 20f)
            } else {
                baseH
            }
            val filled = progress > (index.toFloat() / baseHeights.size.toFloat())
            Box(
                Modifier
                    .width(2.5.dp)
                    .height(animatedHeight.dp)
                    .background(
                        activeColor.copy(alpha = if (filled) 1f else 0.38f),
                        RoundedCornerShape(1.5.dp),
                    ),
            )
        }
    }
}

