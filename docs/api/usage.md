---
last_updated: 2026-11-17
status: active
owner: @kuikly-chat-team
---

# KuiklyChat API 使用指南

本文给出宿主从添加依赖到渲染 Chat UI 的最小完整链路。当前唯一主维护 UI 为 Compose（`kuiklychat-compose`）；Kuikly DSL（`kuiklychat-compat`）已暂时冻结，仅保留用于兼容存量宿主。参数级说明见 [chat-ui.md](chat-ui.md)，公开面基线见 [public-keep-set.md](public-keep-set.md)。

## 1. 添加依赖

标准平台使用 `1.2.9-2.1.21`，鸿蒙使用 `1.2.9-2.0.21-KBA-010`。仓库地址与模块选择见 [host-integration.md](host-integration.md)。

```kotlin
repositories {
    google()
    mavenCentral()
    maven { url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/") }
}

dependencies {
    // Compose UI；kuiklychat-core 会随它传递。
    implementation("com.tencent.kuiklybase:kuiklychat-compose:1.2.9-2.1.21")

    // Kuikly DSL 会话页时改用或追加：
    // implementation("com.tencent.kuiklybase:kuiklychat-compat:1.2.9-2.1.21")

    // Preview / Mock 必须显式依赖：
    // implementation("com.tencent.kuiklybase:kuiklychat-testing:1.2.9-2.1.21")
}

// 只用一套 UI 时不要加下面的排除。
// 只有 Compose 与 Kuikly DSL 同时接入时，Android 宿主才排除重复的 Markdown parser。
// 不要在宿主 dependencies 中手写 markdown / KuiklyMarkdown；它们由 ChatUI 模块传递。
configurations.configureEach {
    exclude(group = "org.jetbrains", module = "markdown")
}
```

## 2. 创建 Controller

`ChatController` 是两套 UI 共用的状态所有者。它在进程内工作，不读取网络凭据；真实请求由宿主的 `ChatMessageSender` 注入。

```kotlin
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatStreamEvent
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.flow

val scope = CoroutineScope(SupervisorJob())
val controller = ChatController(
    currentUser = ChatUser(id = "me", name = "我"),
    scope = scope,
    sender = ChatMessageSender { message ->
        flow {
            emit(ChatStreamEvent.TextDelta(text = "收到：${message.text}"))
            emit(ChatStreamEvent.Completed)
        }
    },
)
```

结构化日志由宿主注入 `ChatLogger`。SDK 只回传事件名、`message_id` 等标识和异常对象；消息原文与附件 URI 不会进入 attributes，宿主实现不得额外记录敏感内容。

常用操作：`sendText()` / `sendMessage()` 追加消息，`dispatch(ChatIntent.StopGeneration)` 停止生成，`state` / `stateFlow` 观察状态，`effects` 处理滚动、错误与复制。页面销毁时调用 `controller.dispose()` 并取消宿主 `scope`。

发送状态由 `ChatController` 统一持有。发送中再调用 `sendMessage()` 会进入 `state.queuedMessages`；宿主感知到网络不可用时调用 `setConnectionState(ChatConnectionState.DISCONNECTED)`，后续请求继续排队；网络恢复时调用 `setConnectionState(ChatConnectionState.CONNECTED)`，队列按原顺序恢复。可重试的流失败会保留已收文本并标记 `state.partialMessageIds`，失败消息可通过 `dispatch(ChatIntent.RetryMessage(messageId))` 重发。输入框文本和附件也保存在 `state.draftText` / `state.draftAttachments`，切页面或会话时不要在 UI 层另存一份。

## 3. 渲染 Compose UI

```kotlin
import com.tencent.kuiklybase.chat.compose.ui.ChatScreen

ChatScreen(
    controller = controller,
    config = ChatScreenConfig.Default.copy(
        showDateSeparators = true,
    ),
)
```

`ChatScreen` 的两个重载分别对应无用户解析和 `ChatUserResolutionConfig`；后者要求 `cacheNamespace` 非空。自定义整条消息渲染时传入 `rendererRegistry`，默认行为由 `defaultChatRendererRegistry()` 提供。

`ChatScreenConfig.Default` 的 `composerBottomInsetDp` 为 `0f`；宿主自行处理系统底部安全区时才需要传入额外 inset。

