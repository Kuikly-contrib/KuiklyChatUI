package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.animation.core.FastOutSlowInEasing
import com.tencent.kuikly.compose.animation.core.animateFloatAsState
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.LiquidGlassStyle
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.interaction.collectIsPressedAsState
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.offset
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.draw.scale
import com.tencent.kuikly.compose.ui.draw.shadow
import com.tencent.kuikly.compose.ui.geometry.CornerRadius
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.geometry.Size
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.Path
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.graphics.StrokeJoin
import com.tencent.kuikly.compose.ui.graphics.drawscope.Stroke
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.input.pointer.PointerEventPass
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

public data class ChatMessageActionTarget(
    val message: ChatMessage,
    val text: String,
    val touchXPx: Float,
    val touchYPx: Float,
    val bubbleLeftPx: Float,
    val bubbleTopPx: Float,
    val bubbleWidthPx: Float,
    val bubbleHeightPx: Float,
)

public data class ChatMessageActionPlacement(
    val touchXPx: Float,
    val touchYPx: Float,
    val bubbleLeftPx: Float,
    val bubbleTopPx: Float,
    val bubbleWidthPx: Float,
    val bubbleHeightPx: Float,
)

public data class ChatMessageActionItem(
    val id: String,
    val label: String,
    val icon: (@Composable (Color) -> Unit)? = null,
    val destructive: Boolean = false,
    val onClick: (ChatMessageActionTarget) -> Unit,
)

public class ChatSelectionCopyCardBounds(
    public val leftPx: Float,
    public val topPx: Float,
    public val rightPx: Float,
    public val bottomPx: Float,
) {
    public fun contains(x: Float, y: Float): Boolean = x in leftPx..rightPx && y in topPx..bottomPx
}

public fun placeChatMessageActionMenu(
    pressXPx: Float,
    pressYPx: Float,
    bubbleLeftInRootPx: Float,
    bubbleTopInRootPx: Float,
    bubbleWidthPx: Float,
    bubbleHeightPx: Float,
    containerOriginXPx: Float,
    containerOriginYPx: Float,
): ChatMessageActionPlacement {
    val bubbleLeft = bubbleLeftInRootPx - containerOriginXPx
    val bubbleTop = bubbleTopInRootPx - containerOriginYPx
    val fingerReady = pressXPx.isFinite() && pressYPx.isFinite()
    return ChatMessageActionPlacement(
        touchXPx = if (fingerReady) pressXPx else bubbleLeft + bubbleWidthPx / 2f,
        touchYPx = if (fingerReady) pressYPx else bubbleTop + bubbleHeightPx / 2f,
        bubbleLeftPx = bubbleLeft,
        bubbleTopPx = bubbleTop,
        bubbleWidthPx = bubbleWidthPx,
        bubbleHeightPx = bubbleHeightPx,
    )
}

public fun chatSelectionCopyCardBoundsPx(
    anchorXPx: Float,
    anchorTopPx: Float,
    anchorHeightPx: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    density: Float,
    topSafeInsetDp: Float = 0f,
): ChatSelectionCopyCardBounds {
    val safeDensity = density.coerceAtLeast(1f)
    val boxWidthDp = (containerWidthPx / safeDensity).coerceAtLeast(240f)
    val boxHeightDp = (containerHeightPx / safeDensity).coerceAtLeast(320f)
    val cardWidthDp = 72f
    val cardHeightDp = 58f
    val textInsetDp = 10f
    val gapDp = 2f
    val minTopDp = topSafeInsetDp.coerceAtLeast(0f) + 8f
    val maxTopDp = (boxHeightDp - cardHeightDp - 8f).coerceAtLeast(minTopDp)
    val centerXDp = anchorXPx / safeDensity
    val topDp = anchorTopPx / safeDensity
    val heightDp = (anchorHeightPx / safeDensity).coerceAtLeast(0f)
    val cardX = (centerXDp - cardWidthDp / 2f)
        .coerceIn(8f, (boxWidthDp - cardWidthDp - 8f).coerceAtLeast(8f))
    val aboveY = topDp + textInsetDp - cardHeightDp - gapDp
    val belowY = (topDp + heightDp + 22f).coerceIn(minTopDp, maxTopDp)
    val cardY = (if (aboveY in minTopDp..maxTopDp) aboveY else belowY).coerceIn(minTopDp, maxTopDp)
    val left = cardX * safeDensity
    val top = cardY * safeDensity
    return ChatSelectionCopyCardBounds(
        leftPx = left,
        topPx = top,
        rightPx = left + cardWidthDp * safeDensity,
        bottomPx = top + cardHeightDp * safeDensity,
    )
}

