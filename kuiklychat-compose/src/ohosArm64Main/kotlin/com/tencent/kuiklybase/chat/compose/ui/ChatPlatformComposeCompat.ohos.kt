package com.tencent.kuiklybase.chat.compose.ui

import androidx.compose.runtime.Composable
import com.tencent.kuikly.compose.foundation.lazy.LazyListScope
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuiklybase.chat.compose.core.ChatStrings
import com.tencent.kuiklybase.chat.compose.core.ChatTheme

@Composable
internal actual fun rememberChatPullRefreshBridge(isRefreshing: Boolean): ChatPullRefreshBridge =
    ChatPullRefreshBridge(isPullInProgress = false, supportsPullRefresh = false, stateHolder = null)

internal actual fun LazyListScope.chatPullToRefreshItem(
    bridge: ChatPullRefreshBridge,
    onRefresh: () -> Unit,
    scrollState: LazyListState,
    topInsetDp: Float,
    theme: ChatTheme,
    strings: ChatStrings,
) {
    // HarmonyOS target falls back to standard top-scroll load-earlier trigger.
}

internal actual fun Modifier.enableChatLazyListPrefetch(): Modifier = this

@Composable
internal actual fun ChatPlatformSelectionContainer(
    selectionColor: Color,
    isSelecting: Boolean,
    onSelectionReady: (ChatSelectionHandle) -> Unit,
    onSelectionCancel: () -> Unit,
    content: @Composable () -> Unit,
) {
    content()
}

@Composable
internal actual fun ChatPlatformDisableSelection(content: @Composable () -> Unit) {
    content()
}
