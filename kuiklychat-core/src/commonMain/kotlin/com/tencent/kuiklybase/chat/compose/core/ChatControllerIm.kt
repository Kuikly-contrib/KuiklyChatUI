package com.tencent.kuiklybase.chat.compose.core

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/*
 * Local state helpers for IM hosts. Call them after the server accepts a change, or optimistically
 * before it does; each helper updates ChatController state cleanly.
 */

/** Adds or removes the current user's [emoji] reaction on [messageId]. */
public fun ChatController.toggleReaction(messageId: String, emoji: String) {
    val message = state.messages.firstOrNull { it.id == messageId } ?: return
    upsertExternalMessage(message.copy(reactions = toggledReactions(message.reactions, emoji)))
}

/** Replaces the text parts of [messageId] and marks it edited; attachments and text format are kept. */
public fun ChatController.editMessageText(messageId: String, text: String) {
    val message = state.messages.firstOrNull { it.id == messageId } ?: return
    val value = text.trim()
    if (value.isEmpty() || message.isDeleted || value == message.text) return
    val originalFormat = message.parts.filterIsInstance<MessagePart.Text>().firstOrNull()?.format ?: TextFormat.PLAIN
    val parts = listOf(MessagePart.Text(value, format = originalFormat)) + message.parts.filterNot { it is MessagePart.Text }
    upsertExternalMessage(message.copy(parts = parts, isEdited = true))
}

/** Shows [messageId] as recalled for everyone; content, reactions and pin state are dropped. */
public fun ChatController.recallMessage(messageId: String) {
    val message = state.messages.firstOrNull { it.id == messageId } ?: return
    upsertExternalMessage(
        message.copy(parts = emptyList(), isDeleted = true, reactions = emptyList(), isPinned = false, quotedPreview = null),
    )
}

public fun ChatController.setMessagePinned(messageId: String, pinned: Boolean) {
    val message = state.messages.firstOrNull { it.id == messageId } ?: return
    if (message.isPinned != pinned) upsertExternalMessage(message.copy(isPinned = pinned))
}

/**
 * Records that [readerId] has read every message up to and including [upToMessageId].
 * Messages authored by the reader are skipped. Batched into a single state update.
 */
public fun ChatController.markReadBy(readerId: String, upToMessageId: String) {
    val messages = state.messages
    val end = messages.indexOfFirst { it.id == upToMessageId }
    if (end < 0) return
    var changed = false
    val updated = messages.mapIndexed { index, message ->
        if (index <= end && message.author.id != readerId && !message.isDeleted &&
            readerId !in message.readBy && message.status == MessageStatus.SENT
        ) {
            changed = true
            message.copy(readBy = message.readBy + readerId)
        } else {
            message
        }
    }
    if (changed) {
        _state.value = state.copy(messages = updated)
    }
}

/** Scrolls the attached message list to [messageId], optionally flashing a highlight. */
public fun ChatController.scrollToMessage(messageId: String, highlight: Boolean = true) {
    if (closed) return
    emit(ChatEffect.ScrollToMessage(messageId, highlight))
}

/** Scrolls the attached message list to [index] in [ChatState.messages]. */
public fun ChatController.scrollToIndex(index: Int) {
    if (closed) return
    emit(ChatEffect.ScrollToIndex(index))
}

public fun ChatController.setTypingUsers(users: List<ChatUser>) {
    if (closed || state.typingUsers == users) return
    _state.value = state.copy(typingUsers = users)
}

public fun ChatController.setFirstUnreadMessageId(messageId: String?) {
    if (closed || state.firstUnreadMessageId == messageId) return
    _state.value = state.copy(firstUnreadMessageId = messageId)
}

public fun ChatController.setReplyingTo(quote: QuotedPreview?) {
    if (closed || state.replyingTo == quote) return
    _state.value = state.copy(replyingTo = quote)
}

public fun ChatController.startEditing(message: ChatMessage) {
    if (closed || message.isDeleted) return
    _state.value = state.copy(editingMessage = message, replyingTo = null, draftText = message.text)
}

public fun ChatController.cancelEditing(restoreDraft: String = "") {
    if (closed || state.editingMessage == null) return
    _state.value = state.copy(editingMessage = null, draftText = restoreDraft)
}

public fun ChatController.setHighlightedMessage(messageId: String?) {
    if (closed || state.highlightedMessageId == messageId) return
    _state.value = state.copy(highlightedMessageId = messageId)
}

