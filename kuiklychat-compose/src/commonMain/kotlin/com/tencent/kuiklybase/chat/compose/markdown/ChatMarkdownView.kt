@file:Suppress("OPT_IN_USAGE")

package com.tencent.kuiklybase.chat.compose.markdown

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.core.utils.PlatformUtils
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.markdown.annotator.LocalUriHandler
import com.tencent.kuiklybase.markdown.annotator.UriHandler
import com.tencent.kuiklybase.markdown.compat.createMarkdownParser
import com.tencent.kuiklybase.markdown.compose.LocalMarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.compose.Markdown
import com.tencent.kuiklybase.markdown.compose.rememberStreamingMarkdownHost
import com.tencent.kuiklybase.markdown.model.MarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.model.MarkdownState
import com.tencent.kuiklybase.markdown.model.rememberMarkdownState
import com.tencent.kuiklybase.markdown.model.rememberStreamingMarkdownState
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.CancellationToken

/** Payload passed to a custom view/card embedded inside Markdown via a fenced block (e.g. ```card:order). */
public data class ChatMarkdownCustomBlock(
    val type: String,
    val payload: String,
    val isComplete: Boolean,
)

/** Host-provided Composable renderer for custom blocks embedded inside Markdown. */
public fun interface ChatMarkdownBlockRenderer {
    @Composable
    public fun Render(block: ChatMarkdownCustomBlock)
}

internal val LocalChatListState = staticCompositionLocalOf<LazyListState?> { null }
internal val LocalCopyCodeHandler = staticCompositionLocalOf<((String) -> Unit)?> { null }
internal val LocalMarkdownCustomBlocks = staticCompositionLocalOf<Map<String, ChatMarkdownBlockRenderer>> { emptyMap() }
internal val LocalCodeHeaderBackground = staticCompositionLocalOf { Color.Unspecified }
internal val LocalCodeBorderColor = staticCompositionLocalOf { Color.Unspecified }

internal fun resolveMarkdownCustomBlockRenderer(
    language: String?,
    customBlocks: Map<String, ChatMarkdownBlockRenderer>,
): ChatMarkdownBlockRenderer? {
    val key = language?.trim().orEmpty()
    if (key.isEmpty() || customBlocks.isEmpty()) return null
    return customBlocks[key] ?: key.removePrefix("card:").takeIf { it != key }?.let { customBlocks[it] }
}

private val SHARED_MARKDOWN_FLAVOUR = GFMFlavourDescriptor()
private val SHARED_MARKDOWN_PARSER = createMarkdownParser(
    SHARED_MARKDOWN_FLAVOUR,
    CancellationToken.NonCancellable,
)

/**
 * Bounded LRU cache of completed [MarkdownState] ASTs keyed by exact content string.
 */
private object ChatMarkdownStateCache {
    private const val MAX_ENTRIES = 128
    private const val MAX_CACHED_CONTENT_CHARS = 24_000
    private val entries = LinkedHashMap<String, MarkdownState>()

    fun get(content: String): MarkdownState? {
        if (content.isEmpty() || content.length > MAX_CACHED_CONTENT_CHARS) return null
        val state = entries.remove(content) ?: return null
        entries[content] = state
        return state
    }

    fun put(content: String, state: MarkdownState) {
        if (content.isEmpty() || content.length > MAX_CACHED_CONTENT_CHARS || state.nodeListState.isEmpty()) return
        entries.remove(content)
        entries[content] = state
        while (entries.size > MAX_ENTRIES) {
            val eldest = entries.keys.firstOrNull() ?: break
            entries.remove(eldest)
        }
    }
}

/**
 * Public Compose Markdown renderer with streaming AST support, scroll pause gate,
 * code copy button, HTML-in-code-span preservation, and bounded LRU AST caching.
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
    isStreaming: Boolean = false,
    messageId: String? = null,
    onCopyCode: ((String) -> Unit)? = null,
    customBlocks: Map<String, ChatMarkdownBlockRenderer> = emptyMap(),
) {
    val style = remember(theme, isMine) { chatMarkdownStyle(theme, isMine) }
    val currentOnLinkClick by rememberUpdatedState(onLinkClick)
    val currentOnCopyCode by rememberUpdatedState(onCopyCode)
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
    val highlighter = codeHighlighter ?: remember(style.isDarkSurface) { chatCodeHighlighter(style.isDarkSurface) }
    val copyCodeLambda = remember {
        { code: String -> currentOnCopyCode?.invoke(code) ?: Unit }
    }
    CompositionLocalProvider(
        LocalUriHandler provides uriHandler,
        LocalMarkdownCodeHighlighter provides highlighter,
        LocalCopyCodeHandler provides if (onCopyCode != null) copyCodeLambda else null,
        LocalMarkdownCustomBlocks provides customBlocks,
        LocalCodeHeaderBackground provides style.codeHeaderBackground,
        LocalCodeBorderColor provides style.codeBorderColor,
    ) {
        if (isStreaming) {
            val streamingKey = messageId ?: content.hashCode()
            val streamingState = rememberStreamingMarkdownState()
            var committedLength by remember(streamingKey) { mutableIntStateOf(0) }
            val listState = LocalChatListState.current
            if (listState != null) {
                rememberStreamingMarkdownHost(
                    markdownState = streamingState,
                    scrollState = listState,
                    isStreaming = true,
                )
            }
            LaunchedEffect(content, isStreaming, streamingState) {
                if (content.length < committedLength) {
                    streamingState.reset()
                    committedLength = 0
                }
                if (content.length > committedLength) {
                    streamingState.append(content.substring(committedLength))
                    committedLength = content.length
                }
            }
            Markdown(
                streamingMarkdownState = streamingState,
                colors = style.colors,
                typography = style.typography,
                padding = CHAT_MARKDOWN_PADDING,
                dimens = CHAT_MARKDOWN_DIMENS,
                annotator = CHAT_MARKDOWN_ANNOTATOR,
                components = CHAT_MARKDOWN_COMPONENTS,
                modifier = modifier.fillMaxWidth(),
            )
        } else {
            val cachedState = remember(content, enableStateCache) {
                if (enableStateCache) ChatMarkdownStateCache.get(content) else null
            }
            if (cachedState != null) {
                Markdown(
                    state = cachedState,
                    colors = style.colors,
                    typography = style.typography,
                    padding = CHAT_MARKDOWN_PADDING,
                    dimens = CHAT_MARKDOWN_DIMENS,
                    annotator = CHAT_MARKDOWN_ANNOTATOR,
                    components = CHAT_MARKDOWN_COMPONENTS,
                    modifier = modifier.fillMaxWidth(),
                )
            } else {
                val freshState = rememberMarkdownState(
                    flavour = SHARED_MARKDOWN_FLAVOUR,
                    parser = SHARED_MARKDOWN_PARSER,
                )
                LaunchedEffect(content, freshState, enableStateCache) {
                    freshState.parse(content, !PlatformUtils.isIOS())
                    if (enableStateCache) {
                        ChatMarkdownStateCache.put(content, freshState)
                    }
                }
                Markdown(
                    state = freshState,
                    colors = style.colors,
                    typography = style.typography,
                    padding = CHAT_MARKDOWN_PADDING,
                    dimens = CHAT_MARKDOWN_DIMENS,
                    annotator = CHAT_MARKDOWN_ANNOTATOR,
                    components = CHAT_MARKDOWN_COMPONENTS,
                    modifier = modifier.fillMaxWidth(),
                )
            }
        }
    }
}
