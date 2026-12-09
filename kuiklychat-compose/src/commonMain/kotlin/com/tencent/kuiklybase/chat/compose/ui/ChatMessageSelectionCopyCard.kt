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
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.interaction.collectIsPressedAsState
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.offset
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.alpha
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
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

@Composable
public fun ChatSelectionCopyBubbleCard(
    anchorXPx: Float,
    anchorTopPx: Float,
    anchorHeightPx: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    visible: Boolean,
    theme: ChatTheme = ChatTheme.Default,
    topSafeInsetDp: Float = 0f,
    copyLabel: String = "复制",
    onHidden: () -> Unit,
    onCopySelection: () -> Unit,
) {
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val presence = chatFloatingPresence(visible, onHidden)
    val cardBounds = chatSelectionCopyCardBoundsPx(
        anchorXPx = anchorXPx,
        anchorTopPx = anchorTopPx,
        anchorHeightPx = anchorHeightPx,
        containerWidthPx = containerWidthPx,
        containerHeightPx = containerHeightPx,
        density = density,
        topSafeInsetDp = topSafeInsetDp,
    )
    val cardX = cardBounds.leftPx / density
    val cardY = cardBounds.topPx / density
    val cardWidthDp = (cardBounds.rightPx - cardBounds.leftPx) / density
    val cardHeightDp = (cardBounds.bottomPx - cardBounds.topPx) / density
    val cardShape = RoundedCornerShape(14.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 90),
    )
    val inkColor = Color(theme.incomingTextColor)

    Column(
        modifier = Modifier
            .offset(x = cardX.dp, y = cardY.dp)
            .size(cardWidthDp.dp, cardHeightDp.dp)
            .alpha(presence)
            .scale((0.92f + 0.08f * presence) * pressScale)
            .shadow(10.dp, cardShape)
            .clip(cardShape)
            .background(Color(if (pressed) theme.surfaceMutedColor else theme.composerColor))
            .border(1.dp, Color(theme.borderColor), cardShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onCopySelection),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ChatCopyMenuIcon(inkColor, Modifier.size(18.dp))
        Spacer(Modifier.height(3.dp))
        Text(text = copyLabel, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = inkColor)
    }
}

@Composable
public fun ChatCopyToastPill(
    text: String,
    modifier: Modifier = Modifier,
    theme: ChatTheme = ChatTheme.Default,
) {
    val pillShape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .shadow(6.dp, pillShape)
            .clip(pillShape)
            .background(Color(theme.incomingTextColor).copy(alpha = 0.90f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Color(theme.accentForegroundColor),
        )
    }
}

@Composable
internal fun chatFloatingPresence(visible: Boolean, onHidden: () -> Unit): Float {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val shown = entered && visible
    val currentVisible by rememberUpdatedState(visible)
    val currentHidden by rememberUpdatedState(onHidden)
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        finishedListener = { value ->
            if (!currentVisible && value <= 0.01f) {
                currentHidden()
            }
        },
    )
    return progress
}

@Composable
public fun ChatCopyMenuIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 1.9f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(9f * sx, 9f * sy),
            size = Size(11f * sx, 11f * sy),
            cornerRadius = CornerRadius(2f * sx, 2f * sy),
            style = stroke,
        )
        drawPath(
            Path().apply {
                moveTo(5f * sx, 15f * sy)
                lineTo(4f * sx, 15f * sy)
                lineTo(4f * sx, 4f * sy)
                lineTo(15f * sx, 4f * sy)
                lineTo(15f * sx, 5f * sy)
            },
            color = color,
            style = stroke,
        )
    }
}

@Composable
public fun ChatSelectTextMenuIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 1.9f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(5f * sx, 5f * sy),
            size = Size(14f * sx, 14f * sy),
            cornerRadius = CornerRadius(1.5f * sx, 1.5f * sy),
            style = stroke,
        )
        drawLine(color, Offset(5f * sx, 3f * sy), Offset(5f * sx, 5f * sy), strokeWidth = 1.9f * sx)
        drawLine(color, Offset(3f * sx, 5f * sy), Offset(5f * sx, 5f * sy), strokeWidth = 1.9f * sx)
        drawLine(color, Offset(19f * sx, 19f * sy), Offset(21f * sx, 19f * sy), strokeWidth = 1.9f * sx)
        drawLine(color, Offset(19f * sx, 19f * sy), Offset(19f * sx, 21f * sy), strokeWidth = 1.9f * sx)
    }
}
