package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.foundation.gestures.scrollBy
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import kotlinx.coroutines.delay

/** Preserves the visible first-message anchor across prepended load-earlier updates. */
@Composable
internal fun MaintainLoadEarlierScrollAnchor(
    listState: LazyListState,
    messages: List<ChatMessage>,
    effectiveLoadingEarlier: Boolean,
    topHeaderCount: Int,
) {
    var anchorMessageKey by remember(listState) { mutableStateOf<String?>(null) }
    var anchorScrollOffset by remember(listState) { mutableIntStateOf(0) }
    var anchorViewportTopPx by remember(listState) { mutableIntStateOf(0) }
    var anchorPreviousFirstId by remember(listState) { mutableStateOf<String?>(null) }
    var anchorMessageCount by remember(listState) { mutableIntStateOf(0) }
    var pendingRestoreScroll by remember(listState) { mutableStateOf(false) }

    LaunchedEffect(effectiveLoadingEarlier) {
        if (effectiveLoadingEarlier) {
            val messageIds = messages.map { it.id }
            val visibleKeys = listState.layoutInfo.visibleItemsInfo.map { it.key }
            val anchor = firstVisibleMessageKey(visibleKeys, messageIds)
            val anchorItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == anchor }
            anchorMessageKey = anchor
            anchorPreviousFirstId = messages.firstOrNull()?.id
            anchorMessageCount = messages.size
            val itemOffset = anchorItem?.offset ?: 0
            anchorScrollOffset = if (itemOffset < 0) -itemOffset else 0
            anchorViewportTopPx = if (itemOffset > 0) itemOffset else 0
            pendingRestoreScroll = anchor != null
        }
    }

    LaunchedEffect(messages.size, messages.firstOrNull()?.id, effectiveLoadingEarlier, topHeaderCount) {
        if (!effectiveLoadingEarlier && pendingRestoreScroll) {
            val prepended = messages.firstOrNull()?.id != anchorPreviousFirstId || messages.size > anchorMessageCount
            if (!prepended) {
                delay(2000)
                pendingRestoreScroll = false
                anchorMessageKey = null
                anchorPreviousFirstId = null
                anchorMessageCount = 0
                anchorScrollOffset = 0
                anchorViewportTopPx = 0
                return@LaunchedEffect
            }
            val messageIds = messages.map { it.id }
            val targetIndex = lazyIndexOfMessageKey(messageIds, anchorMessageKey, topHeaderCount)
                ?: anchorMessageKey?.let { lazyIndexOfNearestRemainingKey(messageIds, it, topHeaderCount) }
            if (targetIndex != null) {
                listState.requestScrollToItem(targetIndex, anchorScrollOffset)
                withFrameNanos { }
                if (listState.firstVisibleItemIndex != targetIndex) {
                    listState.scrollToItem(targetIndex, anchorScrollOffset)
                }
                if (anchorViewportTopPx > 0) {
                    listState.scrollBy(-anchorViewportTopPx.toFloat())
                }
            }
            pendingRestoreScroll = false
            anchorMessageKey = null
            anchorPreviousFirstId = null
            anchorMessageCount = 0
            anchorScrollOffset = 0
            anchorViewportTopPx = 0
        }
    }
}
