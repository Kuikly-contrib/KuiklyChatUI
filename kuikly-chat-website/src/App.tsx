import { useEffect, useState } from 'react'

const repository = 'https://github.com/Kuikly-contrib/KuiklyChatUI'
const docs = 'https://github.com/Kuikly-contrib/KuiklyChatUI/blob/master/docs/api/usage.md'

type IconName =
  | 'arrow' | 'book' | 'check' | 'chevron' | 'code' | 'copy'
  | 'cube' | 'edit' | 'file' | 'github' | 'image' | 'layers'
  | 'location' | 'menu' | 'mic' | 'pin' | 'quote' | 'reply'
  | 'search' | 'send' | 'shield' | 'spark' | 'stop' | 'terminal'
  | 'video' | 'x'

function Icon({ name, size = 20 }: { name: IconName; size?: number }) {
  const paths: Record<IconName, React.ReactNode> = {
    arrow: <><path d="M5 12h14"/><path d="m13 6 6 6-6 6"/></>,
    book: <><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2Z"/></>,
    check: <path d="m5 12 4 4L19 6"/>,
    chevron: <path d="m9 18 6-6-6-6"/>,
    code: <><path d="m16 18 6-6-6-6"/><path d="m8 6-6 6 6 6"/></>,
    copy: <><rect width="14" height="14" x="8" y="8" rx="2"/><path d="M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2"/></>,
    cube: <><path d="m21 8-9-5-9 5v8l9 5 9-5Z"/><path d="m3 8 9 5 9-5M12 13v9"/></>,
    edit: <><path d="M17 3a2.85 2.83 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z"/><path d="m15 5 4 4"/></>,
    file: <><path d="M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z"/><path d="M14 2v5h6"/></>,
    github: <path d="M15 22v-4a4.8 4.8 0 0 0-1-3.5c3.3-.4 6.8-1.6 6.8-7.4A5.9 5.9 0 0 0 19.3 3 5.5 5.5 0 0 0 19.1 0S17.9-.4 15 1.7a15.3 15.3 0 0 0-8 0C4.1-.4 2.9 0 2.9 0a5.5 5.5 0 0 0-.2 3A5.9 5.9 0 0 0 1.2 7.1c0 5.8 3.5 7 6.8 7.4A4.8 4.8 0 0 0 7 18v4"/>,
    image: <><rect width="18" height="18" x="3" y="3" rx="3"/><circle cx="9" cy="9" r="2"/><path d="m21 15-3.1-3.1a2 2 0 0 0-2.8 0L6 21"/></>,
    layers: <><path d="m12 2 10 5-10 5L2 7Z"/><path d="m2 12 10 5 10-5M2 17l10 5 10-5"/></>,
    location: <><path d="M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 0 1 16 0Z"/><circle cx="12" cy="10" r="2.5"/></>,
    menu: <><path d="M4 6h16M4 12h16M4 18h16"/></>,
    mic: <><rect width="6" height="11" x="9" y="2" rx="3"/><path d="M5 10v1a7 7 0 0 0 14 0v-1M12 18v4"/></>,
    pin: <><path d="M12 17v5M9 10V5l-3 4v1h12V9l-3-4v5Z"/><path d="M6 10h12"/></>,
    quote: <><path d="M3 21c3 0 7-1 7-8V5H2v7h5c0 5-2 6-4 6M14 21c3 0 7-1 7-8V5h-8v7h5c0 5-2 6-4 6"/></>,
    reply: <><path d="m9 17-5-5 5-5"/><path d="M20 18v-2a4 4 0 0 0-4-4H4"/></>,
    search: <><circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/></>,
    send: <><path d="m22 2-7 20-4-9-9-4Z"/><path d="M22 2 11 13"/></>,
    shield: <><path d="M20 13c0 5-3.5 7.5-8 9-4.5-1.5-8-4-8-9V5l8-3 8 3Z"/><path d="m9 12 2 2 4-4"/></>,
    spark: <><path d="m12 3 2.5 6.5L21 12l-6.5 2.5L12 21l-2.5-6.5L3 12l6.5-2.5Z"/></>,
    stop: <rect width="12" height="12" x="6" y="6" rx="2"/>,
    terminal: <><path d="m4 17 6-5-6-5"/><path d="M12 19h8"/></>,
    video: <><path d="m22 8-6 4 6 4Z"/><rect width="14" height="12" x="2" y="6" rx="2"/></>,
    x: <><path d="M18 6 6 18M6 6l12 12"/></>,
  }
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.65" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>
}

