package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.tencent.kuikly.compose.extension.MakeKuiklyComposeNode
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.gestures.awaitEachGesture
import com.tencent.kuikly.compose.foundation.gestures.awaitFirstDown
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.offset
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.widthIn
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.draw.shadow
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.input.pointer.PointerEventPass
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.IntOffset
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.core.base.Color as KuiklyColor
import com.tencent.kuikly.core.views.BlurView
import kotlinx.coroutines.flow.drop
import kotlin.math.roundToInt
import com.tencent.kuiklybase.chat.compose.core.ChatImStrings
import com.tencent.kuiklybase.chat.compose.core.ChatMediaContext
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessagePart

/** Pinned message banner anchored at the top of the chat list. */
@Composable
internal fun ChatImPinnedBanner(
    pinnedMessages: List<ChatMessage>,
    theme: ChatTheme,
    strings: ChatImStrings,
    onJumpToMessage: (ChatMessage) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pinnedMessages.isEmpty()) return
    var activeIndex by remember(pinnedMessages.size) { mutableIntStateOf(pinnedMessages.lastIndex) }
    val safeIndex = activeIndex.coerceIn(0, pinnedMessages.lastIndex)
    val current = pinnedMessages[safeIndex]
    val summary = imMessageSummary(current, strings)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(theme.composerColor))
            .clickable {
                onJumpToMessage(current)
                if (pinnedMessages.size > 1) {
                    activeIndex = (safeIndex + 1) % pinnedMessages.size
                }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .background(Color(theme.accentColor).copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = if (pinnedMessages.size > 1) strings.pinnedBannerCount(pinnedMessages.size) else strings.pinned,
                color = Color(theme.accentColor),
                fontSize = theme.smallFontSize.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Text(
            text = summary,
            color = Color(theme.incomingTextColor),
            fontSize = theme.smallFontSize.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Floating pill to jump directly to the first unread message. */
@Composable
internal fun ChatImUnreadJumpButton(
    unreadCount: Int,
    theme: ChatTheme,
    strings: ChatImStrings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = if (unreadCount > 0) strings.unreadJump(unreadCount) else strings.newMessages
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color(theme.composerColor), shape)
            .border(1.dp, Color(theme.borderColor), shape)
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "↑ $label",
            color = Color(theme.accentColor),
            fontSize = theme.smallFontSize.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** Bottom batch action bar shown during multi-select mode. */
@Composable
internal fun ChatImSelectionBar(
    selectedMessages: List<ChatMessage>,
    theme: ChatTheme,
    strings: ChatImStrings,
    onCopy: (() -> Unit)?,
    onForward: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasSelection = selectedMessages.isNotEmpty()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(theme.composerColor))
            .border(1.dp, Color(theme.borderColor)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = strings.selectedCount(selectedMessages.size),
                color = Color(theme.incomingTextColor),
                fontSize = theme.fontSize.sp,
                fontWeight = FontWeight.Medium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onCopy != null) {
                    SelectionActionText(strings.copy, enabled = hasSelection, color = theme.accentColor, theme = theme, onClick = onCopy)
                }
                if (onForward != null) {
                    SelectionActionText(strings.forward, enabled = hasSelection, color = theme.accentColor, theme = theme, onClick = onForward)
                }
                if (onDelete != null) {
                    SelectionActionText(strings.delete, enabled = hasSelection, color = theme.errorColor, theme = theme, onClick = onDelete)
                }
                SelectionActionText(strings.cancel, enabled = true, color = theme.inkSoftColor, theme = theme, onClick = onCancel)
            }
        }
    }
}

