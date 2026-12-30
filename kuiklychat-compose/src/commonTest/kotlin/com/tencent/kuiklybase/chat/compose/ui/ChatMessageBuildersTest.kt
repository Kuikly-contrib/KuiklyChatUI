@file:Suppress("DEPRECATION")

package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatMessageVariant
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import com.tencent.kuiklybase.chat.compose.core.messageVariant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChatMessageBuildersTest {

    private val user = ChatUser("u1", "Tester")

    @Test
    fun messageVariantCoversAllNineFlyerVariants() {
        assertEquals(
            ChatMessageVariant.TEXT,
            ChatMessage("1", user, listOf(MessagePart.Text("hi"))).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.TEXT_STREAM,
            ChatMessage("2", user, listOf(MessagePart.TextStream("s1", "hi"))).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.TEXT_STREAM,
            ChatMessage("2b", user, listOf(MessagePart.Text("hi")), status = MessageStatus.STREAMING).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.IMAGE,
            ChatMessage("3", user, listOf(MessagePart.Attachment("i", "a.png", "image/png"))).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.FILE,
            ChatMessage("4", user, listOf(MessagePart.Attachment("f", "a.pdf", "application/pdf"))).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.VIDEO,
            ChatMessage("5", user, listOf(MessagePart.Attachment("v", "a.mp4", "video/mp4"))).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.AUDIO,
            ChatMessage("6", user, listOf(MessagePart.Attachment("a", "a.aac", "audio/aac"))).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.SYSTEM,
            ChatMessage("7", user, listOf(MessagePart.SystemNotice("joined"))).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.CUSTOM,
            ChatMessage("8", user, listOf(MessagePart.Custom("card"))).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.UNSUPPORTED,
            ChatMessage("9", user, listOf(MessagePart.Unsupported("legacy"))).messageVariant(),
        )
        assertEquals(
            ChatMessageVariant.UNSUPPORTED,
            ChatMessage("10", user, emptyList()).messageVariant(),
        )
    }

    @Test
    fun emptyBuildersOnlyRenderCoreTextAndFallbackParts() {
        val slots = ChatSlots.Default
        assertTrue(hasRenderablePart(MessagePart.Text("hi"), slots))
        assertTrue(hasRenderablePart(MessagePart.TextStream("s1", "hi"), slots))
        assertTrue(hasRenderablePart(MessagePart.Custom("card"), slots))
        assertTrue(hasRenderablePart(MessagePart.Unsupported("old"), slots))
        assertFalse(hasRenderablePart(MessagePart.SystemNotice("joined"), slots))
        assertFalse(hasRenderablePart(MessagePart.Attachment("1", "a.png", "image/png"), slots))
        assertFalse(hasRenderablePart(MessagePart.Attachment("2", "b.mp4", "video/mp4"), slots))
        assertFalse(hasRenderablePart(MessagePart.Attachment("3", "c.aac", "audio/aac"), slots))
        assertFalse(hasRenderablePart(MessagePart.Attachment("4", "d.pdf", "application/pdf"), slots))
        assertFalse(hasRenderablePart(MessagePart.Location(22.5, 113.9), slots))
    }

    @Test
    fun standardBuildersEnableOfficialImageFileAndSystemParts() {
        val slots = ChatSlots(
            message = ChatMessageSlots(
                builders = ChatDefaultMessageBuilders.standard(),
            ),
        )
        assertTrue(hasRenderablePart(MessagePart.SystemNotice("joined"), slots))
        assertTrue(hasRenderablePart(MessagePart.Attachment("1", "a.png", "image/png"), slots))
        assertTrue(hasRenderablePart(MessagePart.Attachment("4", "d.pdf", "application/pdf"), slots))
        assertFalse(hasRenderablePart(MessagePart.Attachment("2", "b.mp4", "video/mp4"), slots))
        assertFalse(hasRenderablePart(MessagePart.Attachment("3", "c.aac", "audio/aac"), slots))
        assertFalse(hasRenderablePart(MessagePart.Location(22.5, 113.9), slots))
    }

    @Test
    fun allBuildersEnableAllMediaAndLocationParts() {
        val slots = ChatSlots(
            message = ChatMessageSlots(
                builders = ChatDefaultMessageBuilders.all(),
            ),
        )
        assertTrue(hasRenderablePart(MessagePart.Attachment("2", "b.mp4", "video/mp4"), slots))
        assertTrue(hasRenderablePart(MessagePart.Attachment("3", "c.aac", "audio/aac"), slots))
        assertTrue(hasRenderablePart(MessagePart.Location(22.5, 113.9), slots))
    }
}
