package com.tencent.kuiklybase.chat.compose.markdown

import com.tencent.kuikly.compose.foundation.layout.PaddingValues
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.text.SpanStyle
import com.tencent.kuikly.compose.ui.text.TextLinkStyles
import com.tencent.kuikly.compose.ui.text.TextStyle
import com.tencent.kuikly.compose.ui.text.font.FontFamily
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.markdown.model.DefaultMarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.model.DefaultMarkdownColors
import com.tencent.kuiklybase.markdown.model.DefaultMarkdownTypography
import com.tencent.kuiklybase.markdown.model.MarkdownAnnotator
import com.tencent.kuiklybase.markdown.model.MarkdownCodeHighlightColors
import com.tencent.kuiklybase.markdown.model.MarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.model.MarkdownColors
import com.tencent.kuiklybase.markdown.model.MarkdownDimens
import com.tencent.kuiklybase.markdown.model.MarkdownPadding
import com.tencent.kuiklybase.markdown.model.MarkdownTypography
import com.tencent.kuiklybase.markdown.model.markdownAnnotator
import com.tencent.kuiklybase.markdown.model.markdownDimens
import com.tencent.kuiklybase.markdown.model.markdownPadding
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.getTextInNode

private val LIGHT_INLINE_CODE_TEXT = Color(0xFFBE3E5B)
private val LIGHT_INLINE_CODE_BG = Color(0xFFE9EDF3)
private val LIGHT_CODE_BG = Color(0xFFF1F3F6)
private val LIGHT_CODE_HEADER_BG = Color(0xFFE6EBF2)
private val LIGHT_BLOCKQUOTE_BAR = Color(0xFF3F6B9C)
private val LIGHT_BLOCKQUOTE_BG = Color(0xFFEEF2F7)
private val LIGHT_BLOCKQUOTE_TEXT = Color(0xFF4B5563)
private val LIGHT_LINK_TEXT = Color(0xFF3F6B9C)
private val LIGHT_TABLE_BG = Color(0xFFFFFFFF)
private val LIGHT_TABLE_HEADER_BG = Color(0xFFF1F3F6)
private val LIGHT_LINE = Color(0xFFE6E8EC)

private val DARK_INLINE_CODE_TEXT = Color(0xFFF299B0)
private val DARK_INLINE_CODE_BG = Color(0xFF262D38)
private val DARK_CODE_BG = Color(0xFF1B2028)
private val DARK_CODE_HEADER_BG = Color(0xFF222731)
private val DARK_BLOCKQUOTE_BAR = Color(0xFF60A5FA)
private val DARK_BLOCKQUOTE_BG = Color(0xFF19202B)
private val DARK_BLOCKQUOTE_TEXT = Color(0xFFAAB4C2)
private val DARK_LINK_TEXT = Color(0xFF60A5FA)
private val DARK_TABLE_BG = Color(0xFF181C22)
private val DARK_TABLE_HEADER_BG = Color(0xFF222731)
private val DARK_LINE = Color(0xFF2A303B)

private val DARK_BUBBLE_CODE_BG = Color(0x14FFFFFF)
private val DARK_BUBBLE_CODE_HEADER_BG = Color(0x24FFFFFF)
private val DARK_BUBBLE_INLINE_CODE_BG = Color(0x24FFFFFF)
private val DARK_BUBBLE_BLOCKQUOTE_BAR = Color(0x99FFFFFF)
private val DARK_BUBBLE_BLOCKQUOTE_BG = Color(0x1AFFFFFF)
private val DARK_BUBBLE_BLOCKQUOTE_TEXT = Color(0xE6FFFFFF)
private val DARK_BUBBLE_LINK_TEXT = Color(0xFFE0E7FF)
private val DARK_BUBBLE_TABLE_BG = Color(0x14FFFFFF)
private val DARK_BUBBLE_TABLE_HEADER_BG = Color(0x24FFFFFF)
private val DARK_BUBBLE_LINE = Color(0x33FFFFFF)

/**
 * Preserves literal HTML tags (e.g. `<script>`, `<iframe>`) inside Markdown inline code spans.
 */
