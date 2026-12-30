package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatEffect
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.setHighlightedMessage
import kotlinx.coroutines.flow.collect

@Composable
internal fun ChatEffectHandler(
    controller: ChatController,
    scrollState: ChatListScrollState,
    theme: ChatTheme,
    strings: ChatStrings,
    slots: ChatSlots,
    callbacks: ChatCallbacks
) {
    var transientError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(controller) {
        controller.effects.collect { effect ->
            when (effect) {
                // Streaming updates follow the current sticky-bottom policy;
                // only the explicit scroll button uses force=true.
                ChatEffect.ScrollToBottom -> {
                    if (scrollState.isFollowingBottom) {
                        scrollState.followToBottom()
                    }
                }
                is ChatEffect.ScrollToMessage -> {
                    val index = controller.state.messages.indexOfFirst { it.id == effect.messageId && !it.isDeleted }
                    if (index >= 0) {
                        scrollToChatMessage(scrollState.listState, effect.messageId, index)
                        if (effect.highlight) {
                            controller.setHighlightedMessage(effect.messageId)
                        }
                    }
                }
                is ChatEffect.ScrollToIndex -> {
                    val count = controller.state.messages.size
                    if (effect.index in 0 until count) {
                        val id = controller.state.messages[effect.index].id
                        scrollToChatMessage(scrollState.listState, id, effect.index)
                    }
                }
                is ChatEffect.ShowError -> transientError = effect.message
                is ChatEffect.CopyToClipboard -> callbacks.onCopyToClipboard?.invoke(effect.text)
            }
        }
    }

    val state = controller.collectChatState()
    val bannerMessage = transientError ?: state.error?.message
    if (bannerMessage != null) {
        slots.errorBannerContent?.invoke(bannerMessage) ?: DefaultErrorBanner(
            message = bannerMessage,
            theme = theme,
            strings = strings,
            onDismiss = {
                transientError = null
                controller.dispatch(ChatIntent.ClearError)
            }
        )
    }
}

@Composable
private fun DefaultErrorBanner(
    message: String,
    theme: ChatTheme,
    strings: ChatStrings,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(theme.errorColor))
            .clickable { onDismiss() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = "${strings.failed}: $message",
            color = Color(theme.outgoingTextColor),
            fontSize = theme.smallFontSize.sp
        )
    }
}
