package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuiklybase.chat.compose.core.ChatDateTimeFormatter
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.LocalChatDateTimeFormatter
import com.tencent.kuiklybase.chat.compose.core.ChatClock
import com.tencent.kuiklybase.chat.compose.core.MessageGroupStatus
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.markdown.ChatMarkdownBlockRenderer

public enum class ChatComposerActionMode {
    IDLE,
    SEND,
    STOP,
}

public data class ChatComposerActionState(
    val mode: ChatComposerActionMode,
    val enabled: Boolean,
    val isGenerating: Boolean,
    val isSending: Boolean,
    val onSend: () -> Unit,
    val onStop: () -> Unit,
)

public enum class ChatMessageLayoutStyle {
    BUBBLE,
    AGENT_ASSISTANT,
}

/**
 * Replaceable content slots for the Compose Chat UI.
 *
 * Recommended message override pattern:
 * - Use [agentProcess] to bind native Agent process groups and standalone process records.
 * - Use [messageRowContent] to override specific rows or wrap all rows while delegating standard
 *   rows to `defaultRow()`, reading [LocalChatMessageSelection] when rendering custom bubbles.
 * - Use [textPartContent] to customize Markdown/text rendering inside the built-in bubble.
 */
public data class ChatSlots(
    val emptyContent: (@Composable () -> Unit)? = null,
    val initialLoadingContent: (@Composable () -> Unit)? = null,
    @Deprecated(
        message = "Use messageRowContent(message, groupStatus, defaultRow) for unified row override with default fallback.",
        level = DeprecationLevel.WARNING,
    )
    val messageContent: (@Composable (ChatMessage, MessageGroupStatus) -> Unit)? = null,
    /**
     * Primary message row override and wrapper.
     *
     * Receives `(message, groupStatus, defaultRow)` where `defaultRow()` renders the complete
     * default row (native [agentProcess] card, system notice, or full `ChatMessageRow` bubble).
     */
    val messageRowContent: (
        @Composable (
            ChatMessage,
            MessageGroupStatus,
            @Composable () -> Unit
        ) -> Unit
    )? = null,
    /** First-class Agent process group & record renderer binding for [ChatScreen] / [ChatMessageList]. */
    val agentProcess: ChatAgentProcessBinding? = null,
    val avatarContent: (@Composable (ChatUser, Dp) -> Unit)? = null,
    val timeAndStatusContent: (@Composable (ChatMessage, Boolean) -> Unit)? = null,
    val loadEarlierContent: (@Composable (Boolean, () -> Unit) -> Unit)? = null,
    val scrollToBottomContent: (@Composable (Int, () -> Unit) -> Unit)? = null,
    val systemMessageContent: (
        @Composable (
            ChatMessage,
            MessagePart.SystemNotice,
        ) -> Unit
    )? = null,
    val dateSeparatorContent: (@Composable (timestampMillis: Long, label: String) -> Unit)? = null,
    val attachmentContent: (
        @Composable (
            ChatMessage,
            MessagePart.Attachment,
            Boolean,
            Modifier,
            () -> Unit,
        ) -> Unit
    )? = null,
    /**
     * Shared by avatar and image attachments; host must apply [modifier].
     * When provided, this bypasses ChatMediaLoader and owns loading/error UI.
     */
    val imageContent: (@Composable (String, String?, Modifier) -> Unit)? = null,
    val textPartContent: (
        @Composable (
            message: ChatMessage,
            part: MessagePart.Text,
            isMine: Boolean,
        ) -> Unit
    )? = null,
    val errorBannerContent: (@Composable (String) -> Unit)? = null,
    /** Content above pending attachments, such as reply/edit headers. */
    val composerHeaderContent: (@Composable () -> Unit)? = null,
    /** Content rendered inside the top of the composer card above attachments and input (e.g. queue banner). */
    val composerAboveContent: (@Composable () -> Unit)? = null,
    val composerLeadingContent: (@Composable () -> Unit)? = null,
    /** Bottom-left toolbar slot for [ChatComposerStyle.AGENT_CARD] (e.g. Agent/model selector chip). */
    val composerToolbarLeadingContent: (@Composable () -> Unit)? = null,
    /** Bottom-right toolbar slot rendered immediately before the send/stop button. */
    val composerToolbarTrailingContent: (@Composable () -> Unit)? = null,
    val attachmentButtonContent: (
        @Composable (isPicking: Boolean, onClick: () -> Unit) -> Unit
    )? = null,
    val pendingAttachmentsContent: (
        @Composable (
            attachments: List<MessagePart.Attachment>,
            onRemove: (attachmentId: String) -> Unit,
        ) -> Unit
    )? = null,
    val composerTrailingContent: (@Composable (Boolean, () -> Unit) -> Unit)? = null,
    /** Strongly typed replacement for [composerTrailingContent] with explicit action mode. */
    val composerActionContent: (@Composable (ChatComposerActionState) -> Unit)? = null,
    val attachmentSheetContent: (
        @Composable (
            visible: Boolean,
            tiles: List<ChatAttachmentCommandTile>,
            onSelect: (ChatAttachmentCommandTile) -> Unit,
            onDismiss: () -> Unit,
        ) -> Unit
    )? = null,
    /** Overlay content pinned at the top of [ChatScreen] above the message list. */
    val topOverlayContent: (@Composable () -> Unit)? = null,
    /** Floating overlay content anchored above the composer (e.g. pending interaction dock). */
    val floatingOverlayContent: (@Composable () -> Unit)? = null,
    val composerContent: (@Composable (onKeyboardHeightChange: (Float) -> Unit) -> Unit)? = null,
    val message: ChatMessageSlots = ChatMessageSlots(),
    val composer: ChatComposerSlots = ChatComposerSlots(),
    val list: ChatListSlots = ChatListSlots(),
    val markdownCustomBlocks: Map<String, ChatMarkdownBlockRenderer> = emptyMap(),
    val modifier: Modifier = Modifier
) {
    public companion object {
        public val Default: ChatSlots = ChatSlots()
    }
}