public fun ChatController.enterSelectionMode(initialMessageId: String? = null) {
    if (closed) return
    val selected = if (initialMessageId != null) setOf(initialMessageId) else emptySet()
    _state.value = state.copy(isSelectionMode = true, selectedMessageIds = selected)
}

public fun ChatController.toggleMessageSelection(messageId: String) {
    if (closed || !state.isSelectionMode) return
    val next = if (messageId in state.selectedMessageIds) {
        state.selectedMessageIds - messageId
    } else {
        state.selectedMessageIds + messageId
    }
    _state.value = state.copy(selectedMessageIds = next)
}

public fun ChatController.exitSelectionMode() {
    if (closed || (!state.isSelectionMode && state.selectedMessageIds.isEmpty())) return
    _state.value = state.copy(isSelectionMode = false, selectedMessageIds = emptySet())
}

/** Updates upload/download progress (clamped to 0f..1f) for [key] (messageId or attachmentId). */
public fun ChatController.updateUploadProgress(key: String, progress: Float) {
    if (closed) return
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped >= 1f) {
        clearUploadProgress(key)
        return
    }
    _state.value = state.copy(uploadProgress = state.uploadProgress + (key to clamped))
}

public fun ChatController.clearUploadProgress(key: String) {
    if (closed || key !in state.uploadProgress) return
    _state.value = state.copy(uploadProgress = state.uploadProgress - key)
}

/** Case-insensitive search across loaded non-deleted messages (text, sender, attachment, location). */
public fun ChatController.searchMessages(query: String): List<ChatMessage> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    return state.messages.filter { message ->
        !message.isDeleted && (
            message.text.contains(needle, ignoreCase = true) ||
                message.author.name.contains(needle, ignoreCase = true) ||
                message.parts.any { part ->
                    when (part) {
                        is MessagePart.Attachment -> part.name.contains(needle, ignoreCase = true)
                        is MessagePart.Location -> part.name.contains(needle, ignoreCase = true) ||
                            part.address.contains(needle, ignoreCase = true)
                        else -> false
                    }
                }
            )
    }
}

/** Regenerates an assistant reply using its preceding user prompt without duplicating the user bubble. */
public fun ChatController.regenerateMessage(assistantMessageId: String): Boolean {
    if (closed || state.isSending || sender == null) return false
    val index = state.messages.indexOfFirst { it.id == assistantMessageId }
    if (index < 0) return false
    val target = state.messages[index]
    if (target.outgoing || target.author.id == currentUser.id || target.isDeleted) return false
    val userMessage = state.messages.take(index).lastOrNull {
        (it.outgoing || it.author.id == currentUser.id) && !it.isDeleted
    } ?: return false
    val remaining = state.messages.filterNot { it.id == assistantMessageId }
    pendingUserMessageId = userMessage.id
    _state.value = state.copy(
        messages = remaining,
        isSending = true,
        error = null,
        lastMessageId = remaining.lastOrNull()?.id,
        partialMessageIds = state.partialMessageIds - assistantMessageId,
    )
    startRequest(userMessage)
    return true
}

public fun ChatController.uploadProgressFlow(key: String): Flow<Float?> =
    stateFlow.map { it.uploadProgress[key] }.distinctUntilChanged()

/** Id of the first message after [lastReadMessageId] that counts as unread for [currentUserId]. */
public fun List<ChatMessage>.firstUnreadMessageId(lastReadMessageId: String?, currentUserId: String): String? {
    val start = if (lastReadMessageId == null) 0 else indexOfFirst { it.id == lastReadMessageId } + 1
    if (lastReadMessageId != null && start == 0) return null
    return drop(start).firstOrNull { it.author.id != currentUserId && it.countsAsUnread() && !it.isDeleted }?.id
}

internal fun toggledReactions(reactions: List<ReactionItem>, emoji: String): List<ReactionItem> {
    val existing = reactions.firstOrNull { it.type == emoji }
    return when {
        existing == null -> reactions + ReactionItem(emoji, 1, isOwnReaction = true)
        existing.isOwnReaction && existing.count <= 1 -> reactions.filterNot { it.type == emoji }
        existing.isOwnReaction -> reactions.map { if (it.type == emoji) it.copy(count = it.count - 1, isOwnReaction = false) else it }
        else -> reactions.map { if (it.type == emoji) it.copy(count = it.count + 1, isOwnReaction = true) else it }
    }
}

