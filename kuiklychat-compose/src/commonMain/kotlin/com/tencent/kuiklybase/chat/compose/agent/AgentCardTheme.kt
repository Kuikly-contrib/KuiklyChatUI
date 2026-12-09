package com.tencent.kuiklybase.chat.compose.agent

import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

public data class AgentCardTheme(
    val surface: Color = Color(0xFFFFFFFF),
    val surfaceSoft: Color = Color(0xFFF8FAFC),
    val surfaceMuted: Color = Color(0xFFF1F5F9),
    val line: Color = Color(0xFFE2E8F0),
    val ink: Color = Color(0xFF1E293B),
    val inkSoft: Color = Color(0xFF475569),
    val muted: Color = Color(0xFF94A3B8),
    val accent: Color = Color(0xFF2563EB),
    val accentForeground: Color = Color(0xFFFFFFFF),
    val success: Color = Color(0xFF16A34A),
    val failed: Color = Color(0xFFDC2626),
    val warning: Color = Color(0xFFD97706),
    val selection: Color = Color(0xFF2563EB),
    val runningSurface: Color = Color(0xFFEFF6FF),
    val successSurface: Color = Color(0xFFF0FDF4),
    val failedSurface: Color = Color(0xFFFEF2F2),
    val warningSurface: Color = Color(0xFFFFFBEB),
    val warningPressed: Color = Color(0xFFFEF3C7),
    val dangerPressed: Color = Color(0xFFFEE2E2),
    val disabled: Color = Color(0xFFE2E8F0),
) {
    public val shape: RoundedCornerShape get() = RoundedCornerShape(12.dp)
    public val innerShape: RoundedCornerShape get() = RoundedCornerShape(8.dp)

    public companion object {
        public val Default: AgentCardTheme = AgentCardTheme()

        public fun fromChatTheme(theme: ChatTheme): AgentCardTheme = AgentCardTheme(
            surface = Color(theme.composerColor),
            surfaceSoft = Color(theme.backgroundColor),
            surfaceMuted = Color(theme.surfaceMutedColor),
            line = Color(theme.borderColor),
            ink = Color(theme.incomingTextColor),
            inkSoft = Color(theme.inkSoftColor),
            muted = Color(theme.placeholderColor),
            accent = Color(theme.accentColor),
            accentForeground = Color(theme.accentForegroundColor),
            success = Color(theme.successColor),
            failed = Color(theme.errorColor),
            warning = Color(theme.warningColor),
            selection = Color(theme.selectionColor),
            disabled = Color(theme.chipBorderColor),
        )
    }
}
