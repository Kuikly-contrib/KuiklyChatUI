package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.animation.core.Animatable
import com.tencent.kuikly.compose.animation.core.FastOutSlowInEasing
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.extension.contentOffset
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.alpha
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

internal fun isInitialRevealLayoutReady(
    totalItemsCount: Int,
    expectedTotalItems: Int,
    viewportEndOffset: Int,
    visibleItemsNotEmpty: Boolean,
): Boolean = totalItemsCount >= expectedTotalItems.coerceAtLeast(1) &&
    viewportEndOffset > 0 &&
    visibleItemsNotEmpty

internal data class ChatBottomSettleSnapshot(
    val totalItemsCount: Int,
    val lastVisibleIndex: Int,
    val lastVisibleBottomPx: Int,
    val viewportEndOffset: Int,
)

internal fun captureChatBottomSettleSnapshot(listState: LazyListState): ChatBottomSettleSnapshot? {
    val info = listState.layoutInfo
    val last = info.visibleItemsInfo.lastOrNull() ?: return null
    return ChatBottomSettleSnapshot(
        totalItemsCount = info.totalItemsCount,
        lastVisibleIndex = last.index,
        lastVisibleBottomPx = last.offset + last.size,
        viewportEndOffset = info.viewportEndOffset,
    )
}

internal fun isChatBottomSnapshotAtTrueBottom(
    snapshot: ChatBottomSettleSnapshot,
    expectedTotalItems: Int,
    thresholdPx: Int = 16,
): Boolean {
    if (snapshot.totalItemsCount < expectedTotalItems.coerceAtLeast(1)) return false
    if (snapshot.viewportEndOffset <= 0) return false
    if (snapshot.lastVisibleIndex < snapshot.totalItemsCount - 1) return false
    return isNearBottomByRemaining(
        remainingScrollDistance(snapshot.lastVisibleBottomPx, 0, snapshot.viewportEndOffset),
        thresholdPx,
    )
}

internal fun isChatBottomLayoutSettled(
    previous: ChatBottomSettleSnapshot?,
    current: ChatBottomSettleSnapshot,
    expectedTotalItems: Int,
    thresholdPx: Int = 16,
): Boolean {
    if (previous == null) return false
    return previous == current && isChatBottomSnapshotAtTrueBottom(current, expectedTotalItems, thresholdPx)
}

internal data class ChatInitialRevealState(
    val initialRevealReady: Boolean,
    val hasScrolledInitialBottom: Boolean,
    val userScrolledSinceOpen: Boolean,
    val markUserScrolled: () -> Unit = {},
)

/**
 * Single authoritative initial scroll & reveal controller for [ChatMessageList].
 * Waits until all expected lazy items are measured (avoiding stale footer-only layouts),
 * isolates programmatic scrolls from user-scroll detection, and cancels auto-scrolling
 * immediately once the user drags or scrolls the revealed list.
 */
