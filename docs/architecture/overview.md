---
last_updated: 2026-12-17
status: active
owner: @kuikly-chat-team
---

# 系统架构概览

KuiklyChat 1.3.6 由可按需依赖的 KMP 模块和 Android 原生缓存模块组成。

## 发布模块

| 模块 | 职责 |
|------|------|
| `:kuiklychat-core` | 单一 `ChatMessage` + `MessagePart`、`ChatController`、共享 `AgentCard` 模型 |
| `:kuiklychat-compose` | 主维护 UI：`ChatScreen` / `ChatImScreen`、插槽和 Agent 卡片渲染 |
| `:kuiklychat-compat` | 已冻结的 Kuikly DSL 会话页、输入区和频道组件 |
| `:kuiklychat-ai` | LLM provider、传输抽象与 SSE 解码 |
| `:kuiklychat-testing` | Preview / Mock，显式依赖 |
| `:KuiklyChatAndroid` | Android 原生缓存 |

宿主接入见 [`docs/api/host-integration.md`](../api/host-integration.md)。

## 分层

| 层 | 包（commonMain） | 职责 |
|----|----------------|------|
| 宿主层 | `androidApp/` `iosApp/` `ohosApp/` `shared/` `h5App/` `miniApp/` | 集成组件库、提供页面入口 |
| 会话编排层 | `chat/session/controller/`（compat） | `ChatControllerSession`，绑定 `ChatController` |
| Compose Chat UI Core | `chat/compose/core/`（core） | `ChatState`、`ChatIntent`、`ChatController`、消息模型 |
| Compose Chat UI | `chat/compose/ui/`（compose） | `ChatScreen`、消息列表、气泡、Composer 和 Slots |
| 数据接入 | `chat/kuiklyai/`（ai）与宿主适配器 | Provider 和网络协议由宿主接入并转换成 Core 消息和事件 |
| 富卡片层 | `chat/agentcard/`（core 模型）、`chat/compose/agentcard/`（Compose 渲染） | 共用 `AgentCard` 模型，新卡片在 Compose 实现 |
| 频道 | compat 的 `channel/` | `ChatChannelList` 等列表 UI，不是第二套会话页 |
| Preview | testing 的 `ChatPreviewData` | 独立依赖 |

## 依赖方向

```text
Compose 宿主 → kuiklychat-compose → kuiklychat-core
存量 DSL 宿主 → kuiklychat-compat → kuiklychat-core / kuiklychat-ai
可选数据源 → 宿主适配器 → ChatMessageSender / ChatHistoryLoader
```

两套 UI 共用 `ChatMessage` 和 `ChatController`。新交互与卡片只在 Compose 迭代。
