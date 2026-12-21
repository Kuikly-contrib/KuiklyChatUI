package com.tencent.kuiklybase.chat.compose.ui

internal data class ChatScrollbarVisibleItem(
    val index: Int,
    val offset: Int,
    val size: Int,
    val key: Any? = null,
)

internal data class ChatScrollbarMetrics(
    val thumbTopPx: Float,
    val thumbHeightPx: Float,
    val progress: Float,
    val totalContentHeightPx: Float = 0f,
)

/**
 * Pixel-height scrollbar tracker for variable-height virtualized LazyColumn timelines.
 *
 * - Caches each measured item's real pixel height keyed by its stable lazy key (surviving history
 *   prepends that shift item indices).
 * - Estimates unmeasured off-screen items using a globally damped average across all measured items
 *   (each clamped at 1 viewport), avoiding wild thumb-size swings from a single tall message.
 * - Advances thumb position at uniform pixel velocity across short user bubbles and tall AI replies,
 *   while guaranteeing strict monotonicity even when discovering an unmeasured tall item upward.
 */
internal class ChatScrollbarHeightTracker(
    private val defaultItemHeightPx: Float = 240f,
) {
    private val measuredHeightsByKey = LinkedHashMap<Any, Int>()
    private var lastTotalItemsCount: Int = -1
    private var lastFirstIndex: Int = -1
    private var lastFirstScrolledPastPx: Int = 0
    private var lastProgress: Float = Float.NaN

    internal fun recordVisibleItems(
        visibleItems: List<ChatScrollbarVisibleItem>,
        itemKeyAt: (Int) -> Any? = { it },
    ) {
        for (item in visibleItems) {
            if (item.size > 0) {
                val stableKey = item.key ?: itemKeyAt(item.index) ?: item.index
                measuredHeightsByKey[stableKey] = item.size
            }
        }
        while (measuredHeightsByKey.size > CHAT_SCROLLBAR_MAX_CACHED_HEIGHTS) {
            val eldest = measuredHeightsByKey.keys.firstOrNull() ?: break
            measuredHeightsByKey.remove(eldest)
        }
    }

    internal fun estimateThumbHeightPx(
        totalItemsCount: Int,
        viewportHeightPx: Int,
        visibleItems: List<ChatScrollbarVisibleItem>,
        trackHeightPx: Float,
        minThumbHeightPx: Float,
        maxThumbHeightPx: Float = (trackHeightPx * CHAT_SCROLLBAR_MAX_TRACK_RATIO).coerceAtLeast(minThumbHeightPx),
        mainAxisItemSpacingPx: Int = 0,
        itemKeyAt: (Int) -> Any? = { it },
    ): Float {
        if (totalItemsCount <= 0 || viewportHeightPx <= 0 || visibleItems.isEmpty() || trackHeightPx <= 0f) {
            return 0f
        }
        if (fitsEntirelyInViewport(totalItemsCount, viewportHeightPx, visibleItems)) return 0f
        recordVisibleItems(visibleItems, itemKeyAt)
        val totalContentHeightPx = computeTotalContentHeightPx(
            totalItemsCount = totalItemsCount,
            viewportHeightPx = viewportHeightPx,
            visibleItems = visibleItems,
            mainAxisItemSpacingPx = mainAxisItemSpacingPx,
            itemKeyAt = itemKeyAt,
        )
        if (totalContentHeightPx <= viewportHeightPx + 0.5f) return 0f
        return resolveThumbHeightPx(
            viewportHeightPx = viewportHeightPx,
            totalContentHeightPx = totalContentHeightPx,
            trackHeightPx = trackHeightPx,
            minThumbHeightPx = minThumbHeightPx,
            maxThumbHeightPx = maxThumbHeightPx,
        )
    }

    internal fun compute(
        totalItemsCount: Int,
        viewportHeightPx: Int,
        visibleItems: List<ChatScrollbarVisibleItem>,
        trackHeightPx: Float,
        minThumbHeightPx: Float,
        maxThumbHeightPx: Float = (trackHeightPx * CHAT_SCROLLBAR_MAX_TRACK_RATIO).coerceAtLeast(minThumbHeightPx),
        renderedThumbHeightPx: Float? = null,
        mainAxisItemSpacingPx: Int = 0,
        itemKeyAt: (Int) -> Any? = { it },
    ): ChatScrollbarMetrics? {
        if (totalItemsCount <= 0 || viewportHeightPx <= 0 || visibleItems.isEmpty() || trackHeightPx <= 0f) {
            return null
        }
        val first = visibleItems.first()
        val last = visibleItems.last()
        if (fitsEntirelyInViewport(totalItemsCount, viewportHeightPx, visibleItems)) {
            lastTotalItemsCount = totalItemsCount
            lastFirstIndex = first.index
            lastFirstScrolledPastPx = 0
            lastProgress = 0f
            return null
        }

        recordVisibleItems(visibleItems, itemKeyAt)
        val fallbackHeightPx = computeStableEstimatedItemHeightPx(viewportHeightPx)
        val spacing = mainAxisItemSpacingPx.coerceAtLeast(0)
        fun heightAt(index: Int): Float {
            val stableKey = itemKeyAt(index) ?: index
            return measuredHeightsByKey[stableKey]?.toFloat() ?: fallbackHeightPx
        }

        val firstScrolledPastPx = (-first.offset).coerceAtLeast(0)
        var abovePx = firstScrolledPastPx.toFloat()
        for (i in 0 until first.index.coerceAtLeast(0)) {
            abovePx += heightAt(i) + spacing
        }
        val lastRemainingBelowPx = (last.offset + last.size - viewportHeightPx).coerceAtLeast(0)
        var belowPx = lastRemainingBelowPx.toFloat()
        for (i in (last.index + 1) until totalItemsCount) {
            belowPx += heightAt(i) + spacing
        }
        val maxScrollPx = abovePx + belowPx
        if (maxScrollPx <= 0.5f) return null

        val totalContentHeightPx = viewportHeightPx.toFloat() + maxScrollPx
        val rawProgress = (abovePx / maxScrollPx).coerceIn(0f, 1f)
        val sameItemSet = lastTotalItemsCount == totalItemsCount && !lastProgress.isNaN() && lastFirstIndex >= 0

        val progress = when {
            abovePx <= 0.5f -> 0f
            belowPx <= 0.5f -> 1f
            !sameItemSet -> rawProgress
            first.index == lastFirstIndex -> {
                val deltaPx = (firstScrolledPastPx - lastFirstScrolledPastPx).toFloat()
                advanceMonotonicPixelProgress(lastProgress, deltaPx, abovePx, belowPx, rawProgress)
            }
            first.index > lastFirstIndex -> {
                if (first.index - lastFirstIndex > CHAT_SCROLLBAR_MAX_INCREMENTAL_JUMP_ITEMS) {
                    rawProgress
                } else {
                    var deltaPx = (firstScrolledPastPx - lastFirstScrolledPastPx).toFloat()
                    for (i in lastFirstIndex until first.index) {
                        deltaPx += heightAt(i) + spacing
                    }
                    advanceMonotonicPixelProgress(lastProgress, deltaPx, abovePx, belowPx, rawProgress)
                }
            }
            else -> {
                if (lastFirstIndex - first.index > CHAT_SCROLLBAR_MAX_INCREMENTAL_JUMP_ITEMS) {
                    rawProgress
                } else {
                    var crossedPx = (lastFirstScrolledPastPx - firstScrolledPastPx).toFloat()
                    for (i in first.index until lastFirstIndex) {
                        crossedPx += heightAt(i) + spacing
                    }
                    advanceMonotonicPixelProgress(lastProgress, -crossedPx, abovePx, belowPx, rawProgress)
                }
            }
        }

        lastTotalItemsCount = totalItemsCount
        lastFirstIndex = first.index
        lastFirstScrolledPastPx = firstScrolledPastPx
        lastProgress = progress

        val computedThumbHeight = resolveThumbHeightPx(
            viewportHeightPx = viewportHeightPx,
            totalContentHeightPx = totalContentHeightPx,
            trackHeightPx = trackHeightPx,
            minThumbHeightPx = minThumbHeightPx,
            maxThumbHeightPx = maxThumbHeightPx,
        )
        val effectiveThumbHeight = (renderedThumbHeightPx ?: computedThumbHeight)
            .coerceIn(0f, trackHeightPx)
        val thumbTop = ((trackHeightPx - effectiveThumbHeight) * progress)
            .coerceIn(0f, (trackHeightPx - effectiveThumbHeight).coerceAtLeast(0f))
        return ChatScrollbarMetrics(
            thumbTopPx = thumbTop,
            thumbHeightPx = computedThumbHeight,
            progress = progress,
            totalContentHeightPx = totalContentHeightPx,
        )
    }

    private fun computeTotalContentHeightPx(
        totalItemsCount: Int,
        viewportHeightPx: Int,
        visibleItems: List<ChatScrollbarVisibleItem>,
        mainAxisItemSpacingPx: Int,
        itemKeyAt: (Int) -> Any?,
    ): Float {
        val first = visibleItems.first()
        val last = visibleItems.last()
        val fallbackHeightPx = computeStableEstimatedItemHeightPx(viewportHeightPx)
        val spacing = mainAxisItemSpacingPx.coerceAtLeast(0)
        var abovePx = (-first.offset).coerceAtLeast(0).toFloat()
        for (i in 0 until first.index.coerceAtLeast(0)) {
            val k = itemKeyAt(i) ?: i
            abovePx += (measuredHeightsByKey[k]?.toFloat() ?: fallbackHeightPx) + spacing
        }
        var belowPx = (last.offset + last.size - viewportHeightPx).coerceAtLeast(0).toFloat()
        for (i in (last.index + 1) until totalItemsCount) {
            val k = itemKeyAt(i) ?: i
            belowPx += (measuredHeightsByKey[k]?.toFloat() ?: fallbackHeightPx) + spacing
        }
        return viewportHeightPx.toFloat() + abovePx + belowPx
    }

    private fun computeStableEstimatedItemHeightPx(viewportHeightPx: Int): Float {
        val maxSample = viewportHeightPx.coerceAtLeast(1).toFloat()
        var sum = 0f
        var count = 0
        var fallbackSum = 0f
        var fallbackCount = 0
        for (size in measuredHeightsByKey.values) {
            if (size <= 0) continue
            val clamped = size.toFloat().coerceAtMost(maxSample)
            fallbackSum += clamped
            fallbackCount++
            if (size >= CHAT_SCROLLBAR_MIN_MEANINGFUL_ITEM_PX) {
                sum += clamped
                count++
            }
        }
        return when {
            count > 0 -> sum / count
            fallbackCount > 0 -> fallbackSum / fallbackCount
            else -> defaultItemHeightPx
        }
    }

    private fun resolveThumbHeightPx(
        viewportHeightPx: Int,
        totalContentHeightPx: Float,
        trackHeightPx: Float,
        minThumbHeightPx: Float,
        maxThumbHeightPx: Float,
    ): Float {
        val clampedMin = minThumbHeightPx.coerceAtMost(trackHeightPx)
        val clampedMax = maxThumbHeightPx.coerceIn(clampedMin, trackHeightPx)
        val ratio = (viewportHeightPx.toFloat() / totalContentHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return (trackHeightPx * ratio).coerceIn(clampedMin, clampedMax)
    }

    private fun fitsEntirelyInViewport(
        totalItemsCount: Int,
        viewportHeightPx: Int,
        visibleItems: List<ChatScrollbarVisibleItem>,
    ): Boolean {
        val first = visibleItems.first()
        val last = visibleItems.last()
        return first.index == 0 &&
            last.index >= totalItemsCount - 1 &&
            first.offset >= 0 &&
            last.offset + last.size <= viewportHeightPx + 1
    }

    private fun advanceMonotonicPixelProgress(
        prevProgress: Float,
        deltaPx: Float,
        abovePx: Float,
        belowPx: Float,
        rawProgress: Float,
    ): Float = when {
        deltaPx > 0.5f -> {
            val denom = belowPx + deltaPx
            if (denom <= 0.5f) 1f else (1f - (1f - prevProgress) * (belowPx / denom)).coerceIn(prevProgress, 1f)
        }
        deltaPx < -0.5f -> {
            val denom = abovePx + (-deltaPx)
            if (denom <= 0.5f) 0f else (prevProgress * (abovePx / denom)).coerceIn(0f, prevProgress)
        }
        else -> if (prevProgress.isNaN()) rawProgress else prevProgress
    }
}

internal fun computeChatScrollbarMetrics(
    totalItemsCount: Int,
    viewportHeightPx: Int,
    visibleItems: List<ChatScrollbarVisibleItem>,
    trackHeightPx: Float,
    minThumbHeightPx: Float,
    maxThumbHeightPx: Float = (trackHeightPx * CHAT_SCROLLBAR_MAX_TRACK_RATIO).coerceAtLeast(minThumbHeightPx),
): ChatScrollbarMetrics? = ChatScrollbarHeightTracker().compute(
    totalItemsCount = totalItemsCount,
    viewportHeightPx = viewportHeightPx,
    visibleItems = visibleItems,
    trackHeightPx = trackHeightPx,
    minThumbHeightPx = minThumbHeightPx,
    maxThumbHeightPx = maxThumbHeightPx,
)

internal const val CHAT_SCROLLBAR_MAX_TRACK_RATIO = 0.45f
private const val CHAT_SCROLLBAR_MIN_MEANINGFUL_ITEM_PX = 48
private const val CHAT_SCROLLBAR_MAX_CACHED_HEIGHTS = 1024
private const val CHAT_SCROLLBAR_MAX_INCREMENTAL_JUMP_ITEMS = 12
