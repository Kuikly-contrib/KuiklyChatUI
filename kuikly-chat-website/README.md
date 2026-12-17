# KuiklyChatUI 宣传网站

React + TypeScript + Vite 实现的响应式产品宣传页，介绍通用 Core、业务自定义、Agent 对话和 Android / iOS / HarmonyOS 跨端能力。

## 运行

```bash
npm install
npm run dev
```

默认地址：http://localhost:5173

```bash
npm run build
npm run lint
node scripts/visual-check.mjs
```

生产部署使用 `npm run build` 构建，然后使用 `npm start` 启动标准库 HTTP 服务。
如果托管平台默认执行 `node src/app.js`，根目录和本目录都提供了兼容入口；服务会监听平台注入的 `PORT`，默认监听 `0.0.0.0`。健康检查地址为 `/healthz`。

浏览器验收依赖 `@playwright/test`，首次运行前执行 `npx playwright install chromium`。

## 内容结构

- 首屏三端应用截图与 Maven 依赖复制。
- 真实 Android / iOS / HarmonyOS 应用运行画面。
- ChatTheme、ChatSlots、ChatMessageBuilders、ChatCallbacks 自定义示例。
- Agent 工具调用、任务时间线、交互审批与事件卡片。
- ChatController、ChatState、发送队列与流式恢复。
- Markdown、媒体消息、位置、长按菜单、多选和离线发送等能力。
- 通用聊天逻辑与平台原生能力扩展，包括液态玻璃和长按消息菜单。

## 宣传素材

应用运行截图与替换说明见 [public/images/README.md](public/images/README.md)。

页面截图来自实际应用运行，非网页还原。本地字体保存在 `public/fonts`，不依赖 Google Fonts CDN。
