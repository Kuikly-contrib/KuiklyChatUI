@file:Suppress("DEPRECATION")

package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.agent.AgentCardKind
import com.tencent.kuiklybase.chat.compose.agent.AgentCardRecord
import com.tencent.kuiklybase.chat.compose.agent.AgentDisplayGroup
import com.tencent.kuiklybase.chat.compose.agent.AgentDisplayRunState
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChatAgentProcessBindingTest {

    private val me = ChatUser("me", "Me")
    private val bot = ChatUser("bot", "Agent")

    @Test
    fun bindingResolvesGroupAndRecordContentTypesBeforeStandardRows() {
        val group = AgentDisplayGroup(
            groupId = "run-1",
            runId = "run-1",
            state = AgentDisplayRunState.ACTIVE,
        )
        val record = AgentCardRecord(
            recordId = "rec-1",
            kind = AgentCardKind.TOOL_CALL,
            title = "Run command",
        )
        val binding = ChatAgentProcessBinding(
            groupForMessage = { msg -> if (msg.id == "hdr-run-1") group else null },
            recordForMessage = { msg -> if (msg.id == "rec-1") record else null },
        )
        val slots = ChatSlots(agentProcess = binding)
        val registry = defaultChatRendererRegistry()

        val groupMsg = ChatMessage("hdr-run-1", bot, listOf(MessagePart.Text("")))
        val recordMsg = ChatMessage("rec-1", bot, listOf(MessagePart.Text("")))
        val userMsg = ChatMessage("u-1", me, listOf(MessagePart.Text("hi")), outgoing = true)
        val assistantMsg = ChatMessage("a-1", bot, listOf(MessagePart.Text("hello")))
        val systemMsg = ChatMessage("s-1", bot, listOf(MessagePart.SystemNotice("joined")))

        assertTrue(binding.matches(groupMsg))
        assertTrue(binding.matches(recordMsg))
        assertFalse(binding.matches(userMsg))

        assertEquals(
            "agent_process_group",
            resolveChatMessageContentType(groupMsg, "me", slots, registry),
        )
        assertEquals(
            "agent_process_record",
            resolveChatMessageContentType(recordMsg, "me", slots, registry),
        )
        assertEquals(
            "user_message",
            resolveChatMessageContentType(userMsg, "me", slots, registry),
        )
        assertEquals(
            "assistant_message",
            resolveChatMessageContentType(assistantMsg, "me", slots, registry),
        )
        assertEquals(
            "system_notice",
            resolveChatMessageContentType(systemMsg, "me", slots, registry),
        )
    }

    @Test
    fun structuredMessageSlotResolvesAgentProcessBinding() {
        val binding = ChatAgentProcessBinding()
        val resolved = ChatSlots(message = ChatMessageSlots(agentProcess = binding)).resolved()
        assertSame(binding, resolved.agentProcess)
    }
}
