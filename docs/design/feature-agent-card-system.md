---
last_updated: 2026-12-17
status: active
owner: @kuikly-chat-team
---

# Feature: Agent 卡片系统
Status: ✅ Implemented

## 目标
独立于会话页，用富卡片展示 AI Agent 的事件与状态（代码块、命令执行、文件编辑、工具调用、思考过程等）。

## 范围
- `kuiklychat-core` 提供共享的 `AgentCard` 模型。
- 宿主将卡片包装为 `MessagePart.AgentCardContent`，通过 `ChatController` 写入消息。`ChatScreen` 默认只显示卡片类型占位；要展示完整卡片，为 `AGENT_CARD_RENDERER_KEY` 注册 `MessageRenderer`，或在自定义消息插槽中渲染。
- `kuiklychat-compose` 提供 `compose.agent` 下的运行态组件，例如 `AgentRunProcessGroupSection` 与 `AgentInteractionDock`。旧 Kuikly DSL 渲染仅作兼容。

## 自定义业务卡片

业务数据可以放在 `MessagePart.Custom` 中，通过 `ChatMessageBuilders.customMessageBuilder` 渲染。走 Builder 时，应为此类消息避开整条消息的 fallback renderer，例如传 `MessageRendererRegistry.Empty`。新增 SDK 卡片使用共享模型，并只在当前维护的 Compose UI 中添加渲染。

## 列表展开与渲染约束

- `AgentRunProcessGroupSection` 与 `AgentCompactRunProcessGroupSection` 均采用单帧原子展开/收起并通过 `derivedStateOf` 隔离单组折叠态，折叠态下跳过 `timelineStateProvider()` 读取。在 Kuikly `LazyColumn(reverseLayout = true)` 等反向滚动列表中，多帧高度变化或 `translationY` 渐进动画与原生异步帧提交叠合容易产生虚影或位置错乱，因此过程组展开保持单帧提交。
- `AgentCompactRunProcessGroupSection` 提供紧凑边框风格的过程组卡片：收起态单行展示 150ms 最小停留节流的实时活动滚动文案，展开后条目 ≤ 6 走轻量 `Column`、超过 6 条或展开详情走有界 `LazyColumn` 并支持底部自动跟随；支持通过 `activityIcon` 槽位替换默认图标。
- `ChatScreen` / `ChatMessageList` 在开启 `enableMessageSelection` 时暴露 `LocalChatMessageSelection`（`ChatMessageSelectionController`），自定义 `slots.messageRowContent` 气泡可直接唤起内置手指锚定菜单、段落选字弹窗与复制提示，无需业务侧重复实现。
- 运行指示器 `AgentRunningSpinner` 仅绘制静态圆弧并通过 `Modifier.graphicsLayer { rotationZ = ... }` 在绘制层旋转，避免每帧触发重组和 Canvas 重绘。

## 非目标
- 不替代 `ChatControllerSession` / `ChatScreen` 的普通消息渲染。
- 协议解析与事件到 `AgentCard` 的映射由宿主负责。
- 不处理传输层。

## 相关

[Agent 流式数据接入](feature-agui-protocol.md) · [消息渲染 API](../api/chat-ui.md#message-model-9-variants--builders-dispatch)。
