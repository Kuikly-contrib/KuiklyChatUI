package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.animation.core.Animatable
import com.tencent.kuikly.compose.animation.core.FastOutSlowInEasing
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.interaction.MutableInteractionSource
import com.tencent.kuikly.compose.foundation.interaction.collectIsPressedAsState
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.text.SpanStyle
import com.tencent.kuikly.compose.ui.text.buildAnnotatedString
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.text.withStyle
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock

private const val ROLL_ANIM_MS = 200
private const val ROLL_DISTANCE_DP = 16f
private val CLIP_RECT_SHAPE = RoundedCornerShape(0.dp)

@Composable
internal fun CompactProcessGroupHeader(
    group: AgentDisplayGroup,
    headerModel: AgentCompactHeaderModel,
    displayedRolling: AgentRollingStatus?,
    isExpanded: Boolean,
    hasProcess: Boolean,
    theme: AgentCardTheme,
    strings: AgentStrings,
    showDuration: Boolean,
    activityIcon: (@Composable (AgentProcessActivity, Color, Boolean) -> Unit)?,
    onToggle: () -> Unit,
) {
    val isActive = headerModel.isActive
    val isFailed = group.outcome == AgentRunOutcome.FAILED || group.outcome == AgentRunOutcome.INTERRUPTED
    val isWarning = group.observationLost || group.cancelRequested ||
        group.outcome == AgentRunOutcome.CANCELLED ||
        (group.state == AgentDisplayRunState.ENDED && group.outcome == AgentRunOutcome.UNKNOWN)

    val startAnchorMs = remember(group.groupId, group.startedAtMs) {
        group.startedAtMs ?: Clock.System.now().toEpochMilliseconds()
    }
    var nowMs by remember(group.groupId, isActive, showDuration) {
        mutableLongStateOf(Clock.System.now().toEpochMilliseconds())
    }
    if (showDuration && isActive) {
        LaunchedEffect(group.groupId, startAnchorMs) {
            while (true) {
                nowMs = Clock.System.now().toEpochMilliseconds()
                delay(1000L)
            }
        }
    }
    val liveDurationMs = if (isActive) (nowMs - startAnchorMs).coerceAtLeast(0L) else group.durationMs
    val durationText = when {
        !showDuration -> null
        isActive -> formatAgentLiveClock(liveDurationMs ?: 0L)
        else -> formatAgentDuration(liveDurationMs, strings)
    }

    var renderedRolling by remember(group.groupId) { mutableStateOf(displayedRolling) }
    var previousRolling by remember(group.groupId) { mutableStateOf<AgentRollingStatus?>(null) }
    var lastRollKey by remember(group.groupId) { mutableStateOf(displayedRolling?.rollKey) }
    val rollAnim = remember(group.groupId) { Animatable(1f) }
    val latestDisplayed by rememberUpdatedState(displayedRolling)

    if (displayedRolling != null && displayedRolling.rollKey == lastRollKey && renderedRolling != displayedRolling) {
        renderedRolling = displayedRolling
    }

    LaunchedEffect(group.groupId, displayedRolling?.rollKey) {
        val next = latestDisplayed
        when {
            next == null -> {
                previousRolling = null; renderedRolling = null; lastRollKey = null; rollAnim.snapTo(1f)
            }
            lastRollKey == null -> {
                previousRolling = null; renderedRolling = next; lastRollKey = next.rollKey; rollAnim.snapTo(1f)
            }
            next.rollKey != lastRollKey -> {
                previousRolling = renderedRolling; renderedRolling = next; lastRollKey = next.rollKey
                rollAnim.snapTo(0f)
                rollAnim.animateTo(1f, animationSpec = tween(durationMillis = ROLL_ANIM_MS, easing = FastOutSlowInEasing))
                previousRolling = null
            }
        }
    }

    val showRollingTicker = !isExpanded && isActive && renderedRolling != null
    val rollProgressState = rollAnim.asState()
    val shimmerState = if (showRollingTicker) rememberAgentShimmerState(durationMillis = 1600) else null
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .graphicsLayer { val s = if (pressed) 0.992f else 1f; scaleX = s; scaleY = s }
            .clip(theme.shape)
            .background(surface, theme.shape)
            .border(1.dp, border, theme.shape)
            .heightIn(min = 42.dp)
            .then(
                if (hasProcess) Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onToggle)
                else Modifier,
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            showRollingTicker -> AgentCompactActivityIcon(renderedRolling!!.activity, theme.accent, true, activityIcon, Modifier.padding(end = 8.dp))
            isActive -> AgentCompactActivityIcon(headerModel.activity, theme.accent, true, activityIcon, Modifier.padding(end = 8.dp))
            isFailed -> AgentGlyphIcon(AgentGlyph.ERROR, theme.failed, 15.dp, Modifier.padding(end = 8.dp))
            isWarning -> AgentGlyphIcon(AgentGlyph.CLOCK, theme.warning, 15.dp, Modifier.padding(end = 8.dp))
            group.isIntermediateSegment -> AgentCompactActivityIcon(headerModel.activity, theme.muted, false, activityIcon, Modifier.padding(end = 8.dp))
            else -> AgentGlyphIcon(AgentGlyph.CHECK, theme.success, 15.dp, Modifier.padding(end = 8.dp))
        }

        if (showRollingTicker) {
            CompactRollingLabelTicker(
                previousLabel = previousRolling?.label,
                currentLabel = renderedRolling!!.label,
                inkColor = theme.ink,
                rollProgressState = rollProgressState,
                shimmerState = shimmerState!!,
                modifier = Modifier.weight(1f),
            )
        } else {
            val title = if (isExpanded) headerModel.expandedTitle else headerModel.collapsedDoneTitle
            val note = headerModel.trailingNote
            val titleColor = if (isFailed) theme.failed else theme.ink
            val noteColor = when {
                headerModel.isErrorNote -> theme.failed
                headerModel.isWarningNote -> theme.warning
                else -> theme.muted
            }
            val headerText = remember(title, note, titleColor, noteColor) {
                buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = titleColor)) {
                        append(title)
                    }
                    if (!note.isNullOrBlank()) {
                        withStyle(SpanStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal, color = noteColor)) {
                            append(" · ")
                            append(note)
                        }
                    }
                }
            }
            Text(text = headerText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }

        if (!durationText.isNullOrBlank()) {
            AgentGlyphIcon(AgentGlyph.CLOCK, if (isActive) theme.inkSoft else theme.muted, 12.dp, Modifier.padding(start = 8.dp, end = 4.dp))
            Text(
                text = durationText, fontSize = 11.sp,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                color = if (isActive) theme.selection else theme.muted, maxLines = 1,
            )
        }
        if (hasProcess) {
            AgentGlyphIcon(
                glyph = AgentGlyph.CHEVRON_RIGHT, tint = theme.muted, size = 14.dp,
                modifier = Modifier.padding(start = 6.dp).graphicsLayer { rotationZ = if (isExpanded) 90f else 0f },
            )
        }
    }
}

@Composable
private fun CompactRollingLabelTicker(
    previousLabel: String?,
    currentLabel: String,
    inkColor: Color,
    rollProgressState: State<Float>,
    shimmerState: State<Float>,
    modifier: Modifier = Modifier,
) {
    val shouldAnimate = previousLabel != null && previousLabel != currentLabel
    Box(
        modifier = modifier
            .clip(CLIP_RECT_SHAPE)
            .graphicsLayer { alpha = 0.72f + 0.28f * agentShimmerWaveIntensity(shimmerState.value) },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (shouldAnimate) {
            Text(
                text = previousLabel!!, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
                color = inkColor, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().graphicsLayer {
                    val t = rollProgressState.value.coerceIn(0f, 1f)
                    translationY = -t * ROLL_DISTANCE_DP.dp.toPx()
                    alpha = 1f - t
                },
            )
            Text(
                text = currentLabel, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
                color = inkColor, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().graphicsLayer {
                    val t = rollProgressState.value.coerceIn(0f, 1f)
                    translationY = (1f - t) * ROLL_DISTANCE_DP.dp.toPx()
                    alpha = t
                },
            )
        } else {
            Text(
                text = currentLabel, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
                color = inkColor, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
