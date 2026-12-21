package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

internal data class AnchorVisibleCandidate(
    val key: Any?,
    val offset: Int,
)

/**
 * Selects the first visible message whose key belongs to [allowedMessageIds].
 * Filtering strictly against the pre-prepend message set ensures a newly prepended head item
 * can never overwrite the pre-prepend anchor on the measure pass immediately following a prepend.
 */
internal fun selectAnchorFromVisibleItems(
    visibleItems: List<AnchorVisibleCandidate>,
    firstVisibleLazyIndex: Int,
    allowedMessageIds: Set<String>,
): LoadEarlierAnchorSnapshot? {
    if (visibleItems.isEmpty() || allowedMessageIds.isEmpty()) return null
    val item = visibleItems.firstOrNull { candidate ->
        val key = candidate.key as? String
        key != null && key in allowedMessageIds
    } ?: return null
    val key = item.key as? String ?: return null
    val itemOffset = item.offset
    return LoadEarlierAnchorSnapshot(
        messageKey = key,
        firstVisibleLazyIndex = firstVisibleLazyIndex,
        scrollOffsetPx = if (itemOffset < 0) -itemOffset else 0,
        viewportTopPx = if (itemOffset > 0) itemOffset else 0,
    )
}

/**
 * Detects whether [messages] grew by prepending older messages ahead of the previously committed head.
 */
internal fun isHeadPrependTransition(
    previousFirstId: String?,
    previousCount: Int,
    previousAnchorKey: String?,
    previousAnchorLazyIndex: Int,
    topHeaderCount: Int,
    messages: List<ChatMessage>,
): Boolean {
    val currentFirstId = messages.firstOrNull()?.id ?: return false
    if (previousFirstId == null || currentFirstId == previousFirstId || messages.size <= previousCount) {
        return false
    }
    if (messages.indexOfFirst { it.id == previousFirstId } > 0) return true
    if (previousAnchorKey != null) {
        val newAnchorMsgIndex = messages.indexOfFirst { it.id == previousAnchorKey }
        val prevAnchorMsgIndex = (previousAnchorLazyIndex - topHeaderCount).coerceAtLeast(0)
        if (newAnchorMsgIndex > prevAnchorMsgIndex) return true
    }
    return false
}

/**
 * Determines whether Compose-side scroll compensation is required after a prepend.
 *
 * When the first visible item before prepend was already a keyed message (`firstVisibleLazyIndex >= topHeaderCount`),
 * Kuikly Compose's built-in `updateScrollPositionIfTheFirstItemWasMoved` shifts the index in the same measure frame
 * without cancelling native fling inertia. Manual compensation is needed when the viewport was pinned to a
 * fixed top header (`firstVisibleLazyIndex < topHeaderCount`) or if the post-prepend position drifted away
 * (for example, when 100+ items were prepended past LazyList's key-lookup sliding window).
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

private class PrependAnchorTracker {
    var committedFirstId: String? = null
    var committedCount: Int = 0
    var committedIds: Set<String> = emptySet()
    var latestAnchor: LoadEarlierAnchorSnapshot? = null
    var pendingAnchor: LoadEarlierAnchorSnapshot? = null
    var pendingMessageIds: List<String> = emptyList()
    var pendingTopHeaderCount: Int = 1
    var prependToken: Int = 0
    var restoring: Boolean = false
}

private fun captureAnchorFromLayout(
    listState: LazyListState,
    allowedMessageIds: Set<String>,
): LoadEarlierAnchorSnapshot? {
    val info = listState.layoutInfo
    if (info.visibleItemsInfo.isEmpty() || allowedMessageIds.isEmpty()) return null
    return selectAnchorFromVisibleItems(
        visibleItems = info.visibleItemsInfo.map { AnchorVisibleCandidate(key = it.key, offset = it.offset) },
        firstVisibleLazyIndex = listState.firstVisibleItemIndex,
        allowedMessageIds = allowedMessageIds,
    )
}

/**
 * Preserves the visible first-message anchor across prepended history updates — including 0ms
 * off-screen buffer mounts that never toggle [effectiveLoadingEarlier].
 *
 * Returns `true` while a prepend anchor restoration is pending or running so prefetch triggers
 * stay paused until the viewport settles back on the pre-prepend message.
 */
