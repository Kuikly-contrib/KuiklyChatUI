package com.tencent.kuiklybase.chat.compose

import com.tencent.kuiklybase.chat.compose.core.ChatClock
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatConnectionState
import com.tencent.kuiklybase.chat.compose.core.ChatError
import com.tencent.kuiklybase.chat.compose.core.ChatEffect
import com.tencent.kuiklybase.chat.compose.core.ChatHistoryLoader
import com.tencent.kuiklybase.chat.compose.core.ChatHistoryPage
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatStreamEvent
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import com.tencent.kuiklybase.chat.compose.core.QuotedPreview
import com.tencent.kuiklybase.chat.compose.core.SYSTEM_CHAT_USER
import com.tencent.kuiklybase.chat.compose.core.TextFormat
import com.tencent.kuiklybase.chat.compose.core.groupStatus
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChatControllerTest {
    @Test
    fun quotedReplyReachesTheSenderAndSurvivesRetry() = runTest(StandardTestDispatcher()) {
        val submissions = mutableListOf<ChatMessage>()
        val quote = QuotedPreview("original", "林嘉", "请帮我验收")
        val controller = ChatController(ChatUser("me"), backgroundScope, sender = ChatMessageSender { message ->
            flow {
                submissions += message
                if (submissions.size == 1) emit(ChatStreamEvent.Failed(ChatError("offline")))
                else emit(ChatStreamEvent.Completed)
            }
        })

        assertTrue(controller.sendMessage("收到", emptyList(), quote))
        testScheduler.runCurrent()
        val failed = controller.state.messages.single()
        assertEquals(MessageStatus.FAILED, failed.status)
        controller.retryMessage(failed.id)
        testScheduler.runCurrent()

        assertEquals(listOf(quote, quote), submissions.map { it.quotedPreview })
        assertEquals(listOf("original", "original"), submissions.map { it.replyToId })
        assertEquals(MessageStatus.SENT, controller.state.messages.single().status)
    }

    @Test
    fun sendWithoutSenderAddsSentMessage() = runTest {
        val user = ChatUser("user", "Yuki")
        val controller = ChatController(user, backgroundScope)

        assertTrue(controller.sendText(" hello "))
        assertEquals("hello", controller.state.messages.single().text)
        assertEquals(MessageStatus.SENT, controller.state.messages.single().status)
        assertFalse(controller.state.isSending)
    }

    @Test
    fun blankSendIsRejected() = runTest {
        val controller = ChatController(ChatUser("user"), backgroundScope)
        assertFalse(controller.sendText(""))
        assertFalse(controller.sendText("   "))
        assertFalse(controller.sendMessage("", emptyList()))
        assertTrue(controller.state.messages.isEmpty())
    }

    @Test
    fun attachmentOnlySendIsAccepted() = runTest {
        val controller = ChatController(ChatUser("user"), backgroundScope)
        val attachment = MessagePart.Attachment(
            id = "file-1",
            uri = "https://example.com/a.png",
            mimeType = "image/png",
            name = "a.png",
        )

        assertTrue(controller.sendMessage("", listOf(attachment)))
        val message = controller.state.messages.single()
        assertEquals("", message.text)
        assertEquals(listOf(attachment), message.parts)
    }

    @Test
    fun sendMessageRejectsInvalidAttachments() = runTest {
        val controller = ChatController(ChatUser("user"), backgroundScope)
        val attachment = MessagePart.Attachment(id = "", uri = "https://example.com/a.png")

        assertFalse(controller.sendMessage("hi", listOf(attachment)))
        assertTrue(controller.state.messages.isEmpty())
    }

    @Test
    fun loadEarlierPrependsAndDedupes() = runTest(StandardTestDispatcher()) {
        val user = ChatUser("user")
        val loader = com.tencent.kuiklybase.chat.compose.core.ChatHistoryLoader { beforeId ->
            when (beforeId) {
                null -> ChatHistoryPage(
                    messages = listOf(
                        ChatMessage("m1", user, listOf(MessagePart.Text("old")))
                    ),
                    hasMoreEarlier = true
                )
                "m1" -> ChatHistoryPage(
                    messages = listOf(
                        ChatMessage("m0", user, listOf(MessagePart.Text("older"))),
                        ChatMessage("m1", user, listOf(MessagePart.Text("old")))
                    ),
                    hasMoreEarlier = false
                )
                else -> ChatHistoryPage(emptyList(), false)
            }
        }
        val controller = ChatController(user, this, historyLoader = loader)
        testScheduler.advanceUntilIdle()

        assertEquals(1, controller.state.messages.size)
        controller.dispatch(ChatIntent.LoadEarlier)
        testScheduler.advanceUntilIdle()
        assertEquals(2, controller.state.messages.size)
        assertEquals("older", controller.state.messages.first().text)
        assertFalse(controller.state.hasMoreEarlier)
    }

    @Test
    fun unreadIncrementsWhenNotNearBottom() = runTest {
        val controller = ChatController(ChatUser("user"), backgroundScope)
        controller.dispatch(ChatIntent.SetListNearBottom(false))
        assertTrue(controller.sendText("hello"))
        assertEquals(1, controller.state.unreadCount)
        controller.dispatch(ChatIntent.SetListNearBottom(true))
        assertEquals(0, controller.state.unreadCount)
    }

    @Test
    fun systemNoticeUpsertDoesNotIncrementUnread() = runTest {
        val controller = ChatController(ChatUser("user"), backgroundScope)
        controller.dispatch(ChatIntent.SetListNearBottom(false))
        controller.dispatch(
            ChatIntent.UpsertMessage(
                ChatMessage(
                    id = "sys",
                    author = SYSTEM_CHAT_USER,
                    parts = listOf(MessagePart.SystemNotice("joined")),
                )
            )
        )
        assertEquals(0, controller.state.unreadCount)
    }

    @Test
    fun disposeCancelsActiveRequest() = runTest(StandardTestDispatcher()) {
        val user = ChatUser("user")
        var cancelled = false
        val sender = ChatMessageSender {
            flow {
                try {
                    awaitCancellation()
                } catch (_: kotlinx.coroutines.CancellationException) {
                    cancelled = true
                    throw kotlinx.coroutines.CancellationException()
                }
            }
        }
        val controller = ChatController(user, this, sender)
        controller.sendText("dispose")
        testScheduler.runCurrent()
        controller.dispose()
        testScheduler.advanceUntilIdle()
        assertTrue(cancelled)
    }

    @Test
    fun disposeCancelsHistoryLoad() = runTest(StandardTestDispatcher()) {
        var cancelled = false
        val hangingLoader = ChatHistoryLoader {
            try {
                awaitCancellation()
                ChatHistoryPage(emptyList(), false)
            } catch (cancelledError: kotlinx.coroutines.CancellationException) {
                cancelled = true
                throw cancelledError
            }
        }
        val controller = ChatController(
            currentUser = ChatUser("user"),
            scope = this,
            historyLoader = hangingLoader,
        )
        testScheduler.runCurrent()
        controller.dispose()
        testScheduler.advanceUntilIdle()
        assertTrue(cancelled)
    }

    @Test
    fun effectsAreQueuedInsteadOfDropped() = runTest(StandardTestDispatcher()) {
        val controller = ChatController(ChatUser("user"), backgroundScope)
        val collected = mutableListOf<ChatEffect>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            controller.effects.collect { collected += it }
        }
        controller.sendText("one")
        controller.sendText("two")
        job.cancel()
        assertEquals(2, collected.size)
        assertTrue(collected.all { it is ChatEffect.ScrollToBottom })
    }

    @Test
    fun sendTextWritesCreatedAtFromClock() = runTest {
        val clock = ChatClock { 1_704_000_000_000L }
        val controller = ChatController(ChatUser("user"), backgroundScope, clock = clock)
        assertTrue(controller.sendText("hello"))
        assertEquals(1_704_000_000_000L, controller.state.messages.single().createdAt)
    }

    @Test
    fun streamDeltaWritesAssistantCreatedAt() = runTest(StandardTestDispatcher()) {
        val clock = ChatClock { 1_704_000_100_000L }
        val sender = ChatMessageSender {
            flow {
                emit(ChatStreamEvent.TextDelta(messageId = "assistant-1", text = "hi"))
                emit(ChatStreamEvent.Completed)
            }
        }
        val controller = ChatController(ChatUser("user"), this, sender, clock = clock)
        controller.sendText("question")
        testScheduler.advanceUntilIdle()
        assertEquals(1_704_000_100_000L, controller.state.messages.last().createdAt)
    }

    @Test
    fun streamDeltaPreservesTextFormat() = runTest(StandardTestDispatcher()) {
        val user = ChatUser("user")
        val sender = ChatMessageSender {
            flow {
                emit(
                    ChatStreamEvent.TextDelta(
                        text = "# ",
                        format = TextFormat.MARKDOWN,
                    ),
                )
                emit(ChatStreamEvent.TextDelta(text = "title"))
                emit(ChatStreamEvent.Completed)
            }
        }
        val controller = ChatController(user, this, sender)

        controller.sendText("question")
        testScheduler.advanceUntilIdle()

        val assistant = controller.state.messages.last()
        val textPart = assistant.parts.filterIsInstance<MessagePart.Text>().single()
        assertEquals("# title", textPart.value)
        assertEquals(TextFormat.MARKDOWN, textPart.format)
    }

    @Test
    fun groupStatusSeparatesDifferentAuthors() {
        val first = ChatMessage("1", ChatUser("a"), listOf(MessagePart.Text("one")), createdAt = 1L)
        val second = ChatMessage("2", ChatUser("b"), listOf(MessagePart.Text("two")), createdAt = 2L)

        assertEquals(
            com.tencent.kuiklybase.chat.compose.core.MessageGroupStatus.SINGLE,
            first.groupStatus(previous = null, next = second)
        )
    }

}
