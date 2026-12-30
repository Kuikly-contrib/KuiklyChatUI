package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.input.pointer.PointerEventPass
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.layout.onGloballyPositioned
import com.tencent.kuikly.compose.ui.layout.positionInRoot
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import kotlinx.coroutines.delay

/**
 * Host-accessible controller exposed by [ChatScreen] / [ChatMessageList] so custom
 * `slots.messageRowContent` or `slots.messageContent` bubbles can reuse the SDK's built-in
 * finger-anchored action menu, paragraph selection sheet, native copy bubble, and toast.
 */
public interface ChatMessageSelectionController {
    public val selectingMessageId: String?

    public fun showActionMenu(
        message: ChatMessage,
        bubbleLeftInRootPx: Float,
        bubbleTopInRootPx: Float,
        bubbleWidthPx: Float,
        bubbleHeightPx: Float,
    )

    public fun openTextSelectionSheet(message: ChatMessage)

    public fun onSelectionReady(messageId: String, handle: ChatSelectionHandle)

    public fun clearSelection()
}

/** Provides [ChatMessageSelectionController] inside [ChatMessageList] when `enableMessageSelection` is true. */
public val LocalChatMessageSelection: ProvidableCompositionLocal<ChatMessageSelectionController?> =
    staticCompositionLocalOf { null }

internal data class ChatMessageSelectionHostState(
    val enabled: Boolean = false,
    val selectingMessageId: String? = null,
    val onSelectionReady: (String, ChatSelectionHandle) -> Unit = { _, _ -> },
    val onSelectionCancel: () -> Unit = {},
)

internal val LocalChatSelectionState = staticCompositionLocalOf { ChatMessageSelectionHostState() }

private class SelectionPressPosition {
    var x: Float = Float.NaN
    var y: Float = Float.NaN
}

