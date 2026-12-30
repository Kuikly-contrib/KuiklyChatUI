# KuiklyChat

基于 [KuiklyUI](https://github.com/Tencent-TDS/KuiklyUI) 构建的跨端聊天与 AI Agent UI 组件库，支持 **Android、iOS、HarmonyOS、JS 与 macOS**。

> 当前版本：**`1.5.0`**（标准平台 `1.5.0-2.1.21` · 鸿蒙 `1.5.0-2.0.21-KBA-010`）。详细接入示例见 [`docs/api/usage.md`](docs/api/usage.md)，完整 API 参考见 [`docs/api/chat-ui.md`](docs/api/chat-ui.md)。

<p align="center">
  <img src="assets/ios-chat.webp" alt="iOS 聊天界面" width="180">
  <img src="assets/android-chat.webp" alt="Android 聊天界面" width="180">
  <img src="assets/agent-event-card.webp" alt="Agent 事件卡片" width="180">
  <img src="assets/harmony-chat.webp" alt="HarmonyOS 聊天界面" width="180">
  <img src="assets/a2ui.png" alt="A2UI 卡片" width="180">
</p>

---

## 核心特性

- **后端解耦（Backend-Agnostic）**：`ChatController` 管理会话状态，宿主通过 `ChatMessageSender` 注入发送逻辑。SSE、WebSocket、AG-UI 或本地数据源由宿主接入并转换为 SDK 的消息和事件。见 [Agent 流式数据接入](docs/design/feature-agui-protocol.md)。
- **AI 与 Agent 原生支持（GenAI & Agent Ready）**：内置流式输出、`STREAMING_PARTIAL` 断线保护、离线发送队列与恢复，以及 `AgentSessionCard`、`AgentRunProcessGroupSection`、`AgentInteractionDock`、`AgentCommandPaletteSheet` 等 Agent 运行态与审批组件。
- **Compose UI 为主（兼顾存量兼容）**：核心维护 **Kuikly Compose DSL（`ChatScreen` / `ChatImScreen`）**；旧 Kuikly DSL 会话页（`kuiklychat-compat` / `ChatControllerSession`）处于**暂时冻结**状态，仅保留编译与发布以兼容存量宿主，新接入请直接使用 `kuiklychat-compose`。
- **高度可定制与统一覆盖（Customizable）**：消息覆盖统一采用 `ChatSlots.messageRowContent(message, groupStatus, defaultRow)`（支持回退完整默认行或搭配 `LocalChatMessageSelection` 复用长按选词），文本局部覆盖使用 `ChatSlots.textPartContent`；`ChatSlots.agentProcess`（`ChatAgentProcessBinding`）直接将 Agent 过程组与卡片作为 `ChatScreen` 一等公民渲染；内置 iOS 液态玻璃（`ChatLiquidGlass`）、原生附件选择器契约与实现（`ChatAttachmentPicker` / `AndroidChatAttachmentPickerRegistry` / `chatAttachmentPickerExternalModules()`，无需依赖 `kuiklychat-ai`）以及可拖拽底部弹窗（`ChatBottomSheet`）。
- **富媒体与 Markdown**：Compose 侧内置公开版 `com.tencent.kuiklybase:markdown:0.4.5`（鸿蒙 `0.4.5-ohos`），支持深浅色自适应代码块与表格配色（`ChatTheme.isDark` / `isDarkTheme`）、共享解析器与 256 条 AST 缓存、流式渲染隔离、附件缩略条（`ChatAttachmentFilmstrip`）、双模式长按选词（原生手柄 + 段落点选 `ChatMessageTextSelectionSheet`）与引用回复。
- **高性能长会话列表**：内置屏幕外历史预取缓冲（`ChatController.prefetchEarlier()` / `ChatCallbacks.onPrefetchEarlier`）、同帧 key 锚定与防打断 fling 挂载、切换会话首帧无闪烁显隐（连续两帧真贴底稳定判定 + 缓存会话纯色遮罩）、回到底部按钮自下而上浮现动画与原生存量滚动惯性打断、右侧稳定尺寸滚动进度条（`ChatScreenConfig.showScrollbar`）、分钟级时钟解耦重组、输入区渐变羽化与独立禁用态，以及可插拔原生锚定钩子（`ChatVisibleContentAnchorBridge`）。
- **跨端一致（Cross-Platform）**：一套 Kotlin Multiplatform 代码运行于 Android、iOS、HarmonyOS、JS 与 macOS。

---

## 模块与坐标

| 模块 | Maven 坐标 | 职责说明 |
|------|------------|----------|
| 核心模型与状态 | `com.tencent.kuiklybase:kuiklychat-core` | `ChatMessage`、`AgentCard`、`ChatController`、发送队列与流式状态 |
| Compose Chat UI | `com.tencent.kuiklybase:kuiklychat-compose` | **主维护 UI**：`ChatScreen`、`ChatImScreen`、原生附件选择器、Agent 过程组绑定、液态玻璃与底部弹窗（自动传递 `kuiklychat-core`） |
| Kuikly DSL 会话页（已冻结） | `com.tencent.kuiklybase:kuiklychat-compat` | `ChatControllerSession`、频道列表、输入区（**暂时冻结**，仅兼容存量宿主；自动传递 `core` 与 `ai`） |
| KuiklyAI 能力层 | `com.tencent.kuiklybase:kuiklychat-ai` | `LlmProvider`、`SseDecoder` 等 Provider 能力层 |
| Preview / Mock | `com.tencent.kuiklybase:kuiklychat-testing` | `ChatPreviewData`、`MockChatRepository`（需显式依赖） |
| Android 原生缓存 | `com.tencent.kuiklybase:KuiklyChatAndroid` | Android 图片与字节缓存，见 [`KuiklyChatAndroid/README.md`](KuiklyChatAndroid/README.md) |

> **传递依赖说明**：`kuiklychat-compose` 和 `kuiklychat-compat` 会自动带入各平台所需的 Markdown 构件，版本见[宿主接入指南](docs/api/host-integration.md)。仅当 Compose 与 DSL 两套组件同时接入 Android 宿主时，需按 [`docs/api/usage.md`](docs/api/usage.md) 排除重复的 `org.jetbrains:markdown`。

---

## 快速开始

### 1. 添加 Maven 仓库

**标准平台（Android / iOS / JS / macOS）**

在 `settings.gradle.kts` 中配置：

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/")
        }
    }
}
```

**鸿蒙平台（HarmonyOS）**

在鸿蒙构建实际使用的 settings 文件中配置同一组仓库（本仓库为 `settings.ohos.gradle.kts`），并将依赖版本替换为 `1.5.0-2.0.21-KBA-010`。

> `https://mirrors.tencent.com/nexus/repository/maven-tencent/` 是外网上传仓库 `kuikly-open` 映射后的宿主解析入口；上传入口 `https://mirrors.tencent.com/repository/maven/kuikly-open/` 仅用于发布，不需要写进宿主 `repositories`。

