package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatAgentComposerConfigTest {

    @Test
    fun agentCardStyleAndLiquidGlassDefaultsAreBackwardCompatible() {
        val defaultConfig = ChatScreenConfig.Default
        assertEquals(ChatComposerStyle.STANDARD, defaultConfig.composerStyle)
        assertFalse(defaultConfig.enableLiquidGlass)
        assertTrue(defaultConfig.composerAllowSubmit)
        assertFalse(defaultConfig.isExternalGenerating)
        assertNull(defaultConfig.composerPlaceholderWhenGenerating)
        assertNull(defaultConfig.composerPlaceholderWhenSending)

        val agentConfig = defaultConfig.copy(
            composerStyle = ChatComposerStyle.AGENT_CARD,
            enableLiquidGlass = true,
            composerAllowSubmit = false,
            isExternalGenerating = true,
            composerPlaceholderWhenGenerating = "Queueing...",
            composerPlaceholderWhenSending = "Sending...",
        )
        assertEquals(ChatComposerStyle.AGENT_CARD, agentConfig.composerStyle)
        assertTrue(agentConfig.enableLiquidGlass)
        assertFalse(agentConfig.composerAllowSubmit)
        assertTrue(agentConfig.isExternalGenerating)
        assertEquals("Queueing...", agentConfig.composerPlaceholderWhenGenerating)
        assertEquals("Sending...", agentConfig.composerPlaceholderWhenSending)
    }

    @Test
    fun disabledIdleComposerKeepsDefaultInputPlaceholderInsteadOfGeneratingCopy() {
        val strings = ChatStrings.Default.copy(inputPlaceholder = "输入消息", sending = "正在发送…")
        val baseConfig = ChatScreenConfig.Default.copy(
            composerPlaceholderWhenGenerating = "Agent 回复中，发送将加入队列…",
            composerPlaceholderWhenSending = "正在发送…",
        )
        assertEquals(
            "输入消息",
            resolveAgentComposerPlaceholder(
                isSending = false,
                config = baseConfig.copy(composerInputEnabled = false, isExternalGenerating = false),
                strings = strings,
            ),
        )
        assertEquals(
            "Agent 回复中，发送将加入队列…",
            resolveAgentComposerPlaceholder(
                isSending = false,
                config = baseConfig.copy(composerInputEnabled = false, isExternalGenerating = true),
                strings = strings,
            ),
        )
        assertEquals(
            "正在发送…",
            resolveAgentComposerPlaceholder(
                isSending = true,
                config = baseConfig.copy(composerInputEnabled = false, isExternalGenerating = true),
                strings = strings,
            ),
        )
    }

    @Test
    fun agentSlotsAndCallbacksDefaultToNull() {
        val slots = ChatSlots.Default
        assertNull(slots.composerAboveContent)
        assertNull(slots.composerToolbarLeadingContent)
        assertNull(slots.composerToolbarTrailingContent)

        val callbacks = ChatCallbacks.Empty
        assertNull(callbacks.onStopGeneration)
        assertNull(callbacks.onComposerTopChanged)
    }
}