internal val CHAT_MARKDOWN_ANNOTATOR: MarkdownAnnotator = markdownAnnotator(
    annotate = { content, child, _ ->
        val isHtmlInCodeSpan = child.parent?.type == MarkdownElementTypes.CODE_SPAN &&
            (child.type == MarkdownTokenTypes.HTML_TAG ||
                child.type == MarkdownTokenTypes.HTML_BLOCK_CONTENT)
        if (isHtmlInCodeSpan) {
            append(child.getTextInNode(content))
            true
        } else {
            false
        }
    },
)

internal val CHAT_MARKDOWN_DIMENS: MarkdownDimens = markdownDimens(
    dividerThickness = 0.5.dp,
    codeBackgroundCornerSize = 8.dp,
    blockQuoteThickness = 3.dp,
    tableSeparatorThickness = 0.5.dp,
    tableCornerSize = 8.dp,
)

internal val CHAT_MARKDOWN_PADDING: MarkdownPadding = markdownPadding(
    block = 10.dp,
    list = 0.dp,
    listItemBottom = 8.dp,
    codeBlock = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
    blockQuote = PaddingValues(start = 12.dp, top = 6.dp, end = 12.dp, bottom = 6.dp),
    blockQuoteText = PaddingValues(vertical = 4.dp),
    blockQuoteBar = PaddingValues.Absolute(left = 0.dp, top = 0.dp, right = 0.dp, bottom = 0.dp),
    paragraphVerPadding = PaddingValues(vertical = 6.dp),
)

internal fun isChatMarkdownDarkSurface(theme: ChatTheme, isMine: Boolean): Boolean =
    theme.isDarkTheme || (isMine && theme.outgoingTextColor == 0xFFFFFFFF)

internal fun chatCodeHighlighter(isDarkSurface: Boolean): MarkdownCodeHighlighter = DefaultMarkdownCodeHighlighter(
    if (isDarkSurface) {
        MarkdownCodeHighlightColors(
            keyword = Color(0xFFC792EA),
            string = Color(0xFFC3E88D),
            number = Color(0xFFF78C6C),
            comment = Color(0xFF7F8C98),
            annotation = Color(0xFFFFCB6B),
            punctuation = Color(0xFF89DDFF),
        )
    } else {
        MarkdownCodeHighlightColors(
            keyword = Color(0xFF7C3AED),
            string = Color(0xFF15803D),
            number = Color(0xFFD97706),
            comment = Color(0xFF64748B),
            annotation = Color(0xFF0284C7),
            punctuation = Color(0xFF475569),
        )
    },
)

internal val DEFAULT_CHAT_MARKDOWN_HIGHLIGHTER: MarkdownCodeHighlighter = chatCodeHighlighter(isDarkSurface = false)

internal data class ChatMarkdownStyle(
    val colors: MarkdownColors,
    val typography: MarkdownTypography,
    val codeHeaderBackground: Color,
    val codeBorderColor: Color,
    val isDarkSurface: Boolean,
)

