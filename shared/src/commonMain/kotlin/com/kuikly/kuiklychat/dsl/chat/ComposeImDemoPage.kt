package com.kuikly.kuiklychat.dsl.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.kuikly.kuiklychat.base.BridgeModule
import com.kuikly.kuiklychat.base.Utils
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
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.setContent
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.draw.clip
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.platform.LocalConfiguration
import com.tencent.kuikly.compose.ui.platform.LocalDensity
import com.tencent.kuikly.compose.ui.text.font.FontWeight
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.manager.PagerManager
import com.tencent.kuikly.core.module.Module
import com.tencent.kuikly.core.nvi.serialization.json.JSONArray
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatIntent
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatStreamEvent
import com.tencent.kuiklybase.chat.compose.core.ChatTheme
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart
import com.tencent.kuiklybase.chat.compose.core.MessageStatus
import com.tencent.kuiklybase.chat.compose.core.QuotedPreview
import com.tencent.kuiklybase.chat.compose.core.ReactionItem
import com.tencent.kuiklybase.chat.compose.core.SYSTEM_CHAT_USER
import com.tencent.kuiklybase.chat.compose.core.chatByteCacheExternalModules
import com.tencent.kuiklybase.chat.compose.core.editMessageText
import com.tencent.kuiklybase.chat.compose.core.enterSelectionMode
import com.tencent.kuiklybase.chat.compose.core.exitSelectionMode
import com.tencent.kuiklybase.chat.compose.core.recallMessage
import com.tencent.kuiklybase.chat.compose.core.setMessagePinned
import com.tencent.kuiklybase.chat.compose.core.setReplyingTo
import com.tencent.kuiklybase.chat.compose.core.startEditing
import com.tencent.kuiklybase.chat.compose.core.toggleReaction
import com.tencent.kuiklybase.chat.compose.ui.ChatCallbacks
import com.tencent.kuiklybase.chat.compose.ui.ChatDefaultMessageBuilders
import com.tencent.kuiklybase.chat.compose.ui.ChatImActions
import com.tencent.kuiklybase.chat.compose.ui.ChatImAudioPlayer
import com.tencent.kuiklybase.chat.compose.ui.ChatImAudioState
import com.tencent.kuiklybase.chat.compose.ui.ChatImConfig
import com.tencent.kuiklybase.chat.compose.ui.ChatImMessageAction
import com.tencent.kuiklybase.chat.compose.ui.ChatMessageSlots
import com.tencent.kuiklybase.chat.compose.ui.ChatScreen
import com.tencent.kuiklybase.chat.compose.ui.ChatScreenConfig
import com.tencent.kuiklybase.chat.compose.ui.ChatScreenPreset
import com.tencent.kuiklybase.chat.compose.ui.ChatSlots
import com.tencent.kuiklybase.chat.compose.ui.extractChatMessageCopyText
import com.tencent.kuiklybase.chat.compose.ui.formatMessageTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 新的 Compose IM 聊天 Demo：数据与 Flutter flyer_chat_demo 对齐。
 *
 * 角色：我 / 林小满 / 周予安 / Flyer Bot；消息覆盖系统公告、文本、回复引用、
 * 表情回应、已读回执、消息分组、语音、图片、文件、位置、流式消息和撤回。
 */
@Page("compose_im_demo", supportInLocal = true)
internal class ComposeImDemoPage : ComposeContainer() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val controller = ChatController(
        currentUser = me,
        scope = scope,
        sender = ChatMessageSender { message -> reply(message) },
        initialMessages = demoMessages(),
    )

    override fun createExternalModules(): Map<String, Module> =
        chatByteCacheExternalModules() +
            (BridgeModule.MODULE_NAME to BridgeModule()) +
            (ChatImNativeMenuModule.MODULE_NAME to ChatImNativeMenuModule())

    override fun willInit() {
        super.willInit()
        setContent { ImDemo(controller, scope, pagerId = pagerId, isIOS = pageData.isIOS) }
    }

    override fun pageWillDestroy() {
        controller.dispose()
        scope.cancel()
        super.pageWillDestroy()
    }

    private fun reply(message: ChatMessage): Flow<ChatStreamEvent> = flow {
        delay(450)
        val replies = listOf(
            "收到「${message.text}」，这条回复由本地模拟生成。",
            "嗯嗯，我看到你的消息了：${message.text}",
            "这条消息带已读回执和表情回应，点个赞试试。",
            "KuiklyChatUI 的列表支持动画插入，你可以继续连续发送。",
        )
        val text = replies[(message.id.hashCode() and Int.MAX_VALUE) % replies.size]
        emit(ChatStreamEvent.TextDelta(text = text))
        emit(ChatStreamEvent.Completed)
    }
}