@Composable
private fun SelectionActionText(
    label: String,
    enabled: Boolean,
    color: Long,
    theme: ChatTheme,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = Color(if (enabled) color else theme.placeholderColor),
        fontSize = theme.fontSize.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .then(if (enabled) Modifier.clickable(onClickLabel = label, onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
    )
}

@Composable
internal fun ChatImMenuBackdropAndPreview(
    message: ChatMessage,
    isMine: Boolean,
    anchor: ChatImMenuAnchor?,
    animProgress: Float,
    theme: ChatTheme,
    im: ChatImContext,
) {
    val p = animProgress.coerceIn(0f, 1f)
    MakeKuiklyComposeNode<BlurView>(
        factory = { BlurView() },
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = p },
        viewUpdate = { view ->
            view.getViewAttr().apply {
                // Android RenderEffect throws nativePtr is null if blurRadius is 0f.
                blurRadius(12f)
                borderRadius(0f)
                backgroundColor(
                    KuiklyColor(red255 = 0, green255 = 0, blue255 = 0, alpha01 = 0.24f),
                )
            }
        },
    )
    if (anchor == null) return
    val density = LocalDensity.current
    val anchorWidthDp = with(density) { anchor.width.toDp().coerceAtLeast(120.dp) }
    val anchorHeightDp = with(density) { anchor.height.toDp().coerceAtLeast(36.dp) }
    val shape = RoundedCornerShape(theme.bubbleRadius.dp)
    val scale = 0.98f + 0.03f * p
    val imagePart = message.parts
        .filterIsInstance<MessagePart.Attachment>()
        .firstOrNull { isImageMimeType(it.mimeType) }
    val mediaRuntime = im.mediaRuntime
    if (imagePart != null && mediaRuntime != null) {
        Box(
            modifier = Modifier
                .offset { IntOffset(anchor.x.roundToInt(), anchor.y.roundToInt()) }
                .size(anchorWidthDp, anchorHeightDp)
                .graphicsLayer {
                    alpha = p
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(10.dp, shape)
                .clip(shape),
        ) {
            ChatImage(
                mediaContext = ChatMediaContext.AttachmentPreview(
                    message = message,
                    attachment = imagePart,
                    source = attachmentDisplaySource(imagePart),
                ),
                contentDescription = imagePart.name.ifEmpty { null },
                modifier = Modifier.fillMaxSize(),
                theme = theme,
                strings = ChatStrings.Default,
                imageContent = im.imageContent,
                mediaRuntime = mediaRuntime,
                errorContent = {},
            )
        }
        return
    }
    val bubbleColor = Color(if (isMine) theme.outgoingBubbleColor else theme.incomingBubbleColor)
    val textColor = Color(if (isMine) theme.outgoingTextColor else theme.incomingTextColor)
    val previewText = message.text.ifBlank { imMessageSummary(message, im.strings) }
    Box(
        modifier = Modifier
            .offset { IntOffset(anchor.x.roundToInt(), anchor.y.roundToInt()) }
            .widthIn(min = anchorWidthDp, max = anchorWidthDp)
            .graphicsLayer {
                alpha = p
                scaleX = scale
                scaleY = scale
            }
            .shadow(10.dp, shape)
            .clip(shape)
            .background(bubbleColor, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = previewText,
            color = textColor,
            fontSize = theme.fontSize.sp,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun DismissImMenuOnScroll(listState: LazyListState, ui: ChatImUiState) {
    val menuOpen = ui.menuMessage != null
    LaunchedEffect(listState, menuOpen) {
        if (!menuOpen) return@LaunchedEffect
        snapshotFlow {
            Triple(
                listState.isScrollInProgress,
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
            )
        }.drop(1).collect {
            ui.menuMessage = null
            ui.menuAnchor = null
        }
    }
}

internal fun Modifier.dismissOnBackdropTouchOrDrag(onDismiss: () -> Unit): Modifier =
    pointerInput(onDismiss) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
            val touchSlop = viewConfiguration.touchSlop
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) break
                if (!change.pressed) {
                    onDismiss()
                    break
                }
                if ((change.position - down.position).getDistance() > touchSlop) {
                    onDismiss()
                    break
                }
            }
        }
    }
