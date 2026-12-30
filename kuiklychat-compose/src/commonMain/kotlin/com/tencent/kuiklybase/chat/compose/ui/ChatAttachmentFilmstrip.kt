package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.coil3.rememberAsyncImagePainter
import com.tencent.kuikly.compose.foundation.Image
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.PaddingValues
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.lazy.LazyRow
import com.tencent.kuikly.compose.foundation.lazy.items
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.layout.ContentScale
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

private val STRIP_TILE_HEIGHT = 64.dp
private val STRIP_TILE_SHAPE = RoundedCornerShape(14.dp)
private val COMPOSER_FILE_TILE_WIDTH = 220.dp
private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif", "heic", "heif", "bmp")

public fun isChatImageAttachment(part: MessagePart.Attachment): Boolean {
    if (part.mimeType.startsWith("image/", ignoreCase = true)) return true
    val source = part.previewUri.ifBlank { part.uri }.trim()
    if (source.startsWith("data:image/", ignoreCase = true)) return true
    return attachmentFileExtension(part.mimeType, source.ifBlank { part.name }) in IMAGE_EXTS
}

public fun resolveChatAttachmentImageSource(part: MessagePart.Attachment): String {
    val raw = part.previewUri.ifBlank { part.uri }.trim()
    return when {
        raw.startsWith("data:image/") || raw.startsWith("file://") ||
            raw.startsWith("content://") || raw.startsWith("http://") ||
            raw.startsWith("https://") || raw.startsWith("assets/") -> raw
        raw.startsWith("/") -> "file://$raw"
        else -> ""
    }
}

public fun chatAttachmentDisplayName(
    part: MessagePart.Attachment,
    fallbackName: String = "附件",
): String {
    val name = part.name.trim()
    val isImage = isChatImageAttachment(part)
    val uriFileName = part.uri.trim()
        .takeUnless { it.isBlank() || it.startsWith("data:", ignoreCase = true) }
        ?.substringBefore('?')
        ?.substringBefore('#')
        ?.substringAfterLast('/')
        ?.substringAfterLast('\\')
        ?.trim()
        .orEmpty()
    val effectiveName = when {
        name.isBlank() || name == fallbackName || name.equals("attachment", ignoreCase = true) -> uriFileName
        else -> name
    }
    return when {
        effectiveName.isBlank() -> {
            val ext = chatAttachmentExtensionLabel(part, fallbackName)
            when {
                isImage -> "图片${if (ext == "FILE") "" else ".$ext"}"
                ext != "FILE" -> "文件.$ext"
                else -> "未命名文件"
            }
        }
        effectiveName.startsWith("document:") || effectiveName.startsWith("image:") ||
            effectiveName.all(Char::isDigit) || effectiveName.startsWith("android-file-") -> {
            val label = if (isImage) "图片" else "文件"
            val ext = chatAttachmentExtensionLabel(part, fallbackName)
            "$label${if (ext == "FILE") "" else ".$ext"}"
        }
        else -> effectiveName.substringAfterLast('/').substringAfterLast('\\')
    }
}

public fun chatAttachmentExtensionLabel(
    part: MessagePart.Attachment,
    fallbackName: String = "附件",
): String {
    val rawName = part.name.trim()
    if (rawName.isBlank() || rawName == fallbackName || rawName.equals("attachment", ignoreCase = true) ||
        rawName.startsWith("image:") || rawName.startsWith("document:") ||
        rawName.all(Char::isDigit) || rawName.startsWith("android-file-")) {
        return attachmentFileExtension(part.mimeType, part.uri).uppercase().ifBlank { "FILE" }
    }
    val fromName = rawName.substringAfterLast('.', "").takeIf { it.isNotBlank() && it.length <= 6 }
    return (fromName ?: attachmentFileExtension(part.mimeType, part.uri)).uppercase().ifBlank { "FILE" }
}

private fun attachmentFileExtension(mimeType: String, source: String): String {
    val fromSource = source.substringBefore('?').substringAfterLast('.', "").lowercase()
        .takeIf { it.length in 1..6 && it.all(Char::isLetterOrDigit) }
    if (fromSource != null) return fromSource
    return when (mimeType.lowercase()) {
        "image/png" -> "png"
        "image/jpeg", "image/jpg" -> "jpg"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "application/pdf" -> "pdf"
        "text/plain" -> "txt"
        "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xls"
        "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "doc"
        else -> ""
    }
}

/**
 * Shared attachment renderer supporting both horizontal composer filmstrip ([onRemove] != null)
 * with per-item upload spinners/retry badges and adaptive gallery + file cards inside bubbles.
 */
