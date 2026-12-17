package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuiklybase.chat.compose.core.ChatImStrings
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import kotlinx.coroutines.flow.StateFlow

/** Set metadata[CHAT_IM_DELIVERED_METADATA_KEY] to "true" once the server confirms delivery. */
public const val CHAT_IM_DELIVERED_METADATA_KEY: String = "im.delivered"

/** Localizable labels for the optional IM UI (canonical definition lives in core). */
public typealias ChatImStrings = com.tencent.kuiklybase.chat.compose.core.ChatImStrings

/** Preset mode for [ChatScreen]. */
public enum class ChatScreenPreset {
    STANDARD,
    IM,
    AGENT,
}

/** Presentation style for the long-press message menu. */
public enum class ChatMenuStyle {
    BOTTOM_SHEET,
    ANCHORED_POPOVER,
}

/** Audio playback snapshot for a single voice message attachment. */
public data class ChatImAudioState(
    val activeAttachmentId: String? = null,
    val isPlaying: Boolean = false,
    val positionMillis: Long = 0L,
    val durationMillis: Long = 0L,
)

/** Host-provided audio player contract for voice messages. */
public interface ChatImAudioPlayer {
    public val state: StateFlow<ChatImAudioState>
    public fun togglePlay(message: ChatMessage, attachment: MessagePart.Attachment)
    public fun seekTo(attachmentId: String, positionMillis: Long) {}
}

/** Configuration bundle for IM features inside [ChatScreen]. */
public data class ChatImConfig(
    val actions: ChatImActions = ChatImActions(),
    val typingLabel: String? = null,
    val typingUsers: List<ChatUser> = emptyList(),
    val mentionCandidates: List<ChatUser> = emptyList(),
    val firstUnreadMessageId: String? = null,
    val enableSwipeToReply: Boolean = true,
    val enableMultiSelect: Boolean = true,
    val showPinnedBanner: Boolean = true,
    val showUnreadJumpButton: Boolean = false,
    val audioPlayer: ChatImAudioPlayer? = null,
    val onBatchForward: ((List<ChatMessage>) -> Unit)? = null,
    val onBatchDelete: ((List<ChatMessage>) -> Unit)? = null,
    val onSaveImage: ((ChatMessage, MessagePart.Attachment) -> Unit)? = null,
    val onForwardImage: ((ChatMessage, MessagePart.Attachment) -> Unit)? = null,
    val onLocationClick: ((ChatMessage, MessagePart.Location) -> Unit)? = null,
    val menuStyle: ChatMenuStyle = ChatMenuStyle.ANCHORED_POPOVER,
)

/** A host-defined entry in the long-press message menu. */
public data class ChatImMessageAction(
    val id: String,
    val label: String,
    val isDestructive: Boolean = false,
    val onClick: (ChatMessage) -> Unit,
)

/** Link metadata resolved by the host; the SDK never fetches web pages itself. */
public data class ChatImLinkPreview(
    val url: String,
    val title: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val siteName: String = "",
)

/**
 * Callbacks request a host mutation; the host publishes the result through
 * ChatController.upsertExternalMessage or the helpers in ChatControllerIm.kt.
 * A null callback hides the matching menu entry.
 */
public data class ChatImActions(
    val reactions: List<String> = listOf("👍", "❤️", "😂", "😮", "😢", "🙏"),
    val onToggleReaction: ((ChatMessage, String) -> Unit)? = null,
    /** Called when a quoted message is not in the loaded history. */
    val onQuoteClick: ((String) -> Unit)? = null,
    val onEditMessage: ((ChatMessage, String) -> Unit)? = null,
    val onRecallMessage: ((ChatMessage) -> Unit)? = null,
    /** Own-message recall policy, for example a two-minute window. */
    val canRecall: (ChatMessage) -> Boolean = { true },
    val onTogglePin: ((ChatMessage) -> Unit)? = null,
    val onForwardMessage: ((ChatMessage) -> Unit)? = null,
    val onDeleteMessage: ((ChatMessage) -> Unit)? = null,
    val onThreadClick: ((ChatMessage) -> Unit)? = null,
    val extraActions: (ChatMessage) -> List<ChatImMessageAction> = { emptyList() },
    val linkPreviewLoader: (suspend (url: String) -> ChatImLinkPreview?)? = null,
    /** Duration for audio and video attachments; null hides the label. */
    val attachmentDurationMillis: (MessagePart.Attachment) -> Long? = { null },
    /** Rendered inside the message menu after the built-in actions. */
    val menuFooterContent: (@Composable (ChatMessage, dismiss: () -> Unit) -> Unit)? = null,
)

/** Receipt text for an outgoing message, or null when no receipt applies. */
public fun chatImReceiptLabel(message: ChatMessage, currentUserId: String, strings: ChatImStrings): String? {
    if (message.isDeleted) return null
    val readers = message.readBy.filter { it != currentUserId }.distinct()
    return when {
        readers.size > 1 -> strings.readCount(readers.size)
        readers.size == 1 -> strings.read
        message.metadata[CHAT_IM_DELIVERED_METADATA_KEY] == "true" -> strings.delivered
        else -> null
    }
}

/** Users mentioned as "@name" in [text], in candidate order. Use it in a sender to build mention ids. */
public fun extractChatImMentions(text: String, candidates: List<ChatUser>): List<ChatUser> =
    candidates.filter { user -> user.name.isNotBlank() && mentionRanges(text, listOf(user.name)).isNotEmpty() }