private val me = ChatUser("me", "我")
private val alice = ChatUser("alice", "林小满")
private val bob = ChatUser("bob", "周予安")
private val bot = ChatUser("flyer-bot", "Flyer Bot")

private val demoTheme = ChatTheme.Default.copy(
    backgroundColor = 0xFFF5F6F8,
    composerColor = 0xFFFFFFFF,
    incomingBubbleColor = 0xFFFFFFFF,
    outgoingBubbleColor = 0xFF4169E1,
    accentColor = 0xFF4169E1,
    borderColor = 0xFFE5E7EB,
    surfaceMutedColor = 0xFFF3F4F6,
    dateSeparatorBgColor = 0xFFE8EAEE,
    dateSeparatorTextColor = 0xFF6B7280,
)

private class DemoAudioPlayer(private val scope: CoroutineScope) : ChatImAudioPlayer {
    private val _state = MutableStateFlow(ChatImAudioState())
    override val state: StateFlow<ChatImAudioState> = _state.asStateFlow()
    private var tickJob: Job? = null

    override fun togglePlay(message: ChatMessage, attachment: MessagePart.Attachment) {
        val current = _state.value
        if (current.activeAttachmentId == attachment.id && current.isPlaying) {
            tickJob?.cancel()
            tickJob = null
            _state.value = current.copy(isPlaying = false)
            return
        }
        val duration = (attachment.durationMillis ?: 12_000L).coerceAtLeast(1_000L)
        val startPos = if (current.activeAttachmentId == attachment.id && current.positionMillis < duration) {
            current.positionMillis
        } else {
            0L
        }
        _state.value = ChatImAudioState(
            activeAttachmentId = attachment.id,
            isPlaying = true,
            positionMillis = startPos,
            durationMillis = duration,
        )
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                delay(80L)
                val latest = _state.value
                if (!latest.isPlaying || latest.activeAttachmentId != attachment.id) break
                val nextPos = latest.positionMillis + 80L
                if (nextPos >= latest.durationMillis) {
                    _state.value = latest.copy(isPlaying = false, positionMillis = 0L)
                    break
                } else {
                    _state.value = latest.copy(positionMillis = nextPos)
                }
            }
        }
    }

    override fun seekTo(attachmentId: String, positionMillis: Long) {
        val current = _state.value
        if (current.activeAttachmentId == attachmentId) {
            _state.value = current.copy(positionMillis = positionMillis.coerceIn(0L, current.durationMillis))
        }
    }
}