@Composable
internal fun MaintainLoadEarlierScrollAnchor(
    listState: LazyListState,
    conversationKey: String,
    messages: List<ChatMessage>,
    topHeaderCount: Int,
    anchorBridge: ChatVisibleContentAnchorBridge? = null,
): Boolean {
    val tracker = remember(listState, conversationKey) { PrependAnchorTracker() }
    var completedPrependToken by remember(listState, conversationKey) { mutableIntStateOf(0) }

    val currentFirstId = messages.firstOrNull()?.id
    val isPrepend = isHeadPrependTransition(
        previousFirstId = tracker.committedFirstId,
        previousCount = tracker.committedCount,
        previousAnchorKey = tracker.latestAnchor?.messageKey,
        previousAnchorLazyIndex = tracker.latestAnchor?.firstVisibleLazyIndex ?: 0,
        topHeaderCount = topHeaderCount,
        messages = messages,
    )

    if (isPrepend) {
        // Capture synchronously during composition BEFORE LazyColumn remeasures the new messages,
        // filtering strictly against the pre-prepend committedIds so new head items cannot pollute the anchor.
        if (!tracker.restoring || tracker.pendingAnchor == null) {
            val preMeasureAnchor = captureAnchorFromLayout(listState, tracker.committedIds)
            tracker.pendingAnchor = preMeasureAnchor ?: tracker.latestAnchor
        }
        val nextIds = messages.map { it.id }
        tracker.pendingMessageIds = nextIds
        tracker.pendingTopHeaderCount = topHeaderCount
        tracker.committedFirstId = currentFirstId
        tracker.committedCount = messages.size
        tracker.committedIds = nextIds.toHashSet()
        tracker.restoring = true
        tracker.prependToken += 1
    } else if (!tracker.restoring) {
        tracker.committedFirstId = currentFirstId
        tracker.committedCount = messages.size
        tracker.committedIds = messages.mapTo(HashSet(messages.size)) { it.id }
    }

    LaunchedEffect(listState, conversationKey) {
        snapshotFlow {
            if (tracker.restoring) {
                null
            } else {
                captureAnchorFromLayout(listState, tracker.committedIds)
            }
        }.distinctUntilChanged().collect { snapshot ->
            if (snapshot != null && !tracker.restoring) {
                tracker.latestAnchor = snapshot
            }
        }
    }

    val prependToken = tracker.prependToken
    LaunchedEffect(listState, conversationKey, prependToken) {
        if (prependToken == 0) return@LaunchedEffect
        val anchor = tracker.pendingAnchor
        val messageIds = tracker.pendingMessageIds
        val headerCount = tracker.pendingTopHeaderCount
        try {
            if (anchor != null && messageIds.isNotEmpty()) {
                val targetIndex = lazyIndexOfMessageKey(messageIds, anchor.messageKey, headerCount)
                    ?: lazyIndexOfNearestRemainingKey(messageIds, anchor.messageKey, headerCount)
                if (targetIndex != null) {
                    val handledByBridge = anchorBridge?.preserveAnchorOnPrepend(
                        anchorMessageKey = anchor.messageKey,
                        targetLazyIndex = targetIndex,
                        anchorScrollOffsetPx = anchor.scrollOffsetPx,
                        anchorViewportTopPx = anchor.viewportTopPx,
                    ) == true
                    if (!handledByBridge) {
                        // Wait until LazyColumn has measured the expanded item list so scrollToItem
                        // sees the updated totalItemsCount and built-in key anchoring has settled.
                        var waitFrames = 0
                        do {
                            withFrameNanos { }
                            waitFrames++
                        } while (listState.layoutInfo.totalItemsCount <= targetIndex && waitFrames < 6)

                        if (shouldUseManualPrependCompensation(
                                anchorBeforePrepend = anchor,
                                topHeaderCount = headerCount,
                                currentFirstVisibleLazyIndex = listState.firstVisibleItemIndex,
                                expectedTargetLazyIndex = targetIndex,
                            )
                        ) {
                            listState.scrollToItem(targetIndex, anchor.scrollOffsetPx)
                            if (anchor.viewportTopPx > 0) {
                                listState.scrollBy(-anchor.viewportTopPx.toFloat())
                            }
                            withFrameNanos { }
                        }
                    }
                }
            }
        } finally {
            if (tracker.prependToken == prependToken) {
                tracker.pendingAnchor = null
                tracker.latestAnchor = captureAnchorFromLayout(listState, tracker.committedIds)
                tracker.restoring = false
                // Monotonic token commit guarantees recomposition even when the try block finishes synchronously.
                completedPrependToken = prependToken
            }
        }
    }

    return isPrepend || tracker.prependToken != completedPrependToken
}
