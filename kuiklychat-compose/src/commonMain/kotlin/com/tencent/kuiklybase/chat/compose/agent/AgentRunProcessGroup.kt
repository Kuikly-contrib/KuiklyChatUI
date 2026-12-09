package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.animation.core.Animatable
import com.tencent.kuikly.compose.animation.core.FastOutSlowInEasing
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.interaction.collectIsPressedAsState
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxHeight
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.graphics.drawscope.Stroke
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlin.math.abs

private const val INITIAL_INLINE_PROCESS_ITEMS = 8
private const val INLINE_PROCESS_PAGE_STEP = 16
private const val FOOTER_COLLAPSE_MIN_ITEMS = 4
private const val EXPAND_ANIM_MS = 170
private const val COLLAPSE_ANIM_MS = 110
private const val CASCADE_STAGGER_SPAN = 0.34f
private const val CASCADE_SLIDE_DP = 10f

@Composable
public fun AgentRunProcessGroupSection(
    group: AgentDisplayGroup,
    foldStateProvider: () -> AgentRunFoldState,
    timelineStateProvider: () -> AgentCardTimelineState,
    onToggleGroup: (groupId: String, currentlyExpanded: Boolean) -> Unit,
    onCardAction: (AgentCardAction) -> Unit,
    modifier: Modifier = Modifier,
    theme: AgentCardTheme = AgentCardTheme.Default,
    strings: AgentStrings = AgentStrings.Default,
) {
    val foldState = foldStateProvider()
    val timelineState = timelineStateProvider()
    val isExpanded = when {
        group.groupId in foldState.manuallyExpandedRuns -> true
        group.groupId in foldState.manuallyCollapsedRuns -> false
        else -> !group.autoCollapsed
    }

    val progressAnim = remember(group.groupId) { Animatable(if (isExpanded) 1f else 0f) }
    val progressState: State<Float> = progressAnim.asState()
    var shouldRenderRows by remember(group.groupId) { mutableStateOf(isExpanded) }
    var visibleLimit by remember(group.groupId) { mutableIntStateOf(INITIAL_INLINE_PROCESS_ITEMS) }

    if (isExpanded && !shouldRenderRows) shouldRenderRows = true

    LaunchedEffect(isExpanded) {
        val target = if (isExpanded) 1f else 0f
        if (isExpanded) shouldRenderRows = true
        else if (visibleLimit > INITIAL_INLINE_PROCESS_ITEMS) visibleLimit = INITIAL_INLINE_PROCESS_ITEMS
        if (abs(progressAnim.value - target) > 0.001f) {
            progressAnim.animateTo(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = if (isExpanded) EXPAND_ANIM_MS else COLLAPSE_ANIM_MS,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
        if (!isExpanded && progressAnim.value <= 0.001f) shouldRenderRows = false
    }

    val effectiveGroup = if (group.isExpanded == isExpanded) group else group.copy(isExpanded = isExpanded)

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        AgentRunProcessGroupHeader(
            group = effectiveGroup,
            onToggle = { onToggleGroup(group.groupId, isExpanded) },
            theme = theme,
            strings = strings,
            expandProgressState = progressState,
        )

        val totalCount = group.processRecords.size
        val showAllProcess = group.groupId in foldState.expandedAllRuns
        if (shouldRenderRows && totalCount > 0) {
            val visibleRecords = remember(group.processRecords, visibleLimit, group.state, showAllProcess) {
                if (showAllProcess || totalCount <= visibleLimit) group.processRecords
                else if (group.state == AgentDisplayRunState.ACTIVE) group.processRecords.takeLast(visibleLimit)
                else group.processRecords.subList(0, visibleLimit)
            }
            val hiddenCount = (totalCount - visibleRecords.size).coerceAtLeast(0)
            val showFooter = hiddenCount > 0 ||
                (group.state != AgentDisplayRunState.ACTIVE && totalCount >= FOOTER_COLLAPSE_MIN_ITEMS)
            val totalCurtainRows = visibleRecords.size + if (showFooter) 1 else 0

            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.matchParentSize()
                        .padding(start = 10.dp, top = 2.dp, bottom = 6.dp)
                        .graphicsLayer { alpha = progressState.value.coerceIn(0f, 1f) },
                ) {
                    Box(modifier = Modifier.width(1.5.dp).fillMaxHeight().background(theme.line))
                }
                Column(modifier = Modifier.fillMaxWidth().padding(start = 21.dp)) {
                    visibleRecords.forEachIndexed { index, record ->
                        key(record.recordId) {
                            AgentSessionCard(
                                record = record, theme = theme, strings = strings, interactive = isExpanded,
                                timelineState = timelineState, onAction = onCardAction,
                                modifier = Modifier.processCurtainItem(progressState, index, totalCurtainRows),
                            )
                        }
                    }
                    if (showFooter) {
                        val nextStep = hiddenCount.coerceAtMost(INLINE_PROCESS_PAGE_STEP)
                        AgentRunGroupInlineFooter(
                            isActive = group.state == AgentDisplayRunState.ACTIVE,
                            hiddenCount = hiddenCount, nextStepCount = nextStep,
                            interactive = isExpanded, theme = theme, strings = strings,
                            onExpandMore = { visibleLimit = (visibleLimit + INLINE_PROCESS_PAGE_STEP).coerceAtMost(totalCount) },
                            onCollapse = { onToggleGroup(group.groupId, true) },
                            modifier = Modifier.processCurtainItem(progressState, visibleRecords.size, totalCurtainRows),
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.processCurtainItem(
    progressState: State<Float>,
    rowIndex: Int,
    totalRows: Int,
): Modifier = this.graphicsLayer {
    val p = progressState.value.coerceIn(0f, 1f)
    if (p >= 0.999f || totalRows <= 0) {
        alpha = 1f; translationY = 0f
    } else if (p <= 0.001f) {
        alpha = 0f; translationY = -CASCADE_SLIDE_DP.dp.toPx()
    } else {
        val cappedTotal = totalRows.coerceAtMost(INITIAL_INLINE_PROCESS_ITEMS + 1)
        val cappedIndex = rowIndex.coerceAtMost(cappedTotal - 1)
        val step = if (cappedTotal > 1) CASCADE_STAGGER_SPAN / (cappedTotal - 1).toFloat() else 0f
        val window = 1f - CASCADE_STAGGER_SPAN
        val local = ((p - cappedIndex * step) / window).coerceIn(0f, 1f)
        val eased = local * local * (3f - 2f * local)
        alpha = eased
        translationY = -(1f - eased) * CASCADE_SLIDE_DP.dp.toPx()
    }
}

@Composable
public fun AgentRunProcessGroupHeader(
    group: AgentDisplayGroup,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    theme: AgentCardTheme = AgentCardTheme.Default,
    strings: AgentStrings = AgentStrings.Default,
    expandProgressState: State<Float>? = null,
) {
    val isActive = group.state == AgentDisplayRunState.ACTIVE
    val isFailed = group.outcome == AgentRunOutcome.FAILED || group.outcome == AgentRunOutcome.INTERRUPTED
    val isWarning = group.observationLost || group.cancelRequested ||
        group.outcome == AgentRunOutcome.CANCELLED ||
        (group.state == AgentDisplayRunState.ENDED && group.outcome == AgentRunOutcome.UNKNOWN)

    val startAnchorMs = remember(group.groupId, group.startedAtMs) {
        group.startedAtMs ?: Clock.System.now().toEpochMilliseconds()
    }
    var nowMs by remember(group.groupId, isActive) {
        mutableLongStateOf(Clock.System.now().toEpochMilliseconds())
    }
    if (isActive) {
        LaunchedEffect(group.groupId, startAnchorMs) {
            while (true) {
                nowMs = Clock.System.now().toEpochMilliseconds()
                delay(1000L)
            }
        }
    }

    val liveDurationMs = if (isActive) (nowMs - startAnchorMs).coerceAtLeast(0L) else group.durationMs
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val baseSurface = when {
        isFailed -> theme.failedSurface
        isWarning -> theme.warningSurface
        else -> theme.surfaceSoft
    }
    val surface = when {
        !pressed -> baseSurface
        isFailed -> theme.dangerPressed
        isWarning -> theme.warningPressed
        else -> theme.surfaceMuted
    }
    val border = when {
        isFailed -> theme.failed
        isWarning -> theme.warning
        else -> theme.line
    }

    val lead = buildAgentGroupLead(group, strings)
    val metrics = buildAgentGroupMetrics(group, strings)
    val durationText = if (isActive) formatAgentLiveClock(liveDurationMs ?: 0L) else formatAgentDuration(liveDurationMs, strings)
    val headerA11y = listOfNotNull(lead, metrics.takeIf { it.isNotBlank() }, durationText?.takeIf { it.isNotBlank() }).joinToString(" ")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .graphicsLayer { val s = if (pressed) 0.992f else 1f; scaleX = s; scaleY = s }
            .clip(theme.shape)
            .background(surface, theme.shape)
            .border(1.dp, border, theme.shape)
            .heightIn(min = 42.dp)
            .semantics { contentDescription = headerA11y }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            isActive -> AgentRunningSpinner(
                color = theme.accent,
                size = 14.dp,
                modifier = Modifier.padding(end = 8.dp),
            )
            isFailed -> AgentGlyphIcon(AgentGlyph.ERROR, theme.failed, 15.dp, Modifier.padding(end = 8.dp))
            isWarning -> AgentGlyphIcon(AgentGlyph.CLOCK, theme.warning, 15.dp, Modifier.padding(end = 8.dp))
            isEffectivelyCompleted(group) ->
                AgentGlyphIcon(AgentGlyph.CHECK, theme.success, 15.dp, Modifier.padding(end = 8.dp))
            else -> AgentGlyphIcon(AgentGlyph.SPARKLES, theme.inkSoft, 15.dp, Modifier.padding(end = 8.dp))
        }
        Text(
            text = lead, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            color = if (isFailed) theme.failed else theme.ink, maxLines = 1,
            modifier = if (metrics.isBlank()) Modifier.weight(1f) else Modifier,
        )
        if (metrics.isNotBlank()) {
            Text(
                text = "· $metrics", fontSize = 11.sp, color = theme.muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
        }
        if (!durationText.isNullOrBlank()) {
            AgentGlyphIcon(AgentGlyph.CLOCK, if (isActive) theme.inkSoft else theme.muted, 12.dp, Modifier.padding(start = 8.dp, end = 4.dp))
            Text(
                text = durationText, fontSize = 11.sp,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                color = if (isActive) theme.selection else theme.muted, maxLines = 1,
            )
        }
        if (group.processRecords.isNotEmpty()) {
            AgentGlyphIcon(
                glyph = AgentGlyph.CHEVRON_RIGHT, tint = theme.muted, size = 14.dp,
                modifier = Modifier.padding(start = 6.dp).graphicsLayer {
                    val p = expandProgressState?.value ?: if (group.isExpanded) 1f else 0f
                    rotationZ = p.coerceIn(0f, 1f) * 90f
                },
            )
        }
    }
}

@Composable
private fun AgentRunGroupInlineFooter(
    isActive: Boolean,
    hiddenCount: Int,
    nextStepCount: Int,
    interactive: Boolean,
    theme: AgentCardTheme,
    strings: AgentStrings,
    onExpandMore: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val moreSource = remember { MutableInteractionSource() }
    val morePressed by moreSource.collectIsPressedAsState()
    val collapseSource = remember { MutableInteractionSource() }
    val collapsePressed by collapseSource.collectIsPressedAsState()
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 3.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hiddenCount > 0) {
            val label = when {
                isActive -> strings.viewEarlierItemsFormat(nextStepCount, hiddenCount)
                hiddenCount <= nextStepCount -> strings.expandRemainingFormat(hiddenCount)
                else -> strings.continueExpandFormat(nextStepCount, hiddenCount)
            }
            Row(
                modifier = Modifier.clip(theme.innerShape)
                    .background(if (morePressed && interactive) theme.surfaceMuted else theme.surfaceSoft, theme.innerShape)
                    .border(1.dp, theme.line, theme.innerShape)
                    .semantics { contentDescription = label }
                    .clickable(enabled = interactive, interactionSource = moreSource, indication = null, onClick = onExpandMore)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AgentGlyphIcon(AgentGlyph.CHEVRON_DOWN, theme.inkSoft, 12.dp, Modifier.padding(end = 5.dp))
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = theme.inkSoft)
            }
        }
        Row(
            modifier = Modifier.clip(theme.innerShape)
                .background(if (collapsePressed && interactive) theme.surfaceMuted else theme.surface, theme.innerShape)
                .border(1.dp, theme.line, theme.innerShape)
                .semantics { contentDescription = strings.collapseProcess }
                .clickable(enabled = interactive, interactionSource = collapseSource, indication = null, onClick = onCollapse)
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.collapseProcess, fontSize = 11.sp, color = theme.muted)
        }
    }
}

private fun isEffectivelyCompleted(group: AgentDisplayGroup): Boolean =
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
