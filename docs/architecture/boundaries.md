---
last_updated: 2026-12-17
status: active
owner: @kuikly-chat-team
---

# 模块边界与依赖规则

## 平台边界
- `commonMain` 必须平台无关。公共接口或 `expect` 声明放在 `commonMain`，平台 API 调用和 `actual` 放在相应平台源集。

## 协议边界
- 后端协议走 `kuiklychat-ai` 的 provider / transport 或宿主适配器；AG-UI 事件由宿主解析并映射。
- UI 层（`session/controller/`、`channel/`、`compose/ui/`）禁止直接 import 协议类型或解析逻辑；通过 `ChatMessage` / `AgentCard` 模型解耦。

## 数据边界
- 宿主通过 `ChatMessageSender` 和 `ChatHistoryLoader` 接入发送及历史，并通过 Controller 的消息更新 API 同步服务端状态。旧 DSL 的 `ChatRepository` 只用于兼容已有集成。

## 双渲染层边界
- 新卡片和交互只在 `kuiklychat-compose` 实现。`kuiklychat-compat` 已冻结，只维护存量集成。
- 两者不得互相依赖。共享数据只有 core 里的 `AgentCard`；不要再加一套消息模型。
- `MessagePart.AgentCardContent` 先保持，不要往 Core 再堆卡片字段。
- 新 Compose Chat UI 与 `session/` UI 并行存在，不能把旧 UI 类型反向引入 `compose/core`。

## 禁止项
- 禁止在 `commonMain` 使用 `android.*` / `platform.*` / `kotlinx.cinterop` 等平台符号。
- 禁止在 UI 层硬编码主题色值（应使用 `ChatTheme` / `AgentCardTheme` 注入）。

## 自动化校验
以上边界由 `scripts/check-layer-deps.sh` 强制校验——零依赖、可本地运行、CI 与本地跑的是同一条命令：

```bash
bash scripts/check-layer-deps.sh
```

- 规则 1：`commonMain` 不得 import 平台符号（`android.`/`java.`/`javax.`/`platform.`/`kotlinx.cinterop`，`androidx.compose` 除外）。
- `compose/core` 不得依赖 UI 或协议层；Compose UI 不直接依赖协议适配器或 provider。
- 规则 4：`commonMain` 不得遗留裸 `println`。
- 规则 5：单文件 ≤ 400 行（存量超标文件登记在 `scripts/file-size-baseline.txt`，仅告警；新增违规阻断）。

> Compose 渲染可以使用 Core 中的 `AgentCard` 数据类。

违规报错均带 ❌/✅ FIX/📖 三要素，Agent 可直接据此修复。
