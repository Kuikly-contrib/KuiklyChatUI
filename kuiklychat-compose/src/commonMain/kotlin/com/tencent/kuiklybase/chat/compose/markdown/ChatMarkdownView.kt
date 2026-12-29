@file:Suppress("OPT_IN_USAGE")

package com.tencent.kuiklybase.chat.compose.markdown

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.size
import com.tencent.kuikly.compose.foundation.lazy.LazyListState
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.semantics.contentDescription
import com.tencent.kuikly.compose.ui.semantics.semantics
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.core.utils.PlatformUtils
import com.tencent.kuiklybase.chat.compose.agent.AgentGlyph
import com.tencent.kuiklybase.chat.compose.agent.AgentGlyphIcon
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.ui.ChatCopyMenuIcon
import com.tencent.kuiklybase.chat.compose.ui.ChatPlatformDisableSelection
import com.tencent.kuiklybase.markdown.annotator.LocalUriHandler
import com.tencent.kuiklybase.markdown.annotator.UriHandler
import com.tencent.kuiklybase.markdown.compat.createMarkdownParser
import com.tencent.kuiklybase.markdown.compose.LocalMarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.compose.LocalMarkdownColors
import com.tencent.kuiklybase.markdown.compose.Markdown
import com.tencent.kuiklybase.markdown.compose.components.MarkdownComponents
import com.tencent.kuiklybase.markdown.compose.components.markdownComponents
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownCode
import com.tencent.kuiklybase.markdown.compose.elements.MarkdownCodeFence
import com.tencent.kuiklybase.markdown.compose.rememberStreamingMarkdownHost
import com.tencent.kuiklybase.markdown.model.MarkdownCodeHighlighter
import com.tencent.kuiklybase.markdown.model.MarkdownState
import com.tencent.kuiklybase.markdown.model.rememberMarkdownState
import com.tencent.kuiklybase.markdown.model.rememberStreamingMarkdownState
import kotlinx.coroutines.delay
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
private val LocalCopyCodeHandler = staticCompositionLocalOf<((String) -> Unit)?> { null }
private val LocalMarkdownCustomBlocks = staticCompositionLocalOf<Map<String, ChatMarkdownBlockRenderer>> { emptyMap() }
private val LocalCodeHeaderBackground = staticCompositionLocalOf { Color.Unspecified }
private val LocalCodeBorderColor = staticCompositionLocalOf { Color.Unspecified }
private val COPIED_GREEN = Color(0xFF16A34A)

internal fun resolveMarkdownCustomBlockRenderer(
    language: String?,
    customBlocks: Map<String, ChatMarkdownBlockRenderer>,
): ChatMarkdownBlockRenderer? {
    val key = language?.trim().orEmpty()
    if (key.isEmpty() || customBlocks.isEmpty()) return null
    return customBlocks[key] ?: key.removePrefix("card:").takeIf { it != key }?.let { customBlocks[it] }
}

private val CHAT_MARKDOWN_COMPONENTS: MarkdownComponents = markdownComponents(
    codeFence = { model ->
        val onCopy = LocalCopyCodeHandler.current
        val customBlocks = LocalMarkdownCustomBlocks.current
        val headerBg = LocalCodeHeaderBackground.current
        val borderColor = LocalCodeBorderColor.current
        val isComplete = model.node.children.lastOrNull()?.type?.name == "CODE_FENCE_END"
        MarkdownCodeFence(
            content = model.content,
            node = model.node,
            style = model.typography.code,
        ) { code, language, style ->
            val customRenderer = resolveMarkdownCustomBlockRenderer(language, customBlocks)
            if (customRenderer != null) {
                customRenderer.Render(
                    ChatMarkdownCustomBlock(
                        type = language?.trim().orEmpty(),
                        payload = code,
                        isComplete = isComplete,
                    ),
                )
                return@MarkdownCodeFence
            }
            val colors = LocalMarkdownColors.current
            val shape = RoundedCornerShape(CHAT_MARKDOWN_DIMENS.codeBackgroundCornerSize)
            var copied by remember(code) { mutableStateOf(false) }
            LaunchedEffect(copied) {
                if (copied) {
                    delay(1400L)
                    copied = false
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(shape)
                    .background(colors.codeBackground)
                    .then(
                        if (borderColor != Color.Unspecified) {
                            Modifier.border(0.5.dp, borderColor, shape)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (!language.isNullOrBlank() || onCopy != null) {
                    ChatPlatformDisableSelection {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    headerBg.takeUnless { it == Color.Unspecified }
                                        ?: colors.inlineCodeBackground,
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = language.orEmpty().ifBlank { "code" },
                                color = colors.text.copy(alpha = 0.68f),
                                fontSize = 11.sp,
                            )
                            if (onCopy != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .semantics {
                                            contentDescription = if (copied) "已复制" else "复制代码"
                                        }
                                        .clickable {
                                            onCopy(code)
                                            copied = true
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (copied) {
                                        AgentGlyphIcon(AgentGlyph.CHECK, COPIED_GREEN, 14.dp)
                                    } else {
                                        ChatCopyMenuIcon(colors.text.copy(alpha = 0.68f), Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                MarkdownCode(
                    code = code,
                    language = language,
                    style = style,
                    showLanguageHeader = false,
                )
            }
        }
    },
)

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