/** Host callbacks that are intentionally separate from state mutation. */
public data class ChatCallbacks(
    val onMessageClick: ((ChatMessage) -> Unit)? = null,
    /** Whole-message long press (Flyer `onMessageLongPress`). Works on attachments too. */
    val onMessageLongPress: ((ChatMessage) -> Unit)? = null,
    /**
     * Long press with bubble bounds in window coordinates (legacy `onMessageLongPressWithPosition`).
     * When set, takes priority over [onMessageLongPress].
     */
    val onMessageLongPressWithPosition: ((
        message: ChatMessage,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
    ) -> Unit)? = null,
    val onRetryClick: ((ChatMessage) -> Unit)? = null,
    val onRestoreDraftClick: ((ChatMessage) -> Unit)? = null,
    val onLoadEarlier: (() -> Unit)? = null,
    /** Optional host hook to silently prefetch the next earlier page off-screen. */
    val onPrefetchEarlier: (() -> Unit)? = null,
    val onAtBottomChanged: ((Boolean) -> Unit)? = null,
    val onTextChanged: ((String) -> Unit)? = null,
    val onCopyToClipboard: ((String) -> Unit)? = null,
    val onAvatarClick: ((ChatUser) -> Unit)? = null,
    val onAttachmentClick: ((ChatMessage, MessagePart.Attachment) -> Unit)? = null,
    /**
     * Host-owned attachment flow (aligned with Flyer `onAttachmentTap` + picker).
     *
     * The SDK only renders the paperclip button and pending chips. The host must:
     * show source menu / system picker, request permissions, compress, upload, and return
     * send-ready [MessagePart.Attachment] values. Cancel with an empty list.
     */
    val onAttachmentRequest: (suspend () -> List<MessagePart.Attachment>)? = null,
    /**
     * DSH-style command sheet flow: host picks by [ChatAttachmentCommandTile] after the user
     * taps "+" in the composer. When set, [ChatComposer] renders the card layout and bottom sheet.
     */
    val pickAttachmentsFromCommand: (
        suspend (ChatAttachmentCommandTile) -> List<MessagePart.Attachment>
    )? = null,
    /** Tiles shown in the command sheet; defaults to camera/gallery/file when empty. */
    val attachmentCommandTiles: List<ChatAttachmentCommandTile> = emptyList(),
    val onAttachmentRequestError: ((Throwable) -> Unit)? = null,
    val onLinkClick: ((ChatMessage, String) -> Unit)? = null,
    /** Optional host hook to stop an externally tracked Agent run from the composer stop button. */
    val onStopGeneration: (() -> Unit)? = null,
    /** Reports the composer's top Y coordinate in root window coordinates for floating overlays. */
    val onComposerTopChanged: ((Float) -> Unit)? = null,
    /** Optional IM action overrides; when set, merges with [ChatImConfig.actions]. */
    val imActions: ChatImActions? = null,
    val aiActions: ChatAiActions? = null,
    val onSaveImage: ((ChatMessage, MessagePart.Attachment) -> Unit)? = null,
    val onForwardImage: ((ChatMessage, MessagePart.Attachment) -> Unit)? = null,
    /** Optional provider for additional message actions displayed in the built-in long-press menu. */
    val messageActionsProvider: ((ChatMessage) -> List<ChatMessageCustomAction>)? = null,
    /** Optional native container hook for atomic prepend offset preservation. */
    val visibleContentAnchorBridge: ChatVisibleContentAnchorBridge? = null,
) {
    public companion object {
        public val Empty: ChatCallbacks = ChatCallbacks()
    }
}

