package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.tencent.kuikly.compose.animation.core.animateFloatAsState
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.offset
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.extension.contentOffset
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.alpha
import com.tencent.kuikly.compose.ui.graphics.Brush
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.layout.onSizeChanged
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuikly.compose.ui.unit.IntOffset
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatState
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

@Composable
internal fun PullLoadEarlierHeader(
    pullProgress: Float,
    isRefreshing: Boolean,
    refreshThreshold: Dp,
    theme: ChatTheme,
    strings: ChatStrings,
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(refreshThreshold),
        contentAlignment = Alignment.Center,
    ) {
        if (isRefreshing || pullProgress > 0.02f) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text(
                    text = if (isRefreshing) strings.loading else strings.loadEarlier,
                    fontSize = theme.smallFontSize.sp,
                    color = Color(theme.placeholderColor),
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
internal fun ScrollToBottomOverlay(
    scrollState: ChatListScrollState,
    controller: ChatController,
    hasMessages: Boolean,
    unreadCount: Int,
    theme: ChatTheme,
    slots: ChatSlots,
    modifier: Modifier = Modifier,
) {
    val showScrollToBottom by remember(scrollState) {
        derivedStateOf { !scrollState.isNearBottom(thresholdPx = 48) }
    }
    if (!showScrollToBottom || !hasMessages) return
    val onScrollDown = remember(scrollState, controller) {
        {
            scrollState.scrollToBottom(force = true)
            controller.dispatch(ChatIntent.ClearUnread)
        }
    }
    Box(modifier = modifier) {
        slots.scrollToBottomContent?.invoke(unreadCount, onScrollDown)
            ?: ScrollToBottomButton(unreadCount = unreadCount, theme = theme, onClick = onScrollDown)
    }
}

internal fun lazyIndexOfNearestRemainingKey(
    messageIds: List<String>,
    missingKey: String,
    headerCount: Int = 1,
): Int? {
    if (messageIds.isEmpty()) return null
    val originalIndex = messageIds.indexOf(missingKey)
    if (originalIndex >= 0) return chatMessageLazyIndex(originalIndex, headerCount)
    return chatMessageLazyIndex(0, headerCount)
}

internal const val CHAT_LOAD_EARLIER_OVERLAY_HEIGHT_DP = 40f

/**
 * Resolves the top `contentPadding` band reserved for [LoadEarlierTopOverlay].
 * Keeping this band constant from initial composition whenever a host wires pagination
 * callbacks prevents a downward shift when live metadata flips `hasMoreEarlier` from
 * `false` to `true` after a cached session opens at the bottom.
 */
internal fun resolveLoadEarlierBandDp(
    pullToRefreshActive: Boolean,
    hasLoadEarlierHandler: Boolean,
    hasMoreEarlier: Boolean,
    loadingEarlier: Boolean,
    previouslyReserved: Boolean,
): Float = if (
    !pullToRefreshActive &&
    (hasLoadEarlierHandler || hasMoreEarlier || loadingEarlier || previouslyReserved)
) {
    CHAT_LOAD_EARLIER_OVERLAY_HEIGHT_DP
} else {
    0f
}

/**
 * Computes the screen-relative Y offset (px) for the load-earlier header overlay positioned
 * directly above `messages[0]` inside `LazyColumn`'s top `contentPadding` band.
 * Returns `null` when item 0 is not visible or has scrolled above the viewport.
 */
internal fun computeLoadEarlierOverlayOffsetYPx(
    item0OffsetPx: Int?,
    safeTopInsetPx: Int,
    bandHeightPx: Int,
    measuredOverlayHeightPx: Int,
    nativeContentOffsetDp: Int,
    density: Float,
): Int? {
    if (item0OffsetPx == null) return null
    val effectiveHeight = if (measuredOverlayHeightPx > 0) measuredOverlayHeightPx else bandHeightPx
    val overscrollDownPx = ((-nativeContentOffsetDp).coerceAtLeast(0) * density).roundToInt()
    val y = safeTopInsetPx + bandHeightPx - effectiveHeight + item0OffsetPx + overscrollDownPx
    return if (y + effectiveHeight <= 0) null else y
}

/**
 * Renders [LoadEarlierSection] in the top `contentPadding` band above `messages[0]` so
 * `messages[0]` stays at lazy index 0. Keeping the first real message at index 0 lets
 * Kuikly Compose's key-based scroll anchoring shift prepended pages in the exact same
 * measure pass with zero flash and zero manual `scrollToItem` jump.
 */
@Composable
internal fun LoadEarlierTopOverlay(
    listState: LazyListState,
    state: ChatState,
    loadingEarlier: Boolean,
    safeTopInsetDp: Float,
    loadEarlierBandDp: Float,
    slots: ChatSlots,
    strings: ChatStrings,
    theme: ChatTheme,
    onLoadEarlier: () -> Unit,
) {
    val showContent = state.isInitialLoading || loadingEarlier ||
        (state.hasMoreEarlier && state.messages.isNotEmpty())
    if (!showContent) return
    val hasItemZeroVisible by remember(listState) {
        derivedStateOf { listState.layoutInfo.visibleItemsInfo.any { it.index == 0 } }
    }
    if (!hasItemZeroVisible) return
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val safeTopPx = (safeTopInsetDp * density).roundToInt()
    val bandPx = (loadEarlierBandDp * density).roundToInt()
    var measuredHeightPx by remember { mutableIntStateOf(bandPx) }
    val hiddenOffsetY = -(measuredHeightPx.coerceAtLeast(bandPx) + 64)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { size ->
                if (size.height > 0 && size.height != measuredHeightPx) {
                    measuredHeightPx = size.height
                }
            }
            .offset {
                val item0Offset = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }?.offset
                val y = computeLoadEarlierOverlayOffsetYPx(
                    item0OffsetPx = item0Offset,
                    safeTopInsetPx = safeTopPx,
                    bandHeightPx = bandPx,
                    measuredOverlayHeightPx = measuredHeightPx,
                    nativeContentOffsetDp = listState.contentOffset,
                    density = density,
                )
                IntOffset(0, y ?: hiddenOffsetY)
            },
    ) {
        LoadEarlierSection(state, loadingEarlier, slots, strings, theme, onLoadEarlier)
    }
}

