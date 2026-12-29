package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.PaddingValues
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.lazy.LazyColumn
import com.tencent.kuikly.compose.foundation.lazy.items
import com.tencent.kuikly.compose.foundation.lazy.rememberLazyListState
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private const val MAX_PROCESS_PANEL_HEIGHT_DP = 320f
private const val MIN_PROCESS_PANEL_HEIGHT_DP = 58f
private const val PROCESS_ROW_ESTIMATE_DP = 46f
private const val PROCESS_PANEL_VERTICAL_PADDING_DP = 12f
private const val PROCESS_PANEL_ITEM_SPACING_DP = 4f
private const val INLINE_COLUMN_MAX_RECORDS = 6
private const val PROCESS_TITLE_MINIMUM_MS = 150L
private val PROCESS_PANEL_SHAPE = RoundedCornerShape(10.dp)

public fun isAgentCompactGroupExpanded(
    group: AgentDisplayGroup,
    foldState: AgentRunFoldState,
    expandWhileActive: Boolean = false,
): Boolean = when {
    expandWhileActive && (group.state == AgentDisplayRunState.ACTIVE || (group.isIntermediateSegment && !group.autoCollapsed)) ->
        group.groupId !in foldState.manuallyCollapsedRuns
    foldState.viewMode == AgentFoldViewMode.VERBOSE ->
        group.groupId !in foldState.manuallyCollapsedRuns
    else ->
        group.groupId in foldState.manuallyExpandedRuns
}

public fun computeAgentCompactPanelHeightDp(
    recordCount: Int,
    hasExpandedDetail: Boolean,
): Float {
    if (hasExpandedDetail) return MAX_PROCESS_PANEL_HEIGHT_DP
    val spacing = (recordCount - 1).coerceAtLeast(0) * PROCESS_PANEL_ITEM_SPACING_DP
    val estimated = recordCount * PROCESS_ROW_ESTIMATE_DP + spacing + PROCESS_PANEL_VERTICAL_PADDING_DP
    return estimated.coerceIn(MIN_PROCESS_PANEL_HEIGHT_DP, MAX_PROCESS_PANEL_HEIGHT_DP)
}

/**
 * Compact bordered process-group card matching desktop DSH presentation:
 * collapsed by default to a single line with 150ms-throttled vertical rolling live status,
 * expanding atomically in a single frame into a lightweight Column (<= 6 items) or bounded
 * LazyColumn with auto-follow on active runs.
 */
@Composable
public fun AgentCompactRunProcessGroupSection(
    group: AgentDisplayGroup,
    foldStateProvider: () -> AgentRunFoldState,
    timelineStateProvider: () -> AgentCardTimelineState,
    onToggleGroup: (groupId: String, currentlyExpanded: Boolean) -> Unit,
    onCardAction: (AgentCardAction) -> Unit,
    modifier: Modifier = Modifier,
    theme: AgentCardTheme = AgentCardTheme.Default,
    strings: AgentStrings = AgentStrings.Default,
    showDuration: Boolean = true,
    expandWhileActive: Boolean = false,
    activityIcon: (@Composable (AgentProcessActivity, Color, Boolean) -> Unit)? = null,
) {
    val latestFoldStateProvider by rememberUpdatedState(foldStateProvider)
    val isExpanded by remember(
        group.groupId,
        group.state,
        group.isIntermediateSegment,
        group.autoCollapsed,
        expandWhileActive,
    ) {
        derivedStateOf {
            isAgentCompactGroupExpanded(group, latestFoldStateProvider(), expandWhileActive = expandWhileActive)
        }
    }
    val hasProcess = group.processRecords.isNotEmpty()
    val headerModel = remember(group) { buildAgentCompactGroupHeader(group) }
    val displayedRolling = rememberThrottledRollingStatus(
        groupId = group.groupId,
        active = headerModel.isActive,
        desired = headerModel.rollingStatus,
    )

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        CompactProcessGroupHeader(
            group = group,
            headerModel = headerModel,
            displayedRolling = displayedRolling,
            isExpanded = isExpanded,
            hasProcess = hasProcess,
            theme = theme,
            strings = strings,
            showDuration = showDuration,
            activityIcon = activityIcon,
            onToggle = { if (hasProcess) onToggleGroup(group.groupId, isExpanded) },
        )

        if (isExpanded && hasProcess) {
            CompactProcessExpandablePanel(
                group = group,
                isExpanded = isExpanded,
                isActive = headerModel.isActive,
                timelineStateProvider = timelineStateProvider,
                theme = theme,
                strings = strings,
                activityIcon = activityIcon,
                onCardAction = onCardAction,
            )
        }
    }
}