@Composable
public fun ChatMessageActionMenuOverlay(
    target: ChatMessageActionTarget,
    visible: Boolean,
    containerWidthPx: Float,
    containerHeightPx: Float,
    theme: ChatTheme = ChatTheme.Default,
    topSafeInsetDp: Float = 0f,
    enableLiquidGlass: Boolean = false,
    copyLabel: String = "复制",
    selectTextLabel: String = "选取文字",
    extraActions: List<ChatMessageActionItem> = emptyList(),
    onDismiss: () -> Unit,
    onHidden: () -> Unit,
    onCopyAll: (String) -> Unit,
    onSelectText: (ChatMessageActionTarget) -> Unit,
) {
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val boxWidthDp = (containerWidthPx / density).coerceAtLeast(240f)
    val boxHeightDp = (containerHeightPx / density).coerceAtLeast(320f)
    val presence = chatFloatingPresence(visible, onHidden)
    val inkColor = Color(theme.incomingTextColor)
    val lineColor = Color(theme.borderColor)
    val actions = remember(target, copyLabel, selectTextLabel, extraActions) {
        buildList {
            add(
                ChatMessageActionItem(
                    id = "copy",
                    label = copyLabel,
                    icon = { c -> ChatCopyMenuIcon(c, Modifier.size(16.dp)) },
                    onClick = { onCopyAll(it.text) },
                ),
            )
            if (selectTextLabel.isNotBlank()) {
                add(
                    ChatMessageActionItem(
                        id = "select",
                        label = selectTextLabel,
                        icon = { c -> ChatSelectTextMenuIcon(c, Modifier.size(16.dp)) },
                        onClick = onSelectText,
                    ),
                )
            }
            addAll(extraActions)
        }
    }

    val menuWidthDp = if (actions.size == 1 && extraActions.isEmpty()) 104f else 156f
    val menuHeightDp = actions.size * 44f + (actions.size - 1) * 0.5f + 2f
    val fingerXDp = target.touchXPx / density
    val fingerYDp = target.touchYPx / density
    val minTopDp = topSafeInsetDp.coerceAtLeast(0f) + 12f
    val maxMenuTopDp = (boxHeightDp - menuHeightDp - 16f).coerceAtLeast(minTopDp)

    val menuX = (fingerXDp - menuWidthDp / 2f).coerceIn(12f, (boxWidthDp - menuWidthDp - 12f).coerceAtLeast(12f))
    val aboveMenuY = fingerYDp - menuHeightDp - 14f
    val menuY = if (aboveMenuY in minTopDp..maxMenuTopDp) {
        aboveMenuY
    } else {
        (fingerYDp + 18f).coerceIn(minTopDp, maxMenuTopDp)
    }

    val currentOnDismiss by rememberUpdatedState(onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(visible) {
                if (!visible) return@pointerInput
                val touchSlopSq = viewConfiguration.touchSlop * viewConfiguration.touchSlop
                awaitPointerEventScope {
                    var downX = 0f
                    var downY = 0f
                    var active = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.pressed) {
                            if (!active) {
                                downX = change.position.x
                                downY = change.position.y
                                active = true
                            } else {
                                val dx = change.position.x - downX
                                val dy = change.position.y - downY
                                if (dx * dx + dy * dy > touchSlopSq) {
                                    currentOnDismiss()
                                    active = false
                                }
                            }
                        } else {
                            active = false
                        }
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = visible,
                onClick = onDismiss,
            ),
    ) {
        val cardShape = RoundedCornerShape(14.dp)
        val glassEnabled = enableLiquidGlass && isChatLiquidGlassSupported()
        // Keep alpha & scale on an outer wrapper Box so iOS 26 KRVisualEffectView animates in sync
        // with the menu content during both open and close transitions.
        Box(
            modifier = Modifier
                .offset(x = menuX.dp, y = menuY.dp)
                .width(menuWidthDp.dp)
                .graphicsLayer {
                    val s = 0.92f + 0.08f * presence
                    alpha = presence
                    scaleX = s
                    scaleY = s
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(10.dp, cardShape)
                    .clip(cardShape)
                    .background(if (glassEnabled) Color.Transparent else Color(theme.composerColor), cardShape)
                    .chatLiquidGlass(
                        style = LiquidGlassStyle.REGULAR,
                        interactive = false,
                        enable = glassEnabled,
                    )
                    .border(1.dp, lineColor, cardShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                actions.forEachIndexed { index, item ->
                    if (index > 0) {
                        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(lineColor))
                    }
                    val rowColor = if (item.destructive) Color(theme.errorColor) else inkColor
                    ActionMenuRow(
                        label = item.label,
                        inkColor = rowColor,
                        pressedBg = Color(theme.surfaceMutedColor),
                        icon = { item.icon?.invoke(rowColor) },
                        onClick = {
                            item.onClick(target)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionMenuRow(
    label: String,
    inkColor: Color,
    pressedBg: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 90),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .scale(pressScale)
            .background(if (pressed) pressedBg else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(11.dp))
        Text(text = label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = inkColor)
    }
}
