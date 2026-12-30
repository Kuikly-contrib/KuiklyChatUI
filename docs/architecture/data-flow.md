---
last_updated: 2026-12-29
status: active
owner: @kuikly-chat-team
---

# 数据流转

## 1. 常规聊天流

```
ChatMessageSender / ChatHistoryLoader
        │
        ▼
   ChatController  ──►  ChatState / ChatEffect
        │
        ├─ ChatControllerSession   → Kuikly DSL（欢迎态、列表、Dock、看大图）
        └─ ChatScreen              → Kuikly Compose DSL
```

## 2. Agent 流式数据（文本与卡片）

```
后端 SSE / WebSocket / LLM provider
        │
        ▼
宿主解析协议并映射事件
        │
        ▼
ChatMessageSender → Flow<ChatStreamEvent> → ChatController → ChatScreen
```

- 文本通过 `ChatStreamEvent.TextDelta` 增量更新；结构化卡片使用 `MessagePart.AgentCardContent`。
- 流外接收的完整消息可通过 `upsertExternalMessage` 写入 Controller。Agent 过程组与过程记录通过 `ChatSlots.agentProcess`（`ChatAgentProcessBinding`）由 `ChatScreen` 原生渲染；自定义业务消息统一通过 `ChatSlots.messageRowContent(message, groupStatus, defaultRow)` 覆写或包装。
- `kuiklychat-ai` 提供通用 LLM provider 和 SSE 解码；接入 AG-UI 时由宿主完成事件映射，见 [Agent 流式数据接入](../design/feature-agui-protocol.md)。

## 关键解耦点
- UI 层只消费 Controller 状态与消息模型。更换传输或协议不需要更换 `ChatScreen`。
- `ChatController` 按宿主传入的连接状态管理发送队列。重新建立连接和合并协议快照由宿主处理。
