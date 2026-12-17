# KuiklyChatUI 静态能力展示站

静态站包含本地 HTML/CSS/JavaScript 与 KuiklyChatUI 的真实 Kotlin/JS 编译产物；页面本身无外部网络依赖。

演示站需要本地 HTTP 静态服务。在仓库根目录运行：

```bash
node demo-site/scripts/serve-demo.cjs
```

然后访问 `http://localhost:8099/`。编译产物需要由 HTTP 静态服务加载，避免 `file://` 下 iframe 脚本的跨源限制。

`serve-demo.cjs` 使用并发静态服务监听 `127.0.0.1:8099` 并输出结构化日志；可用 `DEMO_HOST` / `DEMO_PORT` 覆盖地址。原来的 Python `http.server` 进程把日志写入无人读取的管道，管道写满后会在请求处理中阻塞，表现为端口仍监听但 `curl` 得到 `Empty reply from server`；改用日志落盘或结构化日志可避免该问题。

需要服务在工具会话结束后继续运行时，安装随仓库提供的 launchd 作业：

```bash
mkdir -p ~/Library/LaunchAgents
cp demo-site/scripts/com.yukiykchen.kuiklychatui.demo-site.plist ~/Library/LaunchAgents/
launchctl bootstrap gui/$(id -u) ~/Library/LaunchAgents/com.yukiykchen.kuiklychatui.demo-site.plist
```

升级服务脚本后用 `launchctl kickstart -k gui/$(id -u)/com.yukiykchen.kuiklychatui.demo-site` 重启；卸载时先 `launchctl bootout gui/$(id -u)/com.yukiykchen.kuiklychatui.demo-site`。

## 内容

- `index.html`：结论、能力矩阵、编译演示外壳与源码证据的页面结构。
- `data.js`：26 项能力判定与 27 个源码/对照入口，判定口径见页面「验证边界」。
- `app.js`：能力筛选、证据渲染与编译页面路由切换。
- `styles.css`：浅色/暗色主题、响应式布局、键盘焦点与 reduced-motion 适配。
- `runtime/`：真实 Kotlin/JS 编译产物，见下节。

## Compose 通用 IM

在展示站选择 **Compose 通用 IM**，直接进入「Kuikly ChatUI 体验群」。可以发送文本、引用回复、添加或取消回应，也可以置顶、编辑或撤回消息。已读回执和机器人回复使用演示数据；本页不连接 IM 服务。

直接访问：`http://localhost:8099/runtime/app.html?use_spa=1&page_name=compose_im_demo`。

## 真实 JS 编译产物

共享演示入口使用 `:shared` 与 `:h5App` 的发布产物副本：

- `runtime/app.html`：Web render 入口，默认 `page_name=compose_chat_component_demo`。
- `runtime/page/nativevue2.js`：Kotlin/JS IR + KSP 页面注册，包含 `ComposeChatComponentDemoPage` 的编译代码。
- `runtime/h5App.js`：Kuikly Web render 宿主入口。
- `runtime/assets/`：编译链复制的静态资源。

## Agent 流式 Markdown

宣传站的 Agent 体验使用独立的 `:agent-web-demo` Kotlin/JS bundle，复用 `ChatScreen`、`ChatController` 和 Compose Markdown renderer。这个构建保留 Compose 所需的 Markdown parser，与含旧解析器的共享演示 bundle 分开加载。

```bash
./gradlew :agent-web-demo:jsBrowserProductionWebpack -Pkotlin.incremental.js=false
cp demo-site/agent-web-demo/build/kotlin-webpack/js/productionExecutable/agent-markdown.js demo-site/runtime/page/agent-markdown.js
cp demo-site/agent-web-demo/build/kotlin-webpack/js/productionExecutable/agent-markdown.js.LICENSE.txt demo-site/runtime/page/
```

演示入口：`runtime/agent-markdown.html?use_spa=1&page_name=agent_markdown_demo`。首次发送时读取 `runtime/assets/markdown_full_syntax.md`，逐段发送 Markdown 文本增量。回复操作只开启重新生成。输入框支持停止生成。

示例改编自 [kuikly-compose-markdown 的语法测试文档](https://github.com/yukiykchen/kuikly-compose-markdown/blob/ab4ca10323d1f31a9f7bb72858b1ac40d8ead053/app/src/main/assets/markdown_full_syntax.md)，仅保留适合当前演示的章节。加载时会将两张外链占位图替换成站内素材。

## 复现共享 IM 与 H5 宿主构建

共享示例同时加载 Compose Markdown 和存量 Kuikly DSL Markdown。两者都可能携带同名解析器声明，Kotlin/JS IR 链接会报 `IrPropertySymbolImpl is already bound`。只在 JS runtime classpath 排除重复的传递依赖即可完成编译：

```bash
./gradlew :shared:packLocalJSBundleRelease -I demo-site/scripts/markdown-js.init.gradle.kts
./gradlew :h5App:publishLocalJSBundle
mkdir -p demo-site/runtime/page demo-site/runtime/assets
cp h5App/build/dist/js/productionExecutable/index.html demo-site/runtime/app.html
cp h5App/build/dist/js/productionExecutable/h5App.js demo-site/runtime/h5App.js
cp h5App/build/dist/js/productionExecutable/page/nativevue2.js demo-site/runtime/page/nativevue2.js
cp -R h5App/build/dist/js/productionExecutable/assets/. demo-site/runtime/assets/
cp -R kuiklychat-compose/src/commonMain/assets/common/. demo-site/runtime/assets/common/
cp -R kuiklychat-compat/src/commonMain/assets/common/. demo-site/runtime/assets/common/
node demo-site/scripts/patch-runtime-cache-module.cjs
```

复制后从 `demo-site/runtime/app.html` 移除 `libpag` 的 CDN script：该依赖不由当前聊天演示使用，移除后站点可以完全离线运行。

Compose Demo 在 Kotlin 侧注册了 `chatByteCacheExternalModules()`，但当前 H5 宿主未注册对应的 `KRChatByteCacheModule`。
展示站用可复现的脚本给编译产物补一个 Web 侧空实现，只满足模块查找与字节缓存接口，不改动 KuiklyChatUI 源码：

```bash
node demo-site/scripts/patch-runtime-cache-module.cjs
```

### 运行验证

在仓库根目录用 `npm ci` 安装 jsdom 后，在两个终端分别运行：

```bash
node demo-site/scripts/serve-demo.cjs
DEMO_ORIGIN=http://127.0.0.1:8099 node demo-site/scripts/verify-runtime.cjs
```

验证脚本用 jsdom 补齐 `matchMedia` / `fetch` / canvas 等浏览器能力，加载 `runtime/app.html`，检查 Kuikly 渲染树、全局导出与脚本错误。
预期输出 `ERRORS=0` 和 `RUNTIME_OK`。该检查只覆盖共享演示的挂载；IM 和独立 Agent 演示的浏览器交互见[宣传站验证命令](../kuikly-chat-website/README.md#运行)。

## 演示边界

聊天控制台加载真实编译产物，运行 Kuikly Compose DSL 的 `ChatScreen` 与脚本回复。宣传站的流式 Markdown 体验使用上文的独立入口。浏览器演示不连接真实模型服务。

左侧可以切换到同一个 bundle 内注册的 `chat_component_demo`、`agent_card_demo` 和 `router` 页面。

能力核对同时抽查了相邻的 `../flutter_chat_ui`、`../flutter_gen_ai_chat_ui` 与 `../ai` 本地仓库的版本、README、AGENTS.md 和导出入口；以 `../` 开头的证据路径按仓库根目录的同级目录解析。

