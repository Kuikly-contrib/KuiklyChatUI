package com.kuikly.kuiklychat.dsl.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kuikly.kuiklychat.base.BridgeModule
import com.kuikly.kuiklychat.module.KRSseModule
import com.tencent.kuikly.compose.ComposeContainer
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.Spacer
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.fillMaxWidth
import com.tencent.kuikly.compose.foundation.layout.height
import com.tencent.kuikly.compose.foundation.layout.heightIn
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.layout.width
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.setContent
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.platform.LocalConfiguration
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.module.Module
import com.tencent.kuikly.core.module.NetworkModule
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatStreamEvent
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.TextFormat
import com.tencent.kuiklybase.chat.compose.core.chatByteCacheExternalModules
import com.tencent.kuiklybase.chat.compose.ui.ChatDefaultMessageBuilders
import com.tencent.kuiklybase.chat.compose.ui.ChatMessageSlots
import com.tencent.kuiklybase.chat.compose.ui.ChatScreen
import com.tencent.kuiklybase.chat.compose.ui.ChatScreenConfig
import com.tencent.kuiklybase.chat.compose.ui.ChatSlots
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
 * Usage sample for the Compose chat session: send a message and stream a Markdown reply.
 */
@Page("chat_component_demo", supportInLocal = true)
internal class ChatComponentDemoPage : ComposeContainer() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var liveProvider: LlmProvider? = null
    private var headerTitleState by mutableStateOf("Chat")
    private val controller = ChatController(
        currentUser = ChatUser(id = "me", name = "我"),
        scope = scope,
        sender = ChatMessageSender { message -> reply(message) },
    )

    override fun createExternalModules(): Map<String, Module> =
        super.createExternalModules().orEmpty() +
            chatByteCacheExternalModules() +
            (BridgeModule.MODULE_NAME to BridgeModule()) +
            (KRSseModule.MODULE_NAME to KRSseModule())

    override fun willInit() {
        super.willInit()
        setContent {
            ChatComponentDemoContent(
                controller = controller,
                headerTitle = headerTitleState,
            )
        }
    }

    override fun created() {
        super.created()
        liveProvider = createLiveProvider()
        headerTitleState = if (liveProvider == null) "Chat" else "Chat · SSE"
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
        val provider = liveProvider ?: return scriptedReply(message)
        return flow {
            provider.generateStream(message.text).collect { delta ->
                emit(ChatStreamEvent.TextDelta(text = delta, format = TextFormat.MARKDOWN))
            }
            emit(ChatStreamEvent.Completed)
        }
    }
}

@Composable
private fun ChatComponentDemoContent(
    controller: ChatController,
    headerTitle: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(CHAT_COMPONENT_DEMO_THEME.backgroundColor)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(CHAT_COMPONENT_DEMO_THEME.composerColor))
                .padding(top = LocalConfiguration.current.statusBarHeight.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = headerTitle,
                        color = Color(CHAT_COMPONENT_DEMO_THEME.incomingTextColor),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Compose DSL · 流式 Markdown",
                        color = Color(CHAT_COMPONENT_DEMO_THEME.inkSoftColor),
                        fontSize = 11.sp,
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color(CHAT_COMPONENT_DEMO_THEME.borderColor)),
            )
        }
        ChatScreen(
            controller = controller,
            modifier = Modifier.weight(1f),
            theme = CHAT_COMPONENT_DEMO_THEME,
            config = ChatScreenConfig(
                showDateSeparators = true,
                showTime = true,
            ),
            slots = ChatSlots(
                message = ChatMessageSlots(builders = ChatDefaultMessageBuilders.standard()),
            ),
            conversationKey = "chat-component-demo",
        )
    }
}

private val CHAT_COMPONENT_DEMO_THEME = ChatTheme.Default.copy(
    backgroundColor = 0xFFF6F8F7,
    outgoingBubbleColor = 0xFF176B5B,
    incomingTextColor = 0xFF334155,
    accentColor = 0xFF176B5B,
    systemBackgroundColor = 0xFFF8FAFC,
    fontSize = 14f,
    bubbleRadius = 12f,
)

private fun scriptedReply(message: ChatMessage): Flow<ChatStreamEvent> = flow {
    val topic = message.text.lineSequence().firstOrNull()?.trim().orEmpty().ifBlank { "这条消息" }
    val reply = """
        # $topic

        这是组件自带的脚本回复，用来看 **流式 Markdown**。
    """.trimIndent()
    var index = 0
    while (index < reply.length) {
        val end = minOf(index + 8, reply.length)
        emit(ChatStreamEvent.TextDelta(text = reply.substring(index, end), format = TextFormat.MARKDOWN))
        index = end
        delay(28)
    }
    emit(ChatStreamEvent.Completed)
}