function Logo({ inverse = false }: { inverse?: boolean }) {
  return <a className={`logo ${inverse ? 'logo-inverse' : ''}`} href="#top" aria-label="KuiklyChatUI 首页">
    <svg className="logo-mark" viewBox="0 0 38 38" fill="none" aria-hidden="true">
      <path d="M6 5h15v15H6z" fill="currentColor" opacity=".32"/>
      <path d="M13 12h19v19H13z" fill="currentColor"/>
      <path d="m17 18 7-4v10l-7-4Z" fill="white"/>
    </svg>
    <span>Kuikly<span className="logo-light">ChatUI</span></span>
  </a>
}

function CopyCommand() {
  const [copied, setCopied] = useState(false)
  const command = 'implementation("com.tencent.kuiklybase:kuiklychat-compose:1.2.9-2.1.21")'
  async function copy() {
    try {
      await navigator.clipboard.writeText(command)
      setCopied(true)
      window.setTimeout(() => setCopied(false), 2200)
    } catch {
      setCopied(false)
    }
  }
  return <div className="install-command">
    <span className="terminal-prompt">+</span>
    <code>{command}</code>
    <button onClick={copy} aria-label="复制依赖代码" title="复制依赖代码">
      <Icon name={copied ? 'check' : 'copy'} size={17}/>
    </button>
    <span className={`copy-status ${copied ? 'visible' : ''}`} role="status" aria-live="polite">已复制依赖代码</span>
  </div>
}

const screenshots = [
  { src: '/images/ios-chat.webp', name: 'iOS', caption: 'iPhone 模拟器 · 实际运行', alt: 'iOS 模拟器中运行的 KuiklyChatUI 聊天界面' },
  { src: '/images/android-chat.webp', name: 'Android', caption: 'Android 模拟器 · 实际运行', alt: 'Android 模拟器中运行的 KuiklyChatUI 聊天界面' },
  { src: '/images/harmony-chat.webp', name: 'HarmonyOS', caption: '鸿蒙模拟器 · 实际运行', alt: '鸿蒙模拟器中运行的 KuiklyChatUI 聊天界面' },
]

function DeviceShot({ src, alt, name, order }: { src: string; alt: string; name: string; order: number }) {
  const [failed, setFailed] = useState(false)
  return <div className={`device device-${order}`}>
    <div className="device-frame">
      <div className="device-speaker"/>
      {failed ? <div className="device-pending"><Icon name="image" size={27}/><span>截图待更新</span></div> :
        <img src={src} alt={alt} onError={() => setFailed(true)} />}
    </div>
    <div className="device-caption"><span className="platform-dot"/><span>{name}</span></div>
  </div>
}

function Hero() {
  return <>
    <section className="hero wrap" id="top">
      <div className="hero-grid" aria-hidden="true"/>
      <div className="hero-copy">
        <a className="release" href={docs}>KuiklyChatUI 1.2.9 <span>最新版本</span><Icon name="arrow" size={14}/></a>
        <h1>一套对话 UI<br/>运行在每个平台<span className="blue-period">.</span></h1>
        <p>通用聊天能力沉淀于 Core，业务体验自由定制。<br className="desktop-break"/>从即时沟通到 Agent 协作，用 Kotlin Multiplatform 构建一致、精致的对话体验。</p>
        <div className="hero-actions">
          <a className="button button-primary" href={docs}>开始接入 <Icon name="arrow" size={17}/></a>
          <a className="button button-quiet" href={repository}><Icon name="github" size={18}/> 查看源码</a>
        </div>
        <div className="platform-line"><Icon name="layers" size={17}/><span>Android</span><span>iOS</span><span>HarmonyOS</span><span className="platform-extra"></span></div>
      </div>
      <div className="hero-visual" aria-label="三端聊天页面真实截图">
        <div className="hero-halo" aria-hidden="true"/>
        <div className="device-trio">{screenshots.map((shot, index) => <DeviceShot key={shot.name} {...shot} order={index}/>)}</div>
  
      </div>
    </section>
    <section className="install wrap"><CopyCommand/><a href={docs}>阅读接入指南 <Icon name="arrow" size={15}/></a></section>
  </>
}