@Composable
private fun CompactProcessExpandablePanel(
    group: AgentDisplayGroup,
    isExpanded: Boolean,
    isActive: Boolean,
    timelineStateProvider: () -> AgentCardTimelineState,
    theme: AgentCardTheme,
    strings: AgentStrings,
    activityIcon: (@Composable (AgentProcessActivity, Color, Boolean) -> Unit)?,
    onCardAction: (AgentCardAction) -> Unit,
) {
    val timelineState = timelineStateProvider()
    val hasExpandedDetail = remember(group.processRecords, timelineState.expanded, timelineState.expandedBodies) {
        group.processRecords.any { it.recordId in timelineState.expanded || it.recordId in timelineState.expandedBodies }
    }
    val useNestedScroll = group.processRecords.size > INLINE_COLUMN_MAX_RECORDS || hasExpandedDetail
    val targetPanelHeightDp = remember(group.processRecords.size, hasExpandedDetail) {
        computeAgentCompactPanelHeightDp(group.processRecords.size, hasExpandedDetail)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PROCESS_PANEL_SHAPE)
                .background(theme.surfaceSoft)
                .border(0.5.dp, theme.line, PROCESS_PANEL_SHAPE),
        ) {
            if (useNestedScroll) {
                val listState = rememberLazyListState()
                var previousCount by remember(group.groupId) { mutableStateOf(group.processRecords.size) }
                LaunchedEffect(group.processRecords.size, isExpanded, isActive) {
                    val count = group.processRecords.size
                    if (isExpanded && isActive && count > previousCount && count > 0) {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: Int.MAX_VALUE
                        if (!listState.canScrollForward || lastVisible >= previousCount - 3) {
                            listState.animateScrollToItem(count - 1)
                        }
                    }
                    previousCount = count
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().height(targetPanelHeightDp.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(items = group.processRecords, key = { it.recordId }) { record ->
                        AgentCompactProcessRow(
                            record = record, timelineState = timelineState, interactive = isExpanded,
                            theme = theme, strings = strings, onAction = onCardAction, activityIcon = activityIcon,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    group.processRecords.forEach { record ->
                        key(record.recordId) {
                            AgentCompactProcessRow(
                                record = record, timelineState = timelineState, interactive = isExpanded,
                                theme = theme, strings = strings, onAction = onCardAction, activityIcon = activityIcon,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberThrottledRollingStatus(
    groupId: String,
    active: Boolean,
    desired: AgentRollingStatus?,
): AgentRollingStatus? {
    var displayed by remember(groupId) { mutableStateOf(if (active) desired else null) }
    var lastCommitMark by remember(groupId) { mutableStateOf<TimeMark?>(null) }
    val latestDesired by rememberUpdatedState(desired)

    if (!active || desired == null) {
        if (displayed != null) {
            displayed = null
            lastCommitMark = null
        }
    } else if (displayed == null) {
        displayed = desired
        lastCommitMark = TimeSource.Monotonic.markNow()
    }

    LaunchedEffect(groupId, active, desired) {
        if (!active || desired == null) {
            displayed = null
            lastCommitMark = null
            return@LaunchedEffect
        }
        if (displayed == desired) return@LaunchedEffect
        val mark = lastCommitMark
        if (mark != null) {
            val remainingMs = PROCESS_TITLE_MINIMUM_MS - mark.elapsedNow().inWholeMilliseconds
            if (remainingMs > 0L) delay(remainingMs)
        }
        val next = latestDesired
        if (next != null) {
            displayed = next
            lastCommitMark = TimeSource.Monotonic.markNow()
        }
    }
    return if (active) displayed ?: desired else null
}
