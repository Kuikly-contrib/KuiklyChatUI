# KuiklyChatUI 宣传网站

React + TypeScript + Vite 实现的响应式产品宣传页，介绍通用 Core、业务自定义、Agent 对话和 Android / iOS / HarmonyOS 跨端能力。

## 运行

从仓库根目录进入 `kuikly-chat-website` 后运行：

```bash
cd kuikly-chat-website
npm ci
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

浏览器验收依赖 `@playwright/test`，首次运行前执行 `npx playwright install chromium`，并保持开发服务运行。默认验证 `http://127.0.0.1:5173`，可通过 `SHOWCASE_ORIGIN` 指向其他预览地址。

## 内容结构

- 首屏三端应用截图、在线体验与快速接入入口。
- 通用 IM 与 Agent 流式 Markdown 在线体验。Agent 演示使用本地 Markdown 示例，支持停止和重新生成。
- 按平台选择 Maven 坐标，按场景切换 Compose 快速接入示例。
- 可放大的 Android / iOS / HarmonyOS 运行截图，以及长按菜单和平台降级说明。
- 使用 ChatMessageBuilders 渲染工单卡片的 Kotlin 示例。
- Agent 流式回答、生成控制、结构化事件与宿主侧数据接入说明，以及实际事件卡片截图。
- ChatController、ChatState、发送队列与流式恢复。
- Markdown、媒体消息、位置、长按菜单、多选和离线发送等能力。
- 通用聊天逻辑与平台原生能力扩展，包括液态玻璃和长按消息菜单。

Vite 在开发时提供 `/demo/runtime/`，构建时从仓库的 `demo-site/runtime/` 复制 Kotlin/JS 产物到 `dist/demo/runtime/`。首次点击体验入口才加载相应演示，无需单独启动演示站服务器。Agent 演示的构建与文档来源见 [demo-site/README.md](../demo-site/README.md#agent-流式-markdown)。

## 宣传素材

应用运行截图与替换说明见 [public/images/README.md](public/images/README.md)。

页面截图来自实际应用运行，非网页还原。本地字体保存在 `public/fonts`，不依赖 Google Fonts CDN。
