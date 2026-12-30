@file:Suppress("DEPRECATION")
package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.layout.onGloballyPositioned
import com.tencent.kuikly.compose.ui.layout.positionInRoot
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatImStrings
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import com.tencent.kuiklybase.chat.compose.core.QuotedPreview
import com.tencent.kuiklybase.chat.compose.core.enterSelectionMode
import com.tencent.kuiklybase.chat.compose.core.exitSelectionMode
import com.tencent.kuiklybase.chat.compose.core.scrollToMessage
import com.tencent.kuiklybase.chat.compose.core.setHighlightedMessage
import com.tencent.kuiklybase.chat.compose.core.setReplyingTo
import com.tencent.kuiklybase.chat.compose.core.startEditing
import com.tencent.kuiklybase.chat.compose.core.toggleMessageSelection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Compatibility entry point for peer and group chat.
 * Delegates to [ChatScreen] with [ChatScreenPreset.IM].
 */
@OptIn(com.tencent.kuikly.compose.foundation.ExperimentalFoundationApi::class)
@Composable
public fun ChatImScreen(
    controller: ChatController,
    modifier: Modifier = Modifier,
    theme: ChatTheme = ChatTheme.Default,
    strings: ChatStrings = ChatStrings.Default,
    imStrings: ChatImStrings = strings.im,
    actions: ChatImActions = ChatImActions(),
    typingLabel: String? = null,
    conversationKey: String = "",
    config: ChatScreenConfig = ChatScreenConfig(showDateSeparators = true),
    slots: ChatSlots = ChatSlots.Default,
    callbacks: ChatCallbacks = ChatCallbacks.Empty,
    mediaConfig: ChatMediaConfig = ChatMediaConfig.Default,
    rendererRegistry: MessageRendererRegistry = defaultChatRendererRegistry(),
    userResolution: ChatUserResolutionConfig? = null,
    typingUsers: List<ChatUser> = emptyList(),
    mentionCandidates: List<ChatUser> = emptyList(),
    firstUnreadMessageId: String? = null,
    listState: LazyListState = remember(controller, conversationKey) { LazyListState() },
) {
    val mergedStrings = if (imStrings == strings.im) strings else strings.copy(im = imStrings)
    val imConfig = ChatImConfig(
        actions = actions,
        typingLabel = typingLabel,
        typingUsers = typingUsers,
        mentionCandidates = mentionCandidates,
        firstUnreadMessageId = firstUnreadMessageId,
    )
    if (userResolution == null) {
        ChatScreen(
            controller = controller,
            modifier = modifier,
            theme = theme,
            strings = mergedStrings,
            config = config,
            slots = slots,
            callbacks = callbacks,
            mediaConfig = mediaConfig,
            rendererRegistry = rendererRegistry,
            listState = listState,
            conversationKey = conversationKey,
            preset = ChatScreenPreset.IM,
            im = imConfig,
        )
    } else {
        ChatScreen(
            controller = controller,
            userResolution = userResolution,
            modifier = modifier,
            theme = theme,
            strings = mergedStrings,
            config = config,
            slots = slots,
            callbacks = callbacks,
            mediaConfig = mediaConfig,
            rendererRegistry = rendererRegistry,
            listState = listState,
            conversationKey = conversationKey,
            preset = ChatScreenPreset.IM,
            im = imConfig,
        )
    }
}

