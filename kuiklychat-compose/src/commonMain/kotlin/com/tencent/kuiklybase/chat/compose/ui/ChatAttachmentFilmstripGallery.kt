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
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.layout.ContentScale
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

private val GALLERY_TILE_SHAPE = RoundedCornerShape(12.dp)
private val GALLERY_SINGLE_SIZE = 96.dp
private val GALLERY_DOUBLE_SIZE = 88.dp
private val GALLERY_GRID_SIZE = 76.dp
private val BUBBLE_FILE_TILE_WIDTH = 216.dp
private val BUBBLE_FILE_TILE_HEIGHT = 64.dp
private val ATTACHMENT_GAP = 6.dp
private val MAX_ROW_WIDTH = 240.dp

@Composable
internal fun BubbleAttachmentGallery(
    attachments: List<MessagePart.Attachment>,
    theme: ChatTheme,
    strings: ChatStrings,
    onOpen: ((String) -> Unit)?,
    uploading: Boolean,
    pendingIds: Set<String>,
) {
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
            val itemWidth = if (isTile) galleryTileSize else BUBBLE_FILE_TILE_WIDTH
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
                            BubbleImageTile(part, theme, strings, onOpen, galleryTileSize, uploading)
                        part.id in pendingIds ->
                            BubblePendingTile(theme, galleryTileSize) { onOpen?.invoke(part.id) }
                        else ->
                            BubbleFileCard(part, theme, strings, onOpen, uploading)
                    }
                }
            }
        }
    }
}

@Composable
private fun BubbleImageTile(
    part: MessagePart.Attachment,
    theme: ChatTheme,
    strings: ChatStrings,
    onOpen: ((String) -> Unit)?,
    tileSize: Dp,
    uploading: Boolean,
) {
    val source = resolveChatAttachmentImageSource(part)
    val hasImage = source.isNotBlank()
    Box(
        modifier = Modifier
            .size(tileSize)
            .clip(GALLERY_TILE_SHAPE)
            .background(Color(theme.surfaceMutedColor))
            .border(0.5.dp, Color(theme.borderColor).copy(alpha = 0.65f), GALLERY_TILE_SHAPE)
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
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (hasImage) Color(0x66000000) else Color(theme.surfaceMutedColor)),
                contentAlignment = Alignment.Center,
            ) {
                ChatAttachmentUploadSpinner(
                    color = if (hasImage) Color.White else Color(theme.placeholderColor),
                    size = 22.dp,
                )
            }
        }
    }
}

@Composable
private fun BubblePendingTile(
    theme: ChatTheme,
    tileSize: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(tileSize)
            .clip(GALLERY_TILE_SHAPE)
            .background(Color(theme.surfaceMutedColor))
            .border(0.5.dp, Color(theme.borderColor).copy(alpha = 0.65f), GALLERY_TILE_SHAPE)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ChatAttachmentUploadSpinner(color = Color(theme.placeholderColor), size = 20.dp)
    }
}

@Composable
private fun BubbleFileCard(
    part: MessagePart.Attachment,
    theme: ChatTheme,
    strings: ChatStrings,
    onOpen: ((String) -> Unit)?,
    uploading: Boolean,
) {
    val ext = chatAttachmentExtensionLabel(part, strings.attachmentFallbackName)
    val extLower = ext.lowercase().takeUnless { it == "file" }.orEmpty()
    val sizeLabel = formatFileSize(part.sizeBytes)
    val metaText = if (uploading) {
        "上传中…"
    } else {
        listOf(extLower, sizeLabel).filter { it.isNotBlank() }.joinToString("  ")
    }
    Row(
        modifier = Modifier
            .size(width = BUBBLE_FILE_TILE_WIDTH, height = BUBBLE_FILE_TILE_HEIGHT)
            .clip(GALLERY_TILE_SHAPE)
            .background(Color(theme.composerColor), GALLERY_TILE_SHAPE)
            .border(0.5.dp, Color(theme.borderColor), GALLERY_TILE_SHAPE)
            .clickable(enabled = onOpen != null) { onOpen?.invoke(part.id) }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatFileTypeBadge(
            extension = ext,
            uploading = uploading,
            failed = false,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = chatAttachmentDisplayName(part, strings.attachmentFallbackName),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Color(theme.incomingTextColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (metaText.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = metaText,
                    fontSize = 11.sp,
                    color = Color(theme.placeholderColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