@Composable
internal fun LoadEarlierSection(
    state: ChatState,
    loadingEarlier: Boolean,
    slots: ChatSlots,
    strings: ChatStrings,
    theme: ChatTheme,
    onLoadEarlier: () -> Unit,
) {
    when {
        state.isInitialLoading || loadingEarlier -> {
            slots.loadEarlierContent?.invoke(true) { }
                ?: Text(
                    text = strings.loading,
                    color = Color(theme.placeholderColor),
                    fontSize = theme.smallFontSize.sp,
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                )
        }
        state.hasMoreEarlier && state.messages.isNotEmpty() -> {
            slots.loadEarlierContent?.invoke(false, onLoadEarlier)
                ?: ChatPressableText(
                    enabled = true,
                    onClick = onLoadEarlier,
                    modifier = Modifier.fillMaxWidth(),
                    onClickLabel = strings.loadEarlier,
                ) { _ ->
                    Text(
                        text = strings.loadEarlier,
                        color = Color(theme.accentColor),
                        fontSize = theme.smallFontSize.sp,
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                    )
                }
        }
    }
}

@Composable
internal fun ChatComposerTopFadeOverlay(
    backgroundColor: Long,
    modifier: Modifier = Modifier,
) {
    val bg = Color(backgroundColor)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        bg.copy(alpha = 0f),
                        bg.copy(alpha = 0.82f),
                        bg,
                    ),
                ),
            ),
    )
}

@Composable
internal fun ChatFailedLeadingIconButton(
    errorColor: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(end = 8.dp)
            .size(20.dp)
            .background(Color(errorColor), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "!",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun ChatFailedTrailingActions(
    message: com.tencent.kuiklybase.chat.compose.core.ChatMessage,
    controller: ChatController,
    theme: ChatTheme,
    strings: ChatStrings,
    callbacks: ChatCallbacks,
) {
    ChatPressableText(
        enabled = true,
        onClick = {
            callbacks.onRetryClick?.invoke(message)
                ?: controller.dispatch(ChatIntent.RetryMessage(message.id))
        },
        modifier = Modifier.padding(start = 8.dp),
        onClickLabel = strings.retry,
    ) { _ ->
        Text(
            text = strings.retry,
            color = Color(theme.errorColor),
            fontSize = theme.smallFontSize.sp,
        )
    }
    if (callbacks.onRestoreDraftClick != null) {
        ChatPressableText(
            enabled = true,
            onClick = { callbacks.onRestoreDraftClick.invoke(message) },
            modifier = Modifier.padding(start = 8.dp),
            onClickLabel = strings.restoreDraft,
        ) { _ ->
            Text(
                text = strings.restoreDraft,
                color = Color(theme.accentColor),
                fontSize = theme.smallFontSize.sp,
            )
        }
    }
}

@Composable
internal fun ChatInitialRevealSkeletonOverlay(
    initialRevealReady: Boolean,
    safeTopInsetDp: Float,
    theme: ChatTheme,
    strings: ChatStrings,
    slots: ChatSlots,
) {
    val skeletonAlpha by animateFloatAsState(
        targetValue = if (initialRevealReady) 0f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "chat-initial-reveal",
    )
    if (!initialRevealReady || skeletonAlpha > 0.01f) {
        val blockInput = if (!initialRevealReady) {
            Modifier.pointerInput(Unit) {
                awaitPointerEventScope { while (true) { awaitPointerEvent() } }
            }
        } else Modifier
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(skeletonAlpha)
                .background(Color(theme.backgroundColor))
                .padding(top = safeTopInsetDp.dp)
                .then(blockInput),
        ) {
            slots.initialLoadingContent?.invoke() ?: ChatConversationSkeleton(theme, strings)
        }
    }
}
