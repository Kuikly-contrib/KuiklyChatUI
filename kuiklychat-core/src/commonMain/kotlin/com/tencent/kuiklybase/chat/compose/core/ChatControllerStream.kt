package com.tencent.kuiklybase.chat.compose.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val DEFAULT_STREAM_COALESCE_INTERVAL_MS: Long = 40L

/** Request and stream handling for ChatController with configurable delta coalescing. */
internal fun ChatController.startRequest(userMessage: ChatMessage) {
    val coalesceIntervalMs = streamCoalesceIntervalMs.coerceAtLeast(0L)
    val messageSender = sender ?: return
    val token = ++requestToken
    activeAssistantId = null
    internalRequestActive = true
    updateSendingState()
    var sawFirstToken = false
    var pendingMessageId: String? = null
    var pendingFormat: TextFormat = TextFormat.PLAIN
    val pendingBuffer = StringBuilder()
    var lastFlushMs = 0L
    var flushJob: Job? = null

    fun flushPendingDeltas() {
        flushJob?.cancel()
        flushJob = null
        if (pendingBuffer.isEmpty() || token != requestToken) return
        val text = pendingBuffer.toString()
        pendingBuffer.clear()
        val delta = ChatStreamEvent.TextDelta(
            messageId = pendingMessageId,
            text = text,
            format = pendingFormat,
        )
        sawFirstToken = applyTextDelta(delta, sawFirstToken) || sawFirstToken
        lastFlushMs = clock.nowMillis()
    }

    log(ChatLogLevel.INFO, "send_started", mapOf("message_id" to userMessage.id))
    val job = controllerScope.launch(start = CoroutineStart.LAZY) {
        try {
            messageSender.send(userMessage).collect { event ->
                if (token != requestToken) return@collect
                when (event) {
                    is ChatStreamEvent.TextDelta -> {
                        if (pendingBuffer.isNotEmpty() &&
                            (pendingMessageId != event.messageId || pendingFormat != event.format)
                        ) {
                            flushPendingDeltas()
                        }
                        pendingMessageId = event.messageId
                        pendingFormat = event.format
                        pendingBuffer.append(event.text)
                        val now = clock.nowMillis()
                        if (!sawFirstToken || coalesceIntervalMs == 0L || now - lastFlushMs >= coalesceIntervalMs) {
                            flushPendingDeltas()
                        } else if (flushJob == null) {
                            flushJob = controllerScope.launch {
                                delay(coalesceIntervalMs)
                                if (token == requestToken) flushPendingDeltas()
                            }
                        }
                    }
                    is ChatStreamEvent.ReplaceMessage -> {
                        flushPendingDeltas()
                        event.message.let { message ->
                            if (message.author.id != currentUser.id &&
                                (message.status == MessageStatus.STREAMING || message.status == MessageStatus.SENDING)
                            ) activeAssistantId = message.id
                            updateMessage(message)
                        }
                    }
                    ChatStreamEvent.Completed -> {
                        flushPendingDeltas()
                        completeLatestAssistant()
                    }
                    is ChatStreamEvent.Failed -> {
                        flushPendingDeltas()
                        log(ChatLogLevel.WARN, "send_failed", mapOf("message_id" to userMessage.id), null)
                        fail(event.error.message, event.error.code, event.error)
                    }
                }
            }
            flushPendingDeltas()
            if (token == requestToken && state.isSending) completeLatestAssistant()
        } catch (cancelled: CancellationException) {
            flushJob?.cancel()
            log(ChatLogLevel.WARN, "stream_cancelled", mapOf("message_id" to userMessage.id), cancelled)
            throw cancelled
        } catch (error: Throwable) {
            flushPendingDeltas()
            if (token == requestToken && !closed) {
                log(ChatLogLevel.ERROR, "send_failed", mapOf("message_id" to userMessage.id), error)
                fail(error.message ?: "Failed to send message", "send")
            }
        } finally {
            flushJob?.cancel()
            if (requestJob === currentCoroutineContext()[Job]) {
                requestJob = null
                internalRequestActive = false
                updateSendingState()
                startNextQueuedIfNeeded()
            }
        }
    }
    requestJob = job
    job.start()
}