@Composable
internal fun rememberChatInitialRevealState(
    controller: ChatController,
    conversationKey: String,
    listState: LazyListState,
    scrollState: ChatListScrollState,
    messages: List<ChatMessage>,
    expectedTotalItems: Int,
    effectiveLoadingInitial: Boolean,
    initialScrollPosition: ChatInitialScrollPosition,
): ChatInitialRevealState {
    val hasInitialContent = messages.isNotEmpty()
    val stayAtTop = initialScrollPosition == ChatInitialScrollPosition.TOP
    var initialRevealReady by remember(controller, conversationKey) {
        mutableStateOf(stayAtTop || (!effectiveLoadingInitial && !hasInitialContent && conversationKey.isBlank()))
    }
    var hasScrolledInitialBottom by remember(controller, conversationKey) { mutableStateOf(stayAtTop) }
    var userScrolledSinceOpen by remember(controller, conversationKey) { mutableStateOf(false) }
    val latestMessageCount by rememberUpdatedState(messages.size)
    val latestInitialRevealReady by rememberUpdatedState(initialRevealReady)

    LaunchedEffect(listState, controller, conversationKey) {
        snapshotFlow {
            !scrollState.isProgrammaticScrolling &&
                (listState.isScrollInProgress || listState.contentOffset < 0)
        }.distinctUntilChanged().collect { userScrolling ->
            if (userScrolling && latestInitialRevealReady) {
                userScrolledSinceOpen = true
            }
        }
    }

    LaunchedEffect(effectiveLoadingInitial) {
        if (effectiveLoadingInitial && !stayAtTop) {
            initialRevealReady = false
            hasScrolledInitialBottom = false
            userScrolledSinceOpen = false
        }
    }

    val lastMessageId = messages.lastOrNull()?.id
    LaunchedEffect(
        listState, controller, conversationKey, effectiveLoadingInitial,
        messages.size, lastMessageId, expectedTotalItems, stayAtTop,
    ) {
        if (stayAtTop || effectiveLoadingInitial) return@LaunchedEffect
        if (messages.isEmpty()) {
            if (!initialRevealReady) {
                if (conversationKey.isNotBlank()) delay(140)
                withFrameNanos { }
                if (!effectiveLoadingInitial && latestMessageCount == 0) initialRevealReady = true
            }
            return@LaunchedEffect
        }
        if ((initialRevealReady && hasScrolledInitialBottom) || userScrolledSinceOpen) {
            initialRevealReady = true
            return@LaunchedEffect
        }
        var readyAttempts = 0
        var layoutReady = false
        while (readyAttempts < 24) {
            val info = listState.layoutInfo
            layoutReady = isInitialRevealLayoutReady(
                totalItemsCount = info.totalItemsCount,
                expectedTotalItems = expectedTotalItems,
                viewportEndOffset = info.viewportEndOffset,
                visibleItemsNotEmpty = info.visibleItemsInfo.isNotEmpty(),
            )
            if (layoutReady) break
            readyAttempts++
            withFrameNanos { }
        }
        if (!layoutReady) return@LaunchedEffect
        if (userScrolledSinceOpen) {
            initialRevealReady = true
            return@LaunchedEffect
        }
        scrollState.runProgrammaticScroll {
            scrollLazyListToTrueBottom(listState, thresholdPx = 16)
            var previousSnapshot: ChatBottomSettleSnapshot? = captureChatBottomSettleSnapshot(listState)
            var settledFrames = 0
            // Wait until the bottom item stays at the same settled true-bottom position across
            // consecutive frames (absorbs async Markdown/card height growth and native scroll
            // dispatch) before lifting the opaque initial cover.
            for (pass in 0 until 8) {
                withFrameNanos { }
                if (userScrolledSinceOpen || effectiveLoadingInitial) break
                val current = captureChatBottomSettleSnapshot(listState)
                if (current != null && isChatBottomLayoutSettled(previousSnapshot, current, expectedTotalItems, thresholdPx = 16)) {
                    settledFrames++
                    if (settledFrames >= 2) break
                } else {
                    settledFrames = 0
                    val atTrueBottom = current != null &&
                        isChatBottomSnapshotAtTrueBottom(current, expectedTotalItems, thresholdPx = 16)
                    if (!atTrueBottom) {
                        scrollLazyListToTrueBottom(listState, thresholdPx = 16)
                    }
                    previousSnapshot = captureChatBottomSettleSnapshot(listState)
                }
            }
        }
        if (!effectiveLoadingInitial && listState.layoutInfo.totalItemsCount >= expectedTotalItems) {
            hasScrolledInitialBottom = true
            initialRevealReady = true
        }
    }

    LaunchedEffect(listState, controller, conversationKey, effectiveLoadingInitial, stayAtTop) {
        if (stayAtTop || initialRevealReady || effectiveLoadingInitial) return@LaunchedEffect
        delay(1200)
        if (!initialRevealReady && !effectiveLoadingInitial) {
            if (latestMessageCount > 0 && !userScrolledSinceOpen) {
                scrollState.runProgrammaticScroll {
                    scrollLazyListToTrueBottom(listState, thresholdPx = 16)
                }
                hasScrolledInitialBottom = true
            }
            initialRevealReady = true
        }
    }

    return ChatInitialRevealState(
        initialRevealReady = initialRevealReady,
        hasScrolledInitialBottom = hasScrolledInitialBottom,
        userScrolledSinceOpen = userScrolledSinceOpen,
        markUserScrolled = { if (latestInitialRevealReady) userScrolledSinceOpen = true },
    )
}

internal enum class ChatInitialCoverVisual {
    HIDDEN,
    SOLID_VEIL,
    SKELETON,
}

internal fun resolveChatInitialCoverVisual(
    initialRevealReady: Boolean,
    showSkeleton: Boolean,
    fadeAlpha: Float,
): ChatInitialCoverVisual {
    if (!initialRevealReady) {
        return if (showSkeleton) ChatInitialCoverVisual.SKELETON else ChatInitialCoverVisual.SOLID_VEIL
    }
    if (fadeAlpha > 0.01f) {
        return if (showSkeleton) ChatInitialCoverVisual.SKELETON else ChatInitialCoverVisual.SOLID_VEIL
    }
    return ChatInitialCoverVisual.HIDDEN
}

@Composable
internal fun ChatInitialRevealSkeletonOverlay(
    controller: ChatController,
    conversationKey: String,
    initialRevealReady: Boolean,
    effectiveLoadingInitial: Boolean,
    safeTopInsetDp: Float,
    theme: ChatTheme,
    strings: ChatStrings,
    slots: ChatSlots,
) {
    // Keyed per controller + conversation so switching sessions immediately covers at alpha = 1f
    // without a 160ms fade-in transparent window that would expose un-scrolled top messages.
    val coverAlpha = remember(controller, conversationKey) {
        Animatable(if (initialRevealReady) 0f else 1f)
    }
    var showedSkeleton by remember(controller, conversationKey) {
        mutableStateOf(effectiveLoadingInitial)
    }
    if (effectiveLoadingInitial && !showedSkeleton) {
        showedSkeleton = true
    }

    LaunchedEffect(controller, conversationKey, initialRevealReady) {
        if (!initialRevealReady) {
            coverAlpha.snapTo(1f)
        } else if (coverAlpha.value > 0f) {
            coverAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
            )
        }
    }

    val effectiveAlpha = if (!initialRevealReady) 1f else coverAlpha.value.coerceIn(0f, 1f)
    val visual = resolveChatInitialCoverVisual(
        initialRevealReady = initialRevealReady,
        showSkeleton = effectiveLoadingInitial || (showedSkeleton && effectiveAlpha > 0.01f),
        fadeAlpha = effectiveAlpha,
    )
    if (visual != ChatInitialCoverVisual.HIDDEN) {
        val blockInput = if (!initialRevealReady) {
            Modifier.pointerInput(Unit) {
                awaitPointerEventScope { while (true) { awaitPointerEvent() } }
            }
        } else Modifier
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(effectiveAlpha)
                .background(Color(theme.backgroundColor))
                .padding(top = safeTopInsetDp.dp)
                .then(blockInput),
        ) {
            if (visual == ChatInitialCoverVisual.SKELETON) {
                slots.initialLoadingContent?.invoke() ?: ChatConversationSkeleton(theme, strings)
            }
        }
    }
}
