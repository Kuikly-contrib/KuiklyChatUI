---
last_updated: 2026-12-29
status: active
owner: @kuikly-chat-team
---

# Agent 流式数据接入（含 AG-UI）

KuiklyChatUI 1.5.0 提供通用的流式消息接口、Agent 卡片模型和渲染组件。宿主负责连接后端、解析 AG-UI 或自有协议，并将事件转换为 UI 模型。当前版本未发布 AG-UI 解析器、会话状态机或 Compose 适配器；旧文档中的 `AgUiEventParser`、`AgUiSession`、`AgUiComposeBridge` 和 `AgUiLlmProvider` 不是可调用的 SDK API。

## 映射到 ChatController

1. 在 `ChatMessageSender` 中调用宿主的 Agent 客户端，返回 `Flow<ChatStreamEvent>`。宿主可以使用 `kuiklychat-ai` 的通用 SSE 解码能力；解码后的协议事件仍需要自行处理。
2. 将文本增量（如 AG-UI 的 `TEXT_MESSAGE_CONTENT`）映射为 `ChatStreamEvent.TextDelta`，同一条回复使用同一个 `messageId`。
3. 将需要展示的工具调用、思考摘要或计划转换为 `AgentCard`，包装成 `MessagePart.AgentCardContent`。流内可用 `ChatStreamEvent.ReplaceMessage` 更新一条完整消息；独立推送也可调用 `upsertExternalMessage`，两种方式都应使用稳定 ID。
4. 运行结束发出 `ChatStreamEvent.Completed`，运行失败转换为 `ChatStreamEvent.Failed`。断线重连、`MESSAGES_SNAPSHOT` 的去重和快照合并由宿主处理；`ChatController` 的连接状态用于控制本地发送队列。

`ReplaceMessage` 替换整条消息：如果文本与卡片共享一个消息 ID，宿主需要在替换时保留已有正文。也可以为卡片使用独立消息 ID。`ChatScreen` 可用 `ChatScreenPreset.AGENT` 渲染 Agent 会话；过程组与过程卡片直接通过 `ChatSlots.agentProcess`（`ChatAgentProcessBinding`）绑定，其他自定义业务行通过 `ChatSlots.messageRowContent` 渲染（见[卡片接入说明](feature-agent-card-system.md#范围)）。停止外部运行时通过 `ChatCallbacks.onStopGeneration` 通知宿主。

## 验证边界

仓库中的 `AgUiScriptedScenarios` 提供示例数据，宣传站的流式 Markdown 使用本地文本。真实协议接入还应验证流结束、取消、错误、重连和重复事件。

相关文档：[Controller API](../api/chat-ui.md#chatcontroller) · [Agent 卡片](feature-agent-card-system.md) · [AG-UI 官方事件规范](https://docs.ag-ui.com/concepts/events)。
