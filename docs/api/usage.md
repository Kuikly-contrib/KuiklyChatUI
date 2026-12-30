---
last_updated: 2026-12-29
status: active
owner: @kuikly-chat-team
---

# KuiklyChat API 使用指南

本文给出宿主从添加依赖到渲染 Chat UI 的最小完整链路。当前唯一主维护 UI 为 Compose（`kuiklychat-compose`）；Kuikly DSL（`kuiklychat-compat`）已暂时冻结，仅保留用于兼容存量宿主。参数级说明见 [chat-ui.md](chat-ui.md)，公开面基线见 [public-keep-set.md](public-keep-set.md)。

## 速查决策表（给新宿主与 AI Agent）

| 需求 | 唯一推荐做法（`1.5.0`） | 避坑说明 |
|------|------------------------|----------|
| 接入 Compose 聊天 / Agent UI | 仅依赖 `com.tencent.kuiklybase:kuiklychat-compose:1.5.0-2.1.21` | 自动传递 `kuiklychat-core` 与 `com.tencent.kuiklybase:markdown:0.4.5`，无需单独声明 |
| 拍照 / 相册 / 文件附件选择 | 使用 `kuiklychat-compose` 内置 `ChatAttachmentPicker` + `AndroidChatAttachmentPickerRegistry` + `chatAttachmentPickerExternalModules()` + `ChatCallbacks.withAttachmentPicker()` | 无需再引入 `kuiklychat-ai`；Android `androidApp` 直接调用 `AndroidChatAttachmentPickerRegistry` 时在 `androidApp` 声明 `kuiklychat-compose` |
| 覆盖特定消息行或自定义气泡 | 使用 `ChatSlots.messageRowContent(message, groupStatus, defaultRow)`，标准行调用 `defaultRow()`，自定义气泡读 `LocalChatMessageSelection.current` | 旧版 `slots.messageContent`、`ChatMessageBuilders`、`MessageRendererRegistry` 已废弃，仅作兼容 |
| 仅定制气泡内文本 / Markdown | 使用 `ChatSlots.textPartContent(message, part, isMine)` | 保持默认气泡、对齐与手势壳不变 |
| 渲染 Agent 过程组与过程记录 | 使用 `ChatSlots.agentProcess = ChatAgentProcessBinding(...)` | 原生一等公民渲染，自带独立 `LazyColumn` `contentType`，无需在 `messageRowContent` 手动按 `rowId` 分发 |

## 1. 添加依赖

