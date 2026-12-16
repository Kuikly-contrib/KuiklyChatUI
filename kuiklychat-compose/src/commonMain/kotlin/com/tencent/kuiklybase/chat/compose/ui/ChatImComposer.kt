package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.lazy.LazyColumn
import com.tencent.kuikly.compose.foundation.lazy.items
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.geometry.CornerRadius
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.geometry.Size
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.Path
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.QuotedPreview
import com.tencent.kuiklybase.chat.compose.core.cancelEditing
import com.tencent.kuiklybase.chat.compose.core.setReplyingTo

/** Edit, reply and mention rows shown above the standard composer input. */
@Composable
internal fun ChatImComposerHeader(
    controller: ChatController,
    theme: ChatTheme,
    im: ChatImContext,
    mentionSuggestions: List<ChatUser>,
    hostHeader: (@Composable () -> Unit)?,
    quoteBannerContent: (@Composable (QuotedPreview, () -> Unit) -> Unit)? = null,
) {
    val ui = im.ui
    Column(Modifier.fillMaxWidth()) {
        // “正在输入”提示已从 ChatUI 移除，不再渲染 typing row。
        val editing = ui.editing ?: controller.state.editingMessage
        val quote = ui.quote ?: controller.state.replyingTo
        when {
            editing != null -> ComposerBanner(im.strings.editing, imMessageSummary(editing, im.strings),
                im.strings.cancelEdit, theme) {
                ui.finishEdit(controller)
                controller.cancelEditing()
            }
            quote != null -> {
                val onCancelQuote: () -> Unit = {
                    ui.quote = null
                    controller.setReplyingTo(null)
                }
                if (quoteBannerContent != null) {
                    quoteBannerContent.invoke(quote, onCancelQuote)
                } else {
                    ComposerBanner(
                        title = im.strings.reply + " " + quote.senderName,
                        body = quote.content,
                        cancelLabel = im.strings.cancelReply,
                        theme = theme,
                        onCancel = onCancelQuote,
                    )
                }
            }
        }
        if (mentionSuggestions.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).padding(top = 4.dp),
            ) {
                items(mentionSuggestions, key = { it.id }) { user ->
                    ChatPressableText(
                        enabled = true,
                        onClick = { controller.setDraft(applyMention(controller.state.draftText, user)) },
                        onClickLabel = "@" + user.name,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    ) { _ ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                Modifier.size(28.dp).background(Color(theme.avatarBackgroundColor), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    avatarInitial(user),
                                    color = Color(theme.avatarForegroundColor),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                "@" + user.name,
                                color = Color(theme.incomingTextColor),
                                fontSize = theme.fontSize.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        hostHeader?.let {
            Spacer(Modifier.height(6.dp))
            it()
        }
    }
}

@Composable
private fun ComposerBanner(title: String, body: String, cancelLabel: String, theme: ChatTheme, onCancel: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ImQuoteCard(title = title.trim(), body = body, theme = theme, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        ChatPressableText(
            enabled = true,
            onClick = onCancel,
            onClickLabel = cancelLabel,
            modifier = Modifier.size(36.dp),
        ) { _ ->
            CloseCrossIcon(color = Color(theme.inkSoftColor), modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun CloseCrossIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val strokeWidth = 2.2f * sx
        drawLine(color, Offset(5f * sx, 5f * sy), Offset(19f * sx, 19f * sy), strokeWidth, StrokeCap.Round)
        drawLine(color, Offset(19f * sx, 5f * sy), Offset(5f * sx, 19f * sy), strokeWidth, StrokeCap.Round)
    }
}

/** Sends the draft, or commits an edit when the IM composer is editing a message. */
internal fun submitImDraft(controller: ChatController, im: ChatImContext?, text: String, attachments: List<com.tencent.kuiklybase.chat.compose.core.MessagePart.Attachment>): Boolean {
    val editing = im?.ui?.editing ?: controller.state.editingMessage
    if (editing != null) {
        val value = text.trim()
        if (value.isEmpty()) return false
        if (value != editing.text.trim()) im?.actions?.onEditMessage?.invoke(editing, value)
        im?.ui?.finishEdit(controller)
        controller.cancelEditing()
        return true
    }
    val quote = im?.ui?.quote ?: controller.state.replyingTo
    val sent = controller.sendMessage(text, attachments, quote)
    if (sent) {
        im?.ui?.quote = null
        controller.setReplyingTo(null)
    }
    return sent
}

@Composable
internal fun ComposerSendButton(
    isSending: Boolean,
    canSend: Boolean,
    theme: ChatTheme,
    onClick: () -> Unit,
) {
    val sendEnabled = isSending || canSend
    val sendBaseColor = when {
        isSending -> theme.errorColor
        canSend -> theme.accentColor
        else -> theme.surfaceMutedColor
    }
    val iconColor = Color(if (canSend || isSending) theme.outgoingTextColor else theme.placeholderColor)
    ChatPressableFilledButton(
        enabled = sendEnabled,
        onClick = onClick,
        theme = theme,
        baseColor = sendBaseColor,
        modifier = Modifier.size(40.dp),
        onClickLabel = if (isSending) CHAT_ACCESSIBILITY_STOP else CHAT_ACCESSIBILITY_SEND,
        shapeRadius = 20.dp,
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val w = size.width
            val h = size.height
            if (isSending) {
                drawRoundRect(
                    color = iconColor,
                    topLeft = Offset(w * 0.22f, h * 0.22f),
                    size = Size(w * 0.56f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
                )
            } else {
                val sx = w / 24f
                val sy = h / 24f
                drawPath(
                    Path().apply {
                        moveTo(21.5f * sx, 3.5f * sy)
                        lineTo(2.5f * sx, 11.2f * sy)
                        lineTo(9.8f * sx, 14.1f * sy)
                        lineTo(12.8f * sx, 21.5f * sy)
                        close()
                    },
                    color = iconColor,
                )
            }
        }
    }
}


