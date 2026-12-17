import { useState } from 'react'
import CodeSample from './CodeSample'
import { docs } from './siteLinks'

const release = '1.2.9'
const platforms = {
  standard: { label: 'Android / iOS', kotlin: '2.1.21' },
  harmony: { label: 'HarmonyOS', kotlin: '2.0.21-KBA-010' },
}
const screens = { im: 'ChatImScreen', agent: 'ChatScreen' }

function screenCode(mode: keyof typeof screens) {
  const screen = screens[mode]
  return `import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.tencent.kuiklybase.chat.compose.core.ChatController
import com.tencent.kuiklybase.chat.compose.core.ChatMessageSender
import com.tencent.kuiklybase.chat.compose.core.ChatStreamEvent
import com.tencent.kuiklybase.chat.compose.core.ChatUser
import com.tencent.kuiklybase.chat.compose.ui.${screen}
${mode === 'agent' ? 'import com.tencent.kuiklybase.chat.compose.ui.ChatScreenPreset\n' : ''}import kotlinx.coroutines.flow.flow

@Composable
fun ChatExample() {
    val scope = rememberCoroutineScope()
    val controller = remember(scope) {
        ChatController(
            currentUser = ChatUser(id = "me", name = "我"),
            scope = scope,
            sender = ChatMessageSender { message ->
                // 本地回显；接入时替换为宿主的数据源。
                flow {
                    emit(ChatStreamEvent.TextDelta(text = "收到：\${message.text}"))
                    emit(ChatStreamEvent.Completed)
                }
            },
        )
    }
    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }
    ${screen}(controller = controller${mode === 'agent' ? ', preset = ChatScreenPreset.AGENT' : ''})
}`
}

function installCode(platform: (typeof platforms)[keyof typeof platforms]) {
  return `// 加入宿主启用的 settings 文件中的 dependencyResolutionManagement.repositories
maven {
    url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/")
}

// 在共享模块 build.gradle.kts 的 kotlin.sourceSets.commonMain.dependencies 中添加
implementation(
    "com.tencent.kuiklybase:kuiklychat-compose:${release}-${platform.kotlin}"
)`
}

export default function QuickStart() {
  const [platform, setPlatform] = useState<keyof typeof platforms>('standard')
  const [mode, setMode] = useState<keyof typeof screens>('im')
  const target = platforms[platform]

  return <section className="quickstart wrap" id="quickstart">
    <div className="section-heading">
      <h2>从依赖到第一条消息</h2>
      <p>在已有的 Kuikly Compose 宿主中，先用本地回显跑通会话页，再接入你的服务。</p>
    </div>
    <ol className="quickstart-steps">
      <li>
        <h3>选择平台，添加依赖</h3>
        <div className="sample-options" role="group" aria-label="目标平台">
          {Object.entries(platforms).map(([key, item]) => <button type="button" key={key} aria-pressed={platform === key} onClick={() => setPlatform(key as keyof typeof platforms)}>{item.label}</button>)}
        </div>
        <CodeSample key={platform} filename="Gradle Kotlin DSL" code={installCode(target)}/>
        <p>将两段配置分别加到仓库配置和共享模块。<a href={docs.host}>查看完整 Gradle 配置</a></p>
      </li>
      <li>
        <h3>创建 Controller，渲染会话</h3>
        <div className="sample-options" role="group" aria-label="对话类型">
          <button type="button" aria-pressed={mode === 'im'} onClick={() => setMode('im')}>通用 IM</button>
          <button type="button" aria-pressed={mode === 'agent'} onClick={() => setMode('agent')}>Agent 对话</button>
        </div>
        <CodeSample key={mode} filename="ChatExample.kt" code={screenCode(mode)}/>
        <p>在 Kuikly Compose 页面中调用 <code>ChatExample()</code>，发送消息即可验证回显。</p>
      </li>
    </ol>
    <dl className="ownership">
      <div><dt>SDK 提供</dt><dd>会话 UI、消息模型、草稿、发送队列、分页接口和流式状态。IM 提供引用、回应和已读状态的界面；Agent 提供事件卡片与交互组件。</dd></div>
      <div><dt>宿主负责</dt><dd>会话列表、用户鉴权、协议解析、传输、消息持久化与服务端同步。附件上传、系统权限和地图等能力由宿主处理。<a href={docs.im}>IM 接入</a> · <a href={docs.agent}>Agent 数据接入</a></dd></div>
    </dl>
  </section>
}