const customizations = [
  { icon: 'layers' as IconName, name: 'ChatTheme', title: '品牌与视觉', desc: '定制主题、气泡、字体、颜色与圆角，让聊天体验融入你的品牌。' },
  { icon: 'cube' as IconName, name: 'ChatSlots', title: '布局与组件', desc: '输入区、引用横幅、头像、时间与状态。按需替换，不受默认布局限制。' },
  { icon: 'code' as IconName, name: 'ChatMessageBuilders', title: '消息与业务卡片', desc: '语音、视频、位置和业务卡片按类型渲染，九种消息变体都有明确边界。' },
  { icon: 'reply' as IconName, name: 'ChatCallbacks', title: '操作与业务协议', desc: '播放、下载、转发与地图跳转由宿主接管，数据源和交互行为自由接入。' },
]

const agentCards = [
  { icon: 'spark' as IconName, title: '思考过程', text: 'Reasoning 与流式 Markdown，让生成过程清晰可读。', className: 'reasoning' },
  { icon: 'terminal' as IconName, title: '工具调用', text: '命令、读取、搜索与技能调用，状态和结果按时间线呈现。', className: 'tools' },
  { icon: 'shield' as IconName, title: '审批交互', text: '提问、授权与任务中断，在对话内完成，不打断工作上下文。', className: 'approval' },
  { icon: 'edit' as IconName, title: '文件编辑', text: '代码差异、增删行数与变更位置，一屏掌握 Agent 的修改。', className: 'changes' },
]

function AgentTimeline() {
  return <div className="agent-timeline" aria-label="Agent 运行时间线示意">
    <div className="timeline-head"><span className="agent-avatar"><Icon name="spark" size={17}/></span><div><strong>正在构建对话页面</strong><span>运行中 · 任务时间线</span></div><Icon name="chevron" size={16}/></div>
    <div className="timeline-item"><span className="timeline-symbol done"><Icon name="check" size={13}/></span><div><strong>分析需求与现有组件</strong><code>Search · ChatScreen.kt</code></div><span className="timeline-time">1.2s</span></div>
    <div className="timeline-item active"><span className="timeline-symbol"><Icon name="edit" size={13}/></span><div><strong>实现消息卡片与交互</strong><code>ChatMessageBuilders.kt</code><span className="diff"><b>+86</b><em>−12</em></span></div><span className="loading-bars"><i/><i/><i/></span></div>
    <div className="timeline-question"><Icon name="shield" size={18}/><div><strong>需要你的确认</strong><p>是否运行 Android 与 iOS 的构建检查？</p><span className="timeline-button">运行构建</span></div></div>
    <div className="timeline-composer"><span>继续描述你的任务…</span><Icon name="send" size={16}/></div>
  </div>
}

const coreRows = [
  ['ChatController', '唯一状态源', '消息、草稿、回复、选中与运行状态。'],
  ['ChatMessage', '统一消息模型', '文本、媒体、位置、Agent 卡片与自定义内容。'],
  ['ChatMessageSender', '宿主数据边界', '自由接入 SSE、WebSocket、AG-UI 或本地数据。'],
  ['ChatHistoryLoader', '历史与分页', '按游标加载更早消息，保持列表锚点稳定。'],
  ['ChatState', '可观察状态', '流式更新、发送队列、失败重试与断线恢复。'],
]

