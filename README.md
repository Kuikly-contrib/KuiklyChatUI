# KuiklyChat

基于 [KuiklyUI](https://github.com/Tencent-TDS/KuiklyUI) 构建的跨端聊天与 AI Agent UI 组件库，支持 **Android、iOS、HarmonyOS、JS 与 macOS**。

> 当前版本：**`1.2.5`**（标准平台 `1.2.5-2.1.21` · 鸿蒙 `1.2.5-2.0.21-KBA-010`）。详细接入示例见 [`docs/api/usage.md`](docs/api/usage.md)，完整 API 参考见 [`docs/api/chat-ui.md`](docs/api/chat-ui.md)。

<div align="center">
  <img src="assets/chat.png" alt="聊天界面" width="200">
  <img src="assets/ai_chat.png" alt="AI 流式对话" width="200">
  <img src="assets/chat-agent-card.jpg" alt="Agent 卡片" width="200">
  <img src="assets/a2ui.png" alt="A2UI 卡片" width="200">
</div>

---

## 核心特性

- **后端解耦（Backend-Agnostic）**：`ChatController` + `ChatMessageSender` 作为唯一状态源，不绑定后端协议，可自由对接 SSE、WebSocket、AG-UI 或本地数据源。
- **AI 与 Agent 原生支持（GenAI & Agent Ready）**：内置流式输出、`STREAMING_PARTIAL` 断线保护、离线发送队列与恢复，以及 `AgentSessionCard`、`AgentRunProcessGroupSection`、`AgentInteractionDock`、`AgentCommandPaletteSheet` 等 Agent 运行态与审批组件。
- **双渲染入口（Dual UI）**：同时提供 Kuikly Compose DSL（`ChatScreen`）与 Kuikly DSL（`ChatControllerSession`），共享同一套 `ChatController` 与消息模型。
- **高度可定制（Customizable）**：支持通过 `ChatTheme`、`ChatSlots`、`ChatCallbacks`、`ChatScreenConfig` 与 `MessageRendererRegistry` 定制主题、插槽与任意消息卡片；内置 iOS 液态玻璃（`ChatLiquidGlass`）与可拖拽底部弹窗（`ChatBottomSheet`）。
- **富媒体与 Markdown**：Compose 侧内置公开版 `com.tencent.kuiklybase:markdown:0.4.4`（鸿蒙 `0.4.4-ohos`），支持附件缩略条（`ChatAttachmentFilmstrip`）、长按选择复制与引用回复。
- **跨端一致（Cross-Platform）**：一套 Kotlin Multiplatform 代码运行于 Android、iOS、HarmonyOS、JS 与 macOS。

---

## 模块与坐标

| 模块 | Maven 坐标 | 职责说明 |
|------|------------|----------|
| 核心模型与状态 | `com.tencent.kuiklybase:kuiklychat-core` | `ChatMessage`、`AgentCard`、`ChatController`、发送队列与流式状态 |
| Compose Chat UI | `com.tencent.kuiklybase:kuiklychat-compose` | `ChatScreen`、Agent 组件、液态玻璃与底部弹窗（自动传递 `kuiklychat-core`） |
| Kuikly DSL 会话页 | `com.tencent.kuiklybase:kuiklychat-compat` | `ChatControllerSession`、频道列表、输入区（自动传递 `core` 与 `ai`） |
| KuiklyAI 能力层 | `com.tencent.kuiklybase:kuiklychat-ai` | `LlmProvider`、`SseDecoder` 等 Provider 能力层 |
| Preview / Mock | `com.tencent.kuiklybase:kuiklychat-testing` | `ChatPreviewData`、`MockChatRepository`（需显式依赖） |
| Android 原生缓存 | `com.tencent.kuiklybase:KuiklyChatAndroid` | Android 图片与字节缓存，见 [`KuiklyChatAndroid/README.md`](KuiklyChatAndroid/README.md) |

> **传递依赖说明**：`kuiklychat-compose` 会自动传递公开版 `com.tencent.kuiklybase:markdown:0.4.4`（鸿蒙 `0.4.4-ohos`），`kuiklychat-compat` 会自动传递 `com.tencent.kuiklybase:KuiklyMarkdown:1.0.6-2.1.21`，宿主**无需手写** Markdown 依赖。仅当 Compose 与 DSL 两套组件同时接入 Android 宿主时，需按 [`docs/api/usage.md`](docs/api/usage.md) 排除重复的 `org.jetbrains:markdown`。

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

在 `settings.ohos.gradle.kts` 中使用同一组仓库，并将依赖版本替换为 `1.2.5-2.0.21-KBA-010`。

> `https://mirrors.tencent.com/nexus/repository/maven-tencent/` 是外网上传仓库 `kuikly-open` 映射后的宿主解析入口；上传入口 `https://mirrors.tencent.com/repository/maven/kuikly-open/` 仅用于发布，不需要写进宿主 `repositories`。

### 2. 添加依赖

```kotlin
kotlin {
    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation("com.tencent.kuiklybase:kuiklychat-compose:1.2.5-2.1.21")
                // 若使用 Kuikly DSL 会话页，改为：
                // implementation("com.tencent.kuiklybase:kuiklychat-compat:1.2.5-2.1.21")
                // 若需要 Preview / Mock 数据，显式追加：
                // implementation("com.tencent.kuiklybase:kuiklychat-testing:1.2.5-2.1.21")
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

// 方式 A：Kuikly Compose DSL（推荐）
ChatScreen(controller = controller)

// 方式 B：Kuikly DSL（父容器需有确定高度，例如 flex(1f)）
ChatControllerSession(controller = controller)
```

在页面销毁时调用 `controller.dispose()` 并取消协程作用域。

---

## 进阶能力

- **队列、断线恢复与草稿**：`sendText` / `sendMessage` 在发送中或 `ChatConnectionState.DISCONNECTED` 时自动入队至 `state.queuedMessages`，恢复连接后按序发送；流式中断会保留已收文本并标记 `state.partialMessageIds`，可通过 `ChatIntent.RetryMessage` 重试。草稿保存在 `state.draftText` / `state.draftAttachments`。
- **自定义渲染与插槽**：通过 `ChatScreen` 的 `slots`、`callbacks`、`config` 与 `rendererRegistry` 定制头部、输入区、气泡和 `AgentCard`（代码块、命令、文件编辑、工具调用、思考、搜索、图表、计划等）；Kuikly DSL 可传入 `renderMessage` 覆盖默认气泡。
- **Agent 运行态组件（`compose.agent`）**：提供 `AgentRunTimelineGrouper`、`AgentCardTimelineStateReducer`、`AgentSessionCard`、`AgentRunProcessGroupSection`、`AgentInteractionDock` 与 `AgentCommandPaletteSheet`。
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
