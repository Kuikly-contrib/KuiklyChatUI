package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.agent.AgentCardAction
import com.tencent.kuiklybase.chat.compose.agent.AgentCardRecord
import com.tencent.kuiklybase.chat.compose.agent.AgentCardTheme
import com.tencent.kuiklybase.chat.compose.agent.AgentCardTimelineState
import com.tencent.kuiklybase.chat.compose.agent.AgentCompactRunProcessGroupSection
import com.tencent.kuiklybase.chat.compose.agent.AgentDisplayGroup
import com.tencent.kuiklybase.chat.compose.agent.AgentProcessActivity
import com.tencent.kuiklybase.chat.compose.agent.AgentRunFoldState
import com.tencent.kuiklybase.chat.compose.agent.AgentRunProcessGroupSection
import com.tencent.kuiklybase.chat.compose.agent.AgentSessionCard
import com.tencent.kuiklybase.chat.compose.agent.AgentStrings
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.containsSystemNotice

/**
 * First-class binding that lets [ChatScreen] and [ChatMessageList] natively render Agent process
 * groups ([AgentCompactRunProcessGroupSection] / [AgentRunProcessGroupSection]) and standalone
 * process records ([AgentSessionCard]) alongside standard [ChatMessage] rows without host-side
 * `rowId` branching inside `slots.messageRowContent`.
 *
 * When a [ChatMessage] matches [groupForMessage] or [recordForMessage], [ChatScreen]:
 * 1. Assigns a dedicated `LazyColumn` `contentType` (`"agent_process_group"` or
 *    `"agent_process_record"`) so process cards never thrash Markdown bubble slots.
 * 2. Renders the Agent section directly as the row's `defaultRow`, which [ChatSlots.messageRowContent]
 *    can still wrap (e.g. for tablet reading width) or pass through via `defaultRow()`.
 */
public data class ChatAgentProcessBinding(
    val groupForMessage: (ChatMessage) -> AgentDisplayGroup? = { null },
    val recordForMessage: (ChatMessage) -> AgentCardRecord? = { null },
    val foldStateProvider: () -> AgentRunFoldState = { AgentRunFoldState() },
    val timelineStateProvider: () -> AgentCardTimelineState = { AgentCardTimelineState() },
    val onToggleGroup: (groupId: String, currentlyExpanded: Boolean) -> Unit = { _, _ -> },
    val onCardAction: (AgentCardAction) -> Unit = {},
    val theme: AgentCardTheme? = null,
    val strings: AgentStrings = AgentStrings.Default,
    val compactStyle: Boolean = true,
    val showDuration: Boolean = true,
    val expandWhileActive: Boolean = false,
    val maxExpandedHeightDp: Float? = null,
    val activityIcon: (@Composable (AgentProcessActivity, Color, Boolean) -> Unit)? = null,
    val headerContent: (@Composable (ChatMessage, AgentDisplayGroup) -> Unit)? = null,
    val recordHeaderContent: (@Composable (ChatMessage, AgentCardRecord) -> Unit)? = null,
) {
    public fun matches(message: ChatMessage): Boolean =
        groupForMessage(message) != null || recordForMessage(message) != null
}

internal enum class ChatMessageRowKind {
    AGENT_PROCESS_GROUP,
    AGENT_PROCESS_RECORD,
    LEGACY_CUSTOM_RENDERER,
    SYSTEM_NOTICE,
    STANDARD,
}

@Suppress("DEPRECATION")
internal fun resolveChatMessageRowKind(
    message: ChatMessage,
    slots: ChatSlots,
    rendererRegistry: MessageRendererRegistry,
): ChatMessageRowKind {
    val agentProcess = slots.agentProcess
    if (agentProcess != null) {
        if (agentProcess.groupForMessage(message) != null) return ChatMessageRowKind.AGENT_PROCESS_GROUP
        if (agentProcess.recordForMessage(message) != null) return ChatMessageRowKind.AGENT_PROCESS_RECORD
    }
    if (rendererRegistry.rendererFor(message) != null) return ChatMessageRowKind.LEGACY_CUSTOM_RENDERER
    if (message.containsSystemNotice) return ChatMessageRowKind.SYSTEM_NOTICE
    return ChatMessageRowKind.STANDARD
}

@Suppress("DEPRECATION")
internal fun resolveChatMessageContentType(
    message: ChatMessage,
    currentUserId: String,
    slots: ChatSlots,
    rendererRegistry: MessageRendererRegistry,
): String = when (resolveChatMessageRowKind(message, slots, rendererRegistry)) {
    ChatMessageRowKind.AGENT_PROCESS_GROUP -> "agent_process_group"
    ChatMessageRowKind.AGENT_PROCESS_RECORD -> "agent_process_record"
    ChatMessageRowKind.LEGACY_CUSTOM_RENDERER -> "custom_renderer"
    ChatMessageRowKind.SYSTEM_NOTICE -> "system_notice"
    ChatMessageRowKind.STANDARD ->
        if (message.outgoing || message.author.id == currentUserId) "user_message" else "assistant_message"
}

@Composable
internal fun ChatAgentProcessRow(
    message: ChatMessage,
    group: AgentDisplayGroup?,
    record: AgentCardRecord?,
    binding: ChatAgentProcessBinding,
    chatTheme: ChatTheme,
) {
    val effectiveTheme = binding.theme ?: remember(chatTheme) { AgentCardTheme.fromChatTheme(chatTheme) }
    when {
        group != null -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                binding.headerContent?.invoke(message, group)
                if (binding.compactStyle) {
                    AgentCompactRunProcessGroupSection(
                        group = group,
                        foldStateProvider = binding.foldStateProvider,
                        timelineStateProvider = binding.timelineStateProvider,
                        onToggleGroup = binding.onToggleGroup,
                        onCardAction = binding.onCardAction,
                        theme = effectiveTheme,
                        strings = binding.strings,
                        showDuration = binding.showDuration,
                        expandWhileActive = binding.expandWhileActive,
                        activityIcon = binding.activityIcon,
                    )
                } else {
                    AgentRunProcessGroupSection(
                        group = group,
                        foldStateProvider = binding.foldStateProvider,
                        timelineStateProvider = binding.timelineStateProvider,
                        onToggleGroup = binding.onToggleGroup,
                        onCardAction = binding.onCardAction,
                        theme = effectiveTheme,
                        strings = binding.strings,
                        compactStyle = false,
                        maxExpandedHeightDp = binding.maxExpandedHeightDp,
                    )
                }
            }
        }
        record != null -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                binding.recordHeaderContent?.invoke(message, record)
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    AgentSessionCard(
                        record = record,
                        theme = effectiveTheme,
                        strings = binding.strings,
                        timelineState = binding.timelineStateProvider(),
                        onAction = binding.onCardAction,
                    )
                }
            }
        }
    }
}
