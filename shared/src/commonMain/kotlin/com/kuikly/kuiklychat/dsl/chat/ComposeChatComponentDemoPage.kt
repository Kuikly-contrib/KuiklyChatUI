package com.kuikly.kuiklychat.dsl.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import com.tencent.kuikly.compose.ComposeContainer
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.border
import com.tencent.kuikly.compose.foundation.layout.Arrangement
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.setContent
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.platform.LocalConfiguration
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.module.Module
import com.tencent.kuikly.core.module.NetworkModule
import com.tencent.kuiklybase.chat.compose.core.AttachmentUriCodec
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatStreamEvent
import com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.StreamingMarkdownMode
import com.tencent.kuiklybase.chat.compose.core.TextFormat
import com.tencent.kuiklybase.chat.compose.core.chatByteCacheExternalModules
import com.tencent.kuiklybase.chat.compose.markdown.ChatMarkdownBlockRenderer
import com.tencent.kuiklybase.chat.compose.ui.CHAT_AI_CITATIONS_METADATA_KEY
import com.tencent.kuiklybase.chat.compose.ui.ChatAiActions
import com.tencent.kuiklybase.chat.compose.ui.ChatAiFeedback
import com.tencent.kuiklybase.chat.compose.ui.ChatAttachmentCommandTile
import com.tencent.kuiklybase.chat.compose.ui.ChatCallbacks
import com.tencent.kuiklybase.chat.compose.ui.ChatComposerStyle
import com.tencent.kuiklybase.chat.compose.ui.ChatDefaultMessageBuilders
import com.tencent.kuiklybase.chat.compose.ui.ChatMessageSlots
import com.tencent.kuiklybase.chat.compose.ui.ChatScreen
import com.tencent.kuiklybase.chat.compose.ui.ChatScreenConfig
import com.tencent.kuiklybase.chat.compose.ui.ChatSlots
import com.tencent.kuiklybase.chat.kuiklyai.platform.LlmAttachmentSource
import com.tencent.kuiklybase.chat.kuiklyai.platform.LlmChatPlatformRegistry
import com.tencent.kuiklybase.chat.kuiklyai.provider.LlmAttachment
import com.tencent.kuiklybase.chat.kuiklyai.provider.LlmAttachmentKind
import com.tencent.kuiklybase.chat.kuiklyai.provider.LlmProvider
import com.tencent.kuiklybase.chat.kuiklyai.provider.OpenAiCompatibleProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Compose DSL sample using [ChatScreen] with [ChatComposerStyle.FLOATING_CAPSULE],
 * real-time `kuikly-compose-markdown` streaming, and native attachment picking.
 */
@Page("compose_chat_component_demo", supportInLocal = true)
internal class ComposeChatComponentDemoPage : ComposeContainer() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var liveProvider: LlmProvider? = null
    private val plainTextDemo: Boolean get() = pageData.params.optString("demo_mode") == "plain_text"
    private val controller = ChatController(
        currentUser = ChatUser(id = "me", name = "我"),
        scope = scope,
        sender = ChatMessageSender { message -> reply(message) },
        initialMessages = demoInitialAiMessages(),
    )

    override fun createExternalModules(): Map<String, Module>? =
        chatByteCacheExternalModules()

    override fun willInit() {
        super.willInit()
        setContent {
            ComposeChatComponentDemoContent(
                controller = controller,
                callbacks = buildDemoCallbacks(),
            )
        }
    }

    override fun created() {
        super.created()
        if (!plainTextDemo) liveProvider = createLiveProvider()
    }

    override fun pageWillDestroy() {
        controller.dispose()
        scope.cancel()
        super.pageWillDestroy()
    }

    private fun createLiveProvider(): LlmProvider? {
        val baseUrl = pageData.params.optString("llmBaseUrl").trim()
        val model = pageData.params.optString("llmModel").trim()
        if (baseUrl.isEmpty() || model.isEmpty()) return null

        val networkModule = acquireModule<NetworkModule>(NetworkModule.MODULE_NAME)
        return OpenAiCompatibleProvider(
            transport = KuiklyNetworkLlmTransport(networkModule),
            baseUrl = baseUrl,
            model = model,
            apiKey = pageData.params.optString("llmApiKey"),
            systemPrompt = pageData.params.optString("llmSystemPrompt")
                .ifBlank { "You are a helpful assistant. Reply in the user's language." },
        )
    }

    private fun reply(message: ChatMessage): Flow<ChatStreamEvent> {
        val provider = liveProvider ?: return demoScriptedReply(message, plainTextDemo)
        return flow {
            provider.generateStream(message.text).collect { delta ->
                emit(ChatStreamEvent.TextDelta(text = delta, format = TextFormat.MARKDOWN))
            }
            emit(ChatStreamEvent.Completed)
        }
    }
}