@Composable
private fun ImDemo(
    controller: ChatController,
    scope: CoroutineScope,
    pagerId: String = "",
    isIOS: Boolean = false,
) {
    var statusBanner by remember { mutableStateOf("") }
    val audioScope = rememberCoroutineScope()
    val audioPlayer = remember(audioScope) { DemoAudioPlayer(audioScope) }
    val density = LocalDensity.current

    LaunchedEffect(statusBanner) {
        if (statusBanner.isNotEmpty()) {
            delay(2200)
            statusBanner = ""
        }
    }

    val statusBarHeightDp = LocalConfiguration.current.statusBarHeight
    val headerHeightDp = statusBarHeightDp + 52.5f

    Box(
        Modifier.fillMaxSize().background(Color(demoTheme.backgroundColor)),
    ) {
        ChatScreen(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            theme = demoTheme,
            config = ChatScreenConfig(
                showDateSeparators = true,
                showTime = true,
                topContentPaddingDp = headerHeightDp,
            ),
            textRenderConfig = com.tencent.kuiklybase.chat.compose.core.ChatTextRenderConfig(
                showStreamingCursor = false,
            ),
            slots = ChatSlots(
                topOverlayContent = {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(Color(demoTheme.composerColor))
                            .padding(top = statusBarHeightDp.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(Modifier.width(4.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = " Kuikly ChatUI 体验群",
                                    color = Color(demoTheme.incomingTextColor),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "4 位成员 · KuiklyChatUI",
                                    color = Color(demoTheme.inkSoftColor),
                                    fontSize = 11.sp,
                                )
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color(demoTheme.borderColor)))
                    }
                },
                message = ChatMessageSlots(builders = ChatDefaultMessageBuilders.all()),
            ),
            conversationKey = "demo-group",
            preset = ChatScreenPreset.IM,
            callbacks = ChatCallbacks(
                onCopyToClipboard = { text -> statusBanner = "已复制：${text.take(18)}" },
                onLinkClick = { _, url -> statusBanner = "打开链接：$url" },
                onAttachmentClick = { _, attachment ->
                    statusBanner = "附件：${attachment.name.ifBlank { "文件" }}"
                },
                onMessageLongPressWithPosition = if (!isIOS || pagerId.isBlank()) null else { message, x, y, w, h ->
                    if (message.isDeleted || message.status == MessageStatus.SENDING) return@ChatCallbacks
                    showIosNativeMenu(
                        pagerId = pagerId,
                        controller = controller,
                        message = message,
                        xPt = with(density) { x.toDp().value },
                        yPt = with(density) { y.toDp().value },
                        wPt = with(density) { w.toDp().value },
                        hPt = with(density) { h.toDp().value },
                        onStatus = { statusBanner = it },
                    )
                },
            ),
            im = ChatImConfig(
                mentionCandidates = listOf(alice, bob),
                audioPlayer = audioPlayer,
                onBatchForward = { messages -> statusBanner = "已转发 ${messages.size} 条消息" },
                onBatchDelete = { messages ->
                    messages.forEach { controller.dispatch(ChatIntent.DeleteMessage(it.id)) }
                    controller.exitSelectionMode()
                    statusBanner = "已删除 ${messages.size} 条消息"
                },
                onSaveImage = { _, attachment -> statusBanner = "已保存 ${attachment.name.ifBlank { "图片" }}" },
                onForwardImage = { _, attachment -> statusBanner = "已转发 ${attachment.name.ifBlank { "图片" }}" },
                onLocationClick = { _, location -> statusBanner = "位置：${location.name.ifBlank { location.address }}" },
                actions = ChatImActions(
                    onToggleReaction = { message, emoji ->
                        controller.toggleReaction(message.id, emoji)
                        statusBanner = "已切换 $emoji 回应"
                    },
                    onEditMessage = { message, text ->
                        controller.editMessageText(message.id, text)
                        statusBanner = "已编辑消息"
                    },
                    onRecallMessage = { message ->
                        controller.recallMessage(message.id)
                        statusBanner = "消息已撤回"
                    },
                    onTogglePin = { message ->
                        controller.setMessagePinned(message.id, !message.isPinned)
                        statusBanner = if (message.isPinned) "已取消置顶" else "已置顶"
                    },
                    onForwardMessage = { _ -> statusBanner = "已转发 1 条消息" },
                    onDeleteMessage = { message ->
                        controller.dispatch(ChatIntent.DeleteMessage(message.id))
                        statusBanner = "消息已删除"
                    },
                    onThreadClick = { _ -> statusBanner = "演示消息暂不展示线程" },
                    extraActions = { message ->
                        listOf(ChatImMessageAction("sender", "查看发送者") {
                            statusBanner = "发送者：${message.author.name}"
                        })
                    },
                ),
            ),
        )
        if (statusBanner.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = LocalConfiguration.current.statusBarHeight.dp + 60.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE62B2D31))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(statusBanner, color = Color.White, fontSize = 12.sp)
            }
        }
    }
}

private fun demoMessage(
    id: String,
    author: ChatUser,
    text: String,
    createdAt: Long,
    status: MessageStatus = MessageStatus.SENT,
    readBy: List<String> = emptyList(),
    reactions: List<ReactionItem> = emptyList(),
    replyToId: String? = null,
    quotedPreview: QuotedPreview? = null,
    isPinned: Boolean = false,
): ChatMessage = ChatMessage(
    id = id,
    author = author,
    parts = listOf(MessagePart.Text(text)),
    status = status,
    createdAt = createdAt,
    outgoing = author == me,
    readBy = readBy,
    reactions = reactions,
    replyToId = replyToId,
    quotedPreview = quotedPreview,
    isPinned = isPinned,
)

