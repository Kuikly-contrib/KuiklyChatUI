package com.tencent.kuiklybase.chat.kuiklyai.platform.android

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.tencent.kuiklybase.chat.kuiklyai.platform.LlmAttachmentSource
import com.tencent.kuiklybase.chat.kuiklyai.provider.LlmAttachment
import com.tencent.kuiklybase.chat.kuiklyai.provider.LlmAttachmentKind
import java.io.ByteArrayOutputStream
import java.io.File

private const val THUMBNAIL_SIZE = 256
private const val THUMBNAIL_QUALITY = 78

internal fun readAndroidAttachment(
    activity: Activity,
    uri: Uri,
    source: LlmAttachmentSource?,
    index: Int,
): LlmAttachment? {
    val bytes = runCatching {
        activity.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }.getOrNull() ?: return null
    val mime = activity.contentResolver.getType(uri).orEmpty()
    val name = resolveDisplayName(activity, uri)
        ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty()
            .ifEmpty { if (source == LlmAttachmentSource.PHOTO_LIBRARY) "image-$index" else "file-$index" }
    val kind = when {
        mime.startsWith("image/") -> LlmAttachmentKind.IMAGE
        mime.startsWith("audio/") -> LlmAttachmentKind.AUDIO
        else -> LlmAttachmentKind.FILE
    }
    val attachmentId = "android-file-${System.nanoTime()}-$index"
    val thumbnail = if (kind == LlmAttachmentKind.IMAGE) createThumbnailJpeg(bytes) else null
    return LlmAttachment(
        id = attachmentId,
        kind = kind,
        name = name,
        mimeType = mime,
        bytesBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
        thumbnailBase64 = thumbnail?.let { Base64.encodeToString(it, Base64.NO_WRAP) }.orEmpty(),
        localPreviewUri = if (kind == LlmAttachmentKind.IMAGE) {
            writePreviewFile(activity, attachmentId, bytes)
        } else {
            ""
        },
        sizeBytes = bytes.size.toLong(),
    )
}

private fun resolveDisplayName(activity: Activity, uri: Uri): String? {
    if (!"content".equals(uri.scheme, ignoreCase = true)) return null
    return runCatching {
        activity.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx)?.trim()?.takeIf { it.isNotEmpty() } else null
                } else {
                    null
                }
            }
    }.getOrNull()
}

private fun createThumbnailJpeg(bytes: ByteArray): ByteArray? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val sampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, THUMBNAIL_SIZE)
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    return try {
        ByteArrayOutputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_QUALITY, output)
            output.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}

private fun writePreviewFile(activity: Activity, id: String, bytes: ByteArray): String {
    return runCatching {
        val dir = File(activity.cacheDir, "chat-previews").apply { mkdirs() }
        val file = File(dir, "$id.jpg")
        file.writeBytes(bytes)
        "file://${file.absolutePath}"
    }.getOrDefault("")
}

private fun calculateSampleSize(width: Int, height: Int, targetSize: Int): Int {
    var sampleSize = 1
    while (width / (sampleSize * 2) >= targetSize &&
        height / (sampleSize * 2) >= targetSize
    ) {
        sampleSize *= 2
    }
    return sampleSize
}
