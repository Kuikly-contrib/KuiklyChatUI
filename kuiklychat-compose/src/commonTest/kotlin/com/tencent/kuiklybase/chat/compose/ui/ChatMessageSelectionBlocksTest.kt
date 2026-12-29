package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.TextFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChatMessageSelectionBlocksTest {
    private val bot = ChatUser("bot", "Assistant")

    private fun markdownMessage(text: String) = ChatMessage(
        id = "m-md",
        author = bot,
        parts = listOf(MessagePart.Text(value = text, format = TextFormat.MARKDOWN)),
    )

    private fun plainMessage(text: String) = ChatMessage(
        id = "m-plain",
        author = bot,
        parts = listOf(MessagePart.Text(value = text, format = TextFormat.PLAIN)),
    )

    @Test
    fun stripsMarkdownFormattingWhilePreservingBoldUnderscoreCodeAndLinkText() {
        val source = """
            ### Heading Title
            > > Quoted **star-bold** and __under-bold__ with `inline_code` and [Click Me](https://example.com/a)
            ---
            * * *
            ####### NotAHeading
        """.trimIndent()
        val blocks = splitMessageSelectionBlocks(markdownMessage(source))
        assertEquals(1, blocks.size)
        assertEquals(
            "Heading Title\nQuoted star-bold and under-bold with inline_code and Click Me\n####### NotAHeading",
            blocks.single().text,
        )
    }

    @Test
    fun splitsPlainTextOnWhitespaceOnlyBlankLines() {
        val source = "First line\nsecond line\n   \t  \n\nThird line"
        val blocks = splitMessageSelectionBlocks(plainMessage(source))
        assertEquals(2, blocks.size)
        assertEquals("First line\nsecond line", blocks[0].text)
        assertEquals("Third line", blocks[1].text)
    }

    @Test
    fun handlesPathologicalLongMarkdownAndPlainLinesLinearly() {
        val fakeHorizontalRule = "- ".repeat(25_000) + "end"
        val nestedQuotes = "> ".repeat(25_000) + "deeply quoted"
        val unclosedLinks = "[a".repeat(20_000) + "]("
        val unclosedStyles = "**a __b `c ".repeat(4_000) + "__ok__"

        val mdBlocks = splitMessageSelectionBlocks(
            markdownMessage("$fakeHorizontalRule\n\n$nestedQuotes\n\n$unclosedLinks\n\n$unclosedStyles"),
        )
        assertTrue(mdBlocks.any { it.text.endsWith("end") })
        assertTrue(mdBlocks.any { it.text == "deeply quoted" })
        assertTrue(mdBlocks.any { it.text.contains("ok") })

        val plainWithHugeBlank = "alpha\n" + " ".repeat(50_000) + "\n\nbeta"
        val plainBlocks = splitMessageSelectionBlocks(plainMessage(plainWithHugeBlank))
        assertEquals(listOf("alpha", "beta"), plainBlocks.map { it.text })
    }
}
