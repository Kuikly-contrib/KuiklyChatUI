package com.tencent.kuiklybase.chat.compose.agent

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.geometry.CornerRadius
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.geometry.Size
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.Path
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.graphics.StrokeJoin
import com.tencent.kuikly.compose.ui.graphics.drawscope.Stroke
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuikly.compose.ui.unit.dp

internal enum class AgentGlyph {
    CHEVRON_RIGHT,
    CHEVRON_DOWN,
    CHECK,
    ERROR,
    CLOCK,
    TERMINAL,
    PENCIL,
    FILE_TEXT,
    SEARCH,
    BOT,
    SPARKLES,
    CODE,
    LIST_CHECK,
    FILES,
    HELP,
    SQUARE,
    USER,
    MESSAGE_SQUARE,
}

@Composable
internal fun AgentGlyphIcon(
    glyph: AgentGlyph,
    tint: Color,
    size: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        val stroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            AgentGlyph.CHEVRON_RIGHT -> drawPath(
                Path().apply { moveTo(9f * sx, 6f * sy); lineTo(15f * sx, 12f * sy); lineTo(9f * sx, 18f * sy) },
                tint, style = stroke,
            )
            AgentGlyph.CHEVRON_DOWN -> drawPath(
                Path().apply { moveTo(6f * sx, 9f * sy); lineTo(12f * sx, 15f * sy); lineTo(18f * sx, 9f * sy) },
                tint, style = stroke,
            )
            AgentGlyph.CHECK -> drawPath(
                Path().apply { moveTo(5f * sx, 13f * sy); lineTo(10f * sx, 18f * sy); lineTo(19f * sx, 7f * sy) },
                tint, style = stroke,
            )
            AgentGlyph.ERROR -> {
                drawCircle(tint, radius = 9f * sx, center = Offset(12f * sx, 12f * sy), style = stroke)
                drawLine(tint, Offset(12f * sx, 7.5f * sy), Offset(12f * sx, 13f * sy), 2f * sx, StrokeCap.Round)
                drawCircle(tint, radius = 1.1f * sx, center = Offset(12f * sx, 16.5f * sy))
            }
            AgentGlyph.CLOCK -> {
                drawCircle(tint, radius = 9f * sx, center = Offset(12f * sx, 12f * sy), style = stroke)
                drawPath(
                    Path().apply { moveTo(12f * sx, 7f * sy); lineTo(12f * sx, 12f * sy); lineTo(15.5f * sx, 14f * sy) },
                    tint, style = stroke,
                )
            }
            AgentGlyph.TERMINAL -> {
                drawPath(
                    Path().apply { moveTo(5f * sx, 8f * sy); lineTo(10f * sx, 12f * sy); lineTo(5f * sx, 16f * sy) },
                    tint, style = stroke,
                )
                drawLine(tint, Offset(12f * sx, 17f * sy), Offset(19f * sx, 17f * sy), 2f * sx, StrokeCap.Round)
            }
            AgentGlyph.PENCIL -> {
                drawPath(
                    Path().apply {
                        moveTo(16.5f * sx, 4.5f * sy)
                        lineTo(19.5f * sx, 7.5f * sy)
                        lineTo(8.5f * sx, 18.5f * sy)
                        lineTo(4.5f * sx, 19.5f * sy)
                        lineTo(5.5f * sx, 15.5f * sy)
                        close()
                    },
                    tint, style = stroke,
                )
            }
            AgentGlyph.SPARKLES -> {
                drawPath(
                    Path().apply {
                        moveTo(12f * sx, 3f * sy)
                        lineTo(14.2f * sx, 9.8f * sy)
                        lineTo(21f * sx, 12f * sy)
                        lineTo(14.2f * sx, 14.2f * sy)
                        lineTo(12f * sx, 21f * sy)
                        lineTo(9.8f * sx, 14.2f * sy)
                        lineTo(3f * sx, 12f * sy)
                        lineTo(9.8f * sx, 9.8f * sy)
                        close()
                    },
                    tint, style = stroke,
                )
            }
            AgentGlyph.BOT -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(4f * sx, 8f * sy),
                    size = Size(16f * sx, 11f * sy),
                    cornerRadius = CornerRadius(3f * sx, 3f * sy),
                    style = stroke,
                )
                drawLine(tint, Offset(12f * sx, 4f * sy), Offset(12f * sx, 8f * sy), 2f * sx, StrokeCap.Round)
                drawCircle(tint, radius = 1.2f * sx, center = Offset(9f * sx, 13.5f * sy))
                drawCircle(tint, radius = 1.2f * sx, center = Offset(15f * sx, 13.5f * sy))
            }
            AgentGlyph.HELP -> {
                drawCircle(tint, radius = 9f * sx, center = Offset(12f * sx, 12f * sy), style = stroke)
                drawPath(
                    Path().apply {
                        moveTo(9.5f * sx, 9.5f * sy)
                        cubicTo(9.5f * sx, 7.8f * sy, 14.5f * sx, 7.8f * sy, 14.5f * sx, 10f * sy)
                        cubicTo(14.5f * sx, 11.4f * sy, 12f * sx, 11.8f * sy, 12f * sx, 13.5f * sy)
                    },
                    tint, style = stroke,
                )
                drawCircle(tint, radius = 1.1f * sx, center = Offset(12f * sx, 16.5f * sy))
            }
            AgentGlyph.FILES -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(8f * sx, 4f * sy),
                    size = Size(11f * sx, 13f * sy),
                    cornerRadius = CornerRadius(1.5f * sx, 1.5f * sy),
                    style = stroke,
                )
                drawPath(
                    Path().apply {
                        moveTo(5f * sx, 8f * sy)
                        lineTo(5f * sx, 19.5f * sy)
                        lineTo(15f * sx, 19.5f * sy)
                    },
                    tint, style = stroke,
                )
            }
            AgentGlyph.SQUARE -> drawRect(
                tint,
                topLeft = Offset(5f * sx, 5f * sy),
                size = Size(14f * sx, 14f * sy),
                style = stroke,
            )
            AgentGlyph.CODE -> {
                drawPath(
                    Path().apply { moveTo(8f * sx, 8f * sy); lineTo(4f * sx, 12f * sy); lineTo(8f * sx, 16f * sy) },
                    tint, style = stroke,
                )
                drawPath(
                    Path().apply { moveTo(16f * sx, 8f * sy); lineTo(20f * sx, 12f * sy); lineTo(16f * sx, 16f * sy) },
                    tint, style = stroke,
                )
            }
            AgentGlyph.SEARCH -> {
                drawCircle(tint, radius = 6.5f * sx, center = Offset(10.5f * sx, 10.5f * sy), style = stroke)
                drawLine(tint, Offset(15.5f * sx, 15.5f * sy), Offset(20f * sx, 20f * sy), 2f * sx, StrokeCap.Round)
            }
            AgentGlyph.LIST_CHECK -> {
                drawLine(tint, Offset(4f * sx, 7f * sy), Offset(20f * sx, 7f * sy), 2f * sx, StrokeCap.Round)
                drawLine(tint, Offset(4f * sx, 12f * sy), Offset(20f * sx, 12f * sy), 2f * sx, StrokeCap.Round)
                drawLine(tint, Offset(4f * sx, 17f * sy), Offset(14f * sx, 17f * sy), 2f * sx, StrokeCap.Round)
            }
            else -> {
                drawRect(
                    tint,
                    topLeft = Offset(5f * sx, 4f * sy),
                    size = Size(14f * sx, 16f * sy),
                    style = stroke,
                )
                drawLine(tint, Offset(8f * sx, 9f * sy), Offset(16f * sx, 9f * sy), 1.8f * sx, StrokeCap.Round)
                drawLine(tint, Offset(8f * sx, 13f * sy), Offset(14f * sx, 13f * sy), 1.8f * sx, StrokeCap.Round)
            }
        }
    }
}
