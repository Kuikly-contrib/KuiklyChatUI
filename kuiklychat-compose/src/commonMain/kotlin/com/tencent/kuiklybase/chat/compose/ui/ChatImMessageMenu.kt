package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.animation.core.Animatable
import com.tencent.kuikly.compose.animation.core.spring
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.BoxWithConstraints
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.offset
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.draw.shadow
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextAlign
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.IntOffset
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.MessageStatus

internal data class ChatImMenuEntry(val id: String, val label: String, val destructive: Boolean, val run: () -> Unit)

/** Menu entries in display order; entries without a host callback are omitted. */
internal fun chatImMenuEntries(
    message: ChatMessage,
    isMine: Boolean,
    im: ChatImContext,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onAskRecall: () -> Unit,
    onMultiSelect: (() -> Unit)? = null,
): List<ChatImMenuEntry> {
    val actions = im.actions
    val strings = im.strings
    val sent = message.status == MessageStatus.SENT
    val text = extractChatMessageCopyText(message)
    return buildList {
        if (sent) add(ChatImMenuEntry("reply", strings.reply, false, onReply))
        val copy = im.onCopy
        if (copy != null && text.isNotBlank()) add(ChatImMenuEntry("copy", strings.copy, false) { copy(text) })
        if (sent && isMine && text.isNotBlank() && actions.onEditMessage != null) {
            add(ChatImMenuEntry("edit", strings.edit, false, onEdit))
        }
        actions.onTogglePin?.takeIf { sent }?.let { pin ->
            add(ChatImMenuEntry("pin", if (message.isPinned) strings.unpin else strings.pin, false) { pin(message) })
        }
        actions.onForwardMessage?.takeIf { sent }?.let { forward ->
            add(ChatImMenuEntry("forward", strings.forward, false) { forward(message) })
        }
        if (im.enableMultiSelect && onMultiSelect != null) {
            add(ChatImMenuEntry("multiselect", strings.multiSelect, false, onMultiSelect))
        }
        actions.extraActions(message).forEach { extra ->
            add(ChatImMenuEntry(extra.id, extra.label, extra.isDestructive) { extra.onClick(message) })
        }
        if (sent && isMine && actions.onRecallMessage != null && actions.canRecall(message)) {
            add(ChatImMenuEntry("recall", strings.recall, true, onAskRecall))
        }
        actions.onDeleteMessage?.let { delete ->
            add(ChatImMenuEntry("delete", strings.delete, true) { delete(message) })
        }
    }
}

