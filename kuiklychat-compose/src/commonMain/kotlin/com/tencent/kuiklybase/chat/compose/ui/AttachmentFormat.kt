package com.tencent.kuiklybase.chat.compose.ui

import com.tencent.kuiklybase.chat.compose.core.AttachmentUriCodec
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.MessagePart

public fun isImageMimeType(mimeType: String): Boolean = mimeType.startsWith("image/")

public fun isDisplayableImageSource(source: String): Boolean {
    val trimmed = source.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return true
    if (trimmed.startsWith("file://") || trimmed.startsWith("content://")) return true
    if (trimmed.startsWith("assets/") || trimmed.startsWith("assets://")) return true
    val dataUri = AttachmentUriCodec.parseDataUri(trimmed)
    return dataUri != null && dataUri.mimeType.startsWith("image/")
}

public fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unitIndex = 0
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    return if (unitIndex == 0) {
        "${bytes} B"
    } else {
        val display = when {
            value >= 100 -> value.toInt().toString()
            value % 1.0 == 0.0 -> value.toInt().toString()
            else -> {
                val tenths = (value * 10).toInt()
                "${tenths / 10}.${tenths % 10}"
            }
        }
        "$display ${units[unitIndex]}"
    }
}

public fun attachmentDisplaySource(attachment: MessagePart.Attachment): String {
    val preview = attachment.previewUri.trim()
    if (preview.isNotEmpty()) return preview
    return attachment.uri.trim()
}

/** True when every part is an image attachment (no text bubble wrapper). */
internal fun isImageOnlyMessage(message: ChatMessage): Boolean {
    return message.parts.isNotEmpty() && message.parts.all { part ->
        part is MessagePart.Attachment && isImageMimeType(part.mimeType)
    }
}

/** True when an attachment placeholder has not yet received concrete metadata or URI. */
internal fun isPendingAttachmentMetadata(part: MessagePart.Attachment): Boolean {
    if (isImageMimeType(part.mimeType)) return false
    val rawName = part.name.trim()
    val hasEffectiveName = rawName.isNotBlank() && rawName != "附件" && !rawName.equals("attachment", ignoreCase = true)
    val rawUri = part.uri.trim()
    val hasConcreteUri = rawUri.isNotBlank() && !rawUri.startsWith("coflow-attachment:", ignoreCase = true)
    return part.mimeType.isBlank() &&
        !hasEffectiveName &&
        part.previewUri.isBlank() &&
        !hasConcreteUri &&
        part.sizeBytes <= 0L
}
