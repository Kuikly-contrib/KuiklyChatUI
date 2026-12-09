package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import com.tencent.kuikly.compose.animation.core.LinearEasing
import com.tencent.kuikly.compose.animation.core.RepeatMode
import com.tencent.kuikly.compose.animation.core.animateFloat
import com.tencent.kuikly.compose.animation.core.infiniteRepeatable
import com.tencent.kuikly.compose.animation.core.rememberInfiniteTransition
import com.tencent.kuikly.compose.animation.core.tween
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.alpha
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.Dp
import androidx.compose.runtime.remember
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import kotlin.math.PI
import kotlin.math.sin

@Composable
public fun rememberChatShimmerProgress(): State<Float> {
    val transition = rememberInfiniteTransition(label = "chat-shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "chat-shimmer-phase",
    )
}

@Composable
public fun ChatConversationSkeleton(
    theme: ChatTheme = ChatTheme.Default,
    strings: ChatStrings = ChatStrings.Default,
    modifier: Modifier = Modifier,
) {
    val progress = rememberChatShimmerProgress()
    val cardBg = Color(theme.composerColor)
    val borderColor = Color(theme.borderColor)
    val bonePrimary = Color(theme.chipBorderColor)
    val boneSecondary = Color(theme.surfaceMutedColor)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(theme.backgroundColor))
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = strings.loading,
                fontSize = theme.smallFontSize.sp,
                color = Color(theme.placeholderColor),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            SkeletonCard(progress, 0, cardBg, borderColor, Modifier.fillMaxWidth(0.54f), 14.dp) { phase ->
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SkeletonBone(bonePrimary, phase, Modifier.fillMaxWidth(0.84f).height(11.dp), 5.dp)
                    SkeletonBone(boneSecondary, phase, Modifier.fillMaxWidth(0.46f).height(10.dp), 5.dp)
                }
            }
        }
        SkeletonCard(progress, 1, cardBg, borderColor, Modifier.fillMaxWidth(0.88f), 14.dp) { phase ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                SkeletonBone(bonePrimary, phase, Modifier.fillMaxWidth(0.92f).height(11.dp), 5.dp)
                SkeletonBone(bonePrimary, phase, Modifier.fillMaxWidth(0.76f).height(11.dp), 5.dp)
                SkeletonBone(boneSecondary, phase, Modifier.fillMaxWidth(0.52f).height(10.dp), 5.dp)
            }
        }
        SkeletonCard(progress, 2, cardBg, borderColor, Modifier.fillMaxWidth(0.74f).alpha(0.80f), 12.dp) { phase ->
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp)) {
                SkeletonBone(boneSecondary, phase, Modifier.fillMaxWidth(0.58f).height(10.dp), 5.dp)
            }
        }
        Box(modifier = Modifier.weight(1f))
        SkeletonCard(progress, 3, cardBg, borderColor, Modifier.fillMaxWidth(), 16.dp) { phase ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBone(boneSecondary, phase, Modifier.size(20.dp), 10.dp)
                Box(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    SkeletonBone(boneSecondary, phase, Modifier.fillMaxWidth(0.45f).height(11.dp), 5.dp)
                }
                SkeletonBone(bonePrimary, phase, Modifier.size(34.dp), 17.dp)
            }
        }
    }
}

@Composable
private fun SkeletonCard(
    progress: State<Float>,
    index: Int,
    backgroundColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    content: @Composable (phase: Float) -> Unit,
) {
    val phase = ((progress.value + index * 0.17f) % 1f)
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor, shape)
            .border(1.dp, borderColor, shape),
    ) {
        content(phase)
    }
}

@Composable
private fun SkeletonBone(
    color: Color,
    phase: Float,
    modifier: Modifier = Modifier,
    radius: Dp = 6.dp,
) {
    val pulse = 0.52f + 0.48f * ((sin(phase * 2f * PI.toFloat()) + 1f) * 0.5f)
    val shape = remember(radius) { RoundedCornerShape(radius) }
    Box(
        modifier = modifier
            .alpha(pulse)
            .clip(shape)
            .background(color, shape),
    )
}
