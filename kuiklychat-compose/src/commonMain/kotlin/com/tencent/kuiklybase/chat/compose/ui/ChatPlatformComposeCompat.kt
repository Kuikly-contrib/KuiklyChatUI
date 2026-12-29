package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.lazy.LazyListScope
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

internal class ChatPullRefreshBridge(
    val isPullInProgress: Boolean,
    val supportsPullRefresh: Boolean,
    val stateHolder: Any?,
)

@Composable
internal expect fun rememberChatPullRefreshBridge(isRefreshing: Boolean): ChatPullRefreshBridge

internal expect fun LazyListScope.chatPullToRefreshItem(
    bridge: ChatPullRefreshBridge,
    onRefresh: () -> Unit,
    scrollState: LazyListState,
    topInsetDp: Float,
    theme: ChatTheme,
    strings: ChatStrings,
)

internal expect fun Modifier.enableChatLazyListPrefetch(): Modifier

@Composable
internal expect fun ChatPlatformSelectionContainer(
    selectionColor: Color,
    isSelecting: Boolean,
    onSelectionReady: (ChatSelectionHandle) -> Unit,
    onSelectionCancel: () -> Unit,
    content: @Composable () -> Unit,
)

@Composable
internal expect fun ChatPlatformDisableSelection(content: @Composable () -> Unit)
