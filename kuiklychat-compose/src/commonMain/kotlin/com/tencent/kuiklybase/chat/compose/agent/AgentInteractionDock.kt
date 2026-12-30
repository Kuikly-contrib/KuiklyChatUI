package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.extension.keyboardHeightChange
import com.tencent.kuikly.compose.foundation.LiquidGlassStyle
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.lazy.LazyColumn
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.platform.LocalConfiguration
import com.tencent.kuikly.compose.ui.platform.LocalFocusManager
import com.tencent.kuikly.compose.ui.platform.LocalSoftwareKeyboardController
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.text.style.TextOverflow
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.ui.chatLiquidGlass

/**
 * Floating minimizable queue dock for pending Agent approvals and questions.
 */
@Composable
public fun AgentInteractionDock(
    record: AgentCardRecord,
    modifier: Modifier = Modifier,
    theme: AgentCardTheme = AgentCardTheme.Default,
    strings: AgentStrings = AgentStrings.Default,
    statusText: String = "",
    errorText: String = "",
    queueIndex: Int = 0,
    queueCount: Int = 1,
    minimized: Boolean = false,
    busy: Boolean = false,
    showRefresh: Boolean = false,
    enableLiquidGlass: Boolean = false,
    draft: AgentQuestionDraftState = AgentQuestionDraftState(),
    onDraftChange: (AgentQuestionDraftState) -> Unit = {},
    onToggleMinimize: () -> Unit = {},
    onNextQueue: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onAction: (AgentCardAction) -> Unit = {},
    extraBannerContent: (@Composable () -> Unit)? = null,
    footerContent: (@Composable () -> Unit)? = null,
) {
    val interaction = record.interaction ?: return
    val configuration = LocalConfiguration.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    var keyboardHeight by remember { mutableFloatStateOf(0f) }
    val cardShape = RoundedCornerShape(14.dp)
    val cardSurface = if (enableLiquidGlass) Color.Transparent else theme.surface
    val borderColor = theme.warning.copy(alpha = 0.42f)
    val maxBodyHeight = (configuration.screenHeightDp - keyboardHeight - 310f).coerceIn(136f, 300f)
    val effectiveStatus = statusText.ifBlank {
        if (interaction.kind == AgentInteractionKind.APPROVAL) strings.waitingApproval else strings.waitingQuestion
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .keyboardHeightChange { event -> keyboardHeight = event.height.coerceAtLeast(0f) }
            .padding(start = 12.dp, end = 12.dp, bottom = (if (keyboardHeight > 0.5f) keyboardHeight + 8f else 6f).dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardSurface, cardShape)
                .chatLiquidGlass(style = LiquidGlassStyle.REGULAR, interactive = false, enable = enableLiquidGlass)
                .border(1.dp, borderColor, cardShape)
                .clickable(enabled = minimized) { onToggleMinimize() },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(3.5.dp))
                        .background(theme.warning),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = effectiveStatus,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = theme.warning,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (minimized) {
                        Text(
                            text = interaction.title,
                            fontSize = 12.sp,
                            color = theme.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (queueCount > 1) {
                    val queueText = "${queueIndex + 1}/$queueCount"
                    Text(
                        text = queueText,
                        fontSize = 11.sp,
                        color = theme.inkSoft,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(theme.surfaceMuted)
                            .semantics { contentDescription = queueText }
                            .clickable(enabled = !busy, onClick = onNextQueue)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (showRefresh && !busy) {
                    Text(
                        text = "刷新",
                        fontSize = 11.sp,
                        color = theme.accent,
                        modifier = Modifier
                            .semantics { contentDescription = "刷新" }
                            .clickable(onClick = onRefresh)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
                AgentGlyphIcon(
                    glyph = AgentGlyph.CHEVRON_DOWN,
                    tint = theme.muted,
                    size = 14.dp,
                    modifier = Modifier
                        .semantics { contentDescription = if (minimized) strings.expandAll else strings.collapse }
                        .clickable {
                            focus.clearFocus()
                            keyboard?.hide()
                            onToggleMinimize()
                        }
                        .padding(4.dp)
                        .graphicsLayer { rotationZ = if (minimized) 180f else 0f },
                )
            }
            if (!minimized) {
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(theme.line))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxBodyHeight.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    if (extraBannerContent != null) {
                        item(key = "extra_banner") { extraBannerContent() }
                    }
                    item(key = "interaction_card_${record.recordId}") {
                        AgentInteractionCard(
                            record = record,
                            theme = theme,
                            strings = strings,
                            draft = draft,
                            onDraftChange = onDraftChange,
                            onAction = onAction,
                        )
                    }
                    if (errorText.isNotBlank()) {
                        item(key = "error_text") {
                            Spacer(Modifier.height(6.dp))
                            Text(text = errorText, fontSize = 11.sp, color = theme.failed)
                        }
                    }
                    if (footerContent != null) {
                        item(key = "footer") { footerContent() }
                    }
                }
            }
        }
    }
}
