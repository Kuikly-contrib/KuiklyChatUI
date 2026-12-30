---
last_updated: 2026-12-29
status: active
owner: @kuikly-chat-team
---

# Public API keep-set

`scripts/public-api-baseline.txt` 是当前四个产品模块（`core` / `compose` / `compat` / `ai`）commonMain 顶层 public dump；testing 模块和 Android 原生模块不纳入这份 dump。
`scripts/check-public-api.sh` 会阻断新增 public 声明，并在收口后要求同步删除基线行。
各库模块（含 Ohos `build.ohos.gradle.kts`）默认严格 `explicitApi()`；`scripts/check-layer-deps.sh` 规则 14 阻断 Warning 模式与属性开关。规则 17 阻断伞形 `api()` testing。

**当前版本为 1.5.0，dump 是文本基线。** 不要把文本 dump 当成 binary / Native ABI 清单；版本变更与公开面变更仍分别由 `gradle.properties` 和 `scripts/public-api-baseline.txt` 校验。

发布构件：

| 模块 | 职责 | 宿主怎么用 |
|------|------|------------|
| `:kuiklychat-core` | `ChatMessage` / `MessagePart` / `ChatController` / `ChatTheme` / 共享 `AgentCard` 模型 | 一般被传递，不必直接写 |
| `:kuiklychat-compose` | Compose `ChatScreen`、slots、列表 | 只要 Compose UI |
| `:kuiklychat-compat` | Kuikly DSL `ChatControllerSession` / `ChatDockComposer` / channel | 只要 DSL 会话页 |
| `:kuiklychat-ai` | KuiklyAI provider 与运行时 | KuiklyAI 按需 |
| `:kuiklychat-testing` | Preview / Mock | 显式依赖 |
| `:KuiklyChatAndroid` | Android 原生图片与字节缓存 | Android 宿主按需 |

接入示例见 [`host-integration.md`](host-integration.md)。

## 四级政策

| 级别 | 含义 | 例子 |
|------|------|------|
| Stable（拟冻结候选） | 冻结前仍允许小版本修正，冻结后变更走 major | `ChatController` / `ChatMessage` / `MessagePart` / `ChatState` / `ChatTheme` / `ChatStrings`；`ChatScreen`、`ChatSlots.messageRowContent`、`ChatControllerSession`、`ChatDockComposer` |
| Evolving | 可随版本增补和调整，调用方应按构件版本查阅文档 | attachments / media config、conversation directory、composer config、slots 细分、channel config |
| Provider / Experimental | 协议与平台扩展面，暂不承诺 1.x 语义稳定 | `LlmProvider`、`LlmTransport`、`SseDecoder`、`LlmChatMessage`；历史封装 `LlmChatController` / `rememberLlmChatController()` |
| Internal SPI | 跨模块但非 App 契约 | `SseDecoder` 内部路径、`UserCache.observe`、`toCore` / `persistParts` / `withExtra` |
| internal | 实现细节，禁止冻结 | View/Attr/Event 叶子、布局估算、`AttachmentDraft` |

Stable 候选仍受 `explicitApi()` 和 baseline dump 约束；文本 dump 不等于 binary ABI 承诺。

`:kuiklychat-testing` 的 `ChatPreviewData` / `MockChatRepository` 是 testing 构件上的 public，不进产品 dump。

## 必须保持 public

- Compose：`ChatScreen`、`ChatAgentComposer`、`ChatController`、`ChatIntent`、`ChatState`、`ChatTheme`、`ChatSlots`（`messageRowContent` / `agentProcess` / `textPartContent`）、`ChatAgentProcessBinding`、`ChatAttachmentPicker` / `ChatPickedAttachment` / `ChatAttachmentPickerRegistry` / `ChatAttachmentPickerModule` / `resolveChatAttachmentPicker` / `chatAttachmentPickerExternalModules` / `ChatCallbacks.withAttachmentPicker`、`LocalChatMessageSelection`、`ChatCallbacks`、`compose.core.ChatMessage` / `MessagePart` / `ChatUser`、iOS 液态玻璃适配 `Modifier.chatLiquidGlass` / `isChatLiquidGlassSupported()`
- 发送与恢复：`ChatController.sendMessage` / `sendText` / `setConnectionState` / `setDraft` / `setDraftAttachments` / `clearDraft`，以及 `ChatState.queuedMessages` / `connectionState` / `partialMessageIds` / `draftText` / `draftAttachments` 和 `ChatConnectionState`
- Kuikly DSL：`ChatControllerSession`（同一 `ChatController` 的会话页；`showHeader = false` / `showComposer = false` 可让宿主自带顶栏与输入区；空态标题和建议通过 `ChatSuggestion` 替换；传入 `ChatConversationHost` 后带会话抽屉）、`ChatDockComposer`（键盘跟随、附件、颜色走 `ChatTheme`；加号展开拍照与相册）、`ChatWelcomeState`、`ChatSuggestionBar`、`sessionChatMessage()`（`typealias ChatMessage = compose.core.ChatMessage`）、`ChatMessageHelper`
- 多段对话：`ChatConversationDirectory`、`ChatConversationStore`、`MemoryChatConversationStore`、`ChatConversationSummary`、`ChatConversationHost`，以及 `ChatController.showConversation` / `regenerateReply`。抽屉、贴底、打点和回答操作条留在会话页内部。
- Compose IM（Evolving）：`ChatImScreen`、`ChatImActions`、`ChatImStrings`、`ChatImMessageAction`、`ChatImLinkPreview`、`chatImReceiptLabel`、`extractChatImMentions`、`CHAT_IM_DELIVERED_METADATA_KEY`，以及 core `ChatControllerIm.kt` 的本地状态助手（`toggleReaction`、`editMessageText`、`recallMessage`、`setMessagePinned`、`markReadBy`、`firstUnreadMessageId`）。宿主用它们接入通用单聊、群聊（会话列表已从 ChatUI 移除，不作为公共组件）；引用发送使用 `ChatController.sendMessage(..., replyTo)`。
- 废弃保留兼容（`@Deprecated(WARNING)`）：`ChatSlots.messageContent`、`ChatMessageBuilders`、`ChatDefaultMessageBuilders`、`MessageRenderer`、`MessageRendererRegistry`、`defaultChatRendererRegistry()`、`unknownCustomRenderer()`（新接入统一走 `ChatSlots.messageRowContent` 与 `ChatSlots.agentProcess`）

