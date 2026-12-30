package com.tencent.kuiklybase.chat.compose

import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatHistoryLoader
import com.tencent.kuiklybase.chat.compose.core.ChatHistoryPage
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatStreamEvent
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChatControllerRegressionTest {
    @Test
    fun externalStreamingKeepsIsSubmittingFalseAndAllowsImmediateQueueSubmit() = runTest(StandardTestDispatcher()) {
        val submittedTexts = mutableListOf<String>()
        val sender = ChatMessageSender { msg ->
            submittedTexts += msg.text
            flow { emit(ChatStreamEvent.Completed) }
        }
        val controller = ChatController(ChatUser("user"), this, sender = sender)
        controller.upsertExternalMessage(
            ChatMessage("assistant-1", ChatUser("assistant"), listOf(MessagePart.Text("working")), MessageStatus.STREAMING),
        )
        assertTrue(controller.state.isSending)
        assertFalse(controller.state.isSubmitting)

        assertTrue(controller.sendText("queued follow-up"))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("queued follow-up"), submittedTexts)
        assertFalse(controller.state.isSubmitting)
        assertTrue(controller.state.isSending)
    }

    @Test
    fun externalStreamingTerminalStateReleasesSendingLock() = runTest {
        val controller = ChatController(ChatUser("user"), backgroundScope)
        controller.upsertExternalMessage(
            ChatMessage("assistant-1", ChatUser("assistant"), emptyList(), MessageStatus.STREAMING),
        )
        assertTrue(controller.state.isSending)
        controller.upsertExternalMessage(
            ChatMessage("assistant-1", ChatUser("assistant"), emptyList(), MessageStatus.SENT),
        )
        assertFalse(controller.state.isSending)
        assertTrue(controller.sendText("after stream"))
    }

    @Test
    fun textDeltaPreservesNonTextParts() = runTest(StandardTestDispatcher()) {
        val assistantId = "assistant-1"
        val attachment = MessagePart.Attachment("a1", "https://example.com/a.png")
        val sender = ChatMessageSender {
            flow {
                emit(
                    ChatStreamEvent.ReplaceMessage(
                        ChatMessage(
                            assistantId,
                            ChatUser("assistant"),
                            listOf(attachment),
                            MessageStatus.STREAMING,
                        ),
                    ),
                )
                emit(ChatStreamEvent.TextDelta(assistantId, "answer"))
                emit(ChatStreamEvent.Completed)
            }
        }
        val controller = ChatController(ChatUser("user"), this, sender)
        controller.sendText("question")
        testScheduler.advanceUntilIdle()
        val assistant = controller.state.messages.last()
        assertEquals(listOf(attachment), assistant.parts.filterIsInstance<MessagePart.Attachment>())
        assertEquals("answer", assistant.text)
        assertEquals(MessageStatus.SENT, assistant.status)
    }

    @Test
    fun localMessageIdSkipsRestoredHistoryIds() = runTest {
        val restored = ChatMessage("user-0", ChatUser("user"), listOf(MessagePart.Text("old")))
        val controller = ChatController(
            ChatUser("user"),
            backgroundScope,
            initialMessages = listOf(restored),
        )
        assertTrue(controller.sendText("new"))
        assertTrue(controller.state.messages.last().id != "user-0")
    }

    @Test
    fun historyFailureDoesNotStopActiveGeneration() = runTest(StandardTestDispatcher()) {
        val gate = CompletableDeferred<Unit>()
        val sender = ChatMessageSender {
            flow {
                emit(ChatStreamEvent.TextDelta(text = "partial"))
                gate.await()
                emit(ChatStreamEvent.Completed)
            }
        }
        val loader = ChatHistoryLoader { throw IllegalStateException("history unavailable") }
        val controller = ChatController(
            ChatUser("user"),
            this,
            sender = sender,
            historyLoader = loader,
            initialMessages = listOf(
                ChatMessage("m1", ChatUser("assistant"), listOf(MessagePart.Text("old"))),
            ),
        )
        controller.sendText("question")
        testScheduler.runCurrent()
        controller.loadEarlier()
        testScheduler.advanceUntilIdle()
        assertTrue(controller.state.isSending)
        assertEquals(MessageStatus.STREAMING, controller.state.messages.last().status)
        gate.complete(Unit)
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun replaceExternalMessagesSkipsNoOpSnapshotAndPreservesPrefetch() = runTest(StandardTestDispatcher()) {
        val bot = ChatUser("assistant")
        val m1 = ChatMessage("m1", bot, listOf(MessagePart.Text("older")))
        val m2 = ChatMessage("m2", bot, listOf(MessagePart.Text("current")))
        val m3 = ChatMessage("m3", bot, listOf(MessagePart.Text("newer")))
        var loaderCalls = 0
        val loader = ChatHistoryLoader {
            loaderCalls += 1
            ChatHistoryPage(listOf(m1), hasMoreEarlier = false)
        }
        val controller = ChatController(
            currentUser = ChatUser("user"),
            scope = this,
            historyLoader = loader,
            initialMessages = listOf(m2),
        )
        controller.prefetchEarlier()
        testScheduler.advanceUntilIdle()
        assertEquals(1, loaderCalls)

        val stateBefore = controller.state
        controller.replaceExternalMessages(listOf(m2.copy()))
        assertSame(stateBefore, controller.state)

        // Prefetched page stayed intact and mounts immediately without issuing another loader call.
        controller.loadEarlier()
        assertEquals(1, loaderCalls)
        assertEquals(listOf("m1", "m2"), controller.state.messages.map { it.id })

        // Distinct snapshot still replaces state as expected.
        controller.replaceExternalMessages(listOf(m2, m3), hasMoreEarlier = true)
        assertEquals(listOf("m2", "m3"), controller.state.messages.map { it.id })
        assertTrue(controller.state.hasMoreEarlier)
        controller.dispose()
    }

    @Test
    fun upsertExternalMessageSkipsNoOpAndUpdatesAtomically() = runTest {
        val controller = ChatController(ChatUser("user"), backgroundScope)
        val streaming = ChatMessage(
            id = "a1",
            author = ChatUser("assistant"),
            parts = listOf(MessagePart.Text("hello")),
            status = MessageStatus.STREAMING,
        )
        controller.upsertExternalMessage(streaming)
        val afterFirst = controller.state
        assertTrue(afterFirst.isSending)
        assertEquals(listOf(streaming), afterFirst.messages)

        controller.upsertExternalMessage(streaming.copy())
        assertSame(afterFirst, controller.state)

        val finished = streaming.copy(status = MessageStatus.SENT)
        controller.upsertExternalMessage(finished)
        assertFalse(controller.state.isSending)
        assertEquals(listOf(finished), controller.state.messages)
        controller.dispose()
    }
}