## 4. 渲染 Kuikly DSL 会话页（已冻结 / 仅存量兼容）

> `kuiklychat-compat` 处于暂时冻结状态，不再新增特性，新接入请使用第 3 节的 Compose UI（`ChatScreen`）。

父容器必须有确定高度，例如 `flex(1f)`：

```kotlin
View {
    attr {
        flex(1f)
        flexDirection(FlexDirection.COLUMN)
    }
    ChatControllerSession(
        controller = controller,
    )
}
```

Demo 不向底部输入区传 `pagerData.safeAreaInsets.bottom`；`ChatControllerSession` 与 `ChatScreenConfig` 的默认值都是 `0f`，键盘跟随由组件内部处理。

`renderMessage` 返回 `true` 可跳过默认消息正文；传入 `ChatConversationHost` 后显示会话抽屉。输入框也可单独使用 `ChatDockComposer { ... }`，但通常由 `ChatControllerSession` 统一管理。宿主自带顶栏或输入区时分别传 `showHeader = false` / `showComposer = false`；隐藏输入区后由宿主调用 `sendText()` / `dispatch(ChatIntent.StopGeneration)` 并处理草稿与键盘。

## 5. 富消息与附件

消息正文是有序 `MessagePart`，包含 `Text`、`Attachment`、`AgentCardContent`、`Custom` 与 `SystemNotice`。新增卡片数据应扩展共享 `AgentCard` / `MessagePart`，不要增加第二套消息模型。

```kotlin
val message = ChatMessage(
    id = "user-1",
    author = ChatUser(id = "me", name = "我"),
    parts = listOf(
        MessagePart.Text("帮我看看这张图"),
        MessagePart.Attachment(/* ... */),
    ),
    outgoing = true,
)
controller.upsertExternalMessage(message)
```

## 6. Agent 双行输入卡片与 iOS 液态玻璃

面向 AI Agent 对话，ChatUI 提供两种接入方式，均共用同一个 `ChatController`：

### 6.1 开箱即用：`ChatScreen` + `ChatComposerStyle.AGENT_CARD`

当宿主直接使用 `ChatScreen` 渲染整页会话时，在 `ChatScreenConfig` 中切到 `ChatComposerStyle.AGENT_CARD`，并按需接入顶部排队横幅、底部工具栏插槽、外部运行停止回调与附件命令面板：

```kotlin
import com.tencent.kuiklybase.chat.compose.ui.ChatAttachmentCommandTile
import com.tencent.kuiklybase.chat.compose.ui.ChatCallbacks
import com.tencent.kuiklybase.chat.compose.ui.ChatComposerStyle
import com.tencent.kuiklybase.chat.compose.ui.ChatScreen
import com.tencent.kuiklybase.chat.compose.ui.ChatScreenConfig
import com.tencent.kuiklybase.chat.compose.ui.ChatSlots

ChatScreen(
    controller = controller,
    config = ChatScreenConfig(
        composerStyle = ChatComposerStyle.AGENT_CARD,
        enableLiquidGlass = true,
        composerAllowSubmit = sessionReady,
        isExternalGenerating = agentRunning,
        composerPlaceholderWhenSending = "正在发送…",
        composerPlaceholderWhenGenerating = "Agent 回复中，发送将加入队列…",
    ),
    slots = ChatSlots(
        composerAboveContent = { QueueBanner() },
        composerToolbarLeadingContent = { AgentModelChip() },
        composerToolbarTrailingContent = { ContextUsageRing() },
    ),
    callbacks = ChatCallbacks(
        pickAttachmentsFromCommand = { tile -> pickHostAttachments(tile) },
        attachmentCommandTiles = listOf(
            ChatAttachmentCommandTile.PHOTO_LIBRARY,
            ChatAttachmentCommandTile.CAMERA,
            ChatAttachmentCommandTile.FILE,
        ),
        onStopGeneration = { stopAgentRun() },
        onComposerTopChanged = { topY -> updateFloatingOverlayAnchor(topY) },
    ),
)
```

### 6.2 自定义会话外壳：直接复用 `ChatAgentComposer`

