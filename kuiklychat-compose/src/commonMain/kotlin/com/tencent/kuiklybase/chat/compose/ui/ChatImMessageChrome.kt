package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.layout.ExperimentalLayoutApi
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.FlowRow
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.aspectRatio
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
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
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.graphics.StrokeJoin
import com.tencent.kuikly.compose.ui.graphics.drawscope.Fill
import com.tencent.kuikly.compose.ui.graphics.drawscope.Stroke
import com.tencent.kuikly.compose.ui.semantics.CustomAccessibilityAction
import com.tencent.kuikly.compose.ui.semantics.customActions
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatMediaContext
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import com.tencent.kuiklybase.chat.compose.core.QuotedPreview
import kotlinx.coroutines.CancellationException

/** Quote, highlight, link preview and recalled state around the standard bubble. */
@Composable
internal fun ChatImMessageBody(
    message: ChatMessage,
    theme: ChatTheme,
    im: ChatImContext,
    isMine: Boolean,
    quoteContent: (@Composable (ChatMessage, QuotedPreview, Boolean, () -> Unit) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    if (message.isDeleted) {
        val who = if (isMine) "" else message.author.name
        Text(listOf(who, im.strings.deleted).filter { it.isNotBlank() }.joinToString(" "),
            color = Color(theme.placeholderColor), fontSize = theme.smallFontSize.sp,
            modifier = Modifier.padding(vertical = 8.dp))
        return
    }
    val highlighted = (im.highlightedMessageId ?: im.ui.highlightedMessageId) == message.id
    val openMenu = message.status != MessageStatus.SENDING
    Column(
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        modifier = Modifier
            .background(if (highlighted) Color(theme.accentColor).copy(alpha = 0.14f) else Color.Transparent,
                RoundedCornerShape(theme.bubbleRadius.dp))
            .semantics {
                if (openMenu) customActions = listOf(CustomAccessibilityAction(im.strings.actions) {
                    im.ui.menuMessage = message
                    true
                })
            },
    ) {
        message.quotedPreview?.let { quote ->
            val openQuote = { im.openQuote(message.replyToId ?: quote.id) }
            if (quoteContent != null) {
                Box(modifier = Modifier.padding(bottom = 4.dp)) {
                    quoteContent.invoke(message, quote, isMine, openQuote)
                }
            } else {
                val label = listOf(quote.senderName, quote.content).filter { it.isNotBlank() }.joinToString("：")
                ChatPressableText(
                    enabled = true,
                    onClick = openQuote,
                    onClickLabel = label,
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    ImQuoteCard(title = quote.senderName, body = quote.content, theme = theme)
                }
            }
        }
        content()
        val loader = im.actions.linkPreviewLoader
        val url = if (loader == null) null else firstLink(message.text)
        if (loader != null && url != null) ChatImLinkPreviewCard(message, url, loader, im, theme)
    }
}

/** Reaction chips plus edited and pinned labels below the bubble. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatImMessageFooter(message: ChatMessage, theme: ChatTheme, im: ChatImContext) {
    if (message.isDeleted) return
    if (message.isEdited || message.isPinned) {
        val labels = listOfNotNull(im.strings.pinned.takeIf { message.isPinned }, im.strings.edited.takeIf { message.isEdited })
        Text(labels.joinToString(" · "), color = Color(theme.placeholderColor), fontSize = theme.smallFontSize.sp,
            modifier = Modifier.padding(top = 2.dp))
    }
    if (message.threadCount > 0) {
        val threadClick = im.actions.onThreadClick
        Text(
            text = "${message.threadCount} 条回复 ›",
            color = Color(theme.accentColor),
            fontSize = theme.smallFontSize.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .padding(top = 4.dp)
                .then(if (threadClick != null) Modifier.clickable { threadClick(message) } else Modifier),
        )
    }
    val reactions = message.reactions.filter { it.count > 0 }
    if (reactions.isEmpty()) return
    val toggle = im.actions.onToggleReaction?.takeIf { message.status == MessageStatus.SENT }
    FlowRow(
        modifier = Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        reactions.forEach { reaction ->
            val count = if (reaction.count > 999) "999+" else reaction.count.toString()
            val spoken = im.strings.reaction(reaction.type) + "，" + reaction.count
            val contentColor = Color(if (reaction.isOwnReaction) theme.accentColor else theme.inkSoftColor)
            val chipShape = RoundedCornerShape(12.dp)
            ChatPressableText(enabled = toggle != null, onClick = { toggle?.invoke(message, reaction.type) },
                onClickLabel = spoken, modifier = Modifier.heightIn(min = 32.dp)) { _ ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    modifier = Modifier
                        .heightIn(min = 26.dp)
                        .background(
                            Color(if (reaction.isOwnReaction) theme.surfaceMutedColor else theme.composerColor),
                            chipShape,
                        )
                        .border(
                            1.dp,
                            Color(if (reaction.isOwnReaction) theme.accentColor else theme.borderColor),
                            chipShape,
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    if (reaction.type == "👍") {
                        ThumbsUpIcon(color = contentColor, size = 13.dp, filled = reaction.isOwnReaction)
                    } else {
                        Text(reaction.type, fontSize = theme.smallFontSize.sp)
                    }
                    Text(count, fontSize = theme.smallFontSize.sp, color = contentColor)
                }
            }
        }
    }
}

@Composable
internal fun ThumbsUpIcon(color: Color, size: Dp = 14.dp, filled: Boolean = false) {
    Canvas(modifier = Modifier.size(size)) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        val stroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(2.5f * sx, 10f * sy),
            size = Size(4f * sx, 11f * sy),
            cornerRadius = CornerRadius(1.5f * sx, 1.5f * sy),
            style = if (filled) Fill else stroke,
        )
        val handPath = Path().apply {
            moveTo(7f * sx, 10.5f * sy)
            lineTo(10.8f * sx, 3.2f * sy)
            lineTo(13.2f * sx, 3.2f * sy)
            lineTo(12.3f * sx, 9f * sy)
            lineTo(19.2f * sx, 9f * sy)
            lineTo(21f * sx, 11f * sy)
            lineTo(19.3f * sx, 19.3f * sy)
            lineTo(17.5f * sx, 21f * sy)
            lineTo(7f * sx, 21f * sy)
            close()
        }
        drawPath(path = handPath, color = color, style = if (filled) Fill else stroke)
    }
}

@Composable
internal fun ChatImUnreadDivider(label: String, theme: ChatTheme) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Color(theme.accentColor).copy(alpha = 0.35f)))
        Text(label, color = Color(theme.accentColor), fontSize = theme.smallFontSize.sp,
            modifier = Modifier.padding(horizontal = 10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Color(theme.accentColor).copy(alpha = 0.35f)))
    }
}

@Composable
private fun ChatImLinkPreviewCard(
    message: ChatMessage,
    url: String,
    loader: suspend (String) -> ChatImLinkPreview?,
    im: ChatImContext,
    theme: ChatTheme,
) {
    val preview = produceState(im.ui.linkPreviews[url], url, loader) {
        if (url in im.ui.linkPreviews) return@produceState
        value = try {
            loader(url)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        im.ui.linkPreviews[url] = value
    }.value ?: return
    if (preview.title.isBlank() && preview.description.isBlank() && preview.imageUrl.isBlank()) return
    val shape = RoundedCornerShape(theme.bubbleRadiusSmall.dp + 6.dp)
    val clickModifier = im.onLinkClick?.let { onLink ->
        Modifier.clickable { onLink(message, preview.url.ifBlank { url }) }
    } ?: Modifier
    Column(
        Modifier.padding(top = 6.dp).width(240.dp)
            .clip(shape)
            .background(Color(theme.composerColor), shape)
            .border(1.dp, Color(theme.borderColor), shape)
            .then(clickModifier)
            .padding(10.dp),
    ) {
        if (preview.imageUrl.isNotBlank()) {
            val mediaRuntime = im.mediaRuntime
            if (mediaRuntime != null) {
                ChatImage(
                    mediaContext = ChatMediaContext.AttachmentPreview(
                        message = message,
                        attachment = com.tencent.kuiklybase.chat.compose.core.MessagePart.Attachment(
                            id = "link-${message.id}",
                            uri = preview.imageUrl,
                            mimeType = "image/*",
                        ),
                        source = preview.imageUrl,
                    ),
                    contentDescription = preview.title.ifBlank { null },
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        .padding(bottom = 6.dp).clip(RoundedCornerShape(6.dp)),
                    theme = theme,
                    strings = ChatStrings.Default,
                    imageContent = im.imageContent,
                    mediaRuntime = mediaRuntime,
                    errorContent = {},
                )
            }
        }
        if (preview.siteName.isNotBlank()) {
            Text(preview.siteName, fontSize = theme.smallFontSize.sp, color = Color(theme.placeholderColor), maxLines = 1)
        }
        if (preview.title.isNotBlank()) {
            Text(preview.title, fontSize = theme.fontSize.sp, fontWeight = FontWeight.Medium,
                color = Color(theme.incomingTextColor), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (preview.description.isNotBlank()) {
            Text(preview.description, fontSize = theme.smallFontSize.sp, color = Color(theme.inkSoftColor),
                maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun ImQuoteCard(
    title: String,
    body: String,
    theme: ChatTheme,
    modifier: Modifier = Modifier,
) {
    val accent = Color(theme.accentColor)
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.08f), shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(if (title.isNotBlank() && body.isNotBlank()) 30.dp else 18.dp)
                .background(accent, RoundedCornerShape(2.dp)),
        )
        Column(modifier = Modifier.padding(start = 8.dp)) {
            if (title.isNotBlank()) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                )
            }
            if (body.isNotBlank()) {
                Text(
                    text = body,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = theme.smallFontSize.sp,
                    color = Color(theme.inkSoftColor),
                )
            }
        }
    }
}

