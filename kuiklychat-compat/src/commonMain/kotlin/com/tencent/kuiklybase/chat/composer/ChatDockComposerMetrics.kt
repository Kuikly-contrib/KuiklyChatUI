package com.tencent.kuiklybase.chat.composer

import com.tencent.kuiklybase.chat.compose.core.AttachmentUriCodec
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.kuiklyai.provider.LlmAttachment
import com.tencent.kuiklybase.chat.kuiklyai.provider.LlmAttachmentKind

internal const val DOCK_ACTION_SIZE = 44f
internal const val DOCK_VERTICAL_PADDING = 8f
internal const val DOCK_INPUT_LINE_HEIGHT = 23f
internal const val DOCK_MAX_INPUT_LINES = 3
internal const val DOCK_KEYBOARD_CLEARANCE = 10f
internal const val DOCK_MAX_NAVIGATION_INSET = 48f
internal const val DOCK_BOTTOM_GAP = 4f

internal fun composerEmptyInputHeight(fontSize: Float): Float =
    maxOf(18f, fontSize + 5f)

internal fun composerInputLineHeight(fontSize: Float): Float =
    maxOf(DOCK_INPUT_LINE_HEIGHT, fontSize + 8f)

internal fun composerMaxInputHeight(fontSize: Float): Float =
    maxOf(DOCK_ACTION_SIZE, composerInputLineHeight(fontSize) * DOCK_MAX_INPUT_LINES)

/** The dock stays at the bottom of a keyboard-shrunk session container. */
internal fun composerRestingBottom(safeAreaBottom: Float): Float {
    val navigationBarInset = safeAreaBottom.coerceIn(0f, DOCK_MAX_NAVIGATION_INSET)
    return navigationBarInset + DOCK_BOTTOM_GAP
}

/** Shrink the session by the keyboard; the composer expands upward in the column. */
internal fun composerSessionBottomInset(
    keyboardHeight: Float,
    safeAreaBottom: Float,
    @Suppress("UNUSED_PARAMETER") inputHeightDelta: Float,
): Float {
    if (keyboardHeight <= 0.5f) return 0f
    val navigationBarInset = safeAreaBottom.coerceIn(0f, DOCK_MAX_NAVIGATION_INSET)
    val duplicatedInset = (safeAreaBottom - navigationBarInset).coerceAtLeast(0f)
    return (keyboardHeight - duplicatedInset).coerceAtLeast(0f) + DOCK_KEYBOARD_CLEARANCE
}

internal fun LlmAttachment.toMessageAttachment(): MessagePart.Attachment {
    val displayMimeType = mimeType.ifEmpty {
        when (kind) {
            LlmAttachmentKind.IMAGE -> "image/unknown"
            LlmAttachmentKind.AUDIO -> "audio/unknown"
            else -> "application/octet-stream"
        }
    }
    val sourceUri = when {
        url.isNotEmpty() -> url
        bytesBase64.isNotEmpty() -> AttachmentUriCodec.toDataUri(displayMimeType, bytesBase64)
        else -> ""
    }
    val previewUri = when {
        localPreviewUri.isNotEmpty() -> localPreviewUri
        kind == LlmAttachmentKind.IMAGE && thumbnailBase64.isNotEmpty() ->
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
