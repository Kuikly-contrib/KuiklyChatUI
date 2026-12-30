package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.ChatMessage

/** Text selection strategy used when a user selects "Select text" from the message action menu. */
public enum class ChatTextSelectionMode {
    /** Native drag-handle selection inside the message bubble. */
    NATIVE_HANDLE,
    /** Full-height paragraph / code-block picker sheet with a fixed bottom copy bar. */
    BLOCK_PICKER_SHEET,
    /** Uses native handles for short messages and the block picker sheet for long or multi-block replies. */
    AUTO,
    /** Disables partial text selection; long-press menu offers copy (and custom actions) only. */
    DISABLED,
}

/** Layout placement for failed outgoing message recovery controls. */
public enum class ChatFailedActionPlacement {
    /** Inline text actions ("Retry" / "Edit") rendered beside the bubble. */
    TRAILING_TEXT,
    /** Circular red exclamation icon rendered on the leading side of an outgoing bubble. */
    LEADING_ICON,
}

/** Initial viewport anchor when entering a conversation. */
public enum class ChatInitialScrollPosition {
    /** Anchor at the newest bottom message (default for chat timelines). */
    BOTTOM,
    /** Stay at the top of the message list without auto-scrolling to bottom. */
    TOP,
}

/** Additional host-provided action rendered inside the message long-press menu. */
public data class ChatMessageCustomAction(
    val id: String,
    val label: String,
    val destructive: Boolean = false,
    val onClick: (ChatMessage) -> Unit,
)

/**
 * Extension hook for native scroll containers that support frame-atomic visible content anchoring
 * (such as a native `maintainVisibleContentPosition` implementation in Kuikly's ScrollerView).
 *
 * Returning `true` signals that the native container has already adjusted its scroll offset
 * atomically in the layout frame and Compose-side fallback compensation should be skipped.
 */
public fun interface ChatVisibleContentAnchorBridge {
    public fun preserveAnchorOnPrepend(
        anchorMessageKey: String,
        targetLazyIndex: Int,
        anchorScrollOffsetPx: Int,
        anchorViewportTopPx: Int,
    ): Boolean
}
