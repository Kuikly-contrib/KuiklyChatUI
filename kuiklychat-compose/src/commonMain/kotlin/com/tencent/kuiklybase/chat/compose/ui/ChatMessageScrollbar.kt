package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Lightweight right-edge pixel-height scroll indicator built into [ChatMessageList].
 * Computes scroll position strictly inside `Modifier.offset { ... }` so scrolling triggers zero
 * per-frame recompositions while moving at uniform pixel speed across short and tall messages.
 */
@Composable
internal fun ChatMessageScrollbar(
    listState: LazyListState,
    thumbColor: Color,
    conversationKey: String = "",
    itemKeyAt: (Int) -> Any? = { it },
    modifier: Modifier = Modifier,
) {
    var visible by remember(listState, conversationKey) { mutableStateOf(false) }
    var trackHeightPx by remember(listState, conversationKey) { mutableFloatStateOf(0f) }
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val minThumbPx = CHAT_SCROLLBAR_MIN_THUMB_HEIGHT_DP * density
    val maxThumbPx = (trackHeightPx * CHAT_SCROLLBAR_MAX_TRACK_RATIO).coerceAtLeast(minThumbPx)
    val latestItemKeyAt by rememberUpdatedState(itemKeyAt)
    val tracker = remember(listState, conversationKey, density) {
        ChatScrollbarHeightTracker(defaultItemHeightPx = CHAT_SCROLLBAR_DEFAULT_ITEM_HEIGHT_DP * density)
    }
    var targetThumbHeightDp by remember(listState, conversationKey) { mutableFloatStateOf(0f) }

    LaunchedEffect(listState, conversationKey) {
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

    LaunchedEffect(listState, conversationKey, trackHeightPx, minThumbPx, maxThumbPx, density) {
        snapshotFlow {
            val info = listState.layoutInfo
            val viewport = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(0)
            val items = info.visibleItemsInfo.map {
                ChatScrollbarVisibleItem(index = it.index, offset = it.offset, size = it.size, key = it.key)
            }
            val heightPx = tracker.estimateThumbHeightPx(
                totalItemsCount = info.totalItemsCount,
                viewportHeightPx = viewport,
                visibleItems = items,
                trackHeightPx = trackHeightPx,
                minThumbHeightPx = minThumbPx,
                maxThumbHeightPx = maxThumbPx,
                mainAxisItemSpacingPx = info.mainAxisItemSpacing,
                itemKeyAt = latestItemKeyAt,
            )
            if (heightPx <= 0f) 0f else (heightPx / density)
        }.collect { nextDp ->
            if (nextDp <= 0f || targetThumbHeightDp <= 0f || abs(nextDp - targetThumbHeightDp) >= CHAT_SCROLLBAR_THUMB_BUCKET_DP) {
                targetThumbHeightDp = nextDp
            }
        }
    }

    val barAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 100 else 260),
        label = "chatScrollbarAlpha",
    )
    val animatedThumbHeightDp by animateFloatAsState(
        targetValue = targetThumbHeightDp,
        animationSpec = tween(durationMillis = 150),
        label = "chatScrollbarThumbHeight",
    )

    Box(
        modifier = modifier
            .onSizeChanged { size ->
                val next = size.height.toFloat()
                if (trackHeightPx != next) trackHeightPx = next
            }
            .alpha(barAlpha),
        contentAlignment = Alignment.TopEnd,
    ) {
        if (barAlpha > 0.01f && animatedThumbHeightDp > 0.5f) {
            Box(
                modifier = Modifier
                    .offset {
                        val info = listState.layoutInfo
                        val viewport = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(0)
                        val visibleItems = info.visibleItemsInfo.map {
                            ChatScrollbarVisibleItem(index = it.index, offset = it.offset, size = it.size, key = it.key)
                        }
                        val metrics = tracker.compute(
                            totalItemsCount = info.totalItemsCount,
                            viewportHeightPx = viewport,
                            visibleItems = visibleItems,
                            trackHeightPx = trackHeightPx,
                            minThumbHeightPx = minThumbPx,
                            maxThumbHeightPx = maxThumbPx,
                            renderedThumbHeightPx = animatedThumbHeightDp * density,
                            mainAxisItemSpacingPx = info.mainAxisItemSpacing,
                            itemKeyAt = latestItemKeyAt,
                        )
                        IntOffset(0, metrics?.thumbTopPx?.roundToInt() ?: 0)
                    }
                    .width(CHAT_SCROLLBAR_THUMB_WIDTH_DP.dp)
                    .height(animatedThumbHeightDp.dp)
                    .background(thumbColor, CircleShape),
            )
        }
    }
}

private const val CHAT_SCROLLBAR_THUMB_WIDTH_DP = 3.5f
private const val CHAT_SCROLLBAR_MIN_THUMB_HEIGHT_DP = 28f
private const val CHAT_SCROLLBAR_DEFAULT_ITEM_HEIGHT_DP = 120f
private const val CHAT_SCROLLBAR_THUMB_BUCKET_DP = 2f
private const val CHAT_SCROLLBAR_HIDE_DELAY_MS = 900L
