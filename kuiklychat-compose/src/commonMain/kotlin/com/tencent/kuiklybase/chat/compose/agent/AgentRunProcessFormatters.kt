package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.State
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.unit.dp

private const val FORMATTER_CASCADE_STAGGER_SPAN = 0.34f
private const val FORMATTER_CASCADE_SLIDE_DP = 10f
private const val FORMATTER_MAX_STAGGER_ITEMS = 9

internal fun Modifier.processCurtainItem(
    progressState: State<Float>,
    rowIndex: Int,
    totalRows: Int,
): Modifier = this.graphicsLayer {
    val p = progressState.value.coerceIn(0f, 1f)
    if (p >= 0.999f || totalRows <= 0) {
        alpha = 1f; translationY = 0f
    } else if (p <= 0.001f) {
        alpha = 0f; translationY = -FORMATTER_CASCADE_SLIDE_DP.dp.toPx()
    } else {
        val cappedTotal = totalRows.coerceAtMost(FORMATTER_MAX_STAGGER_ITEMS)
        val cappedIndex = rowIndex.coerceAtMost(cappedTotal - 1)
        val step = if (cappedTotal > 1) FORMATTER_CASCADE_STAGGER_SPAN / (cappedTotal - 1).toFloat() else 0f
        val window = 1f - FORMATTER_CASCADE_STAGGER_SPAN
        val local = ((p - cappedIndex * step) / window).coerceIn(0f, 1f)
        val eased = local * local * (3f - 2f * local)
        alpha = eased
        translationY = -(1f - eased) * FORMATTER_CASCADE_SLIDE_DP.dp.toPx()
    }
}

internal fun isEffectivelyCompleted(group: AgentDisplayGroup): Boolean =
    (group.state == AgentDisplayRunState.ENDED && group.outcome == AgentRunOutcome.COMPLETED) ||
        (group.autoCollapsed && group.finalAnswerRecordId != null && group.warning == null)

public fun buildAgentGroupLead(group: AgentDisplayGroup, strings: AgentStrings = AgentStrings.Default): String = when {
    group.warning != null -> group.warning
    group.state == AgentDisplayRunState.ACTIVE -> strings.executing
    isEffectivelyCompleted(group) ->
        if (group.finalAnswerRecordId == null && group.answerRecordIds.isEmpty()) strings.completedWithoutAnswer else strings.completed
    else -> strings.executionProcess
}

public fun buildAgentGroupMetrics(group: AgentDisplayGroup, strings: AgentStrings = AgentStrings.Default): String {
    val intermediateReplies = group.processRecords.count { it.kind == AgentCardKind.ASSISTANT_MESSAGE }
    return buildList {
        if (group.toolCallCount > 0) add(strings.toolCallsMetricFormat(group.toolCallCount))
        if (group.reasoningCount > 0) add(strings.reasoningMetricFormat(group.reasoningCount))
        if (group.fileChangeCount > 0) add(strings.fileChangeMetricFormat(group.fileChangeCount))
        if (group.planCount > 0) add(strings.planMetricFormat(group.planCount))
        if (group.noticeCount > 0) add(strings.noticeMetricFormat(group.noticeCount))
        if (intermediateReplies > 0) add(strings.intermediateReplyMetricFormat(intermediateReplies))
    }.joinToString(" · ")
}

public fun formatAgentLiveClock(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    val mm = mins.toString().padStart(2, '0')
    val ss = secs.toString().padStart(2, '0')
    return if (hours > 0L) "$hours:$mm:$ss" else "$mm:$ss"
}

public fun formatAgentDuration(
    durationMs: Long?,
    strings: AgentStrings = AgentStrings.Default,
): String? {
    val ms = durationMs ?: return null
    if (ms < 0L) return null
    val sec = (ms / 1000L).coerceAtLeast(1L)
    return if (sec < 60L) strings.secondsFormat(sec) else {
        val mins = sec / 60L
        val rem = sec % 60L
        if (rem == 0L) strings.minutesFormat(mins) else strings.minutesSecondsFormat(mins, rem)
    }
}