@Composable
internal fun ChatImMessageMenu(
    message: ChatMessage,
    isMine: Boolean,
    theme: ChatTheme,
    im: ChatImContext,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onMultiSelect: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var confirmRecall by remember(message.id) { mutableStateOf(false) }
    val title = imMessageSummary(message, im.strings)
    ChatBottomSheet(title = title, onClose = onDismiss, theme = theme, closeLabel = im.strings.cancel) {
        if (confirmRecall) {
            Text(im.strings.recallConfirm, color = Color(theme.inkSoftColor), fontSize = theme.fontSize.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            MenuRow(im.strings.recall, theme, destructive = true) {
                im.actions.onRecallMessage?.invoke(message)
                onDismiss()
            }
            MenuRow(im.strings.cancel, theme) { confirmRecall = false }
            return@ChatBottomSheet
        }
        val toggle = im.actions.onToggleReaction
        if (toggle != null && message.status == MessageStatus.SENT && im.actions.reactions.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                im.actions.reactions.distinct().take(MAX_QUICK_REACTIONS).forEach { emoji ->
                    val own = message.reactions.any { it.type == emoji && it.isOwnReaction }
                    ChatPressableText(enabled = true, onClick = {
                        toggle(message, emoji)
                        onDismiss()
                    }, onClickLabel = im.strings.reaction(emoji)) { _ ->
                        Box(
                            Modifier.size(44.dp).background(
                                if (own) Color(theme.accentColor).copy(alpha = 0.16f) else Color(theme.surfaceMutedColor),
                                CircleShape,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (emoji == "👍") {
                                ThumbsUpIcon(
                                    color = Color(if (own) theme.accentColor else theme.inkSoftColor),
                                    size = 20.dp,
                                    filled = own,
                                )
                            } else {
                                Text(emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
            }
        }
        val entries = chatImMenuEntries(message, isMine, im,
            onReply = onReply, onEdit = onEdit, onAskRecall = { confirmRecall = true }, onMultiSelect = onMultiSelect)
        Column(Modifier.fillMaxWidth()) {
            entries.forEach { entry ->
                MenuRow(entry.label, theme, entry.destructive) {
                    if (entry.id != "recall") onDismiss()
                    entry.run()
                }
            }
        }
        im.actions.menuFooterContent?.invoke(message, onDismiss)
    }
}

@Composable
private fun MenuRow(label: String, theme: ChatTheme, destructive: Boolean = false, onClick: () -> Unit) {
    ChatPressableText(enabled = true, onClick = onClick, onClickLabel = label,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { _ ->
        Text(label, fontSize = theme.fontSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = Color(if (destructive) theme.errorColor else theme.incomingTextColor),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp))
    }
}

private const val MAX_QUICK_REACTIONS = 6

@Composable
internal fun ChatImAnchoredMenu(
    message: ChatMessage,
    isMine: Boolean,
    anchor: ChatImMenuAnchor?,
    theme: ChatTheme,
    im: ChatImContext,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onMultiSelect: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var confirmRecall by remember(message.id) { mutableStateOf(false) }
    val anim = remember(message.id) { Animatable(0f) }
    LaunchedEffect(message.id) {
        anim.animateTo(1f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f))
    }
    val density = LocalDensity.current
    val toggle = im.actions.onToggleReaction
    val hasReactions = toggle != null && message.status == MessageStatus.SENT && im.actions.reactions.isNotEmpty()
    val entries = remember(message, isMine, im, onReply, onEdit, onMultiSelect) {
        chatImMenuEntries(
            message, isMine, im,
            onReply = onReply,
            onEdit = onEdit,
            onAskRecall = { confirmRecall = true },
            onMultiSelect = onMultiSelect,
        )
    }
    val columns = 4
    val actionRows = entries.chunked(columns)
    val cardWidthDp = 284.dp
    val estimatedHeightDp = if (confirmRecall) {
        140f
    } else {
        (if (hasReactions) 46f else 0f) + actionRows.size * 48f + 16f
    }
    val surfaceColor = Color(0xFF2B2D31)
    val dividerColor = Color(0x26FFFFFF)
    val labelColor = Color(0xFFF3F4F6)
    val destructiveColor = Color(0xFFFCA5A5)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .dismissOnBackdropTouchOrDrag(onDismiss),
    ) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val cardW = with(density) { cardWidthDp.toPx() }
        val cardH = with(density) { estimatedHeightDp.dp.toPx() }
        val margin = with(density) { 12.dp.toPx() }
        val gap = with(density) { 8.dp.toPx() }
        val validAnchor = anchor?.takeIf { it.width > 0f || it.height > 0f }
        val posX = if (validAnchor != null) {
            val preferred = if (isMine) validAnchor.x + validAnchor.width - cardW else validAnchor.x
            preferred.coerceIn(margin, (maxW - cardW - margin).coerceAtLeast(margin))
        } else {
            ((maxW - cardW) / 2f).coerceAtLeast(margin)
        }
        val posY = if (validAnchor != null) {
            val above = validAnchor.y - cardH - gap
            val below = validAnchor.y + validAnchor.height + gap
            when {
                above >= margin -> above
                below + cardH <= maxH - margin -> below.coerceAtLeast(margin)
                else -> (maxH - cardH - margin).coerceAtLeast(margin)
            }
        } else {
            (maxH - cardH) * 0.35f
        }
        val shape = RoundedCornerShape(14.dp)
        ChatImMenuBackdropAndPreview(
            message = message,
            isMine = isMine,
            anchor = validAnchor,
            animProgress = anim.value,
            theme = theme,
            im = im,
        )
        Column(
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .width(cardWidthDp)
                .graphicsLayer {
                    val p = anim.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.88f + 0.12f * p
                    scaleX = s
                    scaleY = s
                }
                .shadow(10.dp, shape)
                .clip(shape)
                .background(surfaceColor, shape)
                .border(0.5.dp, dividerColor, shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(vertical = 8.dp),
        ) {
            if (confirmRecall) {
                Text(
                    im.strings.recallConfirm,
                    color = Color(0xFFD1D5DB),
                    fontSize = theme.smallFontSize.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PopoverActionButton(
                        label = im.strings.cancel,
                        color = labelColor,
                        modifier = Modifier.weight(1f),
                    ) { confirmRecall = false }
                    PopoverActionButton(
                        label = im.strings.recall,
                        color = destructiveColor,
                        modifier = Modifier.weight(1f),
                    ) {
                        im.actions.onRecallMessage?.invoke(message)
                        onDismiss()
                    }
                }
            } else {
                if (hasReactions && toggle != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        im.actions.reactions.distinct().take(MAX_QUICK_REACTIONS).forEach { emoji ->
                            val own = message.reactions.any { it.type == emoji && it.isOwnReaction }
                            ChatPressableText(enabled = true, onClick = {
                                toggle(message, emoji)
                                onDismiss()
                            }, onClickLabel = im.strings.reaction(emoji)) { _ ->
                                Box(
                                    Modifier.size(34.dp).background(
                                        if (own) Color(0x38FFFFFF) else Color.Transparent,
                                        CircleShape,
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (emoji == "👍") {
                                        ThumbsUpIcon(
                                            color = Color.White,
                                            size = 18.dp,
                                            filled = own,
                                        )
                                    } else {
                                        Text(emoji, fontSize = 18.sp)
                                    }
                                }
                            }
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .height(0.5.dp)
                            .background(dividerColor),
                    )
                }
                actionRows.forEach { rowEntries ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                    ) {
                        rowEntries.forEach { entry ->
                            PopoverActionButton(
                                label = entry.label,
                                color = if (entry.destructive) destructiveColor else labelColor,
                                modifier = Modifier.weight(1f),
                            ) {
                                if (entry.id != "recall") onDismiss()
                                entry.run()
                            }
                        }
                        repeat(columns - rowEntries.size) {
                            Box(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopoverActionButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    ChatPressableText(
        enabled = true,
        onClick = onClick,
        onClickLabel = label,
        modifier = modifier.heightIn(min = 44.dp),
    ) { _ ->
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
        }
    }
}