private fun demoMessages(): List<ChatMessage> {
    val now = 1_797_000_000_000L
    val minute = 60_000L
    return listOf(
        ChatMessage(
            id = "sys-1",
            author = SYSTEM_CHAT_USER,
            parts = listOf(MessagePart.SystemNotice("今天 10:00 创建了群聊「Flyer Chat 体验群」")),
            createdAt = now - 58 * minute,
        ),
        demoMessage(
            id = "alice-1",
            author = alice,
            text = "早上好呀 👋 今天我们用 Kuikly ChatUI 做个小演示。",
            createdAt = now - 54 * minute,
        ),
        demoMessage(
            id = "alice-2",
            author = alice,
            text = "支持文本、表情回应、回复引用和已读状态，先看看默认样式。",
            createdAt = now - 53 * minute,
        ),
        demoMessage(
            id = "me-1",
            author = me,
            text = "收到！这个气泡样式挺干净，输入框下面还能加操作栏吗？",
            createdAt = now - 48 * minute,
            readBy = listOf(alice.id, bob.id),
        ),
        demoMessage(
            id = "bob-1",
            author = bob,
            text = "可以，Composer 有 topWidget，把快捷操作塞进去就行。",
            createdAt = now - 44 * minute,
            replyToId = "me-1",
            quotedPreview = QuotedPreview("me-1", me.name, "收到！这个气泡样式挺干净，输入框下面还能加操作栏吗？"),
            reactions = listOf(ReactionItem("👍", 1), ReactionItem("🔥", 1)),
        ),
        demoMessage(
            id = "me-2",
            author = me,
            text = "消息分组是按同一作者 + 时间间隔算的，连续两条会自动收紧间距。",
            createdAt = now - 40 * minute,
            readBy = listOf(alice.id, bob.id),
        ),
        demoMessage(
            id = "me-3",
            author = me,
            text = "再发一条，看看分组效果 👀",
            createdAt = now - 40 * minute,
            readBy = listOf(alice.id, bob.id),
        ),
        demoMessage(
            id = "bot-1",
            author = bot,
            text = "当前会话共 8 条演示消息：系统公告、文本、回复、表情回应、已读回执和消息分组。",
            createdAt = now - 30 * minute,
        ),
        demoMessage(
            id = "alice-3",
            author = alice,
            text = "试试在下面发消息，机器人会在 1 秒后自动回复～",
            createdAt = now - 12 * minute,
            isPinned = true,
        ),
        ChatMessage(
            id = "alice-photos",
            author = alice,
            parts = listOf(
                MessagePart.Attachment(
                    id = "photo-1",
                    uri = "assets/chat.png",
                    mimeType = "image/png",
                    name = "chat.png",
                    width = 413,
                    height = 913,
                ),
            ),
            createdAt = now - 8 * minute,
        ),
        ChatMessage(
            id = "bob-file",
            author = bob,
            parts = listOf(
                MessagePart.Attachment(
                    id = "release-notes",
                    uri = "assets/chat_data/initial_messages.json",
                    mimeType = "application/json",
                    name = "initial_messages.json",
                    sizeBytes = 6483,
                ),
            ),
            createdAt = now - 6 * minute,
        ),
        ChatMessage(
            id = "alice-voice",
            author = alice,
            parts = listOf(
                MessagePart.Attachment(
                    id = "voice-1",
                    uri = "assets/voice.aac",
                    mimeType = "audio/aac",
                    name = "语音",
                    durationMillis = 12_000L,
                ),
            ),
            createdAt = now - 4 * minute,
        ),
        ChatMessage(
            id = "bob-location",
            author = bob,
            parts = listOf(
                MessagePart.Location(
                    latitude = 22.5228,
                    longitude = 113.9345,
                    name = "腾讯滨海大厦",
                    address = "深圳市南山区海天二路33号",
                ),
            ),
            createdAt = now - 2 * minute,
        ),
    )
}

