---
last_updated: 2026-12-29
status: active
owner: @kuikly-chat-team
---

# 宿主按需接入（1.5.0）

当前版本为 `1.5.0`。宿主按模块坐标接入；public keep-set 是文本基线，不是 binary ABI 承诺。

版本坐标：`1.5.0-2.1.21`（标准平台）/ `1.5.0-2.0.21-KBA-010`（鸿蒙）。patch 号依据已发布版本递增，以 `gradle.properties` 的 `MAVEN_VERSION` + Kotlin 版本为准。构件上传到外网 `kuikly-open`，宿主通过 Nexus 映射地址解析。

Markdown 依赖由 ChatUI 自动传递，宿主无需直接声明：Compose 通过 `api` 传递 `com.tencent.kuiklybase:markdown`（标准平台 `0.4.5`，鸿蒙 `0.4.5-ohos`）；Kuikly DSL 使用 `com.tencent.kuiklybase:KuiklyMarkdown`（标准平台 `1.0.6-2.1.21`，鸿蒙 `1.0.6-2.0.21-ohos`）。

## 选模块

| 你要什么 | 依赖 |
|----------|------|
| 只要 Compose Chat UI（`ChatScreen` / `ChatImScreen` / `ChatController` / 原生附件选择 / Agent 过程组绑定） | `com.tencent.kuiklybase:kuiklychat-compose`（**唯一主维护 UI**，无需再为附件选择器引入 `kuiklychat-ai`） |
| 存量 Kuikly DSL 会话页（`ChatControllerSession` / `ChatDockComposer`） | `com.tencent.kuiklybase:kuiklychat-compat`（**暂时冻结，仅兼容存量宿主**） |
| LLM provider（`LlmProvider` / `EchoLlmProvider`） | 再加 `com.tencent.kuiklybase:kuiklychat-ai` |
| Android 原生图片与字节缓存 | 再加 `com.tencent.kuiklybase:KuiklyChatAndroid` |
| Preview / Mock（`ChatPreviewData`） | 再加 `com.tencent.kuiklybase:kuiklychat-testing` |

`kuiklychat-core` 会被 compose / compat 传递出来，一般不必直接写。当前发布脚本发布 `core / compose / compat / ai / testing` 五个 KMP 模块与 `KuiklyChatAndroid`，没有过渡伞模块。

> `1.5.0-*` 在 `1.4.0` 基础上补齐三项接入体验升级：将跨端附件选择器契约、Kuikly Module 桥接与 Android 默认实现下沉至 `kuiklychat-compose`（UI 宿主可彻底移除 `kuiklychat-ai`）；将消息覆盖收敛到 `ChatSlots.messageRowContent(message, groupStatus, defaultRow)` + `LocalChatMessageSelection` 主路径（`defaultRow()` 渲染完整默认行，废弃重叠的 `messageContent` / `ChatMessageBuilders` / `MessageRendererRegistry`）；在 `ChatScreen` 新增原生一等公民 `ChatSlots.agentProcess`（`ChatAgentProcessBinding`）直接渲染 Agent 过程组与过程记录。

宿主仓库至少包含 `https://mirrors.tencent.com/nexus/repository/maven-tencent/`；这是 `kuikly-open` 上传仓库映射到的外网宿主解析入口，可解析 ChatUI 及其传递依赖。`https://mirrors.tencent.com/repository/maven/kuikly-open/` 是发布上传入口，不应写入宿主 `repositories`。底部输入区不需要传 `pagerData.safeAreaInsets.bottom`；默认值 `0f`，键盘跟随由组件内部处理。

## 标准平台

在宿主启用的 `settings.gradle.kts` 中合并仓库配置；已有的仓库与 Gradle 插件配置继续保留。

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/") }
    }
}
```

在已有的 Kuikly Compose 宿主共享模块的 `build.gradle.kts` 中添加依赖：

```kotlin
kotlin {
    sourceSets {
        val commonMain by getting {
            dependencies {
                // 只做 Compose UI（含附件选择器与 Agent 过程组一等公民绑定）
                implementation("com.tencent.kuiklybase:kuiklychat-compose:1.5.0-2.1.21")

                // 只要 Kuikly DSL 会话页时改用：
                // implementation("com.tencent.kuiklybase:kuiklychat-compat:1.5.0-2.1.21")

                // 仅使用内置 LLM Provider 时按需追加：
                // implementation("com.tencent.kuiklybase:kuiklychat-ai:1.5.0-2.1.21")

                // Preview / Mock 必须显式写：
                // implementation("com.tencent.kuiklybase:kuiklychat-testing:1.5.0-2.1.21")
            }
        }
    }
}
```

Android 宿主须在 `gradle.properties` 设置 `android.useAndroidX=true`。若 `androidApp` 直接调用 `AndroidChatAttachmentPickerRegistry`，需在 `androidApp` 的 `dependencies` 添加 `implementation("com.tencent.kuiklybase:kuiklychat-compose:1.5.0-2.1.21")`（或在共享模块改为 `api(...)`）；Android 原生图片与字节缓存按需添加 `implementation("com.tencent.kuiklybase:KuiklyChatAndroid:1.5.0-2.1.21")`。

鸿蒙使用相同的 Maven 仓库，将 KMP 模块的版本换成 `1.5.0-2.0.21-KBA-010`。如果项目使用单独的 settings 文件（本仓库为 `settings.ohos.gradle.kts`），请把仓库配置放在实际启动构建时启用的文件中。

本地发布联调：在 KuiklyChatUI 仓库运行 `./publish-maven.sh -v 1.5.0 -local-only` 发布至 `~/.m2/repository`，并在宿主 `settings.gradle.kts` 临时置顶 `mavenLocal()`；验证完成后再正式发布至外网并移除 `mavenLocal()`。同仓开发也可使用 `implementation(project(":kuiklychat-compose"))`。

## 迁移注意

- **消息模型只有一套。** Compose 与 Kuikly DSL 都用 `compose.core.ChatMessage` + 有序 `MessagePart`。Kuikly 会话页可用 `sessionChatMessage(...)` / `ChatMessageHelper`。不要再造第二套信封。
- **聊天 UI 各留一套。** Kuikly DSL 用 `ChatControllerSession`，Compose 用 `ChatScreen`，两边共用 `ChatController`。入口说明见 [chat-ui.md](chat-ui.md)。
- **Channel 不要再写 `attr {}` / `event {}`。** View 叶子已 internal。宿主走 `ChatChannelList`、`ChatChannelHeader { ... }`。
- **`MessagePart.AgentCardContent` 先留着，不要再往 Core 塞卡片字段。** 纯文本宿主也会带上这个类型；中期再考虑 `Custom` 或可选模块。
- **Preview / Mock 需要显式依赖 `:kuiklychat-testing`。**
