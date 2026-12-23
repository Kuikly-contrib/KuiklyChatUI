@file:Suppress("OPT_IN_USAGE")

package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.foundation.ExperimentalFoundationApi
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.PaddingValues
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxHeight
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.foundation.lazy.LazyColumn
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.foundation.lazy.itemsIndexed
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUserResolver
import com.tencent.kuiklybase.chat.compose.core.UserCache
import com.tencent.kuiklybase.chat.compose.core.containsSystemNotice
import com.tencent.kuiklybase.chat.compose.markdown.LocalChatListState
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
        controller = controller, scrollState = scrollState, theme = theme, strings = strings,
        config = config, slots = slots, callbacks = callbacks, textRenderConfig = textRenderConfig,
        mediaRuntime = mediaRuntime, rendererRegistry = rendererRegistry, conversationKey = conversationKey,
        isLoadingInitial = isLoadingInitial, loadingEarlier = loadingEarlier,
        onDismissKeyboard = onDismissKeyboard, modifier = modifier,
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
    val tailSignature = lastMessage?.let { listOf(it.id, it.status, it.parts, it.metadata) }
    val effectiveLoadingInitial = isLoadingInitial || state.isInitialLoading
    val effectiveLoadingEarlier = loadingEarlier || state.isLoadingEarlier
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
    // In non-PTR mode messages[0] sits directly at lazy index 0 while top inset + load-earlier
    // live in contentPadding + overlay, letting LazyColumn's key anchor shift prepends in-frame.
    val topHeaderCount = if (pullToRefreshActive) 2 else 0
    val safeTopInsetDp = config.topContentPaddingDp.coerceAtLeast(0f)
    val hasLoadEarlierHandler = callbacks.onLoadEarlier != null || callbacks.onPrefetchEarlier != null
    val topBandReservation = remember(controller, conversationKey) { BooleanArray(1) }
    if (hasLoadEarlierHandler || state.hasMoreEarlier || effectiveLoadingEarlier) topBandReservation[0] = true
    val loadEarlierBandDp = resolveLoadEarlierBandDp(
        pullToRefreshActive, hasLoadEarlierHandler, state.hasMoreEarlier, effectiveLoadingEarlier, topBandReservation[0],
    )
    val revealState = rememberChatInitialRevealState(
        controller = controller, conversationKey = conversationKey, listState = listState, scrollState = scrollState,
        messages = messages, expectedTotalItems = topHeaderCount + messages.size + 1,
        effectiveLoadingInitial = effectiveLoadingInitial, initialScrollPosition = config.initialScrollPosition,
    )
    val initialRevealReady = revealState.initialRevealReady
    val hasScrolledInitialBottom = revealState.hasScrolledInitialBottom
    val animatedNewIds = rememberNewTailEntranceIds(controller, conversationKey, messages, initialRevealReady)
    var wasNearBottom by remember(controller, conversationKey) { mutableStateOf(true) }
    var lastRevealedTailSignature by remember(controller, conversationKey) { mutableStateOf<Any?>(null) }
    var observedInitialReveal by remember(controller, conversationKey) { mutableStateOf(false) }

    LaunchedEffect(tailSignature, initialRevealReady) {
        if (!initialRevealReady) {
            observedInitialReveal = false
            return@LaunchedEffect
        }
        if (!observedInitialReveal) {
            // Skip redundant scroll on the exact frame initialRevealReady flips true;
            // rememberChatInitialRevealState has already settled the list at the bottom.
            observedInitialReveal = true
            lastRevealedTailSignature = tailSignature
            return@LaunchedEffect
        }
        if (tailSignature == lastRevealedTailSignature) return@LaunchedEffect
        lastRevealedTailSignature = tailSignature
        if (messages.isNotEmpty()) {
            val isOutgoingTail = lastMessage != null &&
                (lastMessage.outgoing || lastMessage.author.id == controller.currentUser.id)
            if (isOutgoingTail || !revealState.userScrolledSinceOpen) {
                withFrameNanos { }
                scrollState.scrollToBottom(force = true)
            } else if (wasNearBottom) {
                scrollState.scrollToBottomThrottled(force = true)
            }
        }
    }
    LaunchedEffect(safeTopInsetDp, loadEarlierBandDp) {
        if (initialRevealReady && !revealState.userScrolledSinceOpen && messages.isNotEmpty()) {
            withFrameNanos { }
            scrollState.scrollToBottom(force = true)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { scrollState.isNearBottom(thresholdPx = 120) }
            .distinctUntilChanged()
            .collect { near -> wasNearBottom = near }
    }

    LaunchedEffect(listState) {
        snapshotFlow { scrollState.isNearBottom(thresholdPx = 48) }
            .distinctUntilChanged()
            .collect { nearBottom -> controller.dispatch(ChatIntent.SetListNearBottom(nearBottom)) }
    }

    val currentOnAtBottomChanged by rememberUpdatedState(callbacks.onAtBottomChanged)
    val latestLoadingInitial by rememberUpdatedState(effectiveLoadingInitial)
    val latestMessageCount by rememberUpdatedState(messages.size)
    val latestInitialRevealReady by rememberUpdatedState(initialRevealReady)
    val latestHasScrolledInitialBottom by rememberUpdatedState(hasScrolledInitialBottom)
    LaunchedEffect(controller, conversationKey, listState) {
        snapshotFlow {
            latestInitialRevealReady && !latestLoadingInitial &&
                (latestMessageCount == 0 || latestHasScrolledInitialBottom) &&
                scrollState.isNearBottom(thresholdPx = 48)
        }.distinctUntilChanged().collect { atBottom -> currentOnAtBottomChanged?.invoke(atBottom) }
    }
    DisposableEffect(conversationKey) { onDispose { currentOnAtBottomChanged?.invoke(false) } }

    val isRestoringPrependAnchor = MaintainLoadEarlierScrollAnchor(
        listState = listState, conversationKey = conversationKey, messages = messages,
        topHeaderCount = topHeaderCount, anchorBridge = callbacks.visibleContentAnchorBridge,
    )

    LaunchedEffect(listState, onDismissKeyboard) {
        var wasScrolling = false
        snapshotFlow { listState.isScrollInProgress }.distinctUntilChanged().collect { scrolling ->
            if (scrolling && !wasScrolling) onDismissKeyboard()
            wasScrolling = scrolling
        }
    }

    val effectiveTopThresholdPx = config.loadEarlierThresholdPx.coerceAtLeast(0)
    val loadEarlierTrigger = callbacks.onLoadEarlier ?: { controller.dispatch(ChatIntent.LoadEarlier) }
    val prefetchEarlierTrigger = callbacks.onPrefetchEarlier ?: { controller.dispatch(ChatIntent.PrefetchEarlier) }
    val prefetchTracker = remember(listState, controller, conversationKey) { ChatEarlierPrefetchTracker() }
    val canTopPullLoadEarlier = initialRevealReady && !pullToRefreshActive && state.hasMoreEarlier &&
        !effectiveLoadingEarlier && !effectiveLoadingInitial && !isRestoringPrependAnchor && messages.isNotEmpty()
    ChatEarlierPrefetchEffect(
        listState = listState, controller = controller, conversationKey = conversationKey, tracker = prefetchTracker,
        initialRevealReady = initialRevealReady, hasMoreEarlier = state.hasMoreEarlier, messageCount = messages.size,
        effectiveLoadingEarlier = effectiveLoadingEarlier, effectiveLoadingInitial = effectiveLoadingInitial,
        isRestoringPrependAnchor = isRestoringPrependAnchor, pullToRefreshActive = pullToRefreshActive,
        userScrolledSinceOpen = revealState.userScrolledSinceOpen, topOffsetThresholdPx = effectiveTopThresholdPx,
        config = config, onPrefetchEarlier = prefetchEarlierTrigger, onLoadEarlier = loadEarlierTrigger,
    )

    val reserveSenderNameSpace = userResolution?.reserveSenderNameSpace == true
    val showEmpty = messages.isEmpty() && !effectiveLoadingInitial

    ChatMessageSelectionHost(enabled = config.enableMessageSelection, theme = theme, strings = strings, config = config, callbacks = callbacks, modifier = modifier.fillMaxSize()) { effectiveCallbacks ->
    androidx.compose.runtime.CompositionLocalProvider(
        LocalChatListState provides listState,
        LocalChatRenderEnv provides ChatRenderEnv(theme, strings, slots, mediaRuntime),
    ) {
    val displayClockMillis by rememberChatDisplayClockMillis(
        clock = config.dateSeparatorClock,
        enabled = config.showTime || config.showDateSeparators,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .chatMessageListPointerObserver(
                listState = listState,
                tracker = prefetchTracker,
                loadEarlierThresholdPx = effectiveTopThresholdPx,
                canLoadEarlier = canTopPullLoadEarlier,
                onDismissKeyboard = onDismissKeyboard,
                onTopPullLoadEarlier = {
                    revealState.markUserScrolled()
                    loadEarlierTrigger()
                },
                onUserDrag = revealState.markUserScrolled,
            ),
    ) {
        key(conversationKey) {
            LazyColumn(
                state = listState,
                contentPadding = if (pullToRefreshActive) {
                    PaddingValues(0.dp)
                } else {
                    PaddingValues(top = (safeTopInsetDp + loadEarlierBandDp).dp)
                },
                beyondBoundsItemCount = config.beyondBoundsItemCount.coerceAtLeast(0),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (pullToRefreshActive) {
                    chatPullToRefreshItem(
                        bridge = pullToRefreshState,
                        onRefresh = { if (state.hasMoreEarlier && !effectiveLoadingEarlier) loadEarlierTrigger() },
                        scrollState = listState, topInsetDp = safeTopInsetDp, theme = theme, strings = strings,
                    )
                    item(key = CHAT_LIST_LOAD_EARLIER_KEY, contentType = "top_header") {
                        Column(modifier = Modifier.fillMaxWidth()) {}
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
                            rawMessage = rawMessage, previous = messages.getOrNull(index - 1),
                            next = messages.getOrNull(index + 1), nowMillis = displayClockMillis,
                            controller = controller, theme = theme, strings = strings, config = config,
                            slots = slots, callbacks = effectiveCallbacks, textRenderConfig = textRenderConfig,
                            mediaRuntime = mediaRuntime, rendererRegistry = rendererRegistry,
                            userResolution = userResolution, userCache = userCache,
                            latestResolver = latestResolver, resolverAvailable = resolverAvailable,
                            reserveSenderNameSpace = reserveSenderNameSpace,
                            animateEntrance = rawMessage.id in animatedNewIds,
                        )
                    }
                }
                item(key = CHAT_LIST_FOOTER_KEY, contentType = "bottom_spacer") {
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        if (!pullToRefreshActive && initialRevealReady) {
            LoadEarlierTopOverlay(
                listState = listState, state = state, loadingEarlier = effectiveLoadingEarlier,
                safeTopInsetDp = safeTopInsetDp, loadEarlierBandDp = loadEarlierBandDp,
                slots = slots, strings = strings, theme = theme,
                onLoadEarlier = {
                    revealState.markUserScrolled()
                    loadEarlierTrigger()
                },
            )
        }

        if (showEmpty) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                slots.emptyContent?.invoke() ?: EmptyChatContent(strings, theme)
            }
        }

        if (config.showScrollToBottomButton && initialRevealReady) {
            ScrollToBottomOverlay(
                scrollState = scrollState,
                controller = controller,
                conversationKey = conversationKey,
                hasMessages = messages.isNotEmpty(),
                unreadCount = state.unreadCount,
                theme = theme,
                slots = slots,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 12.dp),
            )
        }

        if (config.showScrollbar && initialRevealReady && messages.isNotEmpty()) {
            ChatMessageScrollbar(
                listState = listState,
                thumbColor = Color(theme.incomingTextColor).copy(alpha = if (theme.isDarkTheme) 0.42f else 0.34f),
                conversationKey = conversationKey,
                itemKeyAt = { lazyIndex ->
                    val msgIndex = lazyIndex - topHeaderCount
                    when {
                        lazyIndex < 0 -> null
                        pullToRefreshActive && lazyIndex == 0 -> CHAT_LIST_PULL_REFRESH_KEY
                        pullToRefreshActive && lazyIndex == 1 -> CHAT_LIST_LOAD_EARLIER_KEY
                        msgIndex in messages.indices -> messages[msgIndex].id
                        msgIndex == messages.size -> CHAT_LIST_FOOTER_KEY
                        else -> null
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxHeight()
                    .padding(top = (safeTopInsetDp + 8f).dp, bottom = 8.dp, end = 3.dp)
                    .width(4.dp),
            )
        }

        ChatInitialRevealSkeletonOverlay(
            controller = controller,
            conversationKey = conversationKey,
            initialRevealReady = initialRevealReady,
            effectiveLoadingInitial = effectiveLoadingInitial,
            safeTopInsetDp = safeTopInsetDp,
            theme = theme,
            strings = strings,
            slots = slots,
        )
    }
    }
    }
}
