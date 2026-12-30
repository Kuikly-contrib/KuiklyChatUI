package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.tencent.kuikly.compose.animation.core.LinearEasing
import com.tencent.kuikly.compose.animation.core.RepeatMode
import com.tencent.kuikly.compose.animation.core.animateFloat
import com.tencent.kuikly.compose.animation.core.infiniteRepeatable
import com.tencent.kuikly.compose.animation.core.rememberInfiniteTransition
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.Canvas
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.shape.CircleShape
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.geometry.CornerRadius
import com.tencent.kuikly.compose.ui.geometry.Offset
import com.tencent.kuikly.compose.ui.geometry.Size
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.graphics.Path
import com.tencent.kuikly.compose.ui.graphics.StrokeCap
import com.tencent.kuikly.compose.ui.graphics.graphicsLayer
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Per-attachment upload lifecycle stage rendered inside [ChatAttachmentFilmstrip]. */
public enum class ChatAttachmentUploadStage {
    IDLE,
    UPLOADING,
    READY,
    FAILED,
}

/** Per-attachment upload state rendered on composer thumbnails and file cards. */
public data class ChatAttachmentUploadState(
    val stage: ChatAttachmentUploadStage = ChatAttachmentUploadStage.IDLE,
    val progress: Float? = null,
    val errorMessage: String? = null,
)

internal enum class ChatFileBadgePalette(
    val fill: Color,
    val fold: Color,
    val label: String,
) {
    PDF(Color(0xFFE53935), Color(0xFFB71C1C), "PDF"),
    WORD(Color(0xFF2563EB), Color(0xFF1D4ED8), "DOC"),
    SHEET(Color(0xFF16A34A), Color(0xFF15803D), "XLS"),
    SLIDE(Color(0xFFEA580C), Color(0xFFC2410C), "PPT"),
    ARCHIVE(Color(0xFFD97706), Color(0xFFB45309), "ZIP"),
    CODE(Color(0xFF4F46E5), Color(0xFF3730A3), "TXT"),
    AUDIO(Color(0xFF7C3AED), Color(0xFF5B21B6), "AUD"),
    VIDEO(Color(0xFF0891B2), Color(0xFF0E7490), "VID"),
    GENERIC(Color(0xFF64748B), Color(0xFF475569), "FILE"),
}

internal fun resolveFileBadgePalette(ext: String): ChatFileBadgePalette = when (ext.lowercase()) {
    "pdf" -> ChatFileBadgePalette.PDF
    "doc", "docx", "rtf", "pages" -> ChatFileBadgePalette.WORD
    "xls", "xlsx", "csv", "numbers" -> ChatFileBadgePalette.SHEET
    "ppt", "pptx", "key" -> ChatFileBadgePalette.SLIDE
    "zip", "rar", "7z", "tar", "gz", "tgz" -> ChatFileBadgePalette.ARCHIVE
    "txt", "md", "json", "yaml", "yml", "xml", "kt", "java", "ts", "tsx", "js", "py", "go", "rs", "swift", "c", "cpp", "h", "sh", "sql", "log", "html", "css" -> ChatFileBadgePalette.CODE
    "mp3", "wav", "m4a", "aac", "ogg", "flac" -> ChatFileBadgePalette.AUDIO
    "mp4", "mov", "webm", "mkv", "avi" -> ChatFileBadgePalette.VIDEO
    else -> ChatFileBadgePalette.GENERIC
}

/**
 * Crisp 8-spoke radial activity spinner driven solely in the draw layer via [graphicsLayer]
 * so uploading thumbnails stay smooth without per-frame recomposition.
 */
@Composable
internal fun ChatAttachmentUploadSpinner(
    color: Color = Color.White,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "attachment-upload-spinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "attachment-upload-spinner-angle",
    )
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = angle },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = minOf(cx, cy) * 0.92f
        val innerR = outerR * 0.48f
        val stroke = (outerR * 0.22f).coerceAtLeast(1.8.dp.toPx())
        val spokeCount = 8
        for (i in 0 until spokeCount) {
            val rad = (i * 360.0 / spokeCount) * PI / 180.0
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val alpha = 0.24f + 0.76f * (i.toFloat() / (spokeCount - 1).toFloat())
            drawLine(
                color = color.copy(alpha = alpha),
                start = Offset(cx + innerR * cosA, cy + innerR * sinA),
                end = Offset(cx + outerR * cosA, cy + outerR * sinA),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Color-coded document icon with folded top-right corner and extension label (matching modern
 * mobile chat composers), with optional centered upload spinner or error badge overlay.
 */
@Composable
internal fun ChatFileTypeBadge(
    extension: String,
    uploading: Boolean,
    failed: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = resolveFileBadgePalette(extension)
    val badgeText = extension.uppercase().take(4).ifBlank { palette.label }
    val fillColor = if (failed) Color(0xFFDC2626) else palette.fill
    val foldColor = if (failed) Color(0xFF991B1B) else palette.fold
    Box(
        modifier = modifier
            .size(width = 36.dp, height = 42.dp)
            .clip(RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(width = 36.dp, height = 42.dp)) {
            val w = size.width
            val h = size.height
            val fold = w * 0.28f
            val r = 6.dp.toPx()
            val docPath = Path().apply {
                moveTo(r, 0f)
                lineTo(w - fold, 0f)
                lineTo(w, fold)
                lineTo(w, h - r)
                lineTo(w - r, h)
                lineTo(r, h)
                lineTo(0f, h - r)
                lineTo(0f, r)
                close()
            }
            drawRoundRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r),
            )
            // Soft folded corner accent in top-right.
            val cornerPath = Path().apply {
                moveTo(w - fold, 0f)
                lineTo(w, fold)
                lineTo(w - fold, fold)
                close()
            }
            drawPath(docPath, color = fillColor)
            drawPath(cornerPath, color = foldColor)
        }
        when {
            uploading -> {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 42.dp)
                        .background(Color(0x55000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    ChatAttachmentUploadSpinner(color = Color.White, size = 18.dp)
                }
            }
            failed -> {
                Text(
                    text = "!",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            else -> {
                Text(
                    text = badgeText,
                    fontSize = if (badgeText.length >= 4) 8.5.sp else 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun ChatAttachmentCloseButton(
    circleColor: Color,
    iconColor: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = "移除附件", onClick = onClick)
            .semantics { contentDescription = "移除附件" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(19.dp)
                .clip(CircleShape)
                .background(circleColor),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(8.5.dp)) {
                val w = size.width
                val h = size.height
                val stroke = 1.6.dp.toPx()
                drawLine(iconColor, Offset(w * 0.15f, h * 0.15f), Offset(w * 0.85f, h * 0.85f), stroke, StrokeCap.Round)
                drawLine(iconColor, Offset(w * 0.85f, h * 0.15f), Offset(w * 0.15f, h * 0.85f), stroke, StrokeCap.Round)
            }
        }
    }
}
