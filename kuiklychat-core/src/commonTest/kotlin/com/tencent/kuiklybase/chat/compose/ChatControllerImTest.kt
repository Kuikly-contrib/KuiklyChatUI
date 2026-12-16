package com.tencent.kuiklybase.chat.compose

import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatEffect
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatStreamEvent
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import com.tencent.kuiklybase.chat.compose.core.ReactionItem
import com.tencent.kuiklybase.chat.compose.core.SYSTEM_CHAT_USER
import com.tencent.kuiklybase.chat.compose.core.TextFormat
import com.tencent.kuiklybase.chat.compose.core.cancelEditing
import com.tencent.kuiklybase.chat.compose.core.clearUploadProgress
import com.tencent.kuiklybase.chat.compose.core.editMessageText
import com.tencent.kuiklybase.chat.compose.core.enterSelectionMode
import com.tencent.kuiklybase.chat.compose.core.exitSelectionMode
import com.tencent.kuiklybase.chat.compose.core.firstUnreadMessageId
import com.tencent.kuiklybase.chat.compose.core.markReadBy
import com.tencent.kuiklybase.chat.compose.core.recallMessage
import com.tencent.kuiklybase.chat.compose.core.regenerateMessage
import com.tencent.kuiklybase.chat.compose.core.scrollToIndex
import com.tencent.kuiklybase.chat.compose.core.scrollToMessage
import com.tencent.kuiklybase.chat.compose.core.searchMessages
import com.tencent.kuiklybase.chat.compose.core.setMessagePinned
import com.tencent.kuiklybase.chat.compose.core.setTypingUsers
import com.tencent.kuiklybase.chat.compose.core.startEditing
import com.tencent.kuiklybase.chat.compose.core.toggleMessageSelection
import com.tencent.kuiklybase.chat.compose.core.toggleReaction
import com.tencent.kuiklybase.chat.compose.core.updateUploadProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatControllerImTest {
    private val me = ChatUser("me", "我")
    private val lin = ChatUser("lin", "林嘉")
    private val file = MessagePart.Attachment("f", "assets/a.pdf", "application/pdf", "a.pdf")

    private fun message(id: String, author: ChatUser, text: String = id, extra: List<MessagePart> = emptyList()) =
        ChatMessage(id, author, listOf(MessagePart.Text(text)) + extra, outgoing = author == me)

    @Test
    fun reactionToggleAddsJoinsAndRemovesOwnReaction() = runTest(StandardTestDispatcher()) {
        val controller = ChatController(me, backgroundScope, initialMessages = listOf(
            message("a", lin).copy(reactions = listOf(ReactionItem("👍", 2))),
        ))
        controller.toggleReaction("a", "👍")
        assertEquals(ReactionItem("👍", 3, true), controller.state.messages.single().reactions.single())
        controller.toggleReaction("a", "👍")
        assertEquals(ReactionItem("👍", 2, false), controller.state.messages.single().reactions.single())
        controller.toggleReaction("a", "❤️")
        controller.toggleReaction("a", "❤️")
        assertEquals(listOf("👍"), controller.state.messages.single().reactions.map { it.type })
    }

    @Test
    fun editKeepsAttachmentsAndRecallClearsContent() = runTest(StandardTestDispatcher()) {
        val controller = ChatController(me, backgroundScope, initialMessages = listOf(message("a", me, "旧", listOf(file))))
        controller.editMessageText("a", "  新内容 ")
        val edited = controller.state.messages.single()
        assertEquals("新内容", edited.text)
        assertTrue(edited.isEdited)
        assertEquals(file, edited.parts.last())

        controller.setMessagePinned("a", true)
        controller.recallMessage("a")
        val recalled = controller.state.messages.single()
        assertTrue(recalled.isDeleted && !recalled.isPinned && recalled.parts.isEmpty())
        controller.editMessageText("a", "不能再编辑")
        assertTrue(controller.state.messages.single().parts.isEmpty())
    }

    @Test
    fun markReadByStopsAtTheAnchorAndSkipsTheReadersOwnMessages() = runTest(StandardTestDispatcher()) {
        val controller = ChatController(me, backgroundScope, initialMessages = listOf(
            message("a", me), message("b", lin), message("c", me), message("d", me),
        ))
        controller.markReadBy("lin", "c")
        controller.markReadBy("lin", "c")
        assertEquals(listOf(listOf("lin"), emptyList(), listOf("lin"), emptyList()), controller.state.messages.map { it.readBy })
    }

    @Test
    fun firstUnreadSkipsOwnAndSystemMessages() {
        val notice = ChatMessage("n", SYSTEM_CHAT_USER, listOf(MessagePart.SystemNotice("加入")))
        val messages = listOf(message("a", lin), message("b", me), notice, message("c", lin))
        assertEquals("c", messages.firstUnreadMessageId("a", "me"))
        assertEquals("a", messages.firstUnreadMessageId(null, "me"))
        assertNull(messages.firstUnreadMessageId("c", "me"))
        assertNull(messages.firstUnreadMessageId("missing", "me"))
    }

    @Test
    fun failedMessagesDoNotCollectReadReceipts() = runTest(StandardTestDispatcher()) {
        val controller = ChatController(me, backgroundScope, initialMessages = listOf(
            message("a", me).copy(status = MessageStatus.FAILED),
        ))
        controller.markReadBy("lin", "a")
        assertTrue(controller.state.messages.single().readBy.isEmpty())
    }

    @Test
    fun editMessageTextPreservesMarkdownFormat() = runTest(StandardTestDispatcher()) {
        val md = ChatMessage("m", me, listOf(MessagePart.Text("**bold**", TextFormat.MARKDOWN)), outgoing = true)
        val controller = ChatController(me, backgroundScope, initialMessages = listOf(md))
        controller.editMessageText("m", "**updated**")
        val part = controller.state.messages.single().parts.single() as MessagePart.Text
        assertEquals(TextFormat.MARKDOWN, part.format)
        assertEquals("**updated**", part.value)
    }

    @Test
    fun selectionModeUploadProgressAndScrollEffectsWork() = runTest(StandardTestDispatcher()) {
        val controller = ChatController(me, backgroundScope, initialMessages = listOf(message("a", me), message("b", lin)))
        controller.enterSelectionMode("a")
        assertTrue(controller.state.isSelectionMode)
        assertEquals(setOf("a"), controller.state.selectedMessageIds)
        controller.toggleMessageSelection("b")
        assertEquals(setOf("a", "b"), controller.state.selectedMessageIds)
        controller.exitSelectionMode()
        assertFalse(controller.state.isSelectionMode)
        assertTrue(controller.state.selectedMessageIds.isEmpty())

        controller.updateUploadProgress("att1", 0.5f)
        assertEquals(0.5f, controller.state.uploadProgress["att1"])
        controller.updateUploadProgress("att1", 1.0f)
        assertNull(controller.state.uploadProgress["att1"])
        controller.clearUploadProgress("missing")

        controller.setTypingUsers(listOf(lin))
        assertEquals(listOf(lin), controller.state.typingUsers)
        controller.startEditing(controller.state.messages.first())
        assertEquals("a", controller.state.editingMessage?.id)
        controller.cancelEditing()
        assertNull(controller.state.editingMessage)

        val effects = mutableListOf<ChatEffect>()
        val job = launch { effects.add(controller.effects.first()) }
        testScheduler.advanceUntilIdle()
        controller.scrollToMessage("b", highlight = true)
        testScheduler.advanceUntilIdle()
        job.join()
        assertEquals(listOf<ChatEffect>(ChatEffect.ScrollToMessage("b", true)), effects)

        val job2 = launch { effects.add(controller.effects.first()) }
        testScheduler.advanceUntilIdle()
        controller.scrollToIndex(0)
        testScheduler.advanceUntilIdle()
        job2.join()
        assertEquals(ChatEffect.ScrollToIndex(0), effects.last())

        val hits = controller.searchMessages("b")
        assertEquals(listOf("b"), hits.map { it.id })
        assertTrue(controller.searchMessages("  ").isEmpty())
    }

    @Test
    fun streamCoalescesDeltasAndRegenerateReusesUserPrompt() = runTest(StandardTestDispatcher()) {
        var callCount = 0
        val controller = ChatController(
            me,
            this,
            sender = ChatMessageSender { msg ->
                callCount++
                flow {
                    emit(ChatStreamEvent.TextDelta(text = "A-$callCount:"))
                    emit(ChatStreamEvent.TextDelta(text = msg.text))
                    emit(ChatStreamEvent.Completed)
                }
            },
        )
        controller.sendText("hi")
        testScheduler.advanceUntilIdle()
        val assistant = controller.state.messages.last()
        assertEquals("A-1:hi", assistant.text)

        assertTrue(controller.regenerateMessage(assistant.id))
        testScheduler.advanceUntilIdle()
        assertEquals(2, controller.state.messages.size)
        assertEquals("A-2:hi", controller.state.messages.last().text)
    }
}

