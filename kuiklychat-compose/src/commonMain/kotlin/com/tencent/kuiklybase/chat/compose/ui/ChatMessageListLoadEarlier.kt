package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.foundation.gestures.scrollBy
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import kotlinx.coroutines.flow.distinctUntilChanged

internal data class LoadEarlierAnchorSnapshot(
    val messageKey: String,
    val firstVisibleLazyIndex: Int,
    val scrollOffsetPx: Int,
    val viewportTopPx: Int,
)

/**
 * Determines whether Compose-side `requestScrollToItem` compensation is required after a prepend.
 *
 * When the first visible item before prepend was already a keyed message (`firstVisibleLazyIndex >= topHeaderCount`),
 * Kuikly Compose's built-in `updateScrollPositionIfTheFirstItemWasMoved` shifts the index in the same measure frame
 * without cancelling native fling inertia. Manual compensation is only needed when the viewport was pinned to a
 * fixed top header (`firstVisibleLazyIndex < topHeaderCount`) or if the post-prepend position drifted away.
 */
internal fun shouldUseManualPrependCompensation(
    anchorBeforePrepend: LoadEarlierAnchorSnapshot,
    topHeaderCount: Int,
    currentFirstVisibleLazyIndex: Int,
    expectedTargetLazyIndex: Int,
): Boolean {
    if (anchorBeforePrepend.firstVisibleLazyIndex < topHeaderCount) return true
    return kotlin.math.abs(currentFirstVisibleLazyIndex - expectedTargetLazyIndex) > 1
}

/**
 * Preserves the visible first-message anchor across prepended history updates — including 0ms
 * off-screen buffer mounts that never toggle [effectiveLoadingEarlier].
 *
 * Strategy:
 * 1. Continuously tracks the latest visible message anchor via `snapshotFlow` (no recomposition).
 * 2. When the head of [messages] changes and the previous first message shifts forward, checks:
 *    - Optional native [anchorBridge] (`maintainVisibleContentPosition` hook) first.
 *    - Built-in Kuikly key anchoring when `firstVisibleLazyIndex >= topHeaderCount` (preserves fling).
 *    - Fallback `requestScrollToItem` + `scrollBy` only when anchored on a top header or drifted.
 */
@Composable
internal fun MaintainLoadEarlierScrollAnchor(
    listState: LazyListState,
    messages: List<ChatMessage>,
    effectiveLoadingEarlier: Boolean,
    topHeaderCount: Int,
    anchorBridge: ChatVisibleContentAnchorBridge? = null,
) {
    val latestAnchor = remember(listState) { mutableStateOf<LoadEarlierAnchorSnapshot?>(null) }
    var previousFirstId by remember(listState) { mutableStateOf(messages.firstOrNull()?.id) }
    var previousCount by remember(listState) { mutableStateOf(messages.size) }
    val latestMessages = remember(listState) { mutableStateOf(messages) }
    latestMessages.value = messages

    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            val firstIdx = listState.firstVisibleItemIndex
            val currentMessages = latestMessages.value
            if (visible.isEmpty() || currentMessages.isEmpty()) {
                null
            } else {
                val ids = currentMessages.mapTo(HashSet(currentMessages.size)) { it.id }
                val item = visible.firstOrNull { (it.key as? String)?.let { k -> k in ids } == true }
                val key = item?.key as? String
                if (key == null) {
                    null
                } else {
                    val itemOffset = item.offset
                    LoadEarlierAnchorSnapshot(
                        messageKey = key,
                        firstVisibleLazyIndex = firstIdx,
                        scrollOffsetPx = if (itemOffset < 0) -itemOffset else 0,
                        viewportTopPx = if (itemOffset > 0) itemOffset else 0,
                    )
                }
            }
        }.distinctUntilChanged().collect { snapshot ->
            if (snapshot != null) {
                latestAnchor.value = snapshot
            }
        }
    }

    LaunchedEffect(messages.size, messages.firstOrNull()?.id, effectiveLoadingEarlier, topHeaderCount) {
        val currentFirstId = messages.firstOrNull()?.id
        val prevFirst = previousFirstId
        val prevCount = previousCount
        val prepended = prevFirst != null &&
            currentFirstId != null &&
            currentFirstId != prevFirst &&
            messages.size > prevCount &&
            messages.indexOfFirst { it.id == prevFirst } > 0

        previousFirstId = currentFirstId
        previousCount = messages.size

        if (!prepended) return@LaunchedEffect
        val anchor = latestAnchor.value ?: return@LaunchedEffect
        val messageIds = messages.map { it.id }
        val targetIndex = lazyIndexOfMessageKey(messageIds, anchor.messageKey, topHeaderCount)
            ?: lazyIndexOfNearestRemainingKey(messageIds, anchor.messageKey, topHeaderCount)
            ?: return@LaunchedEffect

        if (anchorBridge?.preserveAnchorOnPrepend(
                anchorMessageKey = anchor.messageKey,
                targetLazyIndex = targetIndex,
                anchorScrollOffsetPx = anchor.scrollOffsetPx,
                anchorViewportTopPx = anchor.viewportTopPx,
            ) == true
        ) {
            return@LaunchedEffect
        }

        // Wait one layout frame so Kuikly's built-in key anchoring can settle first.
        withFrameNanos { }
        if (!shouldUseManualPrependCompensation(
                anchorBeforePrepend = anchor,
                topHeaderCount = topHeaderCount,
                currentFirstVisibleLazyIndex = listState.firstVisibleItemIndex,
                expectedTargetLazyIndex = targetIndex,
            )
        ) {
            return@LaunchedEffect
        }

        listState.requestScrollToItem(targetIndex, anchor.scrollOffsetPx)
        withFrameNanos { }
        if (listState.firstVisibleItemIndex != targetIndex) {
            listState.scrollToItem(targetIndex, anchor.scrollOffsetPx)
        }
        if (anchor.viewportTopPx > 0) {
            listState.scrollBy(-anchor.viewportTopPx.toFloat())
        }
    }
}
