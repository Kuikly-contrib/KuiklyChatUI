package com.tencent.kuiklybase.chat.compose

import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatHistoryLoader
import com.tencent.kuiklybase.chat.compose.core.ChatHistoryPage
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChatControllerPrefetchTest {
    private val me = ChatUser("me", "Me")
    private val bot = ChatUser("bot", "Bot")

    private fun msg(id: String) = ChatMessage(id = id, author = bot, parts = listOf(MessagePart.Text(id)))

    @Test
    fun prefetchBuffersOffscreenAndMountsInstantlyThenPrefetchesNextPage() = runTest {
        val requests = mutableListOf<String?>()
        val loader = ChatHistoryLoader { beforeId ->
            requests += beforeId
            when (beforeId) {
                "m3" -> ChatHistoryPage(listOf(msg("m2")), hasMoreEarlier = true)
                "m2" -> ChatHistoryPage(listOf(msg("m1")), hasMoreEarlier = false)
                else -> ChatHistoryPage(emptyList(), hasMoreEarlier = false)
            }
        }
        val controller = ChatController(
            currentUser = me,
            scope = this,
            historyLoader = loader,
            initialMessages = listOf(msg("m3")),
        )

        controller.dispatch(ChatIntent.PrefetchEarlier)
        advanceUntilIdle()
        assertEquals<List<String?>>(listOf("m3"), requests)
        assertEquals(listOf("m3"), controller.state.messages.map { it.id })
        assertFalse(controller.state.isLoadingEarlier)

        // Consuming buffered page mounts immediately without flipping isLoadingEarlier and kicks off next prefetch.
        controller.loadEarlier()
        assertEquals(listOf("m2", "m3"), controller.state.messages.map { it.id })
        assertFalse(controller.state.isLoadingEarlier)
        assertTrue(controller.state.hasMoreEarlier)

        advanceUntilIdle()
        assertEquals<List<String?>>(listOf("m3", "m2"), requests)

        controller.loadEarlier()
        assertEquals(listOf("m1", "m2", "m3"), controller.state.messages.map { it.id })
        assertFalse(controller.state.hasMoreEarlier)
        controller.dispose()
    }

    @Test
    fun loadEarlierReusesInFlightPrefetchWithoutDuplicateRequest() = runTest {
        val gate = CompletableDeferred<ChatHistoryPage>()
        var callCount = 0
        val loader = ChatHistoryLoader {
            callCount++
            gate.await()
        }
        val controller = ChatController(
            currentUser = me,
            scope = this,
            historyLoader = loader,
            initialMessages = listOf(msg("m2")),
        )

        controller.prefetchEarlier()
        assertFalse(controller.state.isLoadingEarlier)

        controller.loadEarlier()
        assertTrue(controller.state.isLoadingEarlier)
        gate.complete(ChatHistoryPage(listOf(msg("m1")), hasMoreEarlier = false))
        advanceUntilIdle()

        assertEquals(1, callCount)
        assertEquals(listOf("m1", "m2"), controller.state.messages.map { it.id })
        assertFalse(controller.state.isLoadingEarlier)
        assertFalse(controller.state.hasMoreEarlier)
        controller.dispose()
    }

    @Test
    fun themeDerivesDarkModeFromBackgroundLuminanceUnlessExplicitlyOverridden() {
        assertFalse(ChatTheme.Default.isDarkTheme)
        assertTrue(ChatTheme(backgroundColor = 0xFF0F172A).isDarkTheme)
        assertFalse(ChatTheme(backgroundColor = 0xFF0F172A, isDark = false).isDarkTheme)
        assertTrue(ChatTheme(backgroundColor = 0xFFFFFFFF, isDark = true).isDarkTheme)
    }
}
