package com.tencent.kuiklybase.chat.compose.ui

/**
 * Host-facing result of attachment-picker wiring.
 *
 * Compose UI exposes [ChatAttachmentPicker], [ChatAttachmentPickerRegistry],
 * [resolveChatAttachmentPicker], and [ChatCallbacks.withAttachmentPicker] directly so UI-only
 * hosts do not need `kuiklychat-ai`.
 */
public data class ChatAttachmentPickerIntegration(
    val callbacks: ChatCallbacks,
    val slots: ChatSlots,
    val supportedTiles: List<ChatAttachmentCommandTile>,
)
