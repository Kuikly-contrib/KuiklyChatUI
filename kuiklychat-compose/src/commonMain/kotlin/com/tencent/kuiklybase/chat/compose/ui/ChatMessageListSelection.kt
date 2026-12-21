package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.layout.onGloballyPositioned
import com.tencent.kuikly.compose.ui.layout.positionInRoot
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import kotlinx.coroutines.delay

internal data class ChatMessageSelectionHostState(
    val enabled: Boolean = false,
    val selectingMessageId: String? = null,
    val onSelectionReady: (String, ChatSelectionHandle) -> Unit = { _, _ -> },
    val onSelectionCancel: () -> Unit = {},
)

internal val LocalChatSelectionState = staticCompositionLocalOf { ChatMessageSelectionHostState() }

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

    val effectiveCallbacks = remember(callbacks, builtinLongPress) {
        if (!builtinLongPress) {
            callbacks
        } else {
            callbacks.copy(
                onMessageLongPressWithPosition = { message, x, y, width, height ->
                    val text = extractChatMessageCopyText(message)
                    if (text.isNotBlank()) {
                        selectionHandle?.clearSelection()
                        selectionTarget = null
                        selectionHandle = null
                        actionTarget = ChatMessageActionTarget(
                            message = message,
                            text = text,
                            touchXPx = x + width * 0.5f,
                            touchYPx = y + height * 0.5f,
                            bubbleLeftPx = x,
                            bubbleTopPx = y,
                            bubbleWidthPx = width,
                            bubbleHeightPx = height,
                        )
                        actionMenuVisible = true
                    }
                },
            )
        }
    }

    val hostState = remember(enabled, selectionTarget?.message?.id) {
        ChatMessageSelectionHostState(
            enabled = enabled,
            selectingMessageId = selectionTarget?.message?.id,
            onSelectionReady = { messageId, handle ->
                if (selectionTarget?.message?.id == messageId) {
                    selectionHandle = handle
                }
            },
            onSelectionCancel = {
                selectionTarget = null
                selectionHandle = null
            },
        )
    }

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            val pos = coords.positionInRoot()
            containerOriginX = pos.x
            containerOriginY = pos.y
            containerWidthPx = coords.size.width.toFloat()
            containerHeightPx = coords.size.height.toFloat()
        },
    ) {
        CompositionLocalProvider(LocalChatSelectionState provides hostState) {
            content(effectiveCallbacks)
        }

        val currentActionTarget = actionTarget
        if (currentActionTarget != null) {
            val localTarget = currentActionTarget.copy(
                touchXPx = currentActionTarget.touchXPx - containerOriginX,
                touchYPx = currentActionTarget.touchYPx - containerOriginY,
                bubbleLeftPx = currentActionTarget.bubbleLeftPx - containerOriginX,
                bubbleTopPx = currentActionTarget.bubbleTopPx - containerOriginY,
            )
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
                target = localTarget,
                visible = actionMenuVisible,
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                theme = theme,
                topSafeInsetDp = config.topContentPaddingDp,
                enableLiquidGlass = config.enableLiquidGlass,
                copyLabel = strings.copy,
                selectTextLabel = strings.selectText,
                extraActions = customActions,
                onDismiss = { actionMenuVisible = false },
                onHidden = { actionTarget = null },
                onCopyAll = { text ->
                    callbacks.onCopyToClipboard?.invoke(text)
                    toastText = strings.copied
                },
                onSelectText = { target ->
                    actionMenuVisible = false
                    actionTarget = null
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
                anchorXPx = (currentSelection.bubbleLeftPx - containerOriginX) + currentSelection.bubbleWidthPx * 0.5f,
                anchorTopPx = currentSelection.bubbleTopPx - containerOriginY,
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
