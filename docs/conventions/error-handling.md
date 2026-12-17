---
last_updated: 2026-07-27
status: active
owner: @kuikly-chat-team
---

# 错误处理规范

## 消息级
- 发送失败：用户消息标记为 `MessageStatus.FAILED`，可通过 `ChatIntent.RetryMessage` 重试。可重试的流式失败可保留已有回复，标记为 `STREAMING_PARTIAL`。
- 软删除：`isDeleted = true`，气泡替换为「此消息已被删除」。

## 协议级（AG-UI）
- 宿主将 `RUN_ERROR` 转换为 `ChatStreamEvent.Failed(ChatError(...))`，并根据语义设置 `retryable`。
- 工具失败和未知事件由宿主适配器处理；需要呈现的错误可映射为消息或卡片。

## Repository 级
- 所有操作为 `suspend fun`，异常向上抛；调用方必须 try/catch 并转换为 UI 状态（loading / error）。
- 历史加载失败：`hasMoreEarlier` 不变，回滚插入并提示。

## 原则
- 不吞异常：必须让错误可见（UI 提示或日志）。
- 不依赖具体后端错误文案，统一映射为组件可识别的状态。
