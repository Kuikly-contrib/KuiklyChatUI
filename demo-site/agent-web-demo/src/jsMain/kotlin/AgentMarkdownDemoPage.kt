package com.kuikly.kuiklychat.demo

import com.tencent.kuikly.compose.ComposeContainer
import com.tencent.kuikly.compose.setContent
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.module.Module
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatStreamEvent
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.StreamingMarkdownMode
import com.tencent.kuiklybase.chat.compose.core.TextFormat
import com.tencent.kuiklybase.chat.compose.core.chatByteCacheExternalModules
import com.tencent.kuiklybase.chat.compose.ui.ChatAiActions
import com.tencent.kuiklybase.chat.compose.ui.ChatCallbacks
import com.tencent.kuiklybase.chat.compose.ui.ChatComposerStyle
import com.tencent.kuiklybase.chat.compose.ui.ChatMessageLayoutStyle
import com.tencent.kuiklybase.chat.compose.ui.ChatScreen
import com.tencent.kuiklybase.chat.compose.ui.ChatScreenConfig
import com.tencent.kuiklybase.chat.compose.ui.ChatScreenPreset
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.await
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import org.w3c.dom.url.URL

@Page("agent_markdown_demo", supportInLocal = true)
internal class AgentMarkdownDemoPage : ComposeContainer() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var document: String? = null
    private val controller = ChatController(
        currentUser = ChatUser(id = "me", name = "我"),
        scope = scope,
        sender = ChatMessageSender {
            flow {
                val markdown = document ?: loadDocument().also { document = it }
                // Send short prefixes so blocks render while still open.
                var start = 0
                while (start < markdown.length) {
                    val newline = markdown.indexOf('\n', start)
                    var end = minOf(start + 52, if (newline < 0) markdown.length else newline + 1)
                    if (end < markdown.length && markdown[end - 1].isHighSurrogate()) end++
                    emit(ChatStreamEvent.TextDelta(text = markdown.substring(start, end), format = TextFormat.MARKDOWN))
                    start = end
                    if (start < markdown.length) delay(27)
                }
                emit(ChatStreamEvent.Completed)
            }
        },
    )

    override fun createExternalModules(): Map<String, Module> = chatByteCacheExternalModules()

    override fun willInit() {
        super.willInit()
        controller.setDraft("请展示完整的 Markdown 语法测试文档")
        setContent {
            ChatScreen(
                controller = controller,
                preset = ChatScreenPreset.AGENT,
                theme = ChatTheme.Default.copy(
                    backgroundColor = 0xFFF5F7FC,
                    accentColor = 0xFF2254D8,
                    outgoingBubbleColor = 0xFF2254D8,
                    fontSize = 15f,
                ),
                config = ChatScreenConfig.Default.copy(
                    showSenderName = false,
                    showAvatar = false,
                    showTime = false,
                    showStatus = false,
                    composerStyle = ChatComposerStyle.FLOATING_CAPSULE,
                    composerBottomInsetDp = 12f,
                    messageLayoutStyle = ChatMessageLayoutStyle.AGENT_ASSISTANT,
                    bubbleMaxWidthRatio = 0.94f,
                ),
                callbacks = ChatCallbacks(aiActions = ChatAiActions()),
                textRenderConfig = ChatTextRenderConfig(
                    streamingMarkdownMode = StreamingMarkdownMode.RENDER_EACH_UPDATE,
                    showStreamingCursor = true,
                ),
            )
        }
    }

    override fun pageWillDestroy() {
        controller.dispose()
        scope.cancel()
        super.pageWillDestroy()
    }

    private suspend fun loadDocument(): String {
        val documentUrl = URL("assets/markdown_full_syntax.md", window.location.href).href
        val response = window.fetch(documentUrl).await()
        check(response.ok) { "Markdown 测试文档加载失败" }
        return response.text().await()
            .replace("https://via.placeholder.com/300x200/4a90d9/ffffff?text=Markdown+Preview", URL("markdown-example.svg", documentUrl).href)
            .replace("https://via.placeholder.com/400x150/27ae60/ffffff?text=Click+to+Zoom", URL("markdown-preview.svg", documentUrl).href)
    }
}