@Suppress("DEPRECATION")
internal fun chatMarkdownStyle(
    theme: ChatTheme,
    isMine: Boolean,
): ChatMarkdownStyle {
    val isDarkTheme = theme.isDarkTheme
    val isDarkBubble = isMine && theme.outgoingTextColor == 0xFFFFFFFF && !isDarkTheme
    val isDarkSurface = isDarkTheme || isDarkBubble
    val textColor = Color(if (isMine) theme.outgoingTextColor else theme.incomingTextColor)

    val inlineCodeText = when {
        isDarkTheme -> DARK_INLINE_CODE_TEXT
        isDarkBubble -> textColor
        else -> LIGHT_INLINE_CODE_TEXT
    }
    val inlineCodeBg = when {
        isDarkTheme -> DARK_INLINE_CODE_BG
        isDarkBubble -> DARK_BUBBLE_INLINE_CODE_BG
        else -> LIGHT_INLINE_CODE_BG
    }
    val codeBg = when {
        isDarkTheme -> DARK_CODE_BG
        isDarkBubble -> DARK_BUBBLE_CODE_BG
        else -> LIGHT_CODE_BG
    }
    val codeHeaderBg = when {
        isDarkTheme -> DARK_CODE_HEADER_BG
        isDarkBubble -> DARK_BUBBLE_CODE_HEADER_BG
        else -> LIGHT_CODE_HEADER_BG
    }
    val quoteBar = when {
        isDarkTheme -> DARK_BLOCKQUOTE_BAR
        isDarkBubble -> DARK_BUBBLE_BLOCKQUOTE_BAR
        else -> LIGHT_BLOCKQUOTE_BAR
    }
    val quoteBg = when {
        isDarkTheme -> DARK_BLOCKQUOTE_BG
        isDarkBubble -> DARK_BUBBLE_BLOCKQUOTE_BG
        else -> LIGHT_BLOCKQUOTE_BG
    }
    val quoteText = when {
        isDarkTheme -> DARK_BLOCKQUOTE_TEXT
        isDarkBubble -> DARK_BUBBLE_BLOCKQUOTE_TEXT
        else -> LIGHT_BLOCKQUOTE_TEXT
    }
    val linkColor = when {
        isDarkTheme -> DARK_LINK_TEXT
        isDarkBubble -> DARK_BUBBLE_LINK_TEXT
        else -> LIGHT_LINK_TEXT
    }
    val dividerColor = when {
        isDarkTheme -> DARK_LINE
        isDarkBubble -> DARK_BUBBLE_LINE
        else -> LIGHT_LINE
    }
    val tableBg = when {
        isDarkTheme -> DARK_TABLE_BG
        isDarkBubble -> DARK_BUBBLE_TABLE_BG
        else -> LIGHT_TABLE_BG
    }
    val tableHeaderBg = when {
        isDarkTheme -> DARK_TABLE_HEADER_BG
        isDarkBubble -> DARK_BUBBLE_TABLE_HEADER_BG
        else -> LIGHT_TABLE_HEADER_BG
    }

    val bodyFontSize = maxOf(14f, theme.fontSize)
    val body = TextStyle(
        color = textColor,
        fontSize = bodyFontSize.sp,
        lineHeight = (bodyFontSize * 1.75f).sp,
    )
    val code = body.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = (bodyFontSize - 1f).sp,
        lineHeight = (bodyFontSize * 1.5f).sp,
    )
    fun heading(scale: Float, weight: FontWeight) = body.copy(
        fontSize = (bodyFontSize * scale).sp,
        fontWeight = weight,
        lineHeight = (bodyFontSize * scale + 10f).sp,
    )
    return ChatMarkdownStyle(
        colors = DefaultMarkdownColors(
            text = textColor,
            codeText = textColor,
            inlineCodeText = inlineCodeText,
            linkText = linkColor,
            codeBackground = codeBg,
            inlineCodeBackground = inlineCodeBg,
            dividerColor = dividerColor,
            tableText = textColor,
            tableBackground = tableBg,
            tableHeaderBackground = tableHeaderBg,
            tableStroke = dividerColor,
            blockQuoteBar = quoteBar,
            blockQuoteBackground = quoteBg,
        ),
        typography = DefaultMarkdownTypography(
            h1 = heading(1.35f, FontWeight.Bold),
            h2 = heading(1.22f, FontWeight.Bold),
            h3 = heading(1.12f, FontWeight.Bold),
            h4 = heading(1.05f, FontWeight.SemiBold),
            h5 = heading(1f, FontWeight.SemiBold),
            h6 = heading(1f, FontWeight.SemiBold),
            text = body,
            code = code,
            inlineCode = code.copy(color = inlineCodeText),
            quote = body.copy(color = quoteText),
            paragraph = body,
            ordered = body,
            bullet = body,
            list = body,
            link = body.copy(color = linkColor),
            textLink = TextLinkStyles(style = SpanStyle(color = linkColor)),
            table = code,
        ),
        codeHeaderBackground = codeHeaderBg,
        codeBorderColor = dividerColor,
        isDarkSurface = isDarkSurface,
    )
}
