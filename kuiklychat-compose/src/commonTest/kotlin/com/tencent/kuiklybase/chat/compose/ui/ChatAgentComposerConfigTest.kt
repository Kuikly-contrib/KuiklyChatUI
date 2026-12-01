package com.tencent.kuiklybase.chat.compose.ui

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