@Composable
public fun ChatAttachmentFilmstrip(
    attachments: List<MessagePart.Attachment>,
    theme: ChatTheme = ChatTheme.Default,
    strings: ChatStrings = ChatStrings.Default,
    onRemove: ((String) -> Unit)? = null,
    onOpen: ((String) -> Unit)? = null,
    uploading: Boolean = false,
    pendingIds: Set<String> = emptySet(),
    uploadStates: Map<String, ChatAttachmentUploadState> = emptyMap(),
    onRetryUpload: ((String) -> Unit)? = null,
) {
    if (attachments.isEmpty()) return
    if (onRemove == null) {
        BubbleAttachmentGallery(
            attachments = attachments,
            theme = theme,
            strings = strings,
            onOpen = onOpen,
            uploading = uploading,
            pendingIds = pendingIds,
        )
        return
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth().height(76.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(attachments, key = { it.id }) { part ->
            val state = uploadStates[part.id]
            val itemUploading = uploading || state?.stage == ChatAttachmentUploadStage.UPLOADING
            val itemFailed = state?.stage == ChatAttachmentUploadStage.FAILED
            if (isChatImageAttachment(part)) {
                ComposerImageTile(
                    part = part,
                    theme = theme,
                    strings = strings,
                    uploading = itemUploading,
                    failed = itemFailed,
                    onRemove = { onRemove(part.id) },
                    onTap = {
                        when {
                            itemFailed && onRetryUpload != null -> onRetryUpload(part.id)
                            !itemUploading && onOpen != null -> onOpen(part.id)
                        }
                    },
                )
            } else {
                ComposerFileCard(
                    part = part,
                    theme = theme,
                    strings = strings,
                    uploading = itemUploading,
                    failed = itemFailed,
                    errorMessage = state?.errorMessage,
                    onRemove = { onRemove(part.id) },
                    onTap = {
                        when {
                            itemFailed && onRetryUpload != null -> onRetryUpload(part.id)
                            !itemUploading && onOpen != null -> onOpen(part.id)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ComposerImageTile(
    part: MessagePart.Attachment,
    theme: ChatTheme,
    strings: ChatStrings,
    uploading: Boolean,
    failed: Boolean,
    onRemove: () -> Unit,
    onTap: () -> Unit,
) {
    val source = resolveChatAttachmentImageSource(part)
    val hasImage = source.isNotBlank()
    val displayName = chatAttachmentDisplayName(part, strings.attachmentFallbackName)
    Box(
        modifier = Modifier
            .size(STRIP_TILE_HEIGHT)
            .clip(STRIP_TILE_SHAPE)
            .background(Color(theme.surfaceMutedColor))
            .border(
                width = if (failed) 1.dp else 0.5.dp,
                color = if (failed) Color(theme.errorColor) else Color(theme.borderColor).copy(alpha = 0.65f),
                shape = STRIP_TILE_SHAPE,
            )
            .clickable(onClick = onTap)
            .semantics {
                contentDescription = when {
                    uploading -> "$displayName，上传中"
                    failed -> "$displayName，上传失败，点击重试"
                    else -> displayName
                }
            },
    ) {
        if (hasImage) {
            Image(
                painter = rememberAsyncImagePainter(source),
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        when {
            uploading || !hasImage -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (hasImage) Color(0x66000000) else Color(theme.surfaceMutedColor)),
                    contentAlignment = Alignment.Center,
                ) {
                    ChatAttachmentUploadSpinner(
                        color = if (hasImage) Color.White else Color(theme.placeholderColor),
                        size = 24.dp,
                    )
                }
            }
            failed -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x8A000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(theme.errorColor)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("!", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
        ChatAttachmentCloseButton(
            circleColor = Color(0x9E262B33),
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}

@Composable
private fun ComposerFileCard(
    part: MessagePart.Attachment,
    theme: ChatTheme,
    strings: ChatStrings,
    uploading: Boolean,
    failed: Boolean,
    errorMessage: String?,
    onRemove: () -> Unit,
    onTap: () -> Unit,
) {
    val ext = chatAttachmentExtensionLabel(part, strings.attachmentFallbackName)
    val extLower = ext.lowercase().takeUnless { it == "file" }.orEmpty()
    val sizeLabel = formatFileSize(part.sizeBytes)
    val metaText = when {
        uploading -> "上传中…"
        failed -> errorMessage?.takeIf { it.isNotBlank() } ?: "上传失败 · 点击重试"
        else -> listOf(extLower, sizeLabel).filter { it.isNotBlank() }.joinToString("  ")
            .ifBlank { ext.lowercase() }
    }
    val cardBg = if (theme.isDarkTheme) Color(theme.surfaceMutedColor) else Color(0xFFF2F3F5)
    val closeBg = if (theme.isDarkTheme) Color(0xFF4B5563) else Color(0xFFB8BDC7)
    Box(
        modifier = Modifier
            .size(width = COMPOSER_FILE_TILE_WIDTH, height = STRIP_TILE_HEIGHT)
            .clip(STRIP_TILE_SHAPE)
            .background(cardBg, STRIP_TILE_SHAPE)
            .border(
                width = if (failed) 1.dp else 0.5.dp,
                color = if (failed) Color(theme.errorColor) else Color(theme.borderColor).copy(alpha = 0.55f),
                shape = STRIP_TILE_SHAPE,
            )
            .clickable(onClick = onTap),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 30.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChatFileTypeBadge(
                extension = ext,
                uploading = uploading,
                failed = failed,
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = chatAttachmentDisplayName(part, strings.attachmentFallbackName),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(theme.incomingTextColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = metaText,
                    fontSize = 11.5.sp,
                    color = Color(if (failed) theme.errorColor else theme.placeholderColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ChatAttachmentCloseButton(
            circleColor = closeBg,
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 2.dp),
        )
    }
}
