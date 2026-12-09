@file:Suppress("OPT_IN_USAGE")

package com.tencent.kuiklybase.chat.compose.markdown

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.markdown.annotator.LocalUriHandler
import com.tencent.kuiklybase.markdown.annotator.UriHandler
import com.tencent.kuiklybase.markdown.compose.LocalMarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.compose.Markdown
import com.tencent.kuiklybase.markdown.compose.components.markdownComponents
import com.tencent.kuiklybase.markdown.model.MarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.model.MarkdownState
import com.tencent.kuiklybase.markdown.model.rememberMarkdownState

private val CHAT_MARKDOWN_COMPONENTS = markdownComponents()

/**
 * Bounded LRU cache of completed [MarkdownState] ASTs keyed by exact content string.
 * Prevents re-parsing Markdown and avoids 0dp -> full-height jumps when messages re-enter
 * `LazyColumn`'s viewport during fast scrolling.
 */
private object ChatMarkdownStateCache {
    private const val MAX_ENTRIES = 96
    private val entries = LinkedHashMap<String, MarkdownState>()

    fun get(content: String): MarkdownState? {
        if (content.isEmpty()) return null
        val state = entries.remove(content) ?: return null
        entries[content] = state
        return state
    }

    fun put(content: String, state: MarkdownState) {
        if (content.isEmpty() || state.nodeListState.isEmpty()) return
        entries.remove(content)
        entries[content] = state
        while (entries.size > MAX_ENTRIES) {
            val eldest = entries.keys.firstOrNull() ?: break
            entries.remove(eldest)
        }
    }
}

/**
 * Public Compose Markdown renderer with LRU AST caching for smooth scrolling in long conversations.
 */
@Composable
public fun ChatMarkdownView(
    content: String,
    isMine: Boolean,
    theme: ChatTheme = ChatTheme.Default,
    onLinkClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    enableStateCache: Boolean = true,
    codeHighlighter: MarkdownCodeHighlighter? = null,
) {
    val style = remember(theme, isMine) { chatMarkdownStyle(theme, isMine) }
    val currentOnLinkClick by rememberUpdatedState(onLinkClick)
    val uriHandler = remember {
        object : UriHandler {
            override suspend fun openUri(uri: String) {
                currentOnLinkClick?.invoke(uri)
            }

            override suspend fun openRef(ref: List<String>, x: Float, y: Float) {
                currentOnLinkClick?.invoke(ref.lastOrNull().orEmpty())
            }
        }
    }
    val cachedState = remember(content, enableStateCache) {
        if (enableStateCache) ChatMarkdownStateCache.get(content) else null
    }
    val highlighter = codeHighlighter ?: DEFAULT_CHAT_MARKDOWN_HIGHLIGHTER
    CompositionLocalProvider(
        LocalUriHandler provides uriHandler,
        LocalMarkdownCodeHighlighter provides highlighter,
    ) {
        if (cachedState != null) {
            Markdown(
                state = cachedState,
                colors = style.colors,
                typography = style.typography,
                components = CHAT_MARKDOWN_COMPONENTS,
                modifier = modifier.fillMaxWidth(),
            )
        } else {
            val freshState = rememberMarkdownState()
            LaunchedEffect(content, freshState, enableStateCache) {
                freshState.parse(content, false)
                if (enableStateCache) {
                    ChatMarkdownStateCache.put(content, freshState)
                }
            }
            Markdown(
                state = freshState,
                colors = style.colors,
                typography = style.typography,
                components = CHAT_MARKDOWN_COMPONENTS,
                modifier = modifier.fillMaxWidth(),
            )
        }
    }
}
