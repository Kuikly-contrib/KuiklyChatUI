@file:Suppress("OPT_IN_USAGE")

package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.foundation.ExperimentalFoundationApi
import com.tencent.kuikly.compose.foundation.gestures.awaitFirstDown
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.lazy.LazyColumn
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.foundation.lazy.itemsIndexed
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.input.pointer.PointerEventPass
import com.tencent.kuikly.compose.ui.input.pointer.changedToUpIgnoreConsumed
import com.tencent.kuikly.compose.ui.input.pointer.pointerInput
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUserResolver
import com.tencent.kuiklybase.chat.compose.core.UserCache
import com.tencent.kuiklybase.chat.compose.core.containsSystemNotice
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Public virtualized conversation message list composable.
 * Can be composed standalone with [ChatAgentComposer] when hosting custom overlays or top bars.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun ChatMessageList(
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
    onDismissKeyboard: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val scrollState = remember(listState, scope) { ChatListScrollState(listState, scope) }
    val mediaRuntime = rememberChatMediaRuntime(mediaConfig)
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
        conversationKey = conversationKey,
        isLoadingInitial = isLoadingInitial,
        loadingEarlier = loadingEarlier,
        onDismissKeyboard = onDismissKeyboard,
        modifier = modifier,
    )
}

@Composable
internal fun ChatMessageList(
    controller: ChatController,
    scrollState: ChatListScrollState,
    theme: ChatTheme,
    strings: ChatStrings,
    config: ChatScreenConfig,
    slots: ChatSlots,
    callbacks: ChatCallbacks,
    textRenderConfig: ChatTextRenderConfig,
    mediaRuntime: ChatMediaRuntime,
    rendererRegistry: MessageRendererRegistry,
    userResolution: ChatUserResolutionConfig? = null,
    userCache: UserCache? = null,
    latestResolver: State<ChatUserResolver?>? = null,
    resolverAvailable: Boolean = false,
    conversationKey: String = "",
    isLoadingInitial: Boolean = false,
    loadingEarlier: Boolean = false,
    onDismissKeyboard: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state = controller.collectChatState()
    val listState = scrollState.listState
    val messages = state.messages
    val lastMessage = messages.lastOrNull()
    val tailSignature = lastMessage?.let { Triple(it.id, it.status, it.parts) }
    val effectiveLoadingInitial = isLoadingInitial || state.isInitialLoading
    val effectiveLoadingEarlier = loadingEarlier || state.isLoadingEarlier
    val hasInitialContent = messages.isNotEmpty()
    var initialRevealReady by remember(controller, conversationKey) {
        mutableStateOf(!effectiveLoadingInitial && !hasInitialContent && conversationKey.isBlank())
    }
    var hasScrolledInitialBottom by remember(controller, conversationKey) { mutableStateOf(false) }

    LaunchedEffect(effectiveLoadingInitial) {
        if (effectiveLoadingInitial) {
            initialRevealReady = false
            hasScrolledInitialBottom = false
        }
    }

    LaunchedEffect(tailSignature, initialRevealReady) {
        if (initialRevealReady && messages.isNotEmpty()) {
            scrollState.scrollToBottom(force = false)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { scrollState.isNearBottom(thresholdPx = 48) }
            .distinctUntilChanged()
            .collect { nearBottom ->
                controller.dispatch(ChatIntent.SetListNearBottom(nearBottom))
            }
    }

    val currentOnAtBottomChanged by rememberUpdatedState(callbacks.onAtBottomChanged)
    val latestLoadingInitial by rememberUpdatedState(effectiveLoadingInitial)
    val latestMessageCount by rememberUpdatedState(messages.size)
    LaunchedEffect(controller, conversationKey, listState) {
        snapshotFlow {
            initialRevealReady &&
                !latestLoadingInitial &&
                (latestMessageCount == 0 || hasScrolledInitialBottom) &&
                scrollState.isNearBottom(thresholdPx = 48)
        }.distinctUntilChanged().collect { atBottom ->
            currentOnAtBottomChanged?.invoke(atBottom)
        }
    }
    DisposableEffect(conversationKey) {
        onDispose { currentOnAtBottomChanged?.invoke(false) }
    }

    val pullToRefreshState = rememberChatPullRefreshBridge(isRefreshing = effectiveLoadingEarlier)
    val canPullLoadEarlier = config.enablePullToLoadEarlier &&
        pullToRefreshState.supportsPullRefresh &&
        !effectiveLoadingInitial &&
        messages.isNotEmpty()
    val wantPullToRefresh = canPullLoadEarlier && (state.hasMoreEarlier || effectiveLoadingEarlier)
    var keepPullToRefreshMounted by remember(listState) { mutableStateOf(false) }
    LaunchedEffect(wantPullToRefresh, pullToRefreshState.isPullInProgress, effectiveLoadingEarlier) {
        if (wantPullToRefresh) {
            keepPullToRefreshMounted = true
        } else if (!effectiveLoadingEarlier && !pullToRefreshState.isPullInProgress) {
            delay(350)
            keepPullToRefreshMounted = false
        }
    }
    val pullToRefreshActive = canPullLoadEarlier && (wantPullToRefresh || keepPullToRefreshMounted)
    val topHeaderCount = if (pullToRefreshActive) 2 else 1

    LaunchedEffect(controller, conversationKey, effectiveLoadingInitial, messages.size, lastMessage?.id) {
        if (effectiveLoadingInitial) return@LaunchedEffect
        val count = messages.size
        if (count == 0) {
            if (!initialRevealReady) {
                if (conversationKey.isNotBlank()) delay(140)
                withFrameNanos { }
                if (!effectiveLoadingInitial && latestMessageCount == 0) initialRevealReady = true
            }
            return@LaunchedEffect
        }
        if (initialRevealReady && hasScrolledInitialBottom) return@LaunchedEffect
        withFrameNanos { }
        scrollLazyListToTrueBottom(listState, thresholdPx = 16)
        delay(48)
        if (!effectiveLoadingInitial) {
            if (!scrollState.isNearBottom(thresholdPx = 16)) {
                scrollLazyListToTrueBottom(listState, thresholdPx = 16)
            }
            hasScrolledInitialBottom = true
            initialRevealReady = true
        }
    }
    LaunchedEffect(controller, conversationKey, effectiveLoadingInitial) {
        if (initialRevealReady || effectiveLoadingInitial) return@LaunchedEffect
        delay(1200)
        if (!initialRevealReady && !effectiveLoadingInitial) {
            if (latestMessageCount > 0) {
                scrollLazyListToTrueBottom(listState, thresholdPx = 16)
                hasScrolledInitialBottom = true
            }
            initialRevealReady = true
        }
    }

    var anchorMessageKey by remember(listState) { mutableStateOf<String?>(null) }
    var anchorScrollOffset by remember(listState) { mutableIntStateOf(0) }
    var pendingRestoreScroll by remember(listState) { mutableStateOf(false) }

    LaunchedEffect(effectiveLoadingEarlier) {
        if (effectiveLoadingEarlier) {
            val messageIds = messages.map { it.id }
            val visibleKeys = listState.layoutInfo.visibleItemsInfo.map { it.key }
            val anchor = firstVisibleMessageKey(visibleKeys, messageIds)
            anchorMessageKey = anchor
            anchorScrollOffset = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.key == anchor }
                ?.offset
                ?.let { (-it).coerceAtLeast(0) }
                ?: listState.firstVisibleItemScrollOffset
            pendingRestoreScroll = anchor != null
        }
    }

    LaunchedEffect(messages.size, effectiveLoadingEarlier, topHeaderCount) {
        if (!effectiveLoadingEarlier && pendingRestoreScroll) {
            val messageIds = messages.map { it.id }
            val targetIndex = lazyIndexOfMessageKey(messageIds, anchorMessageKey, topHeaderCount)
                ?: anchorMessageKey?.let { lazyIndexOfNearestRemainingKey(messageIds, it, topHeaderCount) }
            if (targetIndex != null) {
                listState.scrollToItem(targetIndex, anchorScrollOffset)
            }
            pendingRestoreScroll = false
            anchorMessageKey = null
            anchorScrollOffset = 0
        }
    }

    LaunchedEffect(listState, onDismissKeyboard) {
        var wasScrolling = false
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling && !wasScrolling) onDismissKeyboard()
                wasScrolling = scrolling
            }
    }

    val loadEarlierTrigger = callbacks.onLoadEarlier ?: { controller.dispatch(ChatIntent.LoadEarlier) }
    LaunchedEffect(listState, initialRevealReady, state.hasMoreEarlier, messages.size, effectiveLoadingEarlier, effectiveLoadingInitial) {
        if (pullToRefreshActive || !initialRevealReady || !state.hasMoreEarlier || effectiveLoadingEarlier || effectiveLoadingInitial) {
            return@LaunchedEffect
        }
        snapshotFlow {
            listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset <= config.loadEarlierThresholdPx
        }.distinctUntilChanged().collect { atTop ->
            if (atTop && messages.isNotEmpty()) loadEarlierTrigger()
        }
    }

    val reserveSenderNameSpace = userResolution?.reserveSenderNameSpace == true
    val showEmpty = messages.isEmpty() && !effectiveLoadingInitial
    val safeTopInsetDp = config.topContentPaddingDp.coerceAtLeast(0f)

    ChatMessageSelectionHost(enabled = config.enableMessageSelection, theme = theme, strings = strings, config = config, callbacks = callbacks, modifier = modifier.fillMaxSize()) { effectiveCallbacks ->
    val nowMillis = remember(messages.size) { config.dateSeparatorClock.nowMillis() }

    Box(modifier = Modifier.fillMaxSize().pointerInput(onDismissKeyboard) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val downPos = down.position
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) {
                                if ((change.position - downPos).getDistance() < 24f) onDismissKeyboard()
                                break
                            }
                            if (!change.pressed) break
                        }
                    }
                }
            },
    ) {
        LazyColumn(
            state = listState,
            beyondBoundsItemCount = config.beyondBoundsItemCount.coerceAtLeast(0),
            modifier = Modifier
                .fillMaxSize()
                .enableChatLazyListPrefetch(),
        ) {
            if (pullToRefreshActive) {
                chatPullToRefreshItem(
                    bridge = pullToRefreshState,
                    onRefresh = {
                        if (state.hasMoreEarlier && !effectiveLoadingEarlier) loadEarlierTrigger()
                    },
                    scrollState = listState,
                    topInsetDp = safeTopInsetDp,
                    theme = theme,
                    strings = strings,
                )
            }
            item(key = CHAT_LIST_LOAD_EARLIER_KEY, contentType = "top_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!pullToRefreshActive && safeTopInsetDp > 0f) {
                        Spacer(Modifier.height(safeTopInsetDp.dp))
                    }
                    if (!pullToRefreshActive) {
                        LoadEarlierSection(state, effectiveLoadingEarlier, slots, strings, theme, loadEarlierTrigger)
                    }
                }
            }
            itemsIndexed(
                items = messages,
                key = { _, message -> message.id },
                contentType = { _, message ->
                    when {
                        rendererRegistry.rendererFor(message) != null -> "custom_renderer"
                        message.containsSystemNotice -> "system_notice"
                        message.outgoing || message.author.id == controller.currentUser.id -> "user_message"
                        else -> "assistant_message"
                    }
                },
            ) { index, rawMessage ->
                key(rawMessage.id) {
                    ChatMessageListItem(
                        rawMessage = rawMessage,
                        previous = messages.getOrNull(index - 1),
                        next = messages.getOrNull(index + 1),
                        nowMillis = nowMillis,
                        controller = controller,
                        theme = theme,
                        strings = strings,
                        config = config,
                        slots = slots,
                        callbacks = effectiveCallbacks,
                        textRenderConfig = textRenderConfig,
                        mediaRuntime = mediaRuntime,
                        rendererRegistry = rendererRegistry,
                        userResolution = userResolution,
                        userCache = userCache,
                        latestResolver = latestResolver,
                        resolverAvailable = resolverAvailable,
                        reserveSenderNameSpace = reserveSenderNameSpace,
                    )
                }
            }
            item(key = CHAT_LIST_FOOTER_KEY, contentType = "bottom_spacer") {
                Spacer(Modifier.height(12.dp))
            }
        }

        if (showEmpty) {
            val nowMillis = remember(messages.size) { config.dateSeparatorClock.nowMillis() }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                slots.emptyContent?.invoke() ?: EmptyChatContent(strings, theme)
            }
        }

        if (config.showScrollToBottomButton && initialRevealReady) {
            ScrollToBottomOverlay(
                scrollState = scrollState,
                controller = controller,
                hasMessages = messages.isNotEmpty(),
                unreadCount = state.unreadCount,
                theme = theme,
                slots = slots,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            )
        }

        ChatInitialRevealSkeletonOverlay(initialRevealReady = initialRevealReady, safeTopInsetDp = safeTopInsetDp, theme = theme, strings = strings, slots = slots)
    }
    }
}