@Composable
internal fun ChatImHost(
    controller: ChatController,
    userResolution: ChatUserResolutionConfig?,
    modifier: Modifier,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    mediaConfig: ChatMediaConfig,
    textRenderConfig: ChatTextRenderConfig,
    rendererRegistry: MessageRendererRegistry,
    listState: LazyListState,
    conversationKey: String,
    isLoadingInitial: Boolean,
    loadingEarlier: Boolean,
    imConfig: ChatImConfig,
    content: @Composable (ChatScreenConfig, ChatSlots, ChatCallbacks) -> Unit,
) {
    val ui = remember(controller, conversationKey) { ChatImUiState() }
    val scope = rememberCoroutineScope()
    val imStrings = strings.im
    val effectiveActions = callbacks.imActions ?: imConfig.actions
    val latestActions by rememberUpdatedState(effectiveActions)
    val mediaRuntime = rememberChatMediaRuntime(mediaConfig)
    val chatState by controller.stateFlow.collectAsState()
    val effectiveFirstUnreadId = imConfig.firstUnreadMessageId ?: chatState.firstUnreadMessageId
    val activeHighlight = chatState.highlightedMessageId ?: ui.highlightedMessageId

    val mentionNames = remember(imConfig.mentionCandidates, controller.currentUser) {
        (imConfig.mentionCandidates.map { it.name } + controller.currentUser.name)
            .filter { it.isNotBlank() }.distinct()
    }
    val onReplyAction: (ChatMessage) -> Unit = remember(controller, ui, imStrings) {
        { message ->
            val preview = QuotedPreview(message.id, message.author.name, imMessageSummary(message, imStrings).take(160))
            ui.quote = preview
            controller.setReplyingTo(preview)
        }
    }
    val context = remember(
        ui, imStrings, effectiveActions, controller, mentionNames, effectiveFirstUnreadId,
        callbacks.onCopyToClipboard, callbacks.onLinkClick, mediaRuntime, slots.imageContent,
        chatState.uploadProgress, chatState.isSelectionMode, chatState.selectedMessageIds,
        imConfig.audioPlayer, imConfig.enableSwipeToReply, imConfig.enableMultiSelect,
        imConfig.onLocationClick, activeHighlight,
    ) {
        ChatImContext(
            ui = ui,
            strings = imStrings,
            actions = effectiveActions,
            currentUserId = controller.currentUser.id,
            selfName = controller.currentUser.name,
            mentionNames = mentionNames,
            firstUnreadMessageId = effectiveFirstUnreadId,
            onCopy = callbacks.onCopyToClipboard,
            openQuote = { id ->
                val index = controller.state.messages.indexOfFirst { it.id == id && !it.isDeleted }
                if (index < 0) {
                    latestActions.onQuoteClick?.invoke(id)
                } else {
                    scope.launch {
                        scrollToChatMessage(listState, id, index)
                        ui.highlightedMessageId = id
                        controller.setHighlightedMessage(id)
                    }
                }
            },
            mediaRuntime = mediaRuntime,
            imageContent = slots.imageContent,
            onLinkClick = callbacks.onLinkClick,
            uploadProgress = chatState.uploadProgress,
            audioPlayer = imConfig.audioPlayer,
            isSelectionMode = chatState.isSelectionMode,
            selectedMessageIds = chatState.selectedMessageIds,
            onToggleSelect = { controller.toggleMessageSelection(it) },
            onReply = onReplyAction,
            enableSwipeToReply = imConfig.enableSwipeToReply,
            enableMultiSelect = imConfig.enableMultiSelect,
            onLocationClick = imConfig.onLocationClick,
            highlightedMessageId = activeHighlight,
        )
    }

    LaunchedEffect(activeHighlight) {
        if (activeHighlight != null) {
            delay(HIGHLIGHT_MILLIS)
            ui.highlightedMessageId = null
            controller.setHighlightedMessage(null)
        }
    }

    val latestCandidates by rememberUpdatedState(imConfig.mentionCandidates)
    val mentionSuggestions by remember(controller) {
        derivedStateOf {
            activeMentionQuery(chatState.draftText)
                ?.let { mentionCandidatesFor(it, latestCandidates, controller.currentUser.id) }
                .orEmpty()
        }
    }
    // 正在输入提示已从 ChatUI 移除（typingLabel / typingUsers 不再渲染）。
    val hostHeader = slots.composerHeaderContent
    val activeQuote = ui.quote ?: chatState.replyingTo
    val activeEdit = ui.editing ?: chatState.editingMessage
    val showHeader = activeQuote != null || activeEdit != null ||
        mentionSuggestions.isNotEmpty() || hostHeader != null
    val pinnedMessages = chatState.pinnedMessages
    val showPinnedBanner = imConfig.showPinnedBanner && pinnedMessages.isNotEmpty()
    val hostTopOverlay = slots.topOverlayContent
    val showUnreadJump by remember(
        listState,
        imConfig.showUnreadJumpButton,
        effectiveFirstUnreadId,
        chatState.messages,
    ) {
        derivedStateOf {
            imConfig.showUnreadJumpButton && effectiveFirstUnreadId != null &&
                chatState.messages.any { it.id == effectiveFirstUnreadId && !it.isDeleted } &&
                listState.layoutInfo.visibleItemsInfo.none { it.key == effectiveFirstUnreadId }
        }
    }
    val hostFloatingOverlay = slots.floatingOverlayContent

    val imSlots = slots.copy(
        composerHeaderContent = if (!showHeader) null else {
            {
                ChatImComposerHeader(
                    controller = controller,
                    theme = theme,
                    im = context,
                    mentionSuggestions = mentionSuggestions,
                    hostHeader = hostHeader,
                    quoteBannerContent = slots.composer.quoteBannerContent,
                )
            }
        },
        topOverlayContent = if (!showPinnedBanner && hostTopOverlay == null) null else {
            {
                Column {
                    hostTopOverlay?.invoke()
                    if (showPinnedBanner) {
                        ChatImPinnedBanner(
                            pinnedMessages = pinnedMessages,
                            theme = theme,
                            strings = imStrings,
                            onJumpToMessage = { target -> controller.scrollToMessage(target.id, highlight = true) },
                        )
                    }
                }
            }
        },
        floatingOverlayContent = if (!showUnreadJump && hostFloatingOverlay == null) null else {
            {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (showUnreadJump && effectiveFirstUnreadId != null) {
                        ChatImUnreadJumpButton(
                            unreadCount = chatState.unreadCount,
                            theme = theme,
                            strings = imStrings,
                            onClick = { controller.scrollToMessage(effectiveFirstUnreadId, highlight = true) },
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    hostFloatingOverlay?.invoke()
                }
            }
        },
        composerContent = if (chatState.isSelectionMode) {
            { _ ->
                val selected = chatState.messages.filter { it.id in chatState.selectedMessageIds }
                ChatImSelectionBar(
                    selectedMessages = selected,
                    theme = theme,
                    strings = imStrings,
                    onCopy = callbacks.onCopyToClipboard?.let { copy ->
                        {
                            val joined = selected.mapNotNull { extractChatMessageCopyText(it).takeIf(String::isNotBlank) }
                                .joinToString("\n")
                            if (joined.isNotBlank()) copy(joined)
                            controller.exitSelectionMode()
                        }
                    },
                    onForward = imConfig.onBatchForward?.let { forward ->
                        {
                            forward(selected)
                            controller.exitSelectionMode()
                        }
                    },
                    onDelete = {
                        val batchDelete = imConfig.onBatchDelete
                        if (batchDelete != null) {
                            batchDelete(selected)
                        } else {
                            selected.forEach { controller.deleteMessage(it.id) }
                        }
                        controller.exitSelectionMode()
                    },
                    onCancel = { controller.exitSelectionMode() },
                )
            }
        } else {
            slots.composerContent
        },
    )

    val hostOrigin = remember { floatArrayOf(0f, 0f) }
    val imCallbacks = callbacks.copy(
        onMessageLongPress = if (imConfig.menuStyle == ChatMenuStyle.BOTTOM_SHEET) {
            callbacks.onMessageLongPress ?: { message ->
                if (!message.isDeleted && message.status != MessageStatus.SENDING && !chatState.isSelectionMode) {
                    ui.menuAnchor = null
                    ui.menuMessage = message
                }
            }
        } else {
            callbacks.onMessageLongPress
        },
        onMessageLongPressWithPosition = if (imConfig.menuStyle == ChatMenuStyle.ANCHORED_POPOVER &&
            callbacks.onMessageLongPressWithPosition == null && callbacks.onMessageLongPress == null
        ) {
            { message, x, y, w, h ->
                if (!message.isDeleted && message.status != MessageStatus.SENDING && !chatState.isSelectionMode) {
                    ui.menuAnchor = ChatImMenuAnchor(
                        x = x - hostOrigin[0],
                        y = y - hostOrigin[1],
                        width = w,
                        height = h,
                    )
                    ui.menuMessage = message
                }
            }
        } else {
            callbacks.onMessageLongPressWithPosition
        },
        onSaveImage = imConfig.onSaveImage ?: callbacks.onSaveImage,
        onForwardImage = imConfig.onForwardImage ?: callbacks.onForwardImage,
    )
    DismissImMenuOnScroll(listState = listState, ui = ui)

    CompositionLocalProvider(LocalChatIm provides context) {
        Box(
            modifier.onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                hostOrigin[0] = pos.x
                hostOrigin[1] = pos.y
            },
        ) {
            content(config, imSlots, imCallbacks)
            ui.menuMessage?.let { target ->
                val live = chatState.messages.firstOrNull { it.id == target.id } ?: target
                val isMine = live.outgoing || live.author.id == controller.currentUser.id
                val onEditAction = {
                    ui.startEdit(controller, live)
                    controller.startEditing(live)
                }
                if (imConfig.menuStyle == ChatMenuStyle.ANCHORED_POPOVER) {
                    ChatImAnchoredMenu(
                        message = live,
                        isMine = isMine,
                        anchor = ui.menuAnchor,
                        theme = theme,
                        im = context,
                        onReply = { onReplyAction(live) },
                        onEdit = onEditAction,
                        onMultiSelect = { controller.enterSelectionMode(live.id) },
                        onDismiss = {
                            ui.menuMessage = null
                            ui.menuAnchor = null
                        },
                    )
                } else {
                    ChatImMessageMenu(
                        message = live,
                        isMine = isMine,
                        theme = theme,
                        im = context,
                        onReply = { onReplyAction(live) },
                        onEdit = onEditAction,
                        onMultiSelect = { controller.enterSelectionMode(live.id) },
                        onDismiss = { ui.menuMessage = null },
                    )
                }
            }
        }
    }
}

