/* Static evidence model for the KuiklyChatUI capability review. */
window.KUIKLY_DEMO_DATA = {
  evidence: [
    { area: "统一消息模型", file: "kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatMessage.kt", note: "ChatMessage / MessagePart / TextFormat / MessageStatus 与消息分组。" },
    { area: "状态与流事件", file: "kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatState.kt", note: "ChatState、ChatIntent、ChatStreamEvent、发送队列与草稿字段。" },
    { area: "流式状态机", file: "kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatControllerStream.kt", note: "TextDelta 追加、Completed、失败保留并标记 partial。" },
    { area: "Compose 入口", file: "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatScreen.kt", note: "ChatScreen 双重载与主题、slots、rendererRegistry 参数。" },
    { area: "插槽与回调", file: "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatSlots.kt", note: "ChatSlots / ChatCallbacks，含附件宿主流程和消息手势。" },
    { area: "消息列表", file: "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatMessageList.kt", note: "LazyColumn、stable key、加载更早消息与回底。" },
    { area: "主题与文案", file: "kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatTheme.kt", note: "ChatTheme token 与 ChatStrings 状态文案。" },
    { area: "渲染策略", file: "kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatTextRenderConfig.kt", note: "PLAIN_UNTIL_COMPLETE / RENDER_EACH_UPDATE 与光标。" },
    { area: "Markdown 渲染", file: "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/markdown/ChatMarkdownView.kt", note: "Markdown AST 缓存、链接回调与 codeHighlighter 注入。" },
    { area: "代码块高亮", file: "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/markdown/ChatMarkdownTheme.kt", note: "DefaultMarkdownCodeHighlighter 默认 token 配色。" },
    { area: "附件分发", file: "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/AttachmentContent.kt", note: "image/* 走图片，其余走文件卡片。" },
    { area: "Agent 卡片模型", file: "kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/agentcard/AgentCard.kt", note: "CodeBlock、ToolCall、SearchResult、Chart、Plan 等类型。" },
    { area: "交互卡片", file: "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/agent/AgentInteractionCards.kt", note: "审批 / 问答草稿、提交与交互状态。" },
    { area: "Provider 契约", file: "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/LlmProvider.kt", note: "LlmProvider 多轮历史、冷流、generateStream 与错误码。" },
    { area: "OpenAI 兼容端点", file: "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/OpenAiCompatibleProvider.kt", note: "baseUrl / model 可配，宿主注入 LlmTransport。" },
    { area: "会话序列化", file: "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/history/LlmChatSerializer.kt", note: "带版本号的 JSON encode/decode，不负责持久化。" },
    { area: "语音边界", file: "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/platform/LlmSpeechRecognizer.kt", note: "宿主实现的 ASR 契约，库内不引入语音 SDK。" },
    { area: "宿主 Demo", file: "shared/src/commonMain/kotlin/com/kuikly/kuiklychat/dsl/chat/ChatComponentDemoPage.kt", note: "脚本 Markdown 流、可配置真实 OpenAI 兼容 provider。" },
    { area: "Compose Demo", file: "shared/src/commonMain/kotlin/com/kuikly/kuiklychat/dsl/chat/ComposeChatComponentDemoPage.kt", note: "RENDER_EACH_UPDATE、附件命令面板与实时 Markdown。" },
    { area: "设计边界", file: "docs/design/feature-compose-text-markdown-renderer.md", note: "明确不实现数学公式、链接预览、逐块淡入动画和 HTML。" },
    { area: "版本与模块", file: "gradle.properties", note: "MAVEN_VERSION=1.2.7；发布模块与 Kotlin 版本基线。" },
    { area: "外部对照", file: "docs/design/flutter-chat-ui-components.md", note: "Flyer Chat 组件参考文档，注明不是 KuiklyChat 现行 API。" },
    { area: "对照版本", file: "../flutter_chat_ui/packages/flutter_chat_ui/pubspec.yaml", note: "flutter_chat_ui 2.11.1；相邻 flutter_chat_core 2.9.0、flutter_gen_ai_chat_ui 2.22.0、flutter_ai_toolkit 1.2.0。" },
    { area: "对照能力表", file: "../flutter_gen_ai_chat_ui/README.md", note: "逐词动画、Markdown/代码高亮、LaTeX 开关、富组件、工具调用、确认、RTL 的对照表。" },
    { area: "对照接入说明", file: "../flutter_gen_ai_chat_ui/AGENTS.md", note: "streamingWordByWord、enableMathRendering、AiActionProvider 等参数与能力边界。" },
    { area: "对照 Toolkit", file: "../ai/README.md", note: "LlmChatView、FirebaseProvider、多轮/流式/语音/附件/序列化的能力清单。" },
    { area: "对照媒体包", file: "../flutter_chat_ui/packages/flyer_chat_audio_message/README.md", note: "音频与视频消息包在当前对照仓库仍标注为 planned / not yet implemented。" }
  ],
  capabilities: [
    {
      id: "chat-entry", name: "Chat widget / 整页会话入口", sources: ["flyer"], status: "ready",
      our: "ChatScreen（Kuikly Compose DSL）与 ChatControllerSession（Kuikly DSL）",
      detail: "两套 UI 入口共用 ChatController；Compose 提供两个重载，Kuikly DSL 需父容器 flex(1f)。",
      evidence: ["kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatScreen.kt", "docs/api/chat-ui.md"]
    },
    {
      id: "animated-list", name: "ChatAnimatedList / 动画列表", sources: ["flyer"], status: "partial",
      our: "ChatMessageList（LazyColumn + stable key + 滚动锚点）",
      detail: "列表、分页、回底按钮与历史锚点已实现；逐条插入/移除动画及 resolver 不是同形态，Compose 侧文档明说不实现 TextStreamMessage 逐块淡入动画。",
      evidence: ["kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatMessageList.kt", "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatListScroll.kt"]
    },
    {
      id: "composer", name: "Composer / 输入框", sources: ["flyer"], status: "ready",
      our: "ChatComposer、ChatAgentComposer、ChatDockComposer",
      detail: "输入、发送/停止、草稿与待发附件由 Controller 状态驱动；提供普通、浮动胶囊与 Agent 双行卡片样式。",
      evidence: ["kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatComposer.kt", "kuiklychat-compat/src/commonMain/kotlin/com/tencent/kuiklybase/chat/composer/ChatDockComposer.kt"]
    },
    {
      id: "controller", name: "ChatController / 数据与状态", sources: ["flyer", "toolkit"], status: "ready",
      our: "ChatController（另有历史便捷封装 LlmChatController）",
      detail: "统一持有消息、错误、队列、partial、草稿、连接态与 effects；生产调研文档指出两个 controller 状态尚未合并。",
      evidence: ["kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatState.kt", "docs/plans/production-readiness-review.md"]
    },
    {
      id: "theme-builders", name: "主题与 Builders 自定义", sources: ["flyer", "toolkit", "genai"], status: "ready",
      our: "ChatTheme / ChatStrings / ChatSlots / ChatCallbacks / MessageRendererRegistry",
      detail: "语义颜色、文案、气泡头像时间等插槽、宿主回调和按 part 类型的 renderer 均可替换；Kuikly DSL 另有 renderMessage。",
      evidence: ["kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatTheme.kt", "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatSlots.kt", "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/MessageRenderer.kt"]
    },
    {
      id: "text", name: "文本消息 / 纯文本与 Markdown", sources: ["flyer"], status: "ready",
      our: "MessagePart.Text(format = PLAIN | MARKDOWN) + TextPartContent / ChatMarkdownView",
      detail: "part 级格式与状态分离，默认流式先纯文本加光标、完成后解析；宿主可切到每次增量渲染。",
      evidence: ["kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatTextRenderConfig.kt", "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/markdown/ChatMarkdownView.kt"]
    },
    {
      id: "streaming-text", name: "text streaming / 逐词流式输出", sources: ["flyer", "genai"], status: "ready",
      our: "ChatStreamEvent.TextDelta → ChatController.applyTextDelta",
      detail: "增量文本追加到 assistant 消息，支持 Markdown format、流式光标、停止生成与 STREAMING_PARTIAL；不是逐词淡入动画。",
      evidence: ["kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatState.kt", "kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatControllerStream.kt"]
    },
    {
      id: "markdown-syntax", name: "Markdown 排版与代码高亮", sources: ["genai", "flyer"], status: "partial",
      our: "kuikly-compose-markdown 0.4.4 / ChatMarkdownView / DefaultMarkdownCodeHighlighter",
      detail: "标题、列表、引用、表格、行内 code、围栏代码块、链接和 AST LRU 缓存均有；高亮器可注入，但默认各类 token 使用同一灰色，文档明确不执行 HTML 与远程图片。",
      evidence: ["kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/markdown/ChatMarkdownTheme.kt", "docs/design/feature-compose-text-markdown-renderer.md"]
    },
    {
      id: "latex", name: "LaTeX / 数学公式", sources: ["genai"], status: "gap",
      our: "无对应 renderer 或依赖",
      detail: "对照包通过 enableMathRendering 开关与 flutter_math_fork 可选启用；KuiklyChatUI 设计文档把数学公式列为非目标，源码与 Gradle 依赖没有公式解析入口，未知语法按文本显示。",
      evidence: ["docs/design/feature-compose-text-markdown-renderer.md", "kuiklychat-compose/build.gradle.kts", "../flutter_gen_ai_chat_ui/AGENTS.md"]
    },
    {
      id: "rich-cards", name: "富内容卡片 / Agent 卡片", sources: ["genai"], status: "ready",
      our: "AgentCard sealed class + MessagePart.AgentCardContent + 双 DSL 渲染入口",
      detail: "代码块、命令执行、文件编辑、工具调用、思考、搜索、表格、图表、计划、阶段与 Todo 进度等类型共用一套模型。",
      evidence: ["kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/agentcard/AgentCard.kt", "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/agent/AgentTimelineCards.kt"]
    },
    {
      id: "tool-approval", name: "工具调用与确认界面", sources: ["genai"], status: "ready",
      our: "AgentCard.ToolCall / AgentInteractionCard / AgentCardTimelineStateReducer",
      detail: "对照包的 AiActionProvider / ActionConfirmationConfig 对应 KuiklyChatUI 的 APPROVAL 与 QUESTION 交互：选项、自由输入、跳过/恢复、提交答案与运行时间线状态归约均有源码；是否连接真实 Agent 由宿主决定。",
      evidence: ["kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/agent/AgentInteractionCards.kt", "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/AgUiScriptedScenarios.kt", "../flutter_gen_ai_chat_ui/AGENTS.md"]
    },
    {
      id: "attachments", name: "附件 / 图片与文件消息", sources: ["flyer", "genai", "toolkit"], status: "partial",
      our: "MessagePart.Attachment + ChatCallbacks 宿主选择器 + 图片/文件渲染 + ChatCrossCache",
      detail: "图片预览与非图片文件卡片、待发附件、命令面板、能力协商、媒体加载边界和缓存存在；选择、权限、压缩、上传与持久化由宿主注入。",
      evidence: ["kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/AttachmentContent.kt", "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatSlots.kt", "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/LlmProviderCapabilities.kt"]
    },
    {
      id: "audio-video", name: "音频 / 视频专用消息组件", sources: ["flyer"], status: "gap",
      our: "附件类型与文件样式可识别；当前对照仓库的音频/视频包也仍是 planned",
      detail: "对照仓库的 flyer_chat_audio_message / flyer_chat_video_message README 明确标注 planned but not yet implemented，lib/src 为空。KuiklyChatUI 的 LlmAttachmentKind.AUDIO 与旧模型 VIDEO 类型/样式可承载数据，但 Compose AttachmentContent 只对 image/* 与非图片做两路分发，未实现播放器消息包。",
      evidence: ["kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/AttachmentContent.kt", "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/LlmChatMessage.kt", "../flutter_chat_ui/packages/flyer_chat_audio_message/README.md"]
    },
    {
      id: "system-message", name: "system 消息 / 通知", sources: ["flyer"], status: "ready",
      our: "MessagePart.SystemNotice + SystemMessageContent",
      detail: "居中通知 part、系统消息插槽与文案，且系统通知不计入未读数。",
      evidence: ["kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/SystemMessageContent.kt", "kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatMessage.kt"]
    },
    {
      id: "rtl", name: "RTL / 双向文字", sources: ["genai"], status: "gap",
      our: "未见布局方向或 Bidi 处理入口",
      detail: "对照包文档把 RTL out of the box 列为核心差异；KuiklyChatUI 当前源码没有 rightToLeft / BiDi / directionality 等布局方向配置，仓库里的 bidi-js 只出现在 Kuikly JS 构建依赖的 package-lock，不是 Chat UI 能力。",
      evidence: ["kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatTheme.kt", "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatMessageRow.kt", "../flutter_gen_ai_chat_ui/README.md"]
    },
    {
      id: "link-preview", name: "链接预览", sources: ["flyer", "genai"], status: "partial",
      our: "AgentCard.LinkPreview 卡片 + Markdown onLinkClick",
      detail: "有链接卡片模型和链接点击回调，但设计文档明确不实现独立 flutter_link_previewer 等价的自动 URL 抓取/预览卡片，也不加载 Markdown 图片。",
      evidence: ["kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/agentcard/AgentCard.kt", "docs/design/feature-compose-text-markdown-renderer.md"]
    },
    {
      id: "pagination-cache", name: "分页、回底与缓存", sources: ["flyer"], status: "ready",
      our: "loadEarlier / ChatListScrollState / UserCache / ChatCrossCache / ChatMarkdownStateCache",
      detail: "历史分页、stable key 与滚动锚点、回底按钮、用户解析 LRU、字节与 Markdown AST 缓存均有实现。",
      evidence: ["kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/ui/ChatMessageList.kt", "kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/UserCache.kt", "kuiklychat-compose/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatCrossCache.kt"]
    },
    {
      id: "llm-view", name: "LlmChatView / 整页 AI 会话", sources: ["toolkit"], status: "ready",
      our: "ChatScreen 或 ChatControllerSession + 宿主注入 ChatMessageSender",
      detail: "UI 入口不感知后端；宿主可用 OpenAiCompatibleProvider、EchoLlmProvider 或脚本 SSE 构造 sender 事件流。",
      evidence: ["docs/api/usage.md", "shared/src/commonMain/kotlin/com/kuikly/kuiklychat/dsl/chat/ComposeChatComponentDemoPage.kt"]
    },
    {
      id: "llm-provider", name: "抽象 LlmProvider", sources: ["toolkit"], status: "ready",
      our: "LlmProvider / BaseLlmProvider / LlmTransport / LlmProviderCapabilities",
      detail: "无状态 generateStream 与有状态 sendMessageStream 均为冷流；history 可替换，能力集可描述附件类型、MIME、大小与数量上限。",
      evidence: ["kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/LlmProvider.kt", "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/LlmProviderCapabilities.kt"]
    },
    {
      id: "firebase", name: "内置 Firebase AI provider", sources: ["toolkit"], status: "gap",
      our: "刻意不提供厂商 SDK 实现",
      detail: "对照仓库 README 说明只有一个 provider 集成 Firebase AI，并要求 firebase_core / firebase_ai；KuiklyChatUI 门禁则禁止 provider 层引入 Firebase 等厂商 SDK，改用 OpenAI 兼容端点、Echo 与脚本 SSE，网络由宿主 LlmTransport 注入。",
      evidence: ["scripts/check-layer-deps.sh", "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/OpenAiCompatibleProvider.kt", "../ai/README.md"]
    },
    {
      id: "multi-turn", name: "多轮对话与历史", sources: ["toolkit"], status: "ready",
      our: "LlmProvider.history / setHistory / addHistoryListener",
      detail: "sendMessageStream 负责读写历史，generateStream 明确不进历史；LlmChatController 订阅历史变化刷新 UI。",
      evidence: ["kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/LlmProvider.kt", "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/runtime/LlmChatController.kt"]
    },
    {
      id: "voice", name: "语音输入", sources: ["toolkit"], status: "partial",
      our: "LlmSpeechRecognizer / LlmSpeechSession 宿主契约",
      detail: "LlmChatController 有 isListening、可用性检查和录音生命周期；库内不提供 ASR 实现，宿主未注入时输入区不显示麦克风按钮。",
      evidence: ["kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/platform/LlmSpeechRecognizer.kt", "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/runtime/LlmChatController.kt"]
    },
    {
      id: "serialization", name: "会话序列化 / 反序列化", sources: ["toolkit"], status: "ready",
      our: "LlmChatSerializer.encode / decode",
      detail: "带 version 的 JSON 格式、容错恢复和 STREAMING → CANCELED 状态归一；只做字符串与模型转换，持久化交给宿主。",
      evidence: ["kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/history/LlmChatSerializer.kt"]
    },
    {
      id: "reliability", name: "队列、断线恢复与 partial", sources: ["toolkit", "genai"], status: "ready",
      our: "queuedMessages / ChatConnectionState / partialMessageIds / RetryMessage",
      detail: "发送中或断线自动排队，恢复后按序发送；流式失败保留已收文本并标记 STREAMING_PARTIAL。AG-UI snapshot 幂等合并仍在改进清单中。",
      evidence: ["kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatState.kt", "docs/plans/production-readiness-review.md"]
    },
    {
      id: "agui", name: "AG-UI 事件与跨端接入", sources: ["genai", "toolkit"], status: "partial",
      our: "AgUiScriptedScenarios / AgUi 事件映射 / 宿主 transport",
      detail: "设计文档记录 16 类事件、脚本化 SSE 工具调用和 TOOL_ERROR 卡片契约；当前工作树没有独立 kuiklychat-agui 模块，真实后端端到端联调仍待宿主注入。",
      evidence: ["docs/design/feature-agui-protocol.md", "kuiklychat-ai/src/commonMain/kotlin/com/tencent/kuiklybase/chat/kuiklyai/provider/AgUiScriptedScenarios.kt"]
    },
    {
      id: "accessibility", name: "可访问性与结构化日志", sources: ["toolkit", "flyer"], status: "partial",
      our: "ChatLogger / ChatPressable / ChatMessageGestures / DSL accessibility",
      detail: "结构化日志只传事件名与 message_id，消息手势与按钮语义已补；屏幕阅读器真机听感验收按生产清单仍待人工执行。",
      evidence: ["kuiklychat-core/src/commonMain/kotlin/com/tencent/kuiklybase/chat/compose/core/ChatState.kt", "docs/plans/production-readiness-review.md"]
    }
  ]
};
