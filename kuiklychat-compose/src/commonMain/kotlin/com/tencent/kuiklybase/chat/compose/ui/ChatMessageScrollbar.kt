package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.tencent.kuikly.compose.animation.core.animateFloatAsState
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.offset
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.alpha
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.layout.onSizeChanged
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuikly.compose.ui.unit.IntOffset
import com.tencent.kuikly.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

internal data class ChatScrollbarVisibleItem(
    val index: Int,
    val offset: Int,
    val size: Int,
)

internal data class ChatScrollbarMetrics(
    val thumbTopPx: Float,
    val thumbHeightPx: Float,
    val progress: Float,
)

/**
 * Computes stable, strictly monotonic scrollbar metrics for variable-height chat timelines.
 *
 * - Thumb height depends only on [totalItemsCount], clamped between [minThumbHeightPx] and
 *   [maxThumbHeightPx], preventing thumb jitter when scrolling past tall assistant replies.
 * - Progress uses symmetric fractional-item units `scrolled / (scrolled + remaining)`,
 *   advancing strictly monotonically on every scrolled pixel from 0 at top to 1 at bottom.
 */
internal fun computeChatScrollbarMetrics(
    totalItemsCount: Int,
    viewportHeightPx: Int,
    visibleItems: List<ChatScrollbarVisibleItem>,
    trackHeightPx: Float,
    minThumbHeightPx: Float,
    maxThumbHeightPx: Float = minThumbHeightPx * 2.4f,
): ChatScrollbarMetrics? {
    if (totalItemsCount <= 0 || viewportHeightPx <= 0 || visibleItems.isEmpty() || trackHeightPx <= 0f) {
        return null
    }
    val first = visibleItems.first()
    val last = visibleItems.last()
    val fitsInViewport = first.index == 0 &&
        last.index >= totalItemsCount - 1 &&
        first.offset >= 0 &&
        last.offset + last.size <= viewportHeightPx + 1
    if (fitsInViewport) return null

    val firstScrolledFraction = ((-first.offset).coerceAtLeast(0).toFloat() / first.size.coerceAtLeast(1)).coerceIn(0f, 1f)
    val lastRemainingFraction = ((last.offset + last.size - viewportHeightPx).coerceAtLeast(0).toFloat() / last.size.coerceAtLeast(1)).coerceIn(0f, 1f)
    val scrolledUnits = (first.index.coerceAtLeast(0) + firstScrolledFraction).coerceAtLeast(0f)
    val remainingUnits = ((totalItemsCount - 1 - last.index).coerceAtLeast(0) + lastRemainingFraction).coerceAtLeast(0f)
    val totalScrollableUnits = scrolledUnits + remainingUnits
    if (totalScrollableUnits <= 0.0001f) return null

    val progress = (scrolledUnits / totalScrollableUnits).coerceIn(0f, 1f)
    val clampedMin = minThumbHeightPx.coerceAtMost(trackHeightPx)
    val clampedMax = maxThumbHeightPx.coerceIn(clampedMin, trackHeightPx)
    val thumbHeight = (trackHeightPx * (CHAT_SCROLLBAR_REFERENCE_VISIBLE_ITEMS / totalItemsCount.toFloat()))
        .coerceIn(clampedMin, clampedMax)
    val thumbTop = ((trackHeightPx - thumbHeight) * progress)
        .coerceIn(0f, (trackHeightPx - thumbHeight).coerceAtLeast(0f))
    return ChatScrollbarMetrics(
        thumbTopPx = thumbTop,
        thumbHeightPx = thumbHeight,
        progress = progress,
    )
}

/**
 * Lightweight right-edge scroll indicator built into [ChatMessageList].
 * Reads scroll offsets exclusively inside `Modifier.offset { ... }` so scrolling triggers zero recompositions.
 */
@Composable
internal fun ChatMessageScrollbar(
    listState: LazyListState,
    thumbColor: Color,
    modifier: Modifier = Modifier,
) {
    var visible by remember(listState) { mutableStateOf(false) }
    var trackHeightPx by remember(listState) { mutableStateOf(0f) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling) {
                    visible = true
                } else if (visible) {
                    delay(CHAT_SCROLLBAR_HIDE_DELAY_MS)
                    if (!listState.isScrollInProgress) {
                        visible = false
                    }
                }
            }
    }

    val barAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 100 else 260),
        label = "chatScrollbarAlpha",
    )

    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val minThumbPx = CHAT_SCROLLBAR_MIN_THUMB_HEIGHT_DP * density
    val maxThumbPx = CHAT_SCROLLBAR_MAX_THUMB_HEIGHT_DP * density

    val thumbHeightDp by remember(listState, trackHeightPx, minThumbPx, maxThumbPx) {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val viewport = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(0)
            val items = info.visibleItemsInfo
            if (total <= 0 || viewport <= 0 || items.isEmpty() || trackHeightPx <= 0f) {
                0f
            } else {
                val first = items.first()
                val last = items.last()
                val fits = first.index == 0 &&
                    last.index >= total - 1 &&
                    first.offset >= 0 &&
                    last.offset + last.size <= viewport + 1
                if (fits) {
                    0f
                } else {
                    val clampedMin = minThumbPx.coerceAtMost(trackHeightPx)
                    val clampedMax = maxThumbPx.coerceIn(clampedMin, trackHeightPx)
                    val heightPx = (trackHeightPx * (CHAT_SCROLLBAR_REFERENCE_VISIBLE_ITEMS / total.toFloat()))
                        .coerceIn(clampedMin, clampedMax)
                    heightPx / density
                }
            }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { size ->
                val next = size.height.toFloat()
                if (trackHeightPx != next) trackHeightPx = next
            }
            .alpha(barAlpha),
        contentAlignment = Alignment.TopEnd,
    ) {
        if (barAlpha > 0.01f && thumbHeightDp > 0f) {
            Box(
                modifier = Modifier
                    .offset {
                        val info = listState.layoutInfo
                        val viewport = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(0)
                        val visibleItems = info.visibleItemsInfo.map {
                            ChatScrollbarVisibleItem(index = it.index, offset = it.offset, size = it.size)
                        }
                        val metrics = computeChatScrollbarMetrics(
                            totalItemsCount = info.totalItemsCount,
                            viewportHeightPx = viewport,
                            visibleItems = visibleItems,
                            trackHeightPx = trackHeightPx,
                            minThumbHeightPx = minThumbPx,
                            maxThumbHeightPx = maxThumbPx,
                        )
                        IntOffset(0, metrics?.thumbTopPx?.roundToInt() ?: 0)
                    }
                    .width(CHAT_SCROLLBAR_THUMB_WIDTH_DP.dp)
                    .height(thumbHeightDp.dp)
                    .background(thumbColor, CircleShape),
            )
        }
    }
}

private const val CHAT_SCROLLBAR_THUMB_WIDTH_DP = 3.5f
private const val CHAT_SCROLLBAR_MIN_THUMB_HEIGHT_DP = 28f
private const val CHAT_SCROLLBAR_MAX_THUMB_HEIGHT_DP = 64f
private const val CHAT_SCROLLBAR_REFERENCE_VISIBLE_ITEMS = 6f
private const val CHAT_SCROLLBAR_HIDE_DELAY_MS = 900L
