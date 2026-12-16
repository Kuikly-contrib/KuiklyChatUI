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

在展示站选择 **Compose 通用 IM**，打开「项目群」或「林嘉」。可以发送文本、添加示例文件、引用回复、添加或取消回应，也可以置顶、编辑或撤回消息。两个会话使用独立的 `ChatController`。会话列表的未读数、输入状态与已读回执使用演示数据；本页不连接 IM 服务。

直接访问：`http://localhost:8099/runtime/app.html?use_spa=1&page_name=compose_im_demo`。

## 真实 JS 编译产物

`runtime/` 是 `:shared` 与 `:h5App` 的发布产物副本：

- `runtime/app.html`：Web render 入口，默认 `page_name=compose_chat_component_demo`。
- `runtime/page/nativevue2.js`：Kotlin/JS IR + KSP 页面注册，包含 `ComposeChatComponentDemoPage` 的编译代码。
- `runtime/h5App.js`：Kuikly Web render 宿主入口。
- `runtime/assets/`：编译链复制的静态资源。

### 复现构建

当前源码同时依赖 `com.tencent.kuiklybase:markdown:0.4.4` 和 `com.tencent.kuiklybase:KuiklyMarkdown:1.0.6-2.1.21`；前者传递的 `org.jetbrains:markdown:0.7.18` 与后者都带有 `org.intellij.markdown.html.DUMMY_ATTRIBUTES_CUSTOMIZER`，Kotlin/JS IR 链接会报 `IrPropertySymbolImpl is already bound`。只在 JS runtime classpath 排除该传递依赖即可完成编译：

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

```bash
node demo-site/scripts/serve-demo.cjs
DEMO_ORIGIN=http://127.0.0.1:8099 NODE_PATH=$PWD/node_modules node demo-site/scripts/verify-runtime.cjs
```

验证脚本用 jsdom 补齐 `matchMedia` / `fetch` / canvas 等浏览器能力，加载 `runtime/app.html`，检查 Kuikly 渲染树、全局导出与脚本错误。
当前验证结果为 `ROOT_CHILDREN=1`、`RENDER_NODES=22`、`ERRORS=0`、`RUNTIME_OK`。

## 演示边界

聊天控制台加载真实编译产物，运行 Kuikly Compose DSL 的 `ChatScreen` 与脚本 Markdown 回复。它不是 Android / iOS / 鸿蒙真机渲染，也不连接真实模型服务。

左侧可以切换到同一个 bundle 内注册的 `chat_component_demo`、`agent_card_demo` 和 `router` 页面。

能力核对同时抽查了相邻的 `../flutter_chat_ui`、`../flutter_gen_ai_chat_ui` 与 `../ai` 本地仓库的版本、README、AGENTS.md 和导出入口；以 `../` 开头的证据路径按仓库根目录的同级目录解析。

