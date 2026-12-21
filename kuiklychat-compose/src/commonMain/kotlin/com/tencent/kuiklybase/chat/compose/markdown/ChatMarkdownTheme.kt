package com.tencent.kuiklybase.chat.compose.markdown

import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.text.SpanStyle
import com.tencent.kuikly.compose.ui.text.TextLinkStyles
import com.tencent.kuikly.compose.ui.text.TextStyle
import com.tencent.kuikly.compose.ui.text.font.FontFamily
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.markdown.model.DefaultMarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.model.DefaultMarkdownColors
import com.tencent.kuiklybase.markdown.model.DefaultMarkdownTypography
import com.tencent.kuiklybase.markdown.model.MarkdownCodeHighlightColors
import com.tencent.kuiklybase.markdown.model.MarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.model.MarkdownColors
import com.tencent.kuiklybase.markdown.model.MarkdownTypography

private val DARK_SURFACE_CODE_BG = Color(0x14FFFFFF)
private val DARK_SURFACE_INLINE_CODE_BG = Color(0x24FFFFFF)
private val DARK_SURFACE_LINE = Color(0x33FFFFFF)
private val DARK_SURFACE_TABLE_BG = Color(0x14FFFFFF)
private val DARK_SURFACE_TABLE_HEADER = Color(0x24FFFFFF)
private val DARK_THEME_CODE_BG = Color(0xFF222731)
private val DARK_THEME_INLINE_CODE_BG = Color(0xFF282E3A)
private val DARK_THEME_TABLE_BG = Color(0xFF181C22)
private val DARK_THEME_TABLE_HEADER = Color(0xFF222731)
private val LIGHT_CODE_BG = Color(0xFFF1F3F6)
private val LIGHT_INLINE_CODE_BG = Color(0xFFECEFF3)
private val LIGHT_TABLE_BG = Color(0xFFFAFAFA)
private val LIGHT_TABLE_HEADER = Color(0xFFF1F5F9)
private val DEFAULT_SYNTAX = Color(0xFFADB5BF)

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
)

internal fun chatMarkdownStyle(
    theme: ChatTheme,
    isMine: Boolean,
): ChatMarkdownStyle {
    val isDarkTheme = theme.isDarkTheme
    val isDarkBubble = isMine && theme.outgoingTextColor == 0xFFFFFFFF
    val isDarkSurface = isDarkTheme || isDarkBubble
    val textColor = Color(if (isMine) theme.outgoingTextColor else theme.incomingTextColor)
    val linkColor = Color(if (isDarkBubble && !isDarkTheme) 0xFFE0E7FF else theme.accentColor)
    val bodyFontSize = maxOf(14f, theme.fontSize)
    val body = TextStyle(
        color = textColor,
        fontSize = bodyFontSize.sp,
        lineHeight = (bodyFontSize + 7f).sp,
    )
    val code = body.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = (bodyFontSize - 1f).sp,
        lineHeight = (bodyFontSize + 5f).sp,
    )
    fun heading(scale: Float, weight: FontWeight) = body.copy(
        fontSize = (bodyFontSize * scale).sp,
        fontWeight = weight,
        lineHeight = (bodyFontSize * scale + 6f).sp,
    )
    return ChatMarkdownStyle(
        colors = DefaultMarkdownColors(
            text = textColor,
            codeText = textColor,
            inlineCodeText = textColor,
            linkText = linkColor,
            codeBackground = when {
                isDarkTheme -> DARK_THEME_CODE_BG
                isDarkBubble -> DARK_SURFACE_CODE_BG
                else -> LIGHT_CODE_BG
            },
            inlineCodeBackground = when {
                isDarkTheme -> DARK_THEME_INLINE_CODE_BG
                isDarkBubble -> DARK_SURFACE_INLINE_CODE_BG
                else -> LIGHT_INLINE_CODE_BG
            },
            dividerColor = if (isDarkBubble && !isDarkTheme) DARK_SURFACE_LINE else Color(theme.borderColor),
            tableText = textColor,
            tableBackground = when {
                isDarkTheme -> DARK_THEME_TABLE_BG
                isDarkBubble -> DARK_SURFACE_TABLE_BG
                else -> LIGHT_TABLE_BG
            },
            tableHeaderBackground = when {
                isDarkTheme -> DARK_THEME_TABLE_HEADER
                isDarkBubble -> DARK_SURFACE_TABLE_HEADER
                else -> LIGHT_TABLE_HEADER
            },
            tableStroke = if (isDarkBubble && !isDarkTheme) DARK_SURFACE_LINE else Color(theme.borderColor),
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
            inlineCode = code,
            quote = body.copy(color = textColor),
            paragraph = body,
            ordered = body,
            bullet = body,
            list = body,
            link = body.copy(color = linkColor),
            textLink = TextLinkStyles(style = SpanStyle(color = linkColor)),
            table = code,
        ),
    )
}
