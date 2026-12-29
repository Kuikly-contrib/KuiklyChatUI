package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.lazy.LazyListScope
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.foundation.lazy.enableLazyListPrefetch
import com.tencent.kuikly.compose.foundation.text.selection.LocalTextSelectionColors
import com.tencent.kuikly.compose.foundation.text.selection.TextSelectionColors
import com.tencent.kuikly.compose.material3.PullToRefreshState
import com.tencent.kuikly.compose.material3.pullToRefreshItem
import com.tencent.kuikly.compose.material3.rememberPullToRefreshState
import com.tencent.kuikly.compose.text.DisableSelection
import com.tencent.kuikly.compose.text.LocalSelectionEnabled
import com.tencent.kuikly.compose.text.SelectionContainer
import com.tencent.kuikly.compose.text.rememberSelectionContainerState
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

@Composable
internal actual fun rememberChatPullRefreshBridge(isRefreshing: Boolean): ChatPullRefreshBridge {
    val state = rememberPullToRefreshState(isRefreshing = isRefreshing)
    return ChatPullRefreshBridge(
        isPullInProgress = state.isPullInProgress,
        supportsPullRefresh = true,
        stateHolder = state,
    )
}

internal actual fun LazyListScope.chatPullToRefreshItem(
    bridge: ChatPullRefreshBridge,
    onRefresh: () -> Unit,
    scrollState: LazyListState,
    topInsetDp: Float,
    theme: ChatTheme,
    strings: ChatStrings,
) {
    val state = bridge.stateHolder as? PullToRefreshState ?: return
    pullToRefreshItem(
        state = state,
        onRefresh = onRefresh,
        scrollState = scrollState,
        topInset = topInsetDp.dp,
        refreshThreshold = 68.dp,
    ) { pullProgress, isRefreshing, refreshThreshold ->
        PullLoadEarlierHeader(pullProgress, isRefreshing, refreshThreshold, theme, strings)
    }
}

internal actual fun Modifier.enableChatLazyListPrefetch(): Modifier = enableLazyListPrefetch(true)

@Composable
internal actual fun ChatPlatformSelectionContainer(
    selectionColor: Color,
    isSelecting: Boolean,
    onSelectionReady: (ChatSelectionHandle) -> Unit,
    onSelectionCancel: () -> Unit,
    content: @Composable () -> Unit,
) {
    val state = rememberSelectionContainerState()
    val handle = remember(state) {
        ChatSelectionHandle(
            readSelection = { callback ->
                state.getSelection { result ->
                    callback(result.content.joinToString("\n").trim())
                }
            },
            clear = { state.clearSelection() },
        )
    }
    LaunchedEffect(isSelecting) {
        if (isSelecting) {
            onSelectionReady(handle)
            withFrameNanos { }
            state.createSelectionAll()
        }
    }
    val colors = remember(selectionColor) {
        TextSelectionColors(selectionColor, selectionColor.copy(alpha = 0.2f))
    }
    CompositionLocalProvider(
        LocalSelectionEnabled provides true,
        LocalTextSelectionColors provides colors,
    ) {
        SelectionContainer(state = state, onSelectCancel = onSelectionCancel) {
            content()
        }
    }
}

@Composable
internal actual fun ChatPlatformDisableSelection(content: @Composable () -> Unit) {
    DisableSelection {
        content()
    }
}
