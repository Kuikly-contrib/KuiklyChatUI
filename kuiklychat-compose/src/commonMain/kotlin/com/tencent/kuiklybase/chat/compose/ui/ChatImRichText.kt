package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.text.AnnotatedString
import com.tencent.kuikly.compose.ui.text.LinkAnnotation
import com.tencent.kuikly.compose.ui.text.SpanStyle
import com.tencent.kuikly.compose.ui.text.TextLinkStyles
import com.tencent.kuikly.compose.ui.text.buildAnnotatedString
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextDecoration
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

internal sealed interface ImTextSpan {
    val range: IntRange
    data class Mention(override val range: IntRange, val isSelf: Boolean) : ImTextSpan
    data class Link(override val range: IntRange, val url: String) : ImTextSpan
}

/** Non-overlapping mention and link spans; links win when both start at the same place. */
internal fun imTextSpans(text: String, mentionNames: List<String>, selfName: String): List<ImTextSpan> {
    val links = linkRanges(text).map { ImTextSpan.Link(it, normalizeLink(text.substring(it.first, it.last + 1))) }
    val mentions = mentionRanges(text, mentionNames)
        .filter { range -> links.none { range.first <= it.range.last && range.last >= it.range.first } }
        .map { ImTextSpan.Mention(it, selfName.isNotBlank() && text.substring(it.first + 1, it.last + 1) == selfName) }
    return (links + mentions).sortedBy { it.range.first }
}

@Composable
internal fun ChatImRichText(
    message: ChatMessage,
    text: String,
    textColor: Long,
    theme: ChatTheme,
    im: ChatImContext,
    callbacks: ChatCallbacks,
    modifier: Modifier,
) {
    if (message.parts.size == 1 && isEmojiOnlyText(text)) {
        Text(text.trim(), fontSize = (theme.fontSize * EMOJI_SCALE).sp, modifier = modifier)
        return
    }
    val latestLink = rememberUpdatedState(callbacks.onLinkClick)
    val latestMessage = rememberUpdatedState(message)
    val selfName = im.selfName
    val annotated = remember(text, textColor, theme.accentColor, im.mentionNames, selfName) {
        val spans = imTextSpans(text, im.mentionNames, selfName)
        if (spans.isEmpty()) return@remember AnnotatedString(text)
        buildAnnotatedString {
            var cursor = 0
            spans.forEach { span ->
                append(text.substring(cursor, span.range.first))
                val value = text.substring(span.range.first, span.range.last + 1)
                when (span) {
                    is ImTextSpan.Mention -> {
                        val start = length
                        append(value)
                        // On outgoing bubbles the accent usually equals the bubble color, so keep the text color.
                        val onOutgoing = textColor == theme.outgoingTextColor
                        val mentionColor = if (onOutgoing) Color(textColor) else Color(theme.accentColor)
                        addStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.SemiBold,
                            background = if (span.isSelf) mentionColor.copy(alpha = 0.16f) else Color.Unspecified),
                            start, length)
                    }
                    is ImTextSpan.Link -> {
                        val linkColor = if (textColor == theme.outgoingTextColor) Color(textColor) else Color(theme.accentColor)
                        pushLink(LinkAnnotation.Clickable(span.url,
                            TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))) {
                            latestLink.value?.invoke(latestMessage.value, span.url)
                        })
                        append(value)
                        pop()
                    }
                }
                cursor = span.range.last + 1
            }
            append(text.substring(cursor))
        }
    }
    Text(annotated, color = Color(textColor), fontSize = theme.fontSize.sp, modifier = modifier)
}

private const val EMOJI_SCALE = 2.4f