@Composable
private fun ComposeChatComponentDemoContent(
    controller: ChatController,
    callbacks: ChatCallbacks,
) {
    val statusBarHeight = LocalConfiguration.current.statusBarHeight.dp
    val feedbackMap = remember { mutableStateMapOf<String, ChatAiFeedback>() }
    val aiCallbacks = remember(callbacks, feedbackMap) {
        callbacks.copy(
            onCopyToClipboard = callbacks.onCopyToClipboard ?: { _ -> },
            aiActions = ChatAiActions(
                feedbackForMessage = { msg -> feedbackMap[msg.id] ?: ChatAiFeedback.NONE },
                onFeedback = { msg, next -> feedbackMap[msg.id] = next },
            ),
        )
    }
    val demoCustomBlocks = remember {
        mapOf(
            "metrics" to ChatMarkdownBlockRenderer { block ->
                val shape = RoundedCornerShape(10.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .background(Color(COMPOSE_DEMO_THEME.surfaceMutedColor), shape)
                        .border(1.dp, Color(COMPOSE_DEMO_THEME.borderColor), shape)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (block.isComplete) "自定义嵌入式指标卡片" else "卡片生成中…",
                        color = Color(COMPOSE_DEMO_THEME.accentColor),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = block.payload.trim(),
                        color = Color(COMPOSE_DEMO_THEME.incomingTextColor),
                        fontSize = 13.sp,
                    )
                }
            },
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(COMPOSE_DEMO_THEME.backgroundColor))
            .padding(top = statusBarHeight),
    ) {
        ChatScreen(
            controller = controller,
            modifier = Modifier.weight(1f),
            theme = COMPOSE_DEMO_THEME,
            config = ChatScreenConfig.Default.copy(
                showSenderName = false,
                showAvatar = false,
                composerBottomInsetDp = 20f,
                composerStyle = ChatComposerStyle.FLOATING_CAPSULE,
            ),
            slots = ChatSlots(
                message = ChatMessageSlots(
                    markdownCustomBlocks = demoCustomBlocks,
                    builders = ChatDefaultMessageBuilders.standard(),
                ),
            ),
            callbacks = aiCallbacks,
            textRenderConfig = ChatTextRenderConfig(
                streamingMarkdownMode = StreamingMarkdownMode.RENDER_EACH_UPDATE,
                showStreamingCursor = true,
            ),
        )
    }
}

@Suppress("DEPRECATION")
private fun buildDemoCallbacks(): ChatCallbacks {
    val picker = LlmChatPlatformRegistry.current?.attachmentPicker ?: return ChatCallbacks.Empty
    val tiles = buildList {
        if (LlmAttachmentSource.CAMERA in picker.supportedSources) add(ChatAttachmentCommandTile.CAMERA)
        if (LlmAttachmentSource.PHOTO_LIBRARY in picker.supportedSources) add(ChatAttachmentCommandTile.GALLERY)
        if (LlmAttachmentSource.FILE in picker.supportedSources) add(ChatAttachmentCommandTile.FILE)
    }
    return ChatCallbacks(
        pickAttachmentsFromCommand = { tile ->
            val source = when (tile) {
                ChatAttachmentCommandTile.CAMERA -> LlmAttachmentSource.CAMERA
                ChatAttachmentCommandTile.GALLERY -> LlmAttachmentSource.PHOTO_LIBRARY
                ChatAttachmentCommandTile.FILE -> LlmAttachmentSource.FILE
            }
            if (source !in picker.supportedSources) {
                emptyList()
            } else {
                runCatching { picker.pick(source, 9) }
                    .getOrDefault(emptyList())
                    .map { it.toDemoAttachment() }
            }
        },
        attachmentCommandTiles = tiles,
    )
}

