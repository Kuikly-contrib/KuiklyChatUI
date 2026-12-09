package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.coil3.rememberAsyncImagePainter
import com.tencent.kuikly.compose.foundation.Canvas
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
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.layout.ContentScale
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

private val STRIP_THUMB_SIZE = 64.dp
private val GALLERY_SINGLE_SIZE = 96.dp
private val GALLERY_DOUBLE_SIZE = 88.dp
private val GALLERY_GRID_SIZE = 76.dp
private val FILE_TILE_WIDTH = 206.dp
private val ATTACHMENT_GAP = 6.dp
private val MAX_ROW_WIDTH = 240.dp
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
 * and adaptive 1/2/grid gallery + file cards inside message bubbles ([onRemove] == null).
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
) {
    if (attachments.isEmpty()) return
    if (onRemove == null) {
        val imageCount = attachments.count { isChatImageAttachment(it) || it.id in pendingIds }
        val galleryTileSize = when (imageCount) {
            1 -> GALLERY_SINGLE_SIZE
            2 -> GALLERY_DOUBLE_SIZE
            else -> GALLERY_GRID_SIZE
        }
        val rows = buildList {
            var current = mutableListOf<MessagePart.Attachment>()
            var currentWidth = 0.dp
            attachments.forEach { part ->
                val isTile = isChatImageAttachment(part) || part.id in pendingIds
                val itemWidth = if (isTile) galleryTileSize else FILE_TILE_WIDTH
                val nextWidth = if (current.isEmpty()) itemWidth else currentWidth + ATTACHMENT_GAP + itemWidth
                if (current.isNotEmpty() && nextWidth > MAX_ROW_WIDTH) {
                    add(current.toList())
                    current = mutableListOf(part)
                    currentWidth = itemWidth
                } else {
                    current.add(part)
                    currentWidth = nextWidth
                }
            }
            if (current.isNotEmpty()) add(current.toList())
        }
        Column(verticalArrangement = Arrangement.spacedBy(ATTACHMENT_GAP)) {
            rows.forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(ATTACHMENT_GAP)) {
                    rowItems.forEach { part ->
                        when {
                            isChatImageAttachment(part) ->
                                FilmstripImageTile(part, theme, strings, onOpen, galleryTileSize, uploading)
                            part.id in pendingIds ->
                                FilmstripPendingTile(theme, galleryTileSize) { onOpen?.invoke(part.id) }
                            else ->
                                FilmstripFileTile(part, theme, strings, onOpen)
                        }
                    }
                }
            }
        }
        return
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth().height(80.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(attachments, key = { it.id }) { part ->
            val isImage = isChatImageAttachment(part)
            val cardWidth = if (isImage) STRIP_THUMB_SIZE else FILE_TILE_WIDTH
            Box(modifier = Modifier.size(width = cardWidth + 10.dp, height = STRIP_THUMB_SIZE + 8.dp)) {
                Box(modifier = Modifier.align(Alignment.BottomStart)) {
                    if (isImage) {
                        FilmstripImageTile(part, theme, strings, onOpen, STRIP_THUMB_SIZE, uploading)
                    } else {
                        FilmstripFileTile(part, theme, strings, onOpen)
                    }
                }
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).size(36.dp).clip(CircleShape)
                        .clickable(onClickLabel = "remove attachment") { onRemove(part.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier.size(24.dp).clip(CircleShape)
                            .background(Color(0xCC17201D))
                            .border(1.5.dp, Color(theme.composerColor), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        CloseCrossMark(color = Color.White, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmstripImageTile(
    part: MessagePart.Attachment,
    theme: ChatTheme,
    strings: ChatStrings,
    onOpen: ((String) -> Unit)?,
    tileSize: Dp,
    uploading: Boolean,
) {
    val shape = RoundedCornerShape(10.dp)
    val source = resolveChatAttachmentImageSource(part)
    val hasImage = source.isNotBlank()
    Box(
        modifier = Modifier
            .size(tileSize)
            .clip(shape)
            .background(Color(theme.surfaceMutedColor))
            .border(1.dp, Color(theme.borderColor), shape)
            .clickable(enabled = onOpen != null && !uploading && hasImage) { onOpen?.invoke(part.id) },
    ) {
        if (hasImage) {
            Image(
                painter = rememberAsyncImagePainter(source),
                contentDescription = chatAttachmentDisplayName(part, strings.attachmentFallbackName),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (uploading || !hasImage) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(if (hasImage) Color(0x66000000) else Color(theme.surfaceMutedColor)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (uploading) "…" else strings.loading,
                    fontSize = 11.sp,
                    color = if (hasImage) Color.White else Color(theme.placeholderColor),
                )
            }
        }
    }
}

@Composable
private fun FilmstripPendingTile(
    theme: ChatTheme,
    tileSize: Dp,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier.size(tileSize).clip(shape)
            .background(Color(theme.surfaceMutedColor))
            .border(1.dp, Color(theme.borderColor), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("…", fontSize = 14.sp, color = Color(theme.placeholderColor))
    }
}

@Composable
private fun FilmstripFileTile(
    part: MessagePart.Attachment,
    theme: ChatTheme,
    strings: ChatStrings,
    onOpen: ((String) -> Unit)?,
) {
    val shape = RoundedCornerShape(10.dp)
    val ext = chatAttachmentExtensionLabel(part, strings.attachmentFallbackName)
    val sizeLabel = formatFileSize(part.sizeBytes)
    Row(
        modifier = Modifier
            .size(width = FILE_TILE_WIDTH, height = STRIP_THUMB_SIZE)
            .clip(shape)
            .background(Color(theme.composerColor))
            .border(1.dp, Color(theme.borderColor), shape)
            .clickable(enabled = onOpen != null) { onOpen?.invoke(part.id) }
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(38.dp)
                .background(Color(theme.surfaceMutedColor), RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(ext.take(4), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(theme.inkSoftColor))
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = chatAttachmentDisplayName(part, strings.attachmentFallbackName),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(theme.incomingTextColor),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (sizeLabel.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(sizeLabel, fontSize = 10.sp, color = Color(theme.placeholderColor), maxLines = 1)
            }
        }
    }
}

@Composable
private fun CloseCrossMark(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()
        drawLine(color, Offset(w * 0.2f, h * 0.2f), Offset(w * 0.8f, h * 0.8f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.8f, h * 0.2f), Offset(w * 0.2f, h * 0.8f), stroke, StrokeCap.Round)
    }
}