标准平台使用 `1.5.0-2.1.21`，鸿蒙使用 `1.5.0-2.0.21-KBA-010`。先按[宿主接入指南](host-integration.md#标准平台)配置 Maven 仓库和共享模块的 `commonMain` 依赖。

仅当同一个 Android 宿主同时使用 Compose 和已冻结的 Kuikly DSL 时，才在 Android 应用模块的 `build.gradle.kts` 排除重复的 Markdown 解析器。两套 UI 所需的 Markdown 构件由 ChatUI 传递，不需要额外添加。

```kotlin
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
import com.tencent.kuiklybase.chat.compose.ui.ChatScreenConfig

ChatScreen(
    controller = controller,
    config = ChatScreenConfig.Default.copy(
        showDateSeparators = true,
    ),
)
```

`ChatScreen` 的两个重载分别对应无用户解析和 `ChatUserResolutionConfig`；后者要求 `cacheNamespace` 非空。自定义消息行统一使用 `ChatSlots.messageRowContent(message, groupStatus, defaultRow)`（调用 `defaultRow()` 即可回退完整默认行或原生 Agent 过程组），文本局部定制使用 `ChatSlots.textPartContent`，自定义气泡可通过 `LocalChatMessageSelection.current` 复用内置长按菜单与段落选词面板；`slots.messageContent`、`ChatMessageBuilders` 与 `MessageRendererRegistry` 仅保留作兼容废弃路径。

### 3.1 统一消息覆盖与原生 Agent 过程组绑定

Agent 会话可直接通过 `ChatSlots.agentProcess`（`ChatAgentProcessBinding`）把 `AgentDisplayGroup` / `AgentCardRecord` 绑定到 `ChatScreen`，无需在 `messageRowContent` 中按 `rowId` 手动分支：

```kotlin
import com.tencent.kuiklybase.chat.compose.ui.ChatAgentProcessBinding
import com.tencent.kuiklybase.chat.compose.ui.ChatScreen
import com.tencent.kuiklybase.chat.compose.ui.ChatSlots

ChatScreen(
    controller = controller,
    slots = ChatSlots(
        agentProcess = ChatAgentProcessBinding(
            groupForMessage = { msg -> groupsByRowId[msg.id] },
            recordForMessage = { msg -> recordsByRowId[msg.id] },
            foldStateProvider = { foldState },
            timelineStateProvider = { timelineState },
            onToggleGroup = { groupId, expanded -> toggleGroup(groupId, expanded) },
            onCardAction = { action -> handleCardAction(action) },
        ),
        messageRowContent = { message, _, defaultRow ->
            when {
                isCustomCard(message) -> CustomCardRow(message)
                else -> defaultRow() // 自动渲染原生 Agent 过程组或完整默认气泡行
            }
        },
    ),
)
```

### 3.2 内置跨端附件选择（无需引入 `kuiklychat-ai`）

**Android 宿主**（`androidApp` 添加 `implementation("com.tencent.kuiklybase:kuiklychat-compose:1.5.0-2.1.21")`）：

```kotlin
import com.tencent.kuiklybase.chat.compose.platform.android.AndroidChatAttachmentPickerRegistry

// Activity.onCreate（可传可选 wrapper 统一处理失败提示）
AndroidChatAttachmentPickerRegistry.install(this) { base ->
    MyToastWrappingPicker(this, base)
}

// Activity.onActivityResult
if (!AndroidChatAttachmentPickerRegistry.dispatchActivityResult(requestCode, resultCode, data)) {
    super.onActivityResult(requestCode, resultCode, data)
}

// Activity.onRequestPermissionsResult
if (!AndroidChatAttachmentPickerRegistry.dispatchPermissionResult(requestCode, grantResults)) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
}

// Activity.onDestroy
AndroidChatAttachmentPickerRegistry.clear()
```

使用相机拍照时，在 `AndroidManifest.xml` 声明 `CAMERA` 权限和固定 authority 为 `${applicationId}.kuiklychat.fileprovider` 的 `FileProvider`：

```xml
<provider
    android:name="androidx.core.content.FileProvider"
    android:authorities="${applicationId}.kuiklychat.fileprovider"
    android:exported="false"
    android:grantUriPermissions="true">
    <meta-data
        android:name="android.support.FILE_PROVIDER_PATHS"
        android:resource="@xml/kuiklychat_camera_paths" />
</provider>
```

**iOS / 鸿蒙宿主**：在 `Pager.createExternalModules()` 注册 `com.tencent.kuiklybase.chat.compose.ui.chatAttachmentPickerExternalModules()`（对接原生 `KRChatAttachmentPickerModule`）。

**共享页面（`commonMain`）**：通过 `resolveChatAttachmentPicker(pager)` 与 `callbacks.withAttachmentPicker(picker)` 一行接入输入区 `+` 面板：

```kotlin
import com.tencent.kuiklybase.chat.compose.ui.ChatCallbacks
import com.tencent.kuiklybase.chat.compose.ui.resolveChatAttachmentPicker
import com.tencent.kuiklybase.chat.compose.ui.withAttachmentPicker

val picker = remember(pagerId) {
    resolveChatAttachmentPicker(runCatching { PagerManager.getPager(pagerId) }.getOrNull())
}
val callbacks = remember(picker) {
    ChatCallbacks(onStopGeneration = { stopRun() }).withAttachmentPicker(picker, maxCount = 8)
}
```

### 3.3 自定义气泡复用内置长按菜单与段落选词

当宿主在 `ChatSlots.messageRowContent` 中自绘气泡时，开启 `ChatScreenConfig(enableMessageSelection = true)` 并读取 `LocalChatMessageSelection.current`，搭配 `ChatSelectableMessage` 即可复用内置手指锚定菜单、段落选词弹窗与复制提示：

```kotlin
import com.tencent.kuiklybase.chat.compose.ui.ChatSelectableMessage
import com.tencent.kuiklybase.chat.compose.ui.LocalChatMessageSelection

val selection = LocalChatMessageSelection.current
ChatSelectableMessage(
    message = message,
    theme = theme,
    isSelecting = selection?.selectingMessageId == message.id,
    onLongPress = { msg, rect ->
        selection?.showActionMenu(msg, rect.left, rect.top, rect.width, rect.height)
    },
    onSelectionReady = { handle -> selection?.onSelectionReady(message.id, handle) },
    onSelectionCancel = { selection?.clearSelection() },
) { interactionModifier ->
    MyCustomBubbleBody(message = message, modifier = interactionModifier)
}
```

`ChatScreenConfig.Default` 的 `composerBottomInsetDp` 为 `0f`；宿主自行处理系统底部安全区时才需要传入额外 inset。

通用 IM 与 Agent 分别使用 [`ChatImScreen`](chat-ui.md#compose-im) 和 `ChatScreen(controller = controller, preset = ChatScreenPreset.AGENT)`。Agent 后端的流式事件和卡片映射见[流式数据接入](../design/feature-agui-protocol.md)。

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

消息正文是一组有序的 `MessagePart`。自定义业务卡片推荐直接通过 `ChatSlots.messageRowContent` 分发渲染；Agent 过程组与过程记录通过 `ChatSlots.agentProcess` 绑定。

```kotlin
import com.tencent.kuiklybase.chat.compose.core.ChatMessage
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.core.MessagePart

val message = ChatMessage(
    id = "user-1",
    author = ChatUser(id = "me", name = "我"),
    parts = listOf(
        MessagePart.Text("帮我看看这张图"),
        MessagePart.Attachment(id = "image-1", uri = imageUri, mimeType = "image/png"),
    ),
    outgoing = true,
)
controller.upsertExternalMessage(message)
```

`imageUri` 由宿主提供，可使用已授权的本地资源地址或已上传的图片地址。

## 6. Agent 双行输入卡片与 iOS 液态玻璃

面向 AI Agent 对话，ChatUI 提供两种接入方式，均共用同一个 `ChatController`：

### 6.1 开箱即用：`ChatScreen` + `ChatComposerStyle.AGENT_CARD`

当宿主直接使用 `ChatScreen` 渲染整页会话时，可在 `ChatScreenConfig` 中切到 `ChatComposerStyle.AGENT_CARD`。以下是扩展示例，横幅、工具栏、附件选择和外部停止逻辑由宿主提供：

内置 Agent 输入框在 Controller 正在发送时禁用输入。发送队列属于 Controller；如果宿主希望生成期间仍能提交消息，应由自己的提交入口调用发送 API。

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
        composerPlaceholderWhenGenerating = "Agent 回复中…",
    ),
    slots = ChatSlots(
        composerAboveContent = { QueueBanner() },
        composerToolbarLeadingContent = { AgentModelChip() },
        composerToolbarTrailingContent = { ContextUsageRing() },
    ),
    callbacks = ChatCallbacks(
        pickAttachmentsFromCommand = { tile -> pickHostAttachments(tile) },
        attachmentCommandTiles = listOf(
            ChatAttachmentCommandTile.GALLERY,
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
import com.tencent.kuiklybase.chat.compose.ui.ChatComposerStyle
import com.tencent.kuiklybase.chat.compose.ui.ChatSlots
import com.tencent.kuiklybase.chat.compose.ui.isChatLiquidGlassSupported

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
        composerPlaceholderWhenGenerating = "Agent 回复中…",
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
import com.tencent.kuiklybase.chat.compose.core.ChatConversationDirectory
import com.tencent.kuiklybase.chat.compose.core.MemoryChatConversationStore
import com.tencent.kuiklybase.chat.compose.core.showConversation

val directory = ChatConversationDirectory(MemoryChatConversationStore())
directory.reload()
// 首次进入时可调用 controller.showConversation(directory.messagesFor(directory.activeConversationId))。
// targetConversationId 来自宿主会话列表。
if (targetConversationId != directory.activeConversationId) {
    val messages = directory.open(targetConversationId, current = controller.state.messages)
    controller.showConversation(messages)
}
```

## 8. Preview / Mock

`:kuiklychat-testing` 不随 UI 模块传递。`ChatPreviewData.messages()` / `channels()` 提供静态数据，`MockChatRepository` 提供内存仓库；两者只用于 Demo、Preview 和测试，不应进入生产依赖链。

## 9. 验证

宿主接入后至少验证：空输入被拒绝；配置 `sender` 后，发送中和离线提交的消息按序出队；流式增量落在同一条回复；中断后已接收的文本保留；页面销毁后协程取消。使用附件、自定义渲染或真实后端的宿主，还应验证相应的数据和权限链路。库侧改动使用 `bash scripts/ci-gates.sh` 检查分层与 Android 编译/单测。
