package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.gestures.awaitEachGesture
import com.tencent.kuikly.compose.foundation.gestures.awaitFirstDown
import com.tencent.kuikly.compose.foundation.gestures.detectTapGestures
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.Path
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.graphics.StrokeJoin
import com.tencent.kuikly.compose.ui.graphics.drawscope.Stroke
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.input.pointer.PointerEventPass
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.unit.dp
import kotlin.math.abs
import com.tencent.kuikly.compose.ui.layout.LayoutCoordinates
import com.tencent.kuikly.compose.ui.layout.boundsInRoot
import com.tencent.kuikly.compose.ui.layout.onGloballyPositioned
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuiklybase.chat.compose.core.ChatMessage

/** Bubble bounds in window coordinates for context-menu anchoring (aligns with legacy long-press). */
internal data class MessagePressBounds(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
)

internal class MessageCoordsRef {
    var value: LayoutCoordinates? = null
}

internal fun messageLongPressEnabled(callbacks: ChatCallbacks): Boolean =
    callbacks.onMessageLongPress != null || callbacks.onMessageLongPressWithPosition != null

internal fun dispatchMessageLongPress(
    message: ChatMessage,
    callbacks: ChatCallbacks,
    bounds: MessagePressBounds?,
) {
    val withPosition = callbacks.onMessageLongPressWithPosition
    if (withPosition != null && bounds != null) {
        withPosition.invoke(message, bounds.x, bounds.y, bounds.width, bounds.height)
    } else {
        callbacks.onMessageLongPress?.invoke(message)
    }
}

/**
 * Tap and long-press on a message bubble (Flyer `onMessageTap` / `onMessageLongPress`).
 *
 * When [onTap] is null, only long-press is registered (when [enableLongPress] is true).
 * Attachment nodes pass their own [onTap] and should set [enableLongPress] to false so the
 * parent bubble receives a single long-press for the whole message.
 */
@Composable
internal fun Modifier.chatMessageGestures(
    message: ChatMessage,
    callbacks: ChatCallbacks,
    onTap: (() -> Unit)?,
    enableLongPress: Boolean = true,
    accessibilityLabel: String? = null,
): Modifier {
    val longPress = enableLongPress && messageLongPressEnabled(callbacks)
    if (onTap == null && !longPress && accessibilityLabel == null) {
        return this
    }
    val trackBounds = longPress && callbacks.onMessageLongPressWithPosition != null
    val coordsRef = remember(message.id) { MessageCoordsRef() }
    val latestMessage by rememberUpdatedState(message)
    val latestCallbacks by rememberUpdatedState(callbacks)
    val latestOnTap by rememberUpdatedState(onTap)
    return this
        .then(
            if (accessibilityLabel != null) {
                Modifier.semantics { contentDescription = accessibilityLabel }
            } else {
                Modifier
            },
        )
        .then(
            if (trackBounds) {
                Modifier.onGloballyPositioned { coordinates ->
                    coordsRef.value = coordinates
                }
            } else {
                Modifier
            },
        )
        .pointerInput(
            message.id,
            longPress,
        ) {
            detectTapGestures(
                onTap = { latestOnTap?.invoke() },
                onLongPress = if (longPress) {
                    { pressOffset ->
                        val coords = coordsRef.value
                        val resolvedBounds = if (coords != null && coords.isAttached) {
                            val rect = coords.boundsInRoot()
                            if (rect.width > 0f || rect.height > 0f) {
                                MessagePressBounds(rect.left, rect.top, rect.width, rect.height)
                            } else {
                                val rootTap = coords.localToRoot(pressOffset)
                                MessagePressBounds(rootTap.x, rootTap.y, 1f, 1f)
                            }
                        } else {
                            null
                        }
                        dispatchMessageLongPress(latestMessage, latestCallbacks, resolvedBounds)
                    }
                } else {
                    null
                },
            )
        }
}

/**
 * Right-swipe gesture on [PointerEventPass.Initial] so child clickables and text selection
 * containers never swallow horizontal reply swipes on any message type.
 */
internal fun Modifier.swipeToReplyGesture(
    key: Any,
    enabled: Boolean,
    triggerPx: Float,
    maxOffsetPx: Float,
    onOffsetChange: (Float) -> Unit,
    onTriggerReply: () -> Unit,
): Modifier {
    if (!enabled) return this
    return pointerInput(key, triggerPx, maxOffsetPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val touchSlop = viewConfiguration.touchSlop
            var totalDx = 0f
            var totalDy = 0f
            var currentOffset = 0f
            var draggingRight = false
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                    if (draggingRight) {
                        if (currentOffset >= triggerPx) onTriggerReply()
                        onOffsetChange(0f)
                        change.consume()
                    }
                    break
                }
                val delta = change.position - change.previousPosition
                totalDx += delta.x
                totalDy += delta.y
                if (!draggingRight) {
                    if (abs(totalDy) > touchSlop * 1.5f && abs(totalDy) > abs(totalDx) * 1.2f) break
                    if (totalDx < -touchSlop) break
                    if (totalDx > touchSlop && totalDx > abs(totalDy)) {
                        draggingRight = true
                        currentOffset = (totalDx - touchSlop).coerceIn(0f, maxOffsetPx)
                        onOffsetChange(currentOffset)
                        change.consume()
                    }
                } else {
                    currentOffset = (currentOffset + delta.x).coerceIn(0f, maxOffsetPx)
                    onOffsetChange(currentOffset)
                    change.consume()
                }
            }
            if (draggingRight) onOffsetChange(0f)
        }
    }
}

@Composable
internal fun SwipeReplyIndicator(
    offsetX: Float,
    triggerPx: Float,
    accentColor: Color,
    surfaceColor: Color,
    modifier: Modifier = Modifier,
) {
    if (offsetX <= 6f) return
    val progress = ((offsetX - 6f) / (triggerPx - 6f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val scale = 0.65f + 0.35f * progress
    Box(
        modifier = modifier
            .size(28.dp)
            .graphicsLayer {
                alpha = progress
                scaleX = scale
                scaleY = scale
            }
            .background(surfaceColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            val sx = size.width / 24f
            val sy = size.height / 24f
            val stroke = Stroke(width = 2.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(
                Path().apply {
                    moveTo(9f * sx, 14f * sy)
                    lineTo(4f * sx, 9f * sy)
                    lineTo(9f * sx, 4f * sy)
                },
                accentColor,
                style = stroke,
            )
            drawPath(
                Path().apply {
                    moveTo(20f * sx, 20f * sy)
                    lineTo(20f * sx, 13f * sy)
                    quadraticBezierTo(20f * sx, 9f * sy, 16f * sx, 9f * sy)
                    lineTo(4f * sx, 9f * sy)
                },
                accentColor,
                style = stroke,
            )
        }
    }
}