private fun ChatController.applyTextDelta(event: ChatStreamEvent.TextDelta, sawFirstToken: Boolean = false): Boolean {
    val assistant = event.messageId?.let { id -> state.messages.lastOrNull { it.id == id } }
        ?: activeAssistantId?.let { id -> state.messages.lastOrNull { it.id == id } }
        ?: ChatMessage(
            id = event.messageId ?: nextLocalId("assistant"),
            author = assistantUser,
            parts = emptyList(),
            status = MessageStatus.STREAMING,
            createdAt = clock.nowMillis()
        )
    activeAssistantId = assistant.id
    val textFormat = assistant.parts.filterIsInstance<MessagePart.Text>().firstOrNull()?.format
        ?: event.format
    val updated = assistant.copy(
        parts = appendTextDelta(assistant.parts, event.text, textFormat),
        status = MessageStatus.STREAMING
    )
    val isNewAssistant = state.messages.lastOrNull { it.id == assistant.id } == null
    if (isNewAssistant) {
        _state.value = state.copy(messages = state.messages + updated, lastMessageId = updated.id)
        maybeIncrementUnread(updated)
    } else {
        updateMessage(updated)
    }
    val firstToken = !sawFirstToken
    if (firstToken) {
        log(ChatLogLevel.INFO, "stream_first_token", emptyMap())
    }
    emit(ChatEffect.ScrollToBottom)
    return firstToken
}

private fun ChatController.completeLatestAssistant() {
    val completedAssistantId = activeAssistantId
    activeAssistantId?.let { assistantId ->
        state.messages.firstOrNull { it.id == assistantId }?.let {
            updateMessage(it.copy(status = MessageStatus.SENT))
        }
    }
    pendingUserMessageId?.let { userId ->
        state.messages.firstOrNull { it.id == userId }?.let { userMessage ->
            if (userMessage.status == MessageStatus.SENDING) {
                updateMessage(userMessage.copy(status = MessageStatus.SENT))
            }
        }
    }
    activeAssistantId = null
    pendingUserMessageId = null
    internalRequestActive = false
    log(ChatLogLevel.INFO, "send_completed", mapOf("message_id" to completedAssistantId.orEmpty()))
    _state.value = state.copy(
        partialMessageIds = state.partialMessageIds - completedAssistantId.orEmpty(),
    )
    updateSendingState()
    startNextQueuedIfNeeded()
    emit(ChatEffect.ScrollToBottom)
}

private fun ChatController.fail(message: String, code: String, error: ChatError = ChatError(message, code)) {
    val failedMessage = activeAssistantId?.let { assistantId ->
        state.messages.firstOrNull { it.id == assistantId }
    } ?: state.messages.lastOrNull { it.author.id == currentUser.id && it.status == MessageStatus.SENDING }
    val queuedUserMessage = pendingUserMessageId?.let { userId ->
        state.messages.firstOrNull { it.id == userId }
    }?.takeIf { it.status == MessageStatus.SENDING }
    failedMessage?.let { failed ->
        if (failed.author.id != currentUser.id && failed.text.isNotEmpty()) {
            updateMessage(failed.copy(status = MessageStatus.STREAMING_PARTIAL))
            _state.value = state.copy(
                partialMessageIds = (state.partialMessageIds + failed.id).distinct(),
            )
        } else {
            updateMessage(failed.copy(status = MessageStatus.FAILED))
        }
    }
    if (error.retryable && sender != null && queuedUserMessage != null) {
        queuedUserMessage?.let { userMessage ->
            sendQueue.addFirst(userMessage)
            _state.value = state.copy(
                queuedMessages = listOf(userMessage) + state.queuedMessages,
                connectionState = ChatConnectionState.DISCONNECTED,
            )
        }
    } else {
        startNextQueuedIfNeeded()
    }
    internalRequestActive = false
    activeAssistantId = null
    pendingUserMessageId = null
    _state.value = state.copy(
        isSending = externalStreamingMessageIdSet.isNotEmpty(),
        isSubmitting = false,
        error = error,
    )
    emit(ChatEffect.ShowError(message))
}

internal fun ChatController.updateSendingState() {
    _state.value = state.copy(
        isSending = internalRequestActive || externalStreamingMessageIdSet.isNotEmpty(),
        isSubmitting = internalRequestActive,
    )
}

internal fun ChatController.nextLocalId(prefix: String): String {
    var candidate: String
    do {
        candidate = "$prefix-${localId++}"
    } while (state.messages.any { it.id == candidate })
    return candidate
}

internal fun ChatController.maybeIncrementUnread(message: ChatMessage? = null) {
    if (!isListNearBottom) {
        if (message != null && !message.countsAsUnread()) return
        _state.value = state.copy(unreadCount = state.unreadCount + 1)
    }
}