const features = [
  { icon: 'file' as IconName, title: 'Markdown 与代码', desc: '流式 Markdown、代码高亮与复制，长回答也能稳定阅读。', className: 'feature-markdown' },
  { icon: 'quote' as IconName, title: '引用与回复', desc: '回复快照随消息发送；点击引用定位原消息并高亮。', className: 'feature-quote' },
  { icon: 'spark' as IconName, title: '表情回应', desc: '回应聚合成气泡下方标签，自己的回应可再次点击切换。', className: 'feature-reactions' },
  { icon: 'pin' as IconName, title: '编辑、置顶与撤回', desc: '编辑保留原草稿；置顶统一呈现；撤回保留完整消息上下文。', className: 'feature-edit' },
  { icon: 'image' as IconName, title: '图片与文件', desc: '附件预览、全屏图片浏览、文件卡片与宿主上传进度。', className: 'feature-media' },
  { icon: 'mic' as IconName, title: '语音与视频', desc: '时长、波形、播放进度与视频卡片，由宿主媒体能力驱动。', className: 'feature-voice' },
  { icon: 'location' as IconName, title: '位置消息', desc: '位置快照、地点与地址，点击交还宿主打开地图。', className: 'feature-location' },
  { icon: 'menu' as IconName, title: '长按与多选', desc: '气泡锚点菜单或底部弹层，多选后批量复制、转发与删除。', className: 'feature-menu' },
  { icon: 'shield' as IconName, title: '离线发送与恢复', desc: '发送自动入队，连接恢复后按序发送；流式中断保留已接收内容。', className: 'feature-resilience' },
]