public enum class ChatComposerStyle {
    STANDARD,
    FLOATING_CAPSULE,
    AGENT_CARD,
}

public data class ChatScreenConfig(
    val showSenderName: Boolean = true,
    val showAvatar: Boolean = true,
    val avatarSizeDp: Float = 32f,
    val hideAvatarWhenGrouped: Boolean = true,
    val hideTimeWhenGrouped: Boolean = true,
    val showTime: Boolean = true,
    val showStatus: Boolean = true,
    val timeAndStatusPosition: TimeAndStatusPosition = TimeAndStatusPosition.BELOW_BUBBLE,
    val timeFormat: String = "HH:mm",
    /** Formats bubble time and date headers (Flyer-style calendar-day separators). */
    val dateTimeFormatter: ChatDateTimeFormatter = LocalChatDateTimeFormatter.Default,
    /** When true, inserts a date header above messages that start a new calendar day. */
    val showDateSeparators: Boolean = false,
    val dateSeparatorClock: ChatClock = ChatClock.System,
    val groupingWindowMillis: Long = 5 * 60 * 1000L,
    val maxLines: Int = 5,
    /** Maximum draft characters; null disables trimming. */
    val maxTextLength: Int? = null,
    /** Requests focus when the composer first appears. */
    val autofocus: Boolean = false,
    val loadEarlierThresholdPx: Int = 120,
    /** Item index threshold from the top where earlier history prefetching activates. */
    val prefetchEarlierIndexThreshold: Int = 16,
    /** Item index threshold where earlier history mounts immediately even while scrolling. */
    val immediateMountIndexThreshold: Int = 2,
    /** Defers non-urgent mid-list prepends until scroll settles to preserve native fling inertia. */
    val deferPrependDuringScroll: Boolean = true,
    /** Max bubble width as a fraction of the list width (aligns with legacy `bubbleMaxWidthRatio`). */
    val bubbleMaxWidthRatio: Float = 0.8f,
    /**
     * Optional bottom inset for the composer. The default is zero; the demo does not apply a
     * safe-area inset. Keyboard avoidance is handled inside [ChatScreen].
     */
    val composerBottomInsetDp: Float = 0f,
    val composerStyle: ChatComposerStyle = ChatComposerStyle.STANDARD,
    /** Enables Kuikly native iOS 26+ liquid glass on floating/agent composers when supported. */
    val enableLiquidGlass: Boolean = false,
    /** Controls whether the composer allows submitting new messages (e.g. while host config loads). */
    val composerAllowSubmit: Boolean = true,
    /** Independently enables or disables composer text input (hides keyboard when false). */
    val composerInputEnabled: Boolean = true,
    /** Renders a subtle vertical gradient fade between the message list bottom and composer. */
    val showComposerTopFade: Boolean = true,
    /** Overlays the composer directly above the full-bleed message list (ideal for Liquid Glass). */
    val overlayComposer: Boolean = false,
    /** Suppresses the composer error banner when a failed outgoing bubble already displays that error. */
    val suppressErrorBannerWhenShownOnBubble: Boolean = true,
    /** Placement style for failed outgoing message recovery controls. */
    val failedActionPlacement: ChatFailedActionPlacement = ChatFailedActionPlacement.TRAILING_TEXT,
    /** Marks an externally tracked Agent run as active so the composer shows the stop action. */
    val isExternalGenerating: Boolean = false,
    /** Optional placeholder shown when [isExternalGenerating] is true. */
    val composerPlaceholderWhenGenerating: String? = null,
    /** Optional placeholder shown while sending. */
    val composerPlaceholderWhenSending: String? = null,
    val messageLayoutStyle: ChatMessageLayoutStyle = ChatMessageLayoutStyle.BUBBLE,
    val topContentPaddingDp: Float = 0f,
    val enablePullToLoadEarlier: Boolean = false,
    val enableMessageSelection: Boolean = false,
    /** Strategy used when selecting text inside a message (native handles, block picker, or auto). */
    val textSelectionMode: ChatTextSelectionMode = ChatTextSelectionMode.NATIVE_HANDLE,
    val showScrollToBottomButton: Boolean = true,
    /** Displays a lightweight right-edge scroll indicator during scrolling. */
    val showScrollbar: Boolean = true,
    /** Initial scroll anchor when opening a conversation. */
    val initialScrollPosition: ChatInitialScrollPosition = ChatInitialScrollPosition.BOTTOM,
    val beyondBoundsItemCount: Int = 3,
    val preset: ChatScreenPreset = ChatScreenPreset.STANDARD,
    val enableBuiltInImageViewer: Boolean = true,
) {
    public companion object {
        public val Default: ChatScreenConfig = ChatScreenConfig()
    }
}
