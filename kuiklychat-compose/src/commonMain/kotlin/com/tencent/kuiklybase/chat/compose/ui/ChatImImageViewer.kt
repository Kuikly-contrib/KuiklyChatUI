package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.gestures.detectTapGestures
import com.tencent.kuikly.compose.foundation.gestures.detectTransformGestures
import com.tencent.kuikly.compose.foundation.gestures.detectVerticalDragGestures
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.lazy.LazyRow
import com.tencent.kuikly.compose.foundation.lazy.itemsIndexed
import com.tencent.kuikly.compose.foundation.lazy.rememberLazyListState
import com.tencent.kuikly.compose.foundation.pager.HorizontalPager
import com.tencent.kuikly.compose.foundation.pager.rememberPagerState
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.layout.ContentScale
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.tencent.kuiklybase.chat.compose.core.ChatMediaContext
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

internal data class ChatImViewerRequest(val images: List<Pair<ChatMessage, MessagePart.Attachment>>, val startIndex: Int)

/** Every visible image in the conversation, opened at [attachment]. */
internal fun imageViewerRequest(
    messages: List<ChatMessage>,
    message: ChatMessage,
    attachment: MessagePart.Attachment,
): ChatImViewerRequest {
    val images = messages.filterNot { it.isDeleted }.flatMap { item ->
        item.parts.filterIsInstance<MessagePart.Attachment>().filter { isImageMimeType(it.mimeType) }.map { item to it }
    }.distinctBy { it.second.id }
    val index = images.indexOfFirst { it.second.id == attachment.id }
    return if (index < 0) ChatImViewerRequest(listOf(message to attachment), 0) else ChatImViewerRequest(images, index)
}

@Composable
internal fun ChatImImageViewer(
    request: ChatImViewerRequest,
    theme: ChatTheme,
    strings: ChatImStrings,
    mediaConfig: ChatMediaConfig,
    imageContent: (@Composable (String, String?, Modifier) -> Unit)?,
    topInsetDp: Float,
    onSave: ((ChatMessage, MessagePart.Attachment) -> Unit)? = null,
    onForward: ((ChatMessage, MessagePart.Attachment) -> Unit)? = null,
    onClose: () -> Unit,
) {
    val runtime = rememberChatMediaRuntime(mediaConfig)
    val pager = rememberPagerState(initialPage = request.startIndex) { request.images.size }
    val thumbListState = rememberLazyListState(initialFirstVisibleItemIndex = request.startIndex)
    val scope = rememberCoroutineScope()
    var chromeVisible by remember { mutableStateOf(true) }
    var dragDismissY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(pager.currentPage) {
        if (request.images.size > 1) {
            thumbListState.animateScrollToItem(pager.currentPage)
        }
    }

    val dismissProgress = (abs(dragDismissY) / DISMISS_DISTANCE_PX).coerceIn(0f, 1f)
    val backdropAlpha = (1f - dismissProgress * 0.65f).coerceIn(0.25f, 1f)
    val dismissScale = (1f - dismissProgress * 0.25f).coerceIn(0.75f, 1f)

    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = backdropAlpha))
            .pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent() }
            },
    ) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), key = { request.images[it].second.id }) { page ->
            val (message, attachment) = request.images[page]
            var scale by remember(attachment.id) { mutableFloatStateOf(1f) }
            var offsetX by remember(attachment.id) { mutableFloatStateOf(0f) }
            var offsetY by remember(attachment.id) { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(attachment.id) {
                        detectTapGestures(
                            onTap = { chromeVisible = !chromeVisible },
                            onDoubleTap = {
                                if (scale > 1.1f) {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    scale = 2.5f
                                }
                            },
                        )
                    }
                    .pointerInput(attachment.id, scale <= 1.05f) {
                        if (scale <= 1.05f) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (abs(dragDismissY) >= DISMISS_THRESHOLD_PX) {
                                        onClose()
                                    }
                                    dragDismissY = 0f
                                },
                                onDragCancel = { dragDismissY = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    dragDismissY += dragAmount
                                },
                            )
                        }
                    }
                    .pointerInput(attachment.id) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            if (nextScale > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val activeScale = if (scale <= 1.05f) scale * dismissScale else scale
                val activeOffsetY = if (scale <= 1.05f) dragDismissY else offsetY
                ChatImage(
                    mediaContext = ChatMediaContext.AttachmentPreview(message, attachment, attachment.uri.trim()),
                    contentDescription = attachment.name.ifEmpty { null },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = activeScale,
                            scaleY = activeScale,
                            translationX = offsetX,
                            translationY = activeOffsetY,
                        ),
                    theme = theme,
                    strings = ChatStrings.Default,
                    imageContent = imageContent,
                    mediaRuntime = runtime,
                    contentScale = ContentScale.Fit,
                    errorContent = { ChatImageErrorPlaceholder(theme, ChatStrings.Default) },
                )
            }
        }
        if (chromeVisible && dismissProgress < 0.1f) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(top = topInsetDp.dp + 8.dp, start = 8.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChatPressableText(enabled = true, onClick = onClose, onClickLabel = strings.cancel,
                        modifier = Modifier.heightIn(min = 44.dp)) { _ ->
                        Text("✕", color = Color.White, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 12.dp))
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        if (request.images.size > 1) {
                            Text((pager.currentPage + 1).toString() + " / " + request.images.size,
                                color = Color.White, fontSize = theme.smallFontSize.sp)
                        }
                    }
                }
                Box(Modifier.weight(1f)) {}
                if (onSave != null || onForward != null) {
                    val (currentMsg, currentAtt) = request.images[pager.currentPage.coerceIn(0, request.images.lastIndex)]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    ) {
                        onForward?.let { forward ->
                            ViewerActionChip(strings.forward) { forward(currentMsg, currentAtt) }
                        }
                        onSave?.let { save ->
                            ViewerActionChip(strings.save) { save(currentMsg, currentAtt) }
                        }
                    }
                }
                if (request.images.size > 1) {
                    LazyRow(
                        state = thumbListState,
                        modifier = Modifier.fillMaxWidth().background(Color(0x66000000)).padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(request.images, key = { _, pair -> pair.second.id }) { idx, (msg, att) ->
                            val selected = idx == pager.currentPage
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .then(
                                        if (selected) Modifier.border(2.dp, Color(theme.accentColor), RoundedCornerShape(6.dp))
                                        else Modifier
                                    )
                                    .clickable { scope.launch { pager.animateScrollToPage(idx) } },
                            ) {
                                ChatImage(
                                    mediaContext = ChatMediaContext.AttachmentPreview(msg, att, attachmentDisplaySource(att)),
                                    contentDescription = att.name.ifEmpty { null },
                                    modifier = Modifier.fillMaxSize(),
                                    theme = theme,
                                    strings = ChatStrings.Default,
                                    imageContent = imageContent,
                                    mediaRuntime = runtime,
                                    contentScale = ContentScale.Crop,
                                    errorContent = {},
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val DISMISS_THRESHOLD_PX = 140f
private const val DISMISS_DISTANCE_PX = 360f

@Composable
private fun ViewerActionChip(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = Color.White,
        fontSize = 14.sp,
        modifier = Modifier
            .background(Color(0x99000000), RoundedCornerShape(16.dp))
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