function App() {
  const [mobileOpen, setMobileOpen] = useState(false)
  const [customActive, setCustomActive] = useState(0)
  const [showAll, setShowAll] = useState(false)
  const [ready, setReady] = useState(false)

  useEffect(() => {
    const frame = requestAnimationFrame(() => setReady(true))
    return () => cancelAnimationFrame(frame)
  }, [])

  return <div className={ready ? 'site ready' : 'site'}>
    <header className="site-header">
      <div className="header-inner wrap">
        <Logo/>
        <nav className={mobileOpen ? 'nav nav-open' : 'nav'} aria-label="主导航">
          <a href="#platforms" onClick={() => setMobileOpen(false)}>跨端体验</a>
          <a href="#core" onClick={() => setMobileOpen(false)}>通用 Core</a>
          <a href="#customize" onClick={() => setMobileOpen(false)}>业务自定义</a>
          <a href="#agent" onClick={() => setMobileOpen(false)}>Agent 对话</a>
          <a href={docs} onClick={() => setMobileOpen(false)}>开发文档</a>
        </nav>
        <a className="header-github" href={repository} aria-label="打开 GitHub 仓库"><Icon name="github" size={21}/></a>
        <button className="mobile-menu" onClick={() => setMobileOpen(!mobileOpen)} aria-label={mobileOpen ? '收起导航' : '展开导航'} aria-expanded={mobileOpen}><Icon name={mobileOpen ? 'x' : 'menu'} size={23}/></button>
      </div>
    </header>
    <main>
      <Hero/>
      <section className="platform-section wrap" id="platforms">
        <div className="section-heading"><h2>三端一致，不必三端重写<span>.</span></h2><p>同一套消息模型、状态流转和交互设计，在 Android、iOS 与 HarmonyOS 上共同运行。差异留给平台能力，产品体验保持一致。</p></div>
        <div className="platform-captures">
          {screenshots.map((shot, index) => <figure key={shot.name}><div className="capture-image"><img src={shot.src} alt={shot.alt} loading="lazy"/></div><figcaption><span><i className={`platform-symbol platform-symbol-${index}`}/>{shot.name}</span><span>{shot.caption}</span></figcaption></figure>)}
        </div>
        <div className="platform-proof"><span><Icon name="check" size={16}/>同一套业务代码</span><span><Icon name="check" size={16}/>统一的主题与组件</span><span><Icon name="check" size={16}/>平台能力按需适配</span><span><Icon name="check" size={16}/>实际应用运行画面</span></div>
      </section>
      <section className="customize-section" id="customize">
        <div className="wrap">
            <div className="section-heading"><h2>通用底座，承载你的业务表达<span>.</span></h2><p>从品牌视觉、消息卡片到业务交互，只定制需要变化的部分。通用核心跨端复用，业务协议与平台能力由你决定。</p></div>
          <div className="customize-workbench">
            <div className="customization-options" role="tablist" aria-label="业务自定义方式">
              {customizations.map((item, index) => <button role="tab" aria-selected={customActive === index} className={`customization ${customActive === index ? 'selected' : ''}`} key={item.name} onClick={() => setCustomActive(index)}><span className="custom-icon"><Icon name={item.icon}/></span><div><h3>{item.title}<code>{item.name}</code></h3><p>{item.desc}</p></div><Icon name="chevron" size={19}/></button>)}
            </div>
            <div className="code-window">
              <div className="code-header"><span/><span/><span/><div>ChatExperience.kt</div></div>
              <pre><code><span className="code-comment">// 只定制业务需要的部分</span>{'\n'}<span className="code-blue">ChatScreen</span>({'\n'}  controller = controller,{'\n'}  theme = <span className="code-blue">ChatTheme</span>.Default.copy({'\n'}    accentColor = <span className="code-purple">0xFF</span>4169E1,{'\n'}    bubbleRadius = <span className="code-purple">18f</span>,{'\n'}  ),{'\n'}  slots = <span className="code-blue">ChatSlots</span>({'\n'}    message = <span className="code-blue">ChatMessageSlots</span>({'\n'}      builders = <span className="code-blue">ChatMessageBuilders</span>({'\n'}        <span className="code-accent">{customizations[customActive].name === 'ChatMessageBuilders' ? 'audioMessageBuilder' : 'customMessageBuilder'}</span> = {'{'} message, part, ... {'->'}{'\n'}          <span className="code-blue">YourBusinessCard</span>(message, part){'\n'}        {'}'},{'\n'}      ),{'\n'}    ),{'\n'}  ),{'\n'})</code></pre>
              <div className="code-footer"><Icon name="check" size={15}/><span>共享 Core · 独立业务 UI · 无需平台分支</span></div>
            </div>
          </div>
          <div className="native-adaptation">
            <div className="native-copy">
              <span className="native-label"><Icon name="spark" size={17}/> 一致的底座，各不相同的精彩</span>
              <h3>跨端体验一致，原生特色自由生长<span>.</span></h3>
              <p>消息、状态、流式与交互由 KuiklyChatUI 跨端统一保障。你不需要为 Android、iOS、鸿蒙重复实现聊天逻辑，却可以让每个平台拥有最贴合系统的体验。</p>
              <div className="native-layers">
                <div className="native-layer"><span className="layer-number">01</span><div><strong>通用核心，跨端一致</strong><p>消息模型、流式状态、发送队列、回复与媒体交互，三端共享同一套行为。</p></div></div>
                <div className="native-layer"><span className="layer-number">02</span><div><strong>原生能力，各展所长</strong><p>通过 Module / View 接入 iOS 液态玻璃、原生菜单、相机、地图与系统能力，不必牺牲平台体验。</p></div></div>
                <div className="native-layer"><span className="layer-number">03</span><div><strong>业务自定义，自由组合</strong><p>品牌视觉、消息卡片、业务操作与协议都由你决定；通用底座与平台特色随业务组合，不被默认 UI 限制。</p></div></div>
              </div>
              <a className="text-link" href={docs}>了解原生适配与降级 <Icon name="arrow" size={16}/></a>
            </div>
            <div className="native-visual native-gallery">
              <figure className="native-phone"><img src="/images/ios-native-menu.webp" alt="iOS 长按消息弹出的原生液态玻璃菜单，包含表情回应和业务操作"/><figcaption>iOS<span>液态玻璃菜单</span></figcaption></figure>
              <figure className="native-phone"><img src="/images/harmony-native-menu.webp" alt="HarmonyOS 长按消息弹出的原生菜单，包含表情回应和业务操作"/><figcaption>HarmonyOS<span>原生消息菜单</span></figcaption></figure>
              <figure className="native-phone"><img src="/images/android-native-menu.webp" alt="Android 长按消息弹出的原生菜单，包含表情回应和业务操作"/><figcaption>Android<span>原生消息菜单</span></figcaption></figure>
            </div>
          </div>
        </div>
      </section>
      <section className="agent-section wrap" id="agent">
        <div className="agent-intro"><div><span className="agent-label"><Icon name="spark" size={17}/> Agent 通用对话 UI</span><h2>不止回答，<br/>让每一步协作清晰可见<span>.</span></h2><p>把对话、工具调用、任务状态和人工确认组织成完整工作流。适用于编程助手、业务 Agent 与通用 AI 应用。</p><a className="text-link" href={docs}>了解 Agent 接入 <Icon name="arrow" size={16}/></a></div><AgentTimeline/></div>
        <div className="agent-capabilities">{agentCards.map(card => <div key={card.title}><Icon name={card.icon} size={22}/><h3>{card.title}</h3><p>{card.text}</p></div>)}</div>
        <div className="agent-showcase">
          <div className="agent-event-copy"><span className="agent-label"><Icon name="layers" size={17}/> Agent 事件卡片</span><h3>把每一次事件，变成清晰的界面</h3><p>思考过程、工具调用、任务计划、文件变更与交互审批，都以结构化卡片呈现。状态随事件实时更新，用户始终知道 Agent 正在做什么、接下来需要做什么。</p><div className="event-types"><span>思考与计划</span><span>工具与命令</span><span>文件变更</span><span>交互审批</span></div></div>
          <div className="agent-shot"><img src="/images/agent-event-card.webp" alt="Agent 事件卡片实际界面" loading="lazy"/><span>实际界面 · Android</span></div>
        </div>
      </section>
      <section className="core-section" id="core">
        <div className="wrap core-layout">
          <div className="core-copy"><h2>通用 Core，沉淀可复用的会话能力<span>.</span></h2><p>统一消息模型、会话状态、流式输出、发送队列与历史分页。业务接入数据源并决定渲染，跨端共享同一套逻辑；原生模块与平台交互留在宿主扩展边界。</p><a className="text-link" href={docs}>查看 Core API <Icon name="arrow" size={16}/></a><div className="core-flow"><span>业务数据源</span><Icon name="arrow" size={15}/><strong>ChatController</strong><Icon name="arrow" size={15}/><span>Compose UI</span></div></div>
          <div className="core-table">{coreRows.map(([name, role, detail]) => <div className="core-row" key={name}><div><code>{name}</code><span>{role}</span></div><p>{detail}</p></div>)}</div>
        </div>
      </section>
      <section className="features-section wrap" id="features">
        <div className="section-heading"><h2>开箱即用的对话能力<span>.</span></h2><p>从消息呈现到协作操作，从弱网恢复到 Agent 运行态。常用功能开箱可用，专业场景自由扩展。</p></div>
        <div className="feature-grid">{features.map(feature => <article className={`feature ${feature.className} ${!showAll && feature.className === 'feature-resilience' ? 'feature-extra' : ''}`} key={feature.title}><div className="feature-icon"><Icon name={feature.icon} size={23}/></div><h3>{feature.title}</h3><p>{feature.desc}</p></article>)}</div>
        <button className="show-features" onClick={() => setShowAll(!showAll)}>{showAll ? '收起扩展能力' : '查看完整能力清单'} <Icon name="chevron" size={17}/></button>
      </section>
      <section className="final-cta wrap"><div className="cta-mark"><Icon name="cube" size={36}/></div><h2>把精力放在产品上，<br/>对话体验交给 KuiklyChatUI<span>.</span></h2><p>一个依赖，一套 Kotlin 代码，开启跨端对话体验。</p><div className="hero-actions"><a className="button button-primary" href={docs}>开始接入 <Icon name="arrow" size={17}/></a><a className="button button-quiet" href={repository}><Icon name="github" size={18}/> GitHub</a></div></section>
    </main>
    <footer className="site-footer"><div className="wrap"><Logo inverse/><p>基于 Kuikly 与 Kotlin Multiplatform 构建的跨端聊天与 Agent UI 组件库。</p><div className="footer-links"><a href={docs}>开发文档</a><a href={repository}>GitHub</a><a href="#top">回到顶部 <Icon name="arrow" size={14}/></a></div><span className="copyright">KuiklyChatUI · Apache 2.0</span></div></footer>
  </div>
}

export default App

