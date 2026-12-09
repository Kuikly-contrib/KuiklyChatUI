package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.tencent.kuikly.compose.foundation.gestures.detectTapGestures
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.geometry.Rect
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.layout.LayoutCoordinates
import com.tencent.kuikly.compose.ui.layout.boundsInRoot
import com.tencent.kuikly.compose.ui.layout.onPlaced
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

private class MessageCoordinatesHolder(
    var coordinates: LayoutCoordinates? = null,
)

/** Cross-platform handle to read or clear the active native text selection. */
public class ChatSelectionHandle internal constructor(
    private val readSelection: ((String) -> Unit) -> Unit,
    private val clear: () -> Unit,
) {
    public fun getSelectedText(onResult: (String) -> Unit): Unit = readSelection(onResult)

    public fun clearSelection(): Unit = clear()
}

/** Extracts plain copyable text from a [ChatMessage]. */
public fun extractChatMessageCopyText(message: ChatMessage): String =
    message.parts
        .filterIsInstance<MessagePart.Text>()
        .joinToString("\n\n") { it.value.trim() }
        .trim()

/**
 * Wraps a message item with native text selection (on supported platforms) and long-press
 * bounds reporting.
 */
@Composable
public fun ChatSelectableMessage(
    message: ChatMessage,
    theme: ChatTheme = ChatTheme.Default,
    isSelecting: Boolean = false,
    onLongPress: (ChatMessage, Rect) -> Unit,
    onSelectionReady: (ChatSelectionHandle) -> Unit,
    onSelectionCancel: () -> Unit,
    onRendered: ((String) -> Unit)? = null,
    content: @Composable (interactionModifier: Modifier) -> Unit,
) {
    val coordsHolder = remember(message.id) { MessageCoordinatesHolder() }
    val latestMessage by rememberUpdatedState(message)
    val latestPress by rememberUpdatedState(onLongPress)
    val hasText = remember(message.id, message.parts) { extractChatMessageCopyText(message).isNotEmpty() }

    ChatPlatformSelectionContainer(
        selectionColor = Color(theme.selectionColor),
        isSelecting = isSelecting,
        onSelectionReady = onSelectionReady,
        onSelectionCancel = onSelectionCancel,
    ) {
        val interactionModifier = Modifier
            .onPlaced { coordinates ->
                coordsHolder.coordinates = coordinates
                if (onRendered != null && coordinates.size.height > 0) {
                    onRendered(message.id)
                }
            }
            .pointerInput(message.id, isSelecting, hasText) {
                if (!isSelecting && hasText) {
                    detectTapGestures(
                        onLongPress = {
                            val coords = coordsHolder.coordinates
                            if (coords != null && coords.isAttached) {
                                latestPress(latestMessage, coords.boundsInRoot())
                            }
                        },
                    )
                }
            }
        content(interactionModifier)
    }
}
