package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.TextFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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
    fun stripsMarkdownFormattingWhilePreservingBoldUnderscoreCodeImagesAndBullets() {
        val source = """
            ### Heading Title
            > > Quoted **star-bold** and __under-bold__ with `inline_code` and [Click Me](https://example.com/a)
            - *强调* 与 file_name 和 `a ** b` 和 ![示意图](https://example.com/a.png)
            ---
            * * *
            ####### NotAHeading
        """.trimIndent()
        val blocks = splitMessageSelectionBlocks(markdownMessage(source))
        assertEquals(1, blocks.size)
        assertEquals(
            "Heading Title\nQuoted star-bold and under-bold with inline_code and Click Me\n- 强调 与 file_name 和 a ** b 和 示意图\n####### NotAHeading",
            blocks.single().text,
        )
    }

    @Test
    fun splitsPlainTextOnWhitespaceOnlyBlankLinesAndPreservesLosslessWrapping() {
        val source = "First line\nsecond line\n   \t  \n\nThird line"
        val blocks = splitMessageSelectionBlocks(plainMessage(source))
        assertEquals(2, blocks.size)
        assertEquals("First line\nsecond line", blocks[0].text)
        assertEquals("Third line", blocks[1].text)

        val chinese = "这是一句刚好可以拆开的话。".repeat(20)
        val zhBlocks = splitPlainSelectionBlocks(chinese, paragraphLimit = 40)
        assertTrue(zhBlocks.size > 1)
        assertEquals(chinese, extractSelectedBlockText(zhBlocks, ChatTextBlockSelection(0, zhBlocks.lastIndex)))

        val english = "Hello. World. Again. More text here."
        val enBlocks = splitPlainSelectionBlocks(english, paragraphLimit = 12)
        assertTrue(enBlocks.size > 1)
        assertEquals(english, extractSelectedBlockText(enBlocks, ChatTextBlockSelection(0, enBlocks.lastIndex)))

        val listText = (1..30).joinToString("\n") { "- 项目$it 的说明文字" }
        val listBlocks = splitPlainSelectionBlocks(listText, paragraphLimit = 80)
        assertTrue(listBlocks.size > 1)
        assertEquals(listText, extractSelectedBlockText(listBlocks, ChatTextBlockSelection(0, listBlocks.lastIndex)))
    }

    @Test
    fun rangeTapSelectionAndUnclosedCodeFencesBehaveDeterministically() {
        val openFence = splitMarkdownSelectionBlocks("前文\n\n```\ncode line")
        assertEquals(listOf("前文", "code line"), openFence.map { it.text })
        assertEquals(ChatTextSelectionBlockKind.CODE, openFence[1].kind)

        var sel = ChatTextBlockSelection().tap(1, 4)
        sel = sel.tap(3, 4)
        assertEquals(1..3, sel.range(4))
        sel = sel.tap(0, 4)
        assertEquals(0..0, sel.range(4))
        assertNull(sel.tap(0, 4).range(4))
        val all = sel.toggleAll(4)
        assertTrue(all.coversAll(4))
        assertFalse(all.toggleAll(4).coversAll(4))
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
