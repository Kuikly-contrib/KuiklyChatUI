package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import com.tencent.kuiklybase.chat.compose.markdown.ChatMarkdownBlockRenderer
import com.tencent.kuiklybase.chat.compose.markdown.resolveMarkdownCustomBlockRenderer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatImLogicTest {
    private val strings = ChatImStrings()
    private val lin = ChatUser("lin", "林嘉")
    private val zhou = ChatUser("zhou", "周宁")
    private val me = ChatUser("me", "我")

    @Test
    fun receiptPrefersReadersOverDelivery() {
        val base = ChatMessage("m", me, listOf(MessagePart.Text("hi")), outgoing = true)
        assertNull(chatImReceiptLabel(base, "me", strings))
        assertEquals("已送达", chatImReceiptLabel(base.copy(metadata = mapOf(CHAT_IM_DELIVERED_METADATA_KEY to "true")), "me", strings))
        assertEquals("已读", chatImReceiptLabel(base.copy(readBy = listOf("me", "lin")), "me", strings))
        assertEquals("2 人已读", chatImReceiptLabel(base.copy(readBy = listOf("lin", "zhou", "lin")), "me", strings))
        assertNull(chatImReceiptLabel(base.copy(readBy = listOf("lin"), isDeleted = true), "me", strings))
    }

    @Test
    fun mentionQueryOnlyTriggersAfterBoundaryAt() {
        assertEquals("", activeMentionQuery("你好 @"))
        assertEquals("林", activeMentionQuery("@林"))
        assertNull(activeMentionQuery("mail@qq"))
        assertNull(activeMentionQuery("@林嘉 你好"))
        assertEquals(listOf(lin), mentionCandidatesFor("林", listOf(me, lin, zhou), "me"))
        assertEquals("请 @林嘉 ", applyMention("请 @林", lin))
    }

    @Test
    fun mentionsMatchWholeNamesAndPreferLongerNames() {
        val text = "@林嘉 和 @林嘉宁 以及 @周宁x"
        assertEquals(listOf(0..2, 6..9), mentionRanges(text, listOf("林嘉", "林嘉宁", "周宁")))
        assertEquals(listOf(lin), extractChatImMentions(text, listOf(lin, zhou)))
    }

    @Test
    fun linksTrimTrailingPunctuationAndMentionsSkipLinks() {
        val text = "看 https://a.com/x?q=1)。和 www.b.cn，@林嘉"
        val spans = imTextSpans(text, listOf("林嘉"), "我")
        assertEquals(listOf("https://a.com/x?q=1", "https://www.b.cn"), spans.filterIsInstance<ImTextSpan.Link>().map { it.url })
        assertEquals(1, spans.filterIsInstance<ImTextSpan.Mention>().size)
        assertEquals("https://a.com/x?q=1", firstLink(text))
        assertTrue(imTextSpans("https://x.com/@林嘉", listOf("林嘉"), "").none { it is ImTextSpan.Mention })
    }

    @Test
    fun emojiOnlyDetectionHandlesSequencesAndLimits() {
        assertTrue(isEmojiOnlyText("👍"))
        assertTrue(isEmojiOnlyText(" 👨‍👩‍👧 🎉 "))
        assertTrue(isEmojiOnlyText("❤️👍🏻"))
        assertFalse(isEmojiOnlyText("👍👍👍👍"))
        assertFalse(isEmojiOnlyText("好👍"))
        assertFalse(isEmojiOnlyText("123"))
        assertFalse(isEmojiOnlyText(""))
    }

    @Test
    fun menuShowsOnlyActionsTheHostSupports() {
        val message = ChatMessage("m", me, listOf(MessagePart.Text("hi")), outgoing = true)
        fun ids(actions: ChatImActions, copy: ((String) -> Unit)? = null, target: ChatMessage = message, mine: Boolean = true) =
            chatImMenuEntries(target, mine, context(actions, copy), {}, {}, {}).map { it.id }
        assertEquals(listOf("reply"), ids(ChatImActions()))
        val full = ChatImActions(
            onEditMessage = { _, _ -> }, onRecallMessage = {}, onTogglePin = {}, onForwardMessage = {}, onDeleteMessage = {},
            extraActions = { listOf(ChatImMessageAction("report", "举报") {}) },
        )
        assertEquals(listOf("reply", "copy", "edit", "pin", "forward", "report", "recall", "delete"), ids(full, copy = {}))
        assertEquals(listOf("reply", "pin", "forward", "report", "delete"), ids(full, target = message.copy(outgoing = false), mine = false))
        assertEquals(listOf("report", "delete"), ids(full, target = message.copy(status = MessageStatus.FAILED)))
        assertFalse("recall" in ids(full.copy(canRecall = { false })))
    }

    @Test
    fun viewerCollectsVisibleImagesInOrder() {
        val a = MessagePart.Attachment("a", "https://x/a.png", "image/png")
        val b = MessagePart.Attachment("b", "https://x/b.png", "image/png")
        val doc = MessagePart.Attachment("d", "https://x/d.pdf", "application/pdf")
        val messages = listOf(
            ChatMessage("1", lin, listOf(a, doc)),
            ChatMessage("2", lin, listOf(b), isDeleted = true),
            ChatMessage("3", lin, listOf(b.copy(id = "c"))),
        )
        val request = imageViewerRequest(messages, messages[2], messages[2].parts.single() as MessagePart.Attachment)
        assertEquals(listOf("a", "c"), request.images.map { it.second.id })
        assertEquals(1, request.startIndex)
    }

    @Test
    fun summaryAndDurationFormatting() {
        val voice = ChatMessage("v", lin, listOf(MessagePart.Attachment("v", "x", "audio/aac")))
        assertEquals("[语音]", imMessageSummary(voice, strings))
        val loc = ChatMessage("l", lin, listOf(MessagePart.Location(22.5, 113.9, name = "腾讯滨海大厦")))
        assertEquals("[位置] 腾讯滨海大厦", imMessageSummary(loc, strings))
        assertEquals("1:05", formatMediaDuration(65_400))
        assertEquals("0:00", formatMediaDuration(-1))
    }

    @Test
    fun adaptiveImageAspectRatioAndStructuredSlotsResolution() {
        assertEquals(4f / 3f, attachmentAspectRatio(null, null))
        assertEquals(2.0f, attachmentAspectRatio(1000, 500))
        assertEquals(0.5f, attachmentAspectRatio(100, 1000))
        assertEquals(2.2f, attachmentAspectRatio(1000, 100))

        val emptySlot: @androidx.compose.runtime.Composable () -> Unit = {}
        val structured = ChatSlots(list = ChatListSlots(emptyContent = emptySlot)).resolved()
        assertEquals(emptySlot, structured.emptyContent)

        assertTrue(isPendingAttachmentMetadata(MessagePart.Attachment("p1", "coflow-attachment:p1")))
        assertFalse(isPendingAttachmentMetadata(MessagePart.Attachment("p2", "assets/a.png", "image/png")))
        assertFalse(isPendingAttachmentMetadata(MessagePart.Attachment("p3", "https://x/a.pdf", name = "a.pdf")))

        assertTrue(hasBlockMarkdownSyntax("$$ x^2 $$"))
        assertTrue(hasBlockMarkdownSyntax("---"))
        assertTrue(hasBlockMarkdownSyntax("hello ==world=="))

        val cited = MessagePart.Text("hi")
        val aiMsg = ChatMessage(
            "ai",
            lin,
            listOf(cited),
            metadata = mapOf(
                CHAT_AI_CITATIONS_METADATA_KEY to """[{"id":"1","title":"Doc","url":"https://a.b"}]""",
                CHAT_AI_FEEDBACK_METADATA_KEY to "LIKED",
            ),
        )
        assertEquals(1, parseCitationsFromMetadata(aiMsg).size)
        assertEquals(ChatAiFeedback.LIKED, parseFeedbackFromMetadata(aiMsg))

        val renderer = ChatMarkdownBlockRenderer { }
        val registry = mapOf("metrics" to renderer)
        assertEquals(renderer, resolveMarkdownCustomBlockRenderer("metrics", registry))
        assertEquals(renderer, resolveMarkdownCustomBlockRenderer("card:metrics", registry))
        assertEquals(null, resolveMarkdownCustomBlockRenderer("kotlin", registry))
    }

    private fun context(actions: ChatImActions, copy: ((String) -> Unit)?) = ChatImContext(
        ui = ChatImUiState(), strings = strings, actions = actions, currentUserId = "me", selfName = "我",
        mentionNames = emptyList(), firstUnreadMessageId = null, onCopy = copy, openQuote = {},
    )
}