/** Query after an unfinished trailing "@", or null when the draft is not mentioning anyone. */
internal fun activeMentionQuery(draft: String): String? {
    val at = draft.lastIndexOf('@')
    if (at < 0) return null
    if (at > 0 && !draft[at - 1].isWhitespace()) return null
    val query = draft.substring(at + 1)
    if (query.any { it.isWhitespace() } || query.length > 20) return null
    return query
}

internal fun mentionCandidatesFor(query: String, candidates: List<ChatUser>, currentUserId: String): List<ChatUser> =
    candidates.filter { it.id != currentUserId && it.name.isNotBlank() && it.name.contains(query, ignoreCase = true) }
        .take(MAX_MENTION_SUGGESTIONS)

internal fun applyMention(draft: String, user: ChatUser): String {
    val at = draft.lastIndexOf('@')
    return if (at < 0) draft + "@" + user.name + " " else draft.substring(0, at) + "@" + user.name + " "
}

internal fun mentionRanges(text: String, names: List<String>): List<IntRange> {
    val ranges = mutableListOf<IntRange>()
    names.filter { it.isNotBlank() }.distinct().sortedByDescending { it.length }.forEach { name ->
        val token = "@" + name
        var from = 0
        while (true) {
            val start = text.indexOf(token, from)
            if (start < 0) break
            val end = start + token.length
            val boundary = end == text.length || !text[end].isLetterOrDigit()
            if (boundary && ranges.none { start <= it.last && end - 1 >= it.first }) ranges += start until end
            from = end
        }
    }
    return ranges.sortedBy { it.first }
}

internal fun linkRanges(text: String): List<IntRange> = LINK_REGEX.findAll(text).mapNotNull { match ->
    var end = match.range.last
    while (end > match.range.first && text[end] in TRAILING_LINK_PUNCTUATION) end--
    (match.range.first..end).takeIf { it.last - it.first >= 4 }
}.toList()

internal fun normalizeLink(raw: String): String =
    if (raw.startsWith("www.", ignoreCase = true)) "https://" + raw else raw

internal fun firstLink(text: String): String? =
    linkRanges(text).firstOrNull()?.let { normalizeLink(text.substring(it.first, it.last + 1)) }

/** True for short messages made only of emoji, which IM apps render large without a bubble. */
internal fun isEmojiOnlyText(text: String, maxEmoji: Int = 3): Boolean {
    val value = text.trim()
    if (value.isEmpty()) return false
    var index = 0
    var count = 0
    var joinNext = false
    while (index < value.length) {
        val high = value[index]
        val codePoint = if (high.isHighSurrogate() && index + 1 < value.length && value[index + 1].isLowSurrogate()) {
            index += 2
            0x10000 + ((high.code - 0xD800) shl 10) + (value[index - 1].code - 0xDC00)
        } else {
            index += 1
            high.code
        }
        when {
            codePoint == 0x200D -> joinNext = true
            codePoint == 0xFE0F || codePoint == 0x20E3 || codePoint in 0x1F3FB..0x1F3FF -> Unit
            codePoint in 0xE0020..0xE007F || codePoint == ' '.code -> Unit
            isEmojiBase(codePoint) -> {
                if (!joinNext) count++
                joinNext = false
            }
            else -> return false
        }
        if (count > maxEmoji) return false
    }
    return count > 0
}

private fun isEmojiBase(cp: Int): Boolean =
    cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x2300..0x23FF || cp in 0x2B00..0x2BFF ||
        cp == 0x00A9 || cp == 0x00AE || cp == 0x203C || cp == 0x2049 || cp == 0x3030

internal fun formatMediaDuration(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val seconds = totalSeconds % 60
    return (totalSeconds / 60).toString() + ":" + (if (seconds < 10) "0" else "") + seconds
}

internal fun isVideoMimeType(mimeType: String): Boolean = mimeType.startsWith("video/")

internal fun isAudioMimeType(mimeType: String): Boolean = mimeType.startsWith("audio/")

/** Short plain-text summary used by quotes, previews and accessibility labels. */
internal fun imMessageSummary(message: ChatMessage, strings: ChatImStrings): String {
    val text = message.text.trim()
    if (text.isNotEmpty()) return text
    val location = message.parts.filterIsInstance<MessagePart.Location>().firstOrNull()
    if (location != null) {
        return "[${strings.location}] " + location.name.ifBlank { location.address }
    }
    val attachment = message.parts.filterIsInstance<MessagePart.Attachment>().firstOrNull() ?: return strings.attachment
    return when {
        isAudioMimeType(attachment.mimeType) -> "[" + strings.voice + "]"
        isVideoMimeType(attachment.mimeType) -> "[" + strings.video + "]"
        else -> attachment.name.ifBlank { strings.attachment }
    }
}

internal const val MAX_MENTION_SUGGESTIONS = 5
// RFC 3986 URI characters only, so adjacent CJK punctuation and text stay outside the link.
private val LINK_REGEX = Regex("""\b(?:https?://|www\.)[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+""", RegexOption.IGNORE_CASE)
private const val TRAILING_LINK_PUNCTUATION = ".,;:!?)]}'\"，。；：！？）】」"

