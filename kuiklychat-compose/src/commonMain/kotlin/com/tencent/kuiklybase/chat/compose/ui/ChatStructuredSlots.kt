package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessageGroupStatus
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.QuotedPreview
import com.tencent.kuiklybase.chat.compose.markdown.ChatMarkdownBlockRenderer

/**
 * Structured message-level slots (aligning with Flutter Builders + ChatMessage wrapper slots).
 */
public data class ChatMessageSlots(
    val messageContent: (@Composable (ChatMessage, MessageGroupStatus) -> Unit)? = null,
    val messageRowContent: (
        @Composable (
            ChatMessage,
            MessageGroupStatus,
            @Composable () -> Unit,
        ) -> Unit
    )? = null,
    val avatarContent: (@Composable (ChatUser, Dp) -> Unit)? = null,
    val timeAndStatusContent: (@Composable (ChatMessage, Boolean) -> Unit)? = null,
    val systemMessageContent: (@Composable (ChatMessage, MessagePart.SystemNotice) -> Unit)? = null,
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
    val imageContent: (@Composable (String, String?, Modifier) -> Unit)? = null,
    val textPartContent: (
        @Composable (
            message: ChatMessage,
            part: MessagePart.Text,
            isMine: Boolean,
        ) -> Unit
    )? = null,
    val locationContent: (
        @Composable (
            message: ChatMessage,
            location: MessagePart.Location,
            isMine: Boolean,
            Modifier,
        ) -> Unit
    )? = null,
    /** Wrapper slot rendered before the message bubble (Flutter `leadingWidget`). */
    val leadingContent: (@Composable (ChatMessage) -> Unit)? = null,
    /** Wrapper slot rendered after the message bubble (Flutter `trailingWidget`). */
    val trailingContent: (@Composable (ChatMessage) -> Unit)? = null,
    /** Wrapper slot rendered above the message bubble (Flutter `topWidget`). */
    val topContent: (@Composable (ChatMessage) -> Unit)? = null,
    /** Wrapper slot rendered below the message bubble (Flutter `bottomWidget`). */
    val bottomContent: (@Composable (ChatMessage) -> Unit)? = null,
    /** Wrapper slot rendered above the entire message item (Flutter `headerWidget`). */
    val headerContent: (@Composable (ChatMessage) -> Unit)? = null,
    /** Custom views/cards embedded inside Markdown fenced blocks (e.g. ```card:order). */
    val markdownCustomBlocks: Map<String, ChatMarkdownBlockRenderer> = emptyMap(),
    /** Optional custom renderer for the quoted-message preview attached to a message bubble. */
    val quoteContent: (
        @Composable (
            message: ChatMessage,
            quote: QuotedPreview,
            isMine: Boolean,
            onClick: () -> Unit,
        ) -> Unit
    )? = null,
    /** Flyer-style per-type message builders; defaults to [ChatMessageBuilders.Empty]. */
    val builders: ChatMessageBuilders = ChatMessageBuilders.Empty,
)

/** Structured composer-level slots. */
public data class ChatComposerSlots(
    val headerContent: (@Composable () -> Unit)? = null,
    /** Optional custom renderer for the active reply/quote banner above the composer. */
    val quoteBannerContent: (@Composable (quote: QuotedPreview, onCancel: () -> Unit) -> Unit)? = null,
    val aboveContent: (@Composable () -> Unit)? = null,
    val leadingContent: (@Composable () -> Unit)? = null,
    val toolbarLeadingContent: (@Composable () -> Unit)? = null,
    val toolbarTrailingContent: (@Composable () -> Unit)? = null,
    val attachmentButtonContent: (@Composable (isPicking: Boolean, onClick: () -> Unit) -> Unit)? = null,
    val pendingAttachmentsContent: (
        @Composable (
            attachments: List<MessagePart.Attachment>,
            onRemove: (attachmentId: String) -> Unit,
        ) -> Unit
    )? = null,
    val trailingContent: (@Composable (Boolean, () -> Unit) -> Unit)? = null,
    val actionContent: (@Composable (ChatComposerActionState) -> Unit)? = null,
    val attachmentSheetContent: (
        @Composable (
            visible: Boolean,
            tiles: List<ChatAttachmentCommandTile>,
            onSelect: (ChatAttachmentCommandTile) -> Unit,
            onDismiss: () -> Unit,
        ) -> Unit
    )? = null,
    val emojiPickerContent: (@Composable (onSelectEmoji: (String) -> Unit, onDismiss: () -> Unit) -> Unit)? = null,
    val voiceRecorderContent: (@Composable (onVoiceRecorded: (MessagePart.Attachment) -> Unit) -> Unit)? = null,
    val composerContent: (@Composable (onKeyboardHeightChange: (Float) -> Unit) -> Unit)? = null,
)

/** Structured list & overlay-level slots. */
public data class ChatListSlots(
    val emptyContent: (@Composable () -> Unit)? = null,
    val initialLoadingContent: (@Composable () -> Unit)? = null,
    val loadEarlierContent: (@Composable (Boolean, () -> Unit) -> Unit)? = null,
    val scrollToBottomContent: (@Composable (Int, () -> Unit) -> Unit)? = null,
    val errorBannerContent: (@Composable (String) -> Unit)? = null,
    val topOverlayContent: (@Composable () -> Unit)? = null,
    val floatingOverlayContent: (@Composable () -> Unit)? = null,
)

internal fun ChatSlots.resolved(): ChatSlots = copy(
    emptyContent = list.emptyContent ?: emptyContent,
    initialLoadingContent = list.initialLoadingContent ?: initialLoadingContent,
    loadEarlierContent = list.loadEarlierContent ?: loadEarlierContent,
    scrollToBottomContent = list.scrollToBottomContent ?: scrollToBottomContent,
    errorBannerContent = list.errorBannerContent ?: errorBannerContent,
    topOverlayContent = list.topOverlayContent ?: topOverlayContent,
    floatingOverlayContent = list.floatingOverlayContent ?: floatingOverlayContent,
    messageContent = message.messageContent ?: messageContent,
    messageRowContent = message.messageRowContent ?: messageRowContent,
    avatarContent = message.avatarContent ?: avatarContent,
    timeAndStatusContent = message.timeAndStatusContent ?: timeAndStatusContent,
    systemMessageContent = message.systemMessageContent ?: systemMessageContent,
    dateSeparatorContent = message.dateSeparatorContent ?: dateSeparatorContent,
    attachmentContent = message.attachmentContent ?: attachmentContent,
    imageContent = message.imageContent ?: imageContent,
    textPartContent = message.textPartContent ?: textPartContent,
    markdownCustomBlocks = message.markdownCustomBlocks.ifEmpty { markdownCustomBlocks },
    composerHeaderContent = composer.headerContent ?: composerHeaderContent,
    composerAboveContent = composer.aboveContent ?: composerAboveContent,
    composerLeadingContent = composer.leadingContent ?: composerLeadingContent,
    composerToolbarLeadingContent = composer.toolbarLeadingContent ?: composerToolbarLeadingContent,
    composerToolbarTrailingContent = composer.toolbarTrailingContent ?: composerToolbarTrailingContent,
    attachmentButtonContent = composer.attachmentButtonContent ?: attachmentButtonContent,
    pendingAttachmentsContent = composer.pendingAttachmentsContent ?: pendingAttachmentsContent,
    composerTrailingContent = composer.trailingContent ?: composerTrailingContent,
    composerActionContent = composer.actionContent ?: composerActionContent,
    attachmentSheetContent = composer.attachmentSheetContent ?: attachmentSheetContent,
    composerContent = composer.composerContent ?: composerContent,
)