### 2. 添加依赖

```kotlin
kotlin {
    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation("com.tencent.kuiklybase:kuiklychat-compose:1.5.0-2.1.21")
                // 若使用 Kuikly DSL 会话页，改为：
                // implementation("com.tencent.kuiklybase:kuiklychat-compat:1.5.0-2.1.21")
                // 若需要 Preview / Mock 数据，显式追加：
                // implementation("com.tencent.kuiklybase:kuiklychat-testing:1.5.0-2.1.21")
            }
        }
    }
}
```

### 3. 接入 `ChatController` 与聊天页面

```kotlin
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

// Kuikly Compose DSL（唯一主维护 UI）
ChatScreen(controller = controller)

// 若存量宿主仍使用已冻结的 Kuikly DSL（父容器需有确定高度，例如 flex(1f)）：
// ChatControllerSession(controller = controller)
```

在页面销毁时调用 `controller.dispose()` 并取消协程作用域。

---

## 进阶能力

- **队列、断线恢复与草稿**：配置 `sender` 后，`sendText` / `sendMessage` 在发送中或 `ChatConnectionState.DISCONNECTED` 时自动入队至 `state.queuedMessages`，宿主更新连接状态后队列按序恢复。流式中断时可保留已收文本并标记 `state.partialMessageIds`；失败消息可通过 `ChatIntent.RetryMessage` 重试。草稿保存在 `state.draftText` / `state.draftAttachments`。
- **通用 IM（Compose）**：`ChatImScreen` 提供滑动引用、引用回复插槽定制、表情回应、已读回执和长按消息菜单。见 [Compose IM 接入](docs/api/chat-ui.md#compose-im)。
- **统一消息覆盖与 Agent 过程组一等公民**：推荐通过 `ChatSlots.agentProcess`（`ChatAgentProcessBinding`）直接绑定 Agent 过程组与过程卡片，通过 `ChatSlots.messageRowContent(message, groupStatus, defaultRow)` 覆写或包装业务行（可调用 `defaultRow()` 回退完整默认行，或用 `LocalChatMessageSelection` 复用内置长按菜单与选词）；旧版 `slots.messageContent`、`ChatMessageBuilders` 与 `MessageRendererRegistry` 保留兼容并标记废弃。
- **跨端附件选择内置进 Compose 模块**：UI 宿主只需依赖 `kuiklychat-compose`：Android 侧调用 `AndroidChatAttachmentPickerRegistry.install(activity)`，iOS / 鸿蒙侧注册 `chatAttachmentPickerExternalModules()`，页面内通过 `resolveChatAttachmentPicker(pager)` 与 `ChatCallbacks.withAttachmentPicker(picker)` 一行接入，无需额外引入 `kuiklychat-ai`。
- **Agent 运行态组件（`compose.agent`）**：提供 `AgentRunTimelineGrouper`（内置分页边界历史折叠与末尾纯思考结论前置）、`AgentCardTimelineStateReducer`、`AgentSessionCard`、`AgentRunProcessGroupSection`（支持紧凑样式与最大高度滚动容器）、`AgentInteractionDock` 与 `AgentCommandPaletteSheet`。
- **引用回复**：设置 `ChatMessage.replyToId` 与 `quotedPreview`，或使用 `ChatMessageHelper.createTextMessage` 构造消息。

---

## 文档导航

- [API 使用指南](docs/api/usage.md) — 完整依赖配置、Controller 生命周期、两套 UI 与自定义扩展
- [API 参考手册](docs/api/chat-ui.md) — 核心类、方法签名与参数说明
- [宿主按需接入](docs/api/host-integration.md) — 模块拆分与版本坐标说明
- [Public API Keep-Set](docs/api/public-keep-set.md) — 公开面基线与兼容性策略
- [文档库总览](docs/README.md) — 架构、设计、规范与验收清单

---

## License

MIT License