private fun showIosNativeMenu(
    pagerId: String,
    controller: ChatController,
    message: ChatMessage,
    xPt: Float,
    yPt: Float,
    wPt: Float,
    hPt: Float,
    onStatus: (String) -> Unit,
) {
    val isMine = message.outgoing || message.author.id == me.id
    val copyText = extractChatMessageCopyText(message)
    val imageAttachment = message.parts
        .filterIsInstance<MessagePart.Attachment>()
        .firstOrNull { it.mimeType.startsWith("image/") }
    val summaryText = copyText.ifBlank {
        message.parts.firstOrNull()?.let { part ->
            when (part) {
                is MessagePart.Attachment -> part.name.ifBlank { "[附件]" }
                is MessagePart.Location -> part.name.ifBlank { "[位置]" }
                else -> "[消息]"
            }
        } ?: "[消息]"
    }
    val actions = JSONArray().apply {
        put(JSONObject().apply { put("id", "reply"); put("title", "回复"); put("icon", "arrowshape.turn.up.left"); put("destructive", false) })
        if (copyText.isNotBlank()) {
            put(JSONObject().apply { put("id", "copy"); put("title", "拷贝"); put("icon", "doc.on.doc"); put("destructive", false) })
        }
        if (isMine && copyText.isNotBlank()) {
            put(JSONObject().apply { put("id", "edit"); put("title", "编辑"); put("icon", "pencil"); put("destructive", false) })
        }
        put(JSONObject().apply {
            put("id", "pin")
            put("title", if (message.isPinned) "取消置顶" else "置顶")
            put("icon", if (message.isPinned) "pin.slash" else "pin")
            put("destructive", false)
        })
        put(JSONObject().apply { put("id", "forward"); put("title", "转发"); put("icon", "arrowshape.turn.up.right"); put("destructive", false) })
        put(JSONObject().apply { put("id", "multiselect"); put("title", "多选"); put("icon", "checkmark.circle"); put("destructive", false) })
        if (isMine) {
            put(JSONObject().apply { put("id", "recall"); put("title", "撤回"); put("icon", "arrow.uturn.backward"); put("destructive", true) })
        }
        put(JSONObject().apply { put("id", "delete"); put("title", "删除"); put("icon", "trash"); put("destructive", true) })
    }
    val reactions = JSONArray().apply {
        listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { put(it) }
    }
    val payload = JSONObject().apply {
        put("x", xPt.toDouble())
        put("y", yPt.toDouble())
        put("width", wPt.toDouble())
        put("height", hPt.toDouble())
        put("text", summaryText)
        put("imageUri", imageAttachment?.previewUri?.ifBlank { imageAttachment.uri }.orEmpty())
        put("time", formatMessageTime(message.createdAt))
        put("isMine", isMine)
        put("actions", actions)
        put("reactions", reactions)
    }
    val menuModule = PagerManager.getPager(pagerId)
        .acquireModule<ChatImNativeMenuModule>(ChatImNativeMenuModule.MODULE_NAME)
    menuModule.showNativeMessageMenu(payload) { res ->
        val actionId = res?.optString("actionId").orEmpty()
        when {
            actionId == "reply" -> {
                val preview = QuotedPreview(message.id, message.author.name, copyText.ifBlank { "[消息]" }.take(160))
                controller.setReplyingTo(preview)
            }
            actionId == "copy" -> {
                Utils.bridgeModule(pagerId).copyToPasteboard(copyText)
                onStatus("已拷贝：${copyText.take(18)}")
            }
            actionId == "edit" -> controller.startEditing(message)
            actionId == "pin" -> {
                controller.setMessagePinned(message.id, !message.isPinned)
                onStatus(if (message.isPinned) "已取消置顶" else "已置顶")
            }
            actionId == "forward" -> onStatus("已转发 1 条消息")
            actionId == "multiselect" -> controller.enterSelectionMode(message.id)
            actionId == "recall" -> {
                controller.recallMessage(message.id)
                onStatus("消息已撤回")
            }
            actionId == "delete" -> {
                controller.dispatch(ChatIntent.DeleteMessage(message.id))
                onStatus("消息已删除")
            }
            actionId.startsWith("react:") -> {
                val emoji = actionId.removePrefix("react:")
                controller.toggleReaction(message.id, emoji)
                onStatus("已切换 $emoji 回应")
            }
        }
    }
}