当宿主拥有自定义消息列表、悬浮审批条或自定义附件预览条时，可以直接组合公开组件 `ChatAgentComposer`，保留 ChatUI 的草稿绑定、键盘跟随、附件选择面板、发送/停止按钮与 iOS 液态玻璃适配：

```kotlin
import com.tencent.kuiklybase.chat.compose.ui.ChatAgentComposer

ChatAgentComposer(
    controller = controller,
    theme = theme,
    strings = strings,
    config = config.copy(
        composerStyle = ChatComposerStyle.AGENT_CARD,
        enableLiquidGlass = isChatLiquidGlassSupported(),
        composerAllowSubmit = allowSubmit,
        isExternalGenerating = agentRunning,
        composerPlaceholderWhenSending = "正在发送…",
        composerPlaceholderWhenGenerating = "Agent 回复中，发送将加入队列…",
    ),
    slots = ChatSlots(
        composerAboveContent = { QueueBanner() },
        composerToolbarLeadingContent = { AgentModelChip() },
        pendingAttachmentsContent = { attachments, onRemove ->
            HostAttachmentFilmstrip(attachments = attachments, onRemove = onRemove)
        },
        errorBannerContent = { message -> HostErrorBanner(message) },
    ),
    callbacks = callbacks.copy(
        onStopGeneration = { stopAgentRun() },
        onComposerTopChanged = { topY -> composerTopPx = topY },
    ),
    onKeyboardHeightChange = { height -> keyboardHeight = height },
)
```

### 6.3 Kuikly iOS 26+ 液态玻璃适配规范

ChatUI 通过 `isChatLiquidGlassSupported()`（内部调用 `PlatformUtils.isLiquidGlassSupported()`）与 `Modifier.chatLiquidGlass(...)` 适配 iOS 26+ 原生液态玻璃：

1. **开启方式**：在 `ChatScreenConfig` 传入 `enableLiquidGlass = true`（对 `FLOATING_CAPSULE` 与 `AGENT_CARD` 均生效）；自定义表面可直接使用 `Modifier.chatLiquidGlass(style = LiquidGlassStyle.REGULAR, interactive = true, enable = enabled)`。
2. **背景色要求**：液态玻璃生效时，卡片容器背景必须为 `Color.Transparent`，避免不透明背景遮挡系统玻璃材质；卡片内部的次级芯片（如模型选择器）建议使用半透明底色（例如 `Color(0x18000000)` + `Color(0x1F000000)` 边框）。
3. **禁止嵌套**：不要在已应用 `chatLiquidGlass` 的父容器内再次叠加 `chatLiquidGlass` / `liquidGlass`。
4. **跨端降级**：在 Android、iOS 26 以下系统以及鸿蒙端，`isChatLiquidGlassSupported()` 返回 `false`，组件自动回退为常规卡片底色、细边框与投影，无需业务写平台分支。

### 6.4 长会话虚拟化列表

`ChatMessageList` 已采用逐消息 `LazyColumn`（`itemsIndexed` + 稳定消息 ID key）渲染，长会话只组合可见区域内的消息；加载更早历史时通过 `firstVisibleMessageKey` 与 `lazyIndexOfMessageKey` 恢复锚点位置，避免列表跳动。

## 7. 多段对话

`ChatConversationStore` 由宿主实现或测试时用 `MemoryChatConversationStore`；`ChatConversationDirectory` 负责保存、切换和归档。切换后把返回的消息列表交给 `ChatController.showConversation()`，重新生成使用 `regenerateReply(messageId)`。

```kotlin
val directory = ChatConversationDirectory(MemoryChatConversationStore())
directory.reload()
val messages = directory.switchTo("conversation-id")
controller.showConversation(messages)
```

## 8. Preview / Mock

`:kuiklychat-testing` 不随 UI 模块传递。`ChatPreviewData.messages()` / `channels()` 提供静态数据，`MockChatRepository` 提供内存仓库；两者只用于 Demo、Preview 和测试，不应进入生产依赖链。

## 9. 验证

宿主接入后至少验证：空输入与并发发送被拒绝、流式增量落在同一条消息、停止生成后可重试、页面销毁后协程取消、附件和自定义 renderer 在两套 UI 中都能渲染。库侧改动使用 `bash scripts/ci-gates.sh` 跑 layer 与 Android 编译/单测。
