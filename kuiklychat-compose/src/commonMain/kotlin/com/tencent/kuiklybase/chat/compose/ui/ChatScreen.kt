package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.foundation.ExperimentalFoundationApi
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.gestures.scrollBy
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.platform.LocalDensity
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
    preset: ChatScreenPreset = config.preset,
    im: ChatImConfig? = null,
) {
    ChatScreenRoot(
        controller = controller,
        userResolution = null,
        modifier = modifier,
        theme = theme,
        strings = strings,
        config = config,
        slots = slots.resolved(),
        callbacks = callbacks,
        mediaConfig = mediaConfig,
        textRenderConfig = textRenderConfig,
        rendererRegistry = rendererRegistry,
        listState = listState,
        conversationKey = conversationKey,
        isLoadingInitial = isLoadingInitial,
        loadingEarlier = loadingEarlier,
        preset = preset,
        im = im,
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
    preset: ChatScreenPreset = config.preset,
    im: ChatImConfig? = null,
) {
    require(userResolution.cacheNamespace.isNotBlank()) {
        "ChatUserResolutionConfig.cacheNamespace must not be blank"
    }
    ChatScreenRoot(
        controller = controller,
        userResolution = userResolution,
        modifier = modifier,
        theme = theme,
        strings = strings,
        config = config,
        slots = slots.resolved(),
        callbacks = callbacks,
        mediaConfig = mediaConfig,
        textRenderConfig = textRenderConfig,
        rendererRegistry = rendererRegistry,
        listState = listState,
        conversationKey = conversationKey,
        isLoadingInitial = isLoadingInitial,
        loadingEarlier = loadingEarlier,
        preset = preset,
        im = im,
    )
}

@Composable
private fun ChatScreenRoot(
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
    preset: ChatScreenPreset,
    im: ChatImConfig?,
) {
    val imEnabled = preset == ChatScreenPreset.IM || im != null || callbacks.imActions != null
    if (!imEnabled) {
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
        return
    }
    val resolvedIm = im ?: ChatImConfig(actions = callbacks.imActions ?: ChatImActions())
    val mergedIm = if (callbacks.imActions != null && im == null) resolvedIm else resolvedIm
    ChatImHost(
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
        imConfig = mergedIm,
    ) { effectiveConfig, effectiveSlots, effectiveCallbacks ->
        ChatScreenContent(
            controller = controller,
            userResolution = userResolution,
            modifier = Modifier.fillMaxSize(),
            theme = theme,
            strings = strings,
            config = effectiveConfig,
            slots = effectiveSlots,
            callbacks = effectiveCallbacks,
            mediaConfig = mediaConfig,
            textRenderConfig = textRenderConfig,
            rendererRegistry = rendererRegistry,
            listState = listState,
            conversationKey = conversationKey,
            isLoadingInitial = isLoadingInitial,
            loadingEarlier = loadingEarlier,
        )
    }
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
    var previousKeyboardHeight by remember { mutableStateOf(0f) }
    var wasNearBottomBeforeKeyboard by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val updateKeyboardHeight: (Float) -> Unit = { nextHeight ->
        val clamped = nextHeight.coerceAtLeast(0f)
        if (clamped > keyboardHeight && keyboardHeight <= 0.5f) {
            wasNearBottomBeforeKeyboard = scrollState.isNearBottom(thresholdPx = 120)
        }
        keyboardHeight = clamped
    }
    LaunchedEffect(keyboardHeight) {
        val deltaDp = keyboardHeight - previousKeyboardHeight
        val hadNearBottom = wasNearBottomBeforeKeyboard
        previousKeyboardHeight = keyboardHeight
        if (deltaDp > 0.5f) {
            withFrameNanos { }
            if (hadNearBottom) {
                scrollLazyListToTrueBottom(scrollState.listState)
            } else {
                val deltaPx = with(density) { deltaDp.dp.toPx() }
                if (deltaPx > 0f) {
                    scrollState.listState.scrollBy(deltaPx)
                }
            }
        }
        if (keyboardHeight <= 0.5f) {
            wasNearBottomBeforeKeyboard = false
        }
    }
    var imageViewerRequest by remember(controller, conversationKey) {
        mutableStateOf<ChatImViewerRequest?>(null)
    }
    val effectiveCallbacks = if (config.enableBuiltInImageViewer && callbacks.onAttachmentClick == null) {
        callbacks.copy(
            onAttachmentClick = { message, attachment ->
                if (isImageMimeType(attachment.mimeType)) {
                    imageViewerRequest = imageViewerRequest(controller.state.messages, message, attachment)
                }
            },
        )
    } else {
        callbacks
    }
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
                callbacks = effectiveCallbacks
            )
            Box(modifier = Modifier.weight(1f)) {
                ChatMessageList(
                    controller = controller,
                    scrollState = scrollState,
                    theme = theme,
                    strings = strings,
                    config = config,
                    slots = slots,
                    callbacks = effectiveCallbacks,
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
            when {
                slots.composerContent != null -> {
                    slots.composerContent.invoke(updateKeyboardHeight)
                }
                config.composerStyle == ChatComposerStyle.AGENT_CARD -> {
                    ChatAgentComposer(
                        controller = controller,
                        theme = theme,
                        strings = strings,
                        config = config,
                        slots = slots,
                        callbacks = effectiveCallbacks,
                        keyboardVisible = keyboardHeight > 0.5f,
                        onKeyboardHeightChange = updateKeyboardHeight,
                    )
                }
                config.composerStyle == ChatComposerStyle.FLOATING_CAPSULE -> {
                    ChatFloatingComposer(
                        controller = controller,
                        theme = theme,
                        strings = strings,
                        config = config,
                        slots = slots,
                        callbacks = effectiveCallbacks,
                        keyboardVisible = keyboardHeight > 0.5f,
                        onKeyboardHeightChange = updateKeyboardHeight,
                    )
                }
                else -> {
                    ChatComposer(
                        controller = controller,
                        theme = theme,
                        strings = strings,
                        config = config,
                        slots = slots,
                        callbacks = effectiveCallbacks,
                        onKeyboardHeightChange = updateKeyboardHeight,
                    )
                }
            }
        }
        if (slots.topOverlayContent != null) {
            Box(modifier = Modifier.align(Alignment.TopCenter)) {
                slots.topOverlayContent.invoke()
            }
        }
        imageViewerRequest?.let { request ->
            ChatImImageViewer(
                request = request,
                theme = theme,
                strings = strings.im,
                mediaConfig = mediaConfig,
                imageContent = slots.imageContent,
                topInsetDp = config.topContentPaddingDp,
                onSave = effectiveCallbacks.onSaveImage,
                onForward = effectiveCallbacks.onForwardImage,
                onClose = { imageViewerRequest = null },
            )
        }
    }
}

public fun defaultChatRendererRegistry(): MessageRendererRegistry =
    MessageRendererRegistry.Empty.withFallback(unknownCustomRenderer())
