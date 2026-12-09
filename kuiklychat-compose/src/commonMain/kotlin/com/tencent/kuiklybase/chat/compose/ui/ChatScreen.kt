package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.tencent.kuikly.compose.foundation.ExperimentalFoundationApi
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.UserCache

/** Compose DSL entry point for the new Chat UI SDK (no user resolution). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun ChatScreen(
    controller: ChatController,
    modifier: Modifier = Modifier,
    theme: ChatTheme = ChatTheme.Default,
    strings: ChatStrings = ChatStrings.Default,
    config: ChatScreenConfig = ChatScreenConfig.Default,
    slots: ChatSlots = ChatSlots.Default,
    callbacks: ChatCallbacks = ChatCallbacks.Empty,
    mediaConfig: ChatMediaConfig = ChatMediaConfig.Default,
    textRenderConfig: ChatTextRenderConfig = ChatTextRenderConfig.Default,
    rendererRegistry: MessageRendererRegistry = defaultChatRendererRegistry(),
    listState: LazyListState = remember(controller) { LazyListState() },
    conversationKey: String = "",
    isLoadingInitial: Boolean = false,
    loadingEarlier: Boolean = false,
) {
    ChatScreenContent(
        controller = controller,
        userResolution = null,
        modifier = modifier,
        theme = theme,
        strings = strings,
        config = config,
        slots = slots,
        callbacks = callbacks,
        mediaConfig = mediaConfig,
        textRenderConfig = textRenderConfig,
        rendererRegistry = rendererRegistry,
        listState = listState,
        conversationKey = conversationKey,
        isLoadingInitial = isLoadingInitial,
        loadingEarlier = loadingEarlier,
    )
}

/** Compose DSL entry with [ChatUserResolutionConfig] for async user directory resolution. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun ChatScreen(
    controller: ChatController,
    userResolution: ChatUserResolutionConfig,
    modifier: Modifier = Modifier,
    theme: ChatTheme = ChatTheme.Default,
    strings: ChatStrings = ChatStrings.Default,
    config: ChatScreenConfig = ChatScreenConfig.Default,
    slots: ChatSlots = ChatSlots.Default,
    callbacks: ChatCallbacks = ChatCallbacks.Empty,
    mediaConfig: ChatMediaConfig = ChatMediaConfig.Default,
    textRenderConfig: ChatTextRenderConfig = ChatTextRenderConfig.Default,
    rendererRegistry: MessageRendererRegistry = defaultChatRendererRegistry(),
    listState: LazyListState = remember(controller) { LazyListState() },
    conversationKey: String = "",
    isLoadingInitial: Boolean = false,
    loadingEarlier: Boolean = false,
) {
    require(userResolution.cacheNamespace.isNotBlank()) {
        "ChatUserResolutionConfig.cacheNamespace must not be blank"
    }
    ChatScreenContent(
        controller = controller,
        userResolution = userResolution,
        modifier = modifier,
        theme = theme,
        strings = strings,
        config = config,
        slots = slots,
        callbacks = callbacks,
        mediaConfig = mediaConfig,
        textRenderConfig = textRenderConfig,
        rendererRegistry = rendererRegistry,
        listState = listState,
        conversationKey = conversationKey,
        isLoadingInitial = isLoadingInitial,
        loadingEarlier = loadingEarlier,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatScreenContent(
    controller: ChatController,
    userResolution: ChatUserResolutionConfig?,
    modifier: Modifier,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    mediaConfig: ChatMediaConfig,
    textRenderConfig: ChatTextRenderConfig,
    rendererRegistry: MessageRendererRegistry,
    listState: LazyListState,
    conversationKey: String,
    isLoadingInitial: Boolean,
    loadingEarlier: Boolean,
) {
    val scope = rememberCoroutineScope()
    val scrollState = remember(listState, scope) { ChatListScrollState(listState, scope) }

    val ownedCache = if (userResolution != null && userResolution.cache == null) {
        rememberUserCache()
    } else {
        null
    }
    val cache: UserCache? = userResolution?.cache ?: ownedCache
    val latestResolver = rememberUpdatedState(userResolution?.resolver)
    val resolverAvailable = userResolution?.resolver != null
    val mediaRuntime = rememberChatMediaRuntime(mediaConfig)
    var keyboardHeight by remember { mutableStateOf(0f) }
    val dismissKeyboard = rememberDismissChatKeyboard(
        onKeyboardHeightReset = { keyboardHeight = 0f },
    )
    // Kuikly keyboardHeightChange reports layout units; use as dp directly (see KuiklyAiChatView).
    val keyboardPadding = keyboardHeight.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(theme.backgroundColor))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = keyboardPadding),
        ) {
            ChatEffectHandler(
                controller = controller,
                scrollState = scrollState,
                theme = theme,
                strings = strings,
                slots = slots,
                callbacks = callbacks
            )
            Box(modifier = Modifier.weight(1f)) {
                ChatMessageList(
                    controller = controller,
                    scrollState = scrollState,
                    theme = theme,
                    strings = strings,
                    config = config,
                    slots = slots,
                    callbacks = callbacks,
                    textRenderConfig = textRenderConfig,
                    mediaRuntime = mediaRuntime,
                    rendererRegistry = rendererRegistry,
                    userResolution = userResolution,
                    userCache = cache,
                    latestResolver = latestResolver,
                    resolverAvailable = resolverAvailable,
                    conversationKey = conversationKey,
                    isLoadingInitial = isLoadingInitial,
                    loadingEarlier = loadingEarlier,
                    onDismissKeyboard = dismissKeyboard,
                    modifier = Modifier.fillMaxSize(),
                )
                if (slots.floatingOverlayContent != null) {
                    Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                        slots.floatingOverlayContent.invoke()
                    }
                }
            }
            when {
                slots.composerContent != null -> {
                    slots.composerContent.invoke { keyboardHeight = it }
                }
                config.composerStyle == ChatComposerStyle.AGENT_CARD -> {
                    ChatAgentComposer(
                        controller = controller,
                        theme = theme,
                        strings = strings,
                        config = config,
                        slots = slots,
                        callbacks = callbacks,
                        keyboardVisible = keyboardHeight > 0.5f,
                        onKeyboardHeightChange = { keyboardHeight = it },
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
                        keyboardVisible = keyboardHeight > 0.5f,
                        onKeyboardHeightChange = { keyboardHeight = it },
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
                        onKeyboardHeightChange = { keyboardHeight = it },
                    )
                }
            }
        }
        if (slots.topOverlayContent != null) {
            Box(modifier = Modifier.align(Alignment.TopCenter)) {
                slots.topOverlayContent.invoke()
            }
        }
    }
}

public fun defaultChatRendererRegistry(): MessageRendererRegistry =
    MessageRendererRegistry.Empty.withFallback(unknownCustomRenderer())