## 禁止再冻成 public（由 `scripts/check-public-api.sh` 强制）

- `AttachmentDraft`
- `estimateComposerLineCount`（输入行数估算，留在 composer 内部）
- `ChatContentBlock`（已删除，统一到 `MessagePart`）
- 已删除的旧会话 UI：`ChatSession`、`ChatMessageComposer`、`ChatBubble*`、`AiMessageText`、`ChatAiTypingIndicator`、`KuiklyAiChatView`。不要把它们加回 public。
- Channel View/Attr/Event：宿主走 `ChatChannelList` / `ChatChannelHeader(ChatChannelHeaderConfig)`
- `ChatScrollToBottomButton*` 保持 internal；DSL 回底用 `ScrollDownFrost`

## 后续（明确不做 / 以后再做）

1. 不要再拆 Gradle 模块、不要再改一轮 Config API、不要膨胀 `ChatMessage` 字段。
2. `MessagePart.AgentCardContent` 先保持，不要加深；中期再考虑 `Custom` 或可选模块。
3. 文本 dump 换成 binary / Native 导出 ABI 清单：以后再做。
4. 工蜂已接 layer + Android + iosSimulatorArm64 + 一个 Ohos 库编译；全 Native target 与发布流水线仍待宿主 CI 扩容。

### 1.2.1 新增 Public Keep-Set 说明
- `compose.agent.*`: `AgentRunTimelineGrouper`、`AgentCardTimelineStateReducer`、`AgentStrings`、`AgentInteractionDock`、`AgentGroupedTimeline`、`AgentTimelineDisplayRow`、`AgentFoldTiming`、`AgentFoldedReplies`、`AgentFoldViewMode`。
- `compose.ui.*`: `ChatBottomSheet`；`ChatScreen` 新增 `listState` / `conversationKey` / `isLoadingInitial` / `loadingEarlier`；`ChatSlots` 新增 `topOverlayContent` / `floatingOverlayContent`。

### 1.3.5 新增 Public Keep-Set 说明
- `compose.core.*`: `ChatIntent.PrefetchEarlier`、`ChatController.prefetchEarlier()`、`ChatTheme.isDark` / `isDarkTheme`、`ChatController.streamCoalesceIntervalMs`。
- `compose.ui.*`: `ChatTextSelectionMode`、`ChatFailedActionPlacement`、`ChatInitialScrollPosition`、`ChatMessageCustomAction`、`ChatVisibleContentAnchorBridge`、`ChatMessageTextSelectionSheet`，以及 `ChatScreenConfig` / `ChatCallbacks` 的预取阈值、右侧滚动条、输入区禁用/渐变遮罩与可扩展长按菜单配置项。
- `compose.agent.*`: `AgentDisplayGroup.processHint`、`AgentStrings.reasoningOnlyHint`、`AgentRunProcessGroupSection` 的 `compactStyle` / `maxExpandedHeightDp`。

### 1.5.0 新增 Public Keep-Set 说明
- `compose.core.*`：`ChatState.isSubmitting`（区分本端提交 RPC 在途与外部 Agent 流式回复，避免 Agent 输出期间锁定输入区）。
- `compose.ui.*`（附件选择器下沉与上传态 UI）：`ChatAttachmentSource`、`ChatAttachmentKind`、`ChatPickedAttachment`、`ChatAttachmentPicker`、`ChatAttachmentPickerRegistry`、`ChatAttachmentPickerModule`、`createChatAttachmentPicker`、`resolveChatAttachmentPicker`、`chatAttachmentPickerExternalModules`、`toAttachmentSource`、`supportedCommandTiles`、`withAttachmentPicker`、`ChatAttachmentUploadStage`、`ChatAttachmentUploadState`（以及 `androidMain` 的 `AndroidChatAttachmentPickerRegistry`）。
- `compose.ui.*`（原生一等公民 Agent 过程组绑定）：`ChatAgentProcessBinding` 与 `ChatSlots.agentProcess` / `ChatMessageSlots.agentProcess`。
- 覆盖收敛：`ChatSlots.messageRowContent`（搭配完整 `defaultRow()` 与 `LocalChatMessageSelection`）确立为唯一推荐消息行覆盖入口；重叠的 `messageContent`、`ChatMessageBuilders`、`ChatDefaultMessageBuilders` 与 `MessageRendererRegistry` 保留兼容并标记 `@Deprecated(level = DeprecationLevel.WARNING)`。
