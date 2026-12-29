package com.tencent.kuiklybase.chat.compose.markdown

import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.text.AnnotatedString
import com.tencent.kuikly.compose.ui.text.SpanStyle
import com.tencent.kuikly.compose.ui.text.TextLinkStyles
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.markdown.annotator.DefaultAnnotatorSettings
import com.tencent.kuiklybase.markdown.annotator.buildMarkdownAnnotatedString
import com.tencent.kuiklybase.markdown.model.markdownAnnotator
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ChatMarkdownThemeTest {
    @Test
    fun lightAndDarkStylesDefineDistinctInlineCodeAndBlockQuoteTokens() {
        val lightTheme = ChatTheme.Default.copy(
            incomingTextColor = 0xFF1A1C20,
            outgoingTextColor = 0xFF1A1C20,
            accentColor = 0xFF1A1C20,
            isDark = false,
        )
        val darkTheme = lightTheme.copy(
            incomingTextColor = 0xFFE6EAF0,
            outgoingTextColor = 0xFFE6EAF0,
            accentColor = 0xFF60A5FA,
            isDark = true,
        )

        val light = chatMarkdownStyle(lightTheme, isMine = false)
        val dark = chatMarkdownStyle(darkTheme, isMine = false)

        assertNotEquals(Color.Unspecified, light.colors.blockQuoteBar)
        assertNotEquals(Color.Unspecified, light.colors.blockQuoteBackground)
        assertNotEquals(Color.Unspecified, dark.colors.blockQuoteBar)
        assertNotEquals(Color.Unspecified, dark.colors.blockQuoteBackground)

        assertNotEquals(light.colors.text, light.colors.inlineCodeText)
        assertNotEquals(light.colors.linkText, light.colors.inlineCodeText)
        assertNotEquals(dark.colors.text, dark.colors.inlineCodeText)
        assertNotEquals(dark.colors.linkText, dark.colors.inlineCodeText)

        assertNotEquals(light.colors.inlineCodeBackground, dark.colors.inlineCodeBackground)
        assertNotEquals(light.colors.inlineCodeText, dark.colors.inlineCodeText)
        assertNotEquals(light.colors.blockQuoteBar, dark.colors.blockQuoteBar)
        assertNotEquals(light.colors.blockQuoteBackground, dark.colors.blockQuoteBackground)
        assertNotEquals(light.typography.quote.color, dark.typography.quote.color)
        assertNotEquals(light.codeHeaderBackground, dark.codeHeaderBackground)
        assertTrue(CHAT_MARKDOWN_DIMENS.blockQuoteThickness >= 3.dp)
    }

    @Test
    fun darkOutgoingBubbleInLightModeUsesTranslucentSurfaceTokens() {
        val bubbleTheme = ChatTheme.Default.copy(
            outgoingTextColor = 0xFFFFFFFF,
            isDark = false,
        )
        val style = chatMarkdownStyle(bubbleTheme, isMine = true)

        assertTrue(style.isDarkSurface)
        assertEquals(Color(0xFFFFFFFF), style.colors.inlineCodeText)
        assertNotEquals(Color.Unspecified, style.colors.blockQuoteBar)
        assertNotEquals(Color.Unspecified, style.colors.blockQuoteBackground)
    }

    @Test
    fun inlineCodeSpanPreservesHtmlTagLiterals() {
        val sample = "- `<script>`、`<iframe>`、`onclick` 等通常会被移除"
        val parser = MarkdownParser(GFMFlavourDescriptor())
        val root = parser.buildMarkdownTreeFromString(sample)
        val paragraph = root.children
            .flatMap { it.children }
            .flatMap { it.children }
            .first { it.type == MarkdownElementTypes.PARAGRAPH }

        val defaultSettings = DefaultAnnotatorSettings(
            linkTextSpanStyle = TextLinkStyles(),
            codeSpanStyle = SpanStyle(),
            annotator = markdownAnnotator(),
        )
        val defaultText = AnnotatedString.Builder().apply {
            buildMarkdownAnnotatedString(sample, paragraph, defaultSettings)
        }.toAnnotatedString().text
        assertFalse(defaultText.contains("<script>"))
        assertFalse(defaultText.contains("<iframe>"))

        val fixedSettings = DefaultAnnotatorSettings(
            linkTextSpanStyle = TextLinkStyles(),
            codeSpanStyle = SpanStyle(),
            annotator = CHAT_MARKDOWN_ANNOTATOR,
        )
        val fixedText = AnnotatedString.Builder().apply {
            buildMarkdownAnnotatedString(sample, paragraph, fixedSettings)
        }.toAnnotatedString().text
        assertTrue(fixedText.contains("<script>"), "fixedText=[$fixedText]")
        assertTrue(fixedText.contains("<iframe>"), "fixedText=[$fixedText]")
        assertTrue(fixedText.contains("onclick"), "fixedText=[$fixedText]")
    }
}
