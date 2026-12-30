package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.AttachmentUriCodec
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import kotlinx.coroutines.CancellationException

/**
 * Attachment capture sources supported by a host [ChatAttachmentPicker].
 */
public enum class ChatAttachmentSource {
    /** System photo gallery / media library. */
    PHOTO_LIBRARY,

    /** System camera capture. */
    CAMERA,

    /** System file / document picker. */
    FILE,
}

/**
 * Logical media category produced by [ChatAttachmentPicker].
 */
public enum class ChatAttachmentKind {
    IMAGE,
    FILE,
    AUDIO,
}

/**
 * Platform-neutral attachment payload returned by [ChatAttachmentPicker].
 *
 * Hosts that send directly through [ChatScreen] / [ChatCallbacks] can call [toMessageAttachment]
 * (or [ChatCallbacks.withAttachmentPicker]) to obtain a send-ready [MessagePart.Attachment].
 */
public data class ChatPickedAttachment(
    val id: String,
    val kind: ChatAttachmentKind,
    val name: String = "",
    val mimeType: String = "",
    val url: String = "",
    val bytesBase64: String = "",
    val thumbnailBase64: String = "",
    val localPreviewUri: String = "",
    val sizeBytes: Long = 0L,
) {
    public val hasInlineBytes: Boolean
        get() = bytesBase64.isNotEmpty()

    public fun toMessageAttachment(): MessagePart.Attachment {
        val displayMimeType = mimeType.ifEmpty {
            when (kind) {
                ChatAttachmentKind.IMAGE -> "image/unknown"
                ChatAttachmentKind.AUDIO -> "audio/unknown"
                ChatAttachmentKind.FILE -> "application/octet-stream"
            }
        }
        val sourceUri = when {
            url.isNotEmpty() -> url
            bytesBase64.isNotEmpty() -> AttachmentUriCodec.toDataUri(displayMimeType, bytesBase64)
            else -> ""
        }
        val previewUri = when {
            localPreviewUri.isNotEmpty() -> localPreviewUri
            kind == ChatAttachmentKind.IMAGE && thumbnailBase64.isNotEmpty() ->
                AttachmentUriCodec.toDataUri(displayMimeType, thumbnailBase64)
            else -> ""
        }
        return MessagePart.Attachment(
            id = id,
            uri = sourceUri,
            mimeType = displayMimeType,
            name = name,
            sizeBytes = sizeBytes,
            previewUri = previewUri,
        )
    }
}

/**
 * Host-provided attachment picker contract in `kuiklychat-compose`.
 *
 * UI-only hosts no longer need to depend on `kuiklychat-ai`:
 * - Android hosts can install `AndroidChatAttachmentPickerRegistry.install(activity)`
 * - iOS / HarmonyOS hosts register [chatAttachmentPickerExternalModules] and call
 *   [resolveChatAttachmentPicker] (backed by native `KRChatAttachmentPickerModule`)
 */
public interface ChatAttachmentPicker {
    /** Supported capture sources; returning an empty set hides attachment actions. */
    public val supportedSources: Set<ChatAttachmentSource>

    /** Launches the host picker and returns chosen attachments (empty list when cancelled). */
    public suspend fun pick(source: ChatAttachmentSource): List<ChatPickedAttachment>

    /** Variant of [pick] capped at [maxCount] items. */
    public suspend fun pick(source: ChatAttachmentSource, maxCount: Int): List<ChatPickedAttachment> =
        pick(source).take(maxCount.coerceAtLeast(0))

    public fun kindOf(source: ChatAttachmentSource): ChatAttachmentKind = when (source) {
        ChatAttachmentSource.PHOTO_LIBRARY, ChatAttachmentSource.CAMERA -> ChatAttachmentKind.IMAGE
        ChatAttachmentSource.FILE -> ChatAttachmentKind.FILE
    }
}

/**
 * Process-local registry for host-installed [ChatAttachmentPicker] implementations
 * (typically installed by Android Activity hosts on `onCreate` and cleared on `onDestroy`).
 */
public object ChatAttachmentPickerRegistry {
    private var installedPicker: ChatAttachmentPicker? = null

    public val current: ChatAttachmentPicker?
        get() = installedPicker

    public fun install(picker: ChatAttachmentPicker) {
        installedPicker = picker
    }

    public fun clear() {
        installedPicker = null
    }
}

/** Maps a composer command tile to its corresponding [ChatAttachmentSource]. */
public fun ChatAttachmentCommandTile.toAttachmentSource(): ChatAttachmentSource = when (this) {
    ChatAttachmentCommandTile.CAMERA -> ChatAttachmentSource.CAMERA
    ChatAttachmentCommandTile.GALLERY -> ChatAttachmentSource.PHOTO_LIBRARY
    ChatAttachmentCommandTile.FILE -> ChatAttachmentSource.FILE
}

/** Returns composer command tiles supported by this picker in canonical display order. */
public fun ChatAttachmentPicker.supportedCommandTiles(): List<ChatAttachmentCommandTile> = buildList {
    if (ChatAttachmentSource.CAMERA in supportedSources) add(ChatAttachmentCommandTile.CAMERA)
    if (ChatAttachmentSource.PHOTO_LIBRARY in supportedSources) add(ChatAttachmentCommandTile.GALLERY)
    if (ChatAttachmentSource.FILE in supportedSources) add(ChatAttachmentCommandTile.FILE)
}

/**
 * Wires a [ChatAttachmentPicker] directly into [ChatCallbacks] for [ChatScreen] / [ChatAgentComposer].
 *
 * When [picker] is null or supports no sources, returns `this` unchanged.
 */
public fun ChatCallbacks.withAttachmentPicker(
    picker: ChatAttachmentPicker?,
    maxCount: Int = 9,
): ChatCallbacks {
    if (picker == null) return this
    val tiles = picker.supportedCommandTiles()
    if (tiles.isEmpty()) return this
    val limit = maxCount.coerceAtLeast(1)
    return copy(
        attachmentCommandTiles = tiles,
        pickAttachmentsFromCommand = { tile ->
            val source = tile.toAttachmentSource()
            if (source !in picker.supportedSources) {
                emptyList()
            } else {
                try {
                    picker.pick(source, limit).map { it.toMessageAttachment() }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    onAttachmentRequestError?.invoke(error)
                    emptyList()
                }
            }
        },
    )
}