private fun LlmAttachment.toDemoAttachment(): MessagePart.Attachment {
    val displayMimeType = mimeType.ifEmpty {
        when (kind) {
            LlmAttachmentKind.IMAGE -> "image/unknown"
            LlmAttachmentKind.AUDIO -> "audio/unknown"
            else -> "application/octet-stream"
        }
    }
    val sourceUri = when {
        url.isNotEmpty() -> url
        bytesBase64.isNotEmpty() -> AttachmentUriCodec.toDataUri(displayMimeType, bytesBase64)
        else -> ""
    }
    val previewUri = when {
        localPreviewUri.isNotEmpty() -> localPreviewUri
        kind == LlmAttachmentKind.IMAGE && thumbnailBase64.isNotEmpty() ->
            AttachmentUriCodec.toDataUri(displayMimeType, thumbnailBase64)
        else -> ""
    }
    return MessagePart.Attachment(
        id = id,
        uri = sourceUri,
        mimeType = displayMimeType,
        name = name,
        sizeBytes = sizeBytes,
        previewUri = previewUri,
    )
}

private fun demoInitialAiMessages(): List<ChatMessage> {
    val me = ChatUser(id = "me", name = "我")
    val ai = ChatUser(id = "assistant", name = "Assistant")
    val sampleAnswer = """
        ### 流式 Markdown & 代码高亮示例

        支持增量 AST 解析、滚动暂停闸门与一键复制代码：

        ```kotlin
        // 40ms 合帧节流 + StreamingMarkdownState
        fun ChatController.streamDemo(prompt: String) {
            sendText(prompt)
        }
        ```

        ```card:metrics
        流式合帧: 40ms  |  首字延迟: 0ms  |  滚动帧率: 60fps
        ```

        - 支持 **粗体**、==高亮== 与引用来源芯片
        - 支持底部 **复制 / 重新生成 / 赞踩反馈**
    """.trimIndent()
    val citationsJson = """[{"id":"1","title":"KuiklyChat 文档","url":"https://kuikly.tds.qq.com"},{"id":"2","title":"Markdown 流式渲染","url":"https://kuikly.tds.qq.com/markdown"}]"""
    return listOf(
        ChatMessage(
            id = "demo-user-1",
            author = me,
            parts = listOf(MessagePart.Text("介绍一下 AI Chat 的流式 Markdown 和代码高亮能力")),
            outgoing = true,
        ),
        ChatMessage(
            id = "demo-ai-1",
            author = ai,
            parts = listOf(MessagePart.Text(sampleAnswer, format = TextFormat.MARKDOWN)),
            metadata = mapOf(CHAT_AI_CITATIONS_METADATA_KEY to citationsJson),
        ),
    )
}

private fun demoScriptedReply(message: ChatMessage, plainText: Boolean): Flow<ChatStreamEvent> = flow {
    val topic = message.text.lineSequence().firstOrNull()?.trim().orEmpty().ifBlank { "这条消息" }
    val attachments = message.parts.filterIsInstance<MessagePart.Attachment>()
    val attachmentLine = if (attachments.isNotEmpty()) {
        "\n- 附件：${attachments.joinToString { it.name.ifBlank { "未命名附件" } }}"
    } else {
        ""
    }
    val format = if (plainText) TextFormat.PLAIN else TextFormat.MARKDOWN
    val reply = if (plainText) "收到：$topic\n这条回复由本地脚本生成，正在分段显示。" else """
        # $topic

        这是组件自带的脚本回复，用来看 **流式 Markdown**。$attachmentLine
    """.trimIndent()
    var index = 0
    while (index < reply.length) {
        val end = minOf(index + 8, reply.length)
        emit(ChatStreamEvent.TextDelta(text = reply.substring(index, end), format = format))
        index = end
        delay(28)
    }
    emit(ChatStreamEvent.Completed)
}

private val COMPOSE_DEMO_THEME = ChatTheme.Default.copy(
    backgroundColor = 0xFFF6F8F7,
    outgoingBubbleColor = 0xFF176B5B,
    incomingTextColor = 0xFF334155,
    accentColor = 0xFF176B5B,
    systemBackgroundColor = 0xFFF8FAFC,
    fontSize = 14f,
    bubbleRadius = 12f,
)
