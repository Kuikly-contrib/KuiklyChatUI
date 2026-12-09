package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatUpgradeComponentsTest {
    @Test
    fun nextChatEndScrollAdjustsWhenTailExtendsPastViewport() {
        val action = nextChatEndScroll(
            totalItemsCount = 10,
            firstVisibleIndex = 7,
            firstVisibleScrollOffset = 20,
            lastVisibleIndex = 9,
            lastVisibleOffset = 400,
            lastVisibleSize = 300,
            viewportEndOffset = 500,
        )
        val adjust = assertIs<ChatEndScrollAction.Adjust>(action)
        assertEquals(7, adjust.index)
        assertEquals(220, adjust.scrollOffset)

        val settled = nextChatEndScroll(
            totalItemsCount = 10,
            firstVisibleIndex = 8,
            firstVisibleScrollOffset = 220,
            lastVisibleIndex = 9,
            lastVisibleOffset = 200,
            lastVisibleSize = 300,
            viewportEndOffset = 500,
        )
        assertNull(settled)
    }

    @Test
    fun attachmentDisplayNameCleansContentIds() {
        val doc = MessagePart.Attachment(id = "1", uri = "content://docs/12", mimeType = "application/pdf", name = "document:12")
        assertEquals("文件.PDF", chatAttachmentDisplayName(doc))
        assertTrue(!isChatImageAttachment(doc))

        val img = MessagePart.Attachment(id = "2", uri = "file:///tmp/photo.png", mimeType = "image/png", name = "")
        assertTrue(isChatImageAttachment(img))
        assertEquals("photo.png", chatAttachmentDisplayName(img))
    }

    @Test
    fun messageActionMenuPlacementAndCopyText() {
        val msg = ChatMessage(
            id = "m1",
            author = ChatUser("u1"),
            parts = listOf(MessagePart.Text("  hello  "), MessagePart.Text("world")),
        )
        assertEquals("hello\n\nworld", extractChatMessageCopyText(msg))

        val placement = placeChatMessageActionMenu(
            pressXPx = Float.NaN,
            pressYPx = Float.NaN,
            bubbleLeftInRootPx = 100f,
            bubbleTopInRootPx = 200f,
            bubbleWidthPx = 80f,
            bubbleHeightPx = 40f,
            containerOriginXPx = 10f,
            containerOriginYPx = 20f,
        )
        assertEquals(130f, placement.touchXPx)
        assertEquals(200f, placement.touchYPx)

        val cardBounds = chatSelectionCopyCardBoundsPx(150f, 300f, 60f, 400f, 800f, 2f)
        assertTrue(cardBounds.contains(150f, cardBounds.topPx + 10f))
    }
}