@Composable
internal fun ChatMessageSelectionHost(
    enabled: Boolean,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    callbacks: ChatCallbacks,
    modifier: Modifier = Modifier,
    content: @Composable (effectiveCallbacks: ChatCallbacks) -> Unit,
) {
    val builtinLongPress = enabled &&
        callbacks.onMessageLongPressWithPosition == null &&
        callbacks.onMessageLongPress == null

    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val lastPress = remember { SelectionPressPosition() }
    var containerOriginX by remember { mutableFloatStateOf(0f) }
    var containerOriginY by remember { mutableFloatStateOf(0f) }
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }

    var actionTarget by remember { mutableStateOf<ChatMessageActionTarget?>(null) }
    var actionMenuVisible by remember { mutableStateOf(false) }
    var selectionTarget by remember { mutableStateOf<ChatMessageActionTarget?>(null) }
    var blockPickerTarget by remember { mutableStateOf<ChatMessageActionTarget?>(null) }
    var selectionHandle by remember { mutableStateOf<ChatSelectionHandle?>(null) }
    var toastText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1800L)
            toastText = null
        }
    }

    val openMenu: (ChatMessage, Float, Float, Float, Float) -> Unit = remember {
        { message, x, y, width, height ->
            val text = extractChatMessageCopyText(message)
            if (text.isNotBlank()) {
                val placement = placeChatMessageActionMenu(
                    pressXPx = lastPress.x,
                    pressYPx = lastPress.y,
                    bubbleLeftInRootPx = x,
                    bubbleTopInRootPx = y,
                    bubbleWidthPx = width,
                    bubbleHeightPx = height,
                    containerOriginXPx = containerOriginX,
                    containerOriginYPx = containerOriginY,
                )
                selectionHandle?.clearSelection()
                selectionTarget = null
                selectionHandle = null
                actionTarget = ChatMessageActionTarget(
                    message = message,
                    text = text,
                    touchXPx = placement.touchXPx,
                    touchYPx = placement.touchYPx,
                    bubbleLeftPx = placement.bubbleLeftPx,
                    bubbleTopPx = placement.bubbleTopPx,
                    bubbleWidthPx = placement.bubbleWidthPx,
                    bubbleHeightPx = placement.bubbleHeightPx,
                )
                actionMenuVisible = true
            }
        }
    }

    val effectiveCallbacks = remember(callbacks, builtinLongPress, openMenu) {
        if (!builtinLongPress) callbacks else callbacks.copy(onMessageLongPressWithPosition = openMenu)
    }

    val clearActiveSelection = rememberUpdatedState {
        selectionHandle?.clearSelection()
        selectionHandle = null
        selectionTarget = null
    }
    val activeSelectionId = selectionTarget?.message?.id
    val selectingIdState = rememberUpdatedState(activeSelectionId)
    val isInCopyCard = rememberUpdatedState { tapX: Float, tapY: Float ->
        val sel = selectionTarget
        if (sel == null || selectionHandle == null) {
            false
        } else {
            chatSelectionCopyCardBoundsPx(
                anchorXPx = sel.bubbleLeftPx + sel.bubbleWidthPx * 0.5f,
                anchorTopPx = sel.bubbleTopPx,
                anchorHeightPx = sel.bubbleHeightPx,
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                density = density,
                topSafeInsetDp = config.topContentPaddingDp,
            ).contains(tapX, tapY)
        }
    }

    val hostState = remember(enabled, activeSelectionId) {
        ChatMessageSelectionHostState(
            enabled = enabled,
            selectingMessageId = activeSelectionId,
            onSelectionReady = { messageId, handle ->
                if (selectionTarget?.message?.id == messageId) selectionHandle = handle
            },
            onSelectionCancel = {
                selectionTarget = null
                selectionHandle = null
            },
        )
    }

    val selectionController = remember(enabled, activeSelectionId, openMenu) {
        if (!enabled) {
            null
        } else {
            object : ChatMessageSelectionController {
                override val selectingMessageId: String? get() = activeSelectionId

                override fun showActionMenu(
                    message: ChatMessage,
                    bubbleLeftInRootPx: Float,
                    bubbleTopInRootPx: Float,
                    bubbleWidthPx: Float,
                    bubbleHeightPx: Float,
                ) {
                    openMenu(message, bubbleLeftInRootPx, bubbleTopInRootPx, bubbleWidthPx, bubbleHeightPx)
                }

                override fun openTextSelectionSheet(message: ChatMessage) {
                    val text = extractChatMessageCopyText(message)
                    if (text.isNotBlank()) {
                        selectionHandle?.clearSelection()
                        selectionTarget = null
                        selectionHandle = null
                        actionMenuVisible = false
                        actionTarget = null
                        blockPickerTarget = ChatMessageActionTarget(
                            message = message,
                            text = text,
                            touchXPx = 0f,
                            touchYPx = 0f,
                            bubbleLeftPx = 0f,
                            bubbleTopPx = 0f,
                            bubbleWidthPx = 0f,
                            bubbleHeightPx = 0f,
                        )
                    }
                }

                override fun onSelectionReady(messageId: String, handle: ChatSelectionHandle) {
                    if (selectionTarget?.message?.id == messageId) selectionHandle = handle
                }

                override fun clearSelection() {
                    selectionHandle?.clearSelection()
                    selectionTarget = null
                    selectionHandle = null
                }
            }
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                containerOriginX = pos.x
                containerOriginY = pos.y
                containerWidthPx = coords.size.width.toFloat()
                containerHeightPx = coords.size.height.toFloat()
            }
            .then(
                if (!enabled) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        val touchSlop = viewConfiguration.touchSlop
                        val touchSlopSq = touchSlop * touchSlop
                        awaitPointerEventScope {
                            var wasPressed = false
                            var downX = 0f
                            var downY = 0f
                            var dragged = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull()
                                if (change != null && change.pressed) {
                                    if (!wasPressed) {
                                        lastPress.x = change.position.x
                                        lastPress.y = change.position.y
                                        downX = change.position.x
                                        downY = change.position.y
                                        dragged = false
                                    } else if (!dragged) {
                                        if (change.isConsumed) {
                                            dragged = true
                                        } else {
                                            val dx = change.position.x - downX
                                            val dy = change.position.y - downY
                                            if (dx * dx + dy * dy > touchSlopSq) {
                                                dragged = true
                                            } else {
                                                lastPress.x = change.position.x
                                                lastPress.y = change.position.y
                                            }
                                        }
                                    }
                                } else if (wasPressed && change != null && !dragged) {
                                    if (selectingIdState.value != null &&
                                        !isInCopyCard.value(change.position.x, change.position.y)
                                    ) {
                                        clearActiveSelection.value()
                                    }
                                }
                                wasPressed = change?.pressed == true
                            }
                        }
                    }
                },
            ),
    ) {
        CompositionLocalProvider(
            LocalChatSelectionState provides hostState,
            LocalChatMessageSelection provides selectionController,
        ) {
            content(effectiveCallbacks)
        }

        val currentActionTarget = actionTarget
        if (currentActionTarget != null) {
            val customActions = remember(currentActionTarget.message, callbacks.messageActionsProvider) {
                callbacks.messageActionsProvider?.invoke(currentActionTarget.message).orEmpty().map { custom ->
                    ChatMessageActionItem(
                        id = custom.id,
                        label = custom.label,
                        destructive = custom.destructive,
                        onClick = { custom.onClick(it.message) },
                    )
                }
            }
            ChatMessageActionMenuOverlay(
                target = currentActionTarget,
                visible = actionMenuVisible,
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                theme = theme,
                topSafeInsetDp = config.topContentPaddingDp,
                enableLiquidGlass = config.enableLiquidGlass,
                copyLabel = strings.copy,
                selectTextLabel = if (config.textSelectionMode == ChatTextSelectionMode.DISABLED) "" else strings.selectText,
                extraActions = customActions,
                onDismiss = { actionMenuVisible = false },
                onHidden = { if (!actionMenuVisible) actionTarget = null },
                onCopyAll = { text ->
                    callbacks.onCopyToClipboard?.invoke(text)
                    toastText = strings.copied
                },
                onSelectText = { target ->
                    actionMenuVisible = false
                    actionTarget = null
                    if (config.textSelectionMode == ChatTextSelectionMode.DISABLED) return@ChatMessageActionMenuOverlay
                    val blocks = splitMessageSelectionBlocks(target.message)
                    if (shouldUseBlockPickerSheet(config.textSelectionMode, target.text, blocks)) {
                        blockPickerTarget = target
                    } else {
                        selectionTarget = target
                    }
                },
            )
        }

        val currentBlockPicker = blockPickerTarget
        if (currentBlockPicker != null) {
            ChatMessageTextSelectionSheet(
                message = currentBlockPicker.message,
                theme = theme,
                strings = strings,
                topSafeInsetDp = config.topContentPaddingDp,
                onDismiss = { blockPickerTarget = null },
                onCopy = { selectedText ->
                    callbacks.onCopyToClipboard?.invoke(selectedText)
                    toastText = strings.copied
                },
            )
        }

        val currentSelection = selectionTarget
        if (currentSelection != null && selectionHandle != null) {
            ChatSelectionCopyBubbleCard(
                anchorXPx = currentSelection.bubbleLeftPx + currentSelection.bubbleWidthPx * 0.5f,
                anchorTopPx = currentSelection.bubbleTopPx,
                anchorHeightPx = currentSelection.bubbleHeightPx,
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                visible = true,
                theme = theme,
                topSafeInsetDp = config.topContentPaddingDp,
                copyLabel = strings.copy,
                onHidden = {
                    selectionTarget = null
                    selectionHandle = null
                },
                onCopySelection = {
                    selectionHandle?.getSelectedText { selected ->
                        val textToCopy = selected.ifBlank { currentSelection.text }
                        callbacks.onCopyToClipboard?.invoke(textToCopy)
                        toastText = strings.copied
                    }
                    selectionHandle?.clearSelection()
                    selectionTarget = null
                    selectionHandle = null
                },
            )
        }

        toastText?.let { text ->
            Box(
                modifier = Modifier.fillMaxSize().padding(bottom = 24.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                ChatCopyToastPill(text = text, theme = theme)
            }
        }
    }
}
