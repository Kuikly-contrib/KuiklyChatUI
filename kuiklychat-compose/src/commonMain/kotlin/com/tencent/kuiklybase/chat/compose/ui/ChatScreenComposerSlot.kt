package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.layout.onSizeChanged
import com.tencent.kuikly.compose.ui.unit.Dp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

@Composable
internal fun ChatScreenBodyScaffold(
    config: ChatScreenConfig,
    theme: ChatTheme,
    slots: ChatSlots,
    keyboardPadding: Dp,
    density: Float,
    overlayComposerHeightDp: Float,
    onOverlayComposerHeightChange: (Float) -> Unit,
    renderMessageList: @Composable (Float) -> Unit,
    renderComposer: @Composable () -> Unit,
) {
    if (config.overlayComposer) {
        Box(modifier = Modifier.fillMaxSize().padding(bottom = keyboardPadding)) {
            renderMessageList(overlayComposerHeightDp)
            Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                if (config.showComposerTopFade) {
                    ChatComposerTopFadeOverlay(backgroundColor = theme.backgroundColor)
                }
                slots.floatingOverlayContent?.invoke()
                Box(
                    modifier = Modifier.fillMaxWidth().onSizeChanged { size ->
                        onOverlayComposerHeightChange(size.height / density.coerceAtLeast(1f))
                    },
                ) { renderComposer() }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().padding(bottom = keyboardPadding)) {
            Box(modifier = Modifier.weight(1f)) {
                renderMessageList(0f)
                if (config.showComposerTopFade) {
                    ChatComposerTopFadeOverlay(
                        backgroundColor = theme.backgroundColor,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                if (slots.floatingOverlayContent != null) {
                    Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                        slots.floatingOverlayContent.invoke()
                    }
                }
            }
            renderComposer()
        }
    }
}

@Composable
internal fun ChatScreenComposerSlot(
    controller: ChatController,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    keyboardVisible: Boolean,
    onKeyboardHeightChange: (Float) -> Unit,
) {
    when {
        slots.composerContent != null -> {
            slots.composerContent.invoke(onKeyboardHeightChange)
        }
        config.composerStyle == ChatComposerStyle.AGENT_CARD -> {
            ChatAgentComposer(
                controller = controller,
                theme = theme,
                strings = strings,
                config = config,
                slots = slots,
                callbacks = callbacks,
                keyboardVisible = keyboardVisible,
                onKeyboardHeightChange = onKeyboardHeightChange,
            )
        }
        config.composerStyle == ChatComposerStyle.FLOATING_CAPSULE -> {
            ChatFloatingComposer(
                controller = controller,
                theme = theme,
                strings = strings,
                config = config,
                slots = slots,
                callbacks = callbacks,
                keyboardVisible = keyboardVisible,
                onKeyboardHeightChange = onKeyboardHeightChange,
            )
        }
        else -> {
            ChatComposer(
                controller = controller,
                theme = theme,
                strings = strings,
                config = config,
                slots = slots,
                callbacks = callbacks,
                onKeyboardHeightChange = onKeyboardHeightChange,
            )
        }
    }
}
