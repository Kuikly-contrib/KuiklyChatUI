package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatImStrings
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.QuotedPreview

internal data class ChatImMenuAnchor(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
)

internal class ChatImUiState {
    var quote: QuotedPreview? by mutableStateOf(null)
    var editing: ChatMessage? by mutableStateOf(null)
    var menuMessage: ChatMessage? by mutableStateOf(null)
    var menuAnchor: ChatImMenuAnchor? by mutableStateOf(null)
    var highlightedMessageId: String? by mutableStateOf(null)
    val linkPreviews: MutableMap<String, ChatImLinkPreview?> = mutableMapOf()
    private var draftBeforeEdit = ""

    fun startEdit(controller: ChatController, message: ChatMessage) {
        if (editing == null) draftBeforeEdit = controller.state.draftText
        quote = null
        editing = message
        controller.setDraft(message.text)
    }

    fun finishEdit(controller: ChatController) {
        editing = null
        controller.setDraft(draftBeforeEdit)
        draftBeforeEdit = ""
    }
}

internal suspend fun scrollToChatMessage(listState: LazyListState, messageId: String, messageIndex: Int) {
    val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == messageId }
    if (visible != null && visible.offset >= listState.layoutInfo.viewportStartOffset) return
    listState.scrollToItem(messageIndex + 1)
    val target = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == messageId } ?: return
    listState.scrollToItem(target.index)
}

internal data class ChatImContext(
    val ui: ChatImUiState,
    val strings: ChatImStrings,
    val actions: ChatImActions,
    val currentUserId: String,
    val selfName: String,
    val mentionNames: List<String>,
    val firstUnreadMessageId: String?,
    val onCopy: ((String) -> Unit)?,
    val openQuote: (String) -> Unit,
    val mediaRuntime: ChatMediaRuntime? = null,
    val imageContent: (@Composable (String, String?, Modifier) -> Unit)? = null,
    val onLinkClick: ((ChatMessage, String) -> Unit)? = null,
    val uploadProgress: Map<String, Float> = emptyMap(),
    val audioPlayer: ChatImAudioPlayer? = null,
    val isSelectionMode: Boolean = false,
    val selectedMessageIds: Set<String> = emptySet(),
    val onToggleSelect: (String) -> Unit = {},
    val onReply: (ChatMessage) -> Unit = {},
    val enableSwipeToReply: Boolean = false,
    val enableMultiSelect: Boolean = false,
    val onLocationClick: ((ChatMessage, MessagePart.Location) -> Unit)? = null,
    val highlightedMessageId: String? = null,
)

internal val LocalChatIm = staticCompositionLocalOf<ChatImContext?> { null }

internal const val HIGHLIGHT_MILLIS: Long = 1600L
