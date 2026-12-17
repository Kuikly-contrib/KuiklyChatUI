import { useEffect, useRef, useState } from 'react'
import Customization from './Customization'
import Experience from './Experience'
import QuickStart from './QuickStart'
import { docs, repository } from './siteLinks'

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
  return <section className="hero wrap" id="top">
      <div className="hero-grid" aria-hidden="true"/>
      <div className="hero-copy">
        <a className="release" href={docs.host}>KuiklyChatUI 1.2.9<Icon name="arrow" size={14}/></a>
        <h1>一套 Kotlin 代码<br/>构建三端对话</h1>
        <p>为 IM 和 Agent 复用会话状态、消息列表与输入框，按需替换业务卡片、交互和数据源。</p>
        <div className="hero-actions">
          <a className="button button-primary" href="#experience">在线体验 <Icon name="arrow" size={17}/></a>
          <a className="button button-quiet" href="#quickstart"><Icon name="code" size={18}/> 快速接入</a>
        </div>
        <div className="platform-line"><Icon name="layers" size={17}/><span>Android</span><span>iOS</span><span>HarmonyOS</span></div>
      </div>
      <div className="hero-visual" aria-label="三端聊天页面真实截图">
        <div className="hero-halo" aria-hidden="true"/>
        <div className="device-trio">{screenshots.map((shot, index) => <DeviceShot key={shot.name} {...shot} order={index}/>)}</div>

      </div>
  </section>
}

const agentCards = [
  { icon: 'file' as IconName, title: '流式回答', text: '同一条回复随文本增量更新，即时渲染 Markdown、表格和带高亮的代码块。' },
  { icon: 'stop' as IconName, title: '生成控制', text: '生成中可以停止，保留已收到的内容；也可以用原问题重新生成。' },
  { icon: 'terminal' as IconName, title: '结构化事件', text: '复用 Agent 运行态组件，将宿主映射的工具调用、任务计划和文件差异显示为事件卡片。' },
  { icon: 'layers' as IconName, title: '接入流式数据', text: '宿主将 AG-UI 或自有协议的事件转换为 SDK 的流式事件与消息模型。' },
]

const coreRows = [
  ['ChatController', '唯一状态源', '消息、草稿、回复、选中与运行状态。'],
  ['ChatMessage', '统一消息模型', '文本、媒体、位置、Agent 卡片与自定义内容。'],
  ['ChatMessageSender', '宿主数据边界', '接收宿主发送逻辑与流事件，可对接自有服务。'],
  ['ChatHistoryLoader', '历史与分页', '按消息 ID 请求更早的历史记录，保留列表锚点。'],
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
  { icon: 'shield' as IconName, title: '发送队列与恢复', desc: '宿主通知连接状态后，队列按序恢复；可重试的流式错误保留已接收内容。', className: 'feature-resilience' },
]

function App() {
  const [mobileOpen, setMobileOpen] = useState(false)
  const [zoomed, setZoomed] = useState<(typeof screenshots)[number] | null>(null)
  const screenshotDialog = useRef<HTMLDialogElement>(null)
  const [showAll, setShowAll] = useState(false)
  useEffect(() => {
    if (zoomed && !screenshotDialog.current?.open) screenshotDialog.current?.showModal()
  }, [zoomed])

  return <div className="site">
    <header className="site-header">
      <div className="header-inner wrap">
        <Logo/>
        <nav className={mobileOpen ? 'nav nav-open' : 'nav'} aria-label="主导航">
          <a href="#experience" onClick={() => setMobileOpen(false)}>在线体验</a>
          <a href="#quickstart" onClick={() => setMobileOpen(false)}>快速接入</a>
          <a href="#platforms" onClick={() => setMobileOpen(false)}>跨端体验</a>
          <a href="#customize" onClick={() => setMobileOpen(false)}>业务自定义</a>
          <a href="#agent" onClick={() => setMobileOpen(false)}>Agent 对话</a>
          <a href={docs.usage} onClick={() => setMobileOpen(false)}>开发文档</a>
        </nav>
        <a className="header-github" href={repository} aria-label="打开 GitHub 仓库"><Icon name="github" size={21}/></a>
        <button className="mobile-menu" onClick={() => setMobileOpen(!mobileOpen)} aria-label={mobileOpen ? '收起导航' : '展开导航'} aria-expanded={mobileOpen}><Icon name={mobileOpen ? 'x' : 'menu'} size={23}/></button>
      </div>
    </header>
    <main>
      <Hero/>
      <Experience/>
      <QuickStart/>
      <section className="platform-section wrap" id="platforms">
        <div className="section-heading"><h2>三端一致，不必三端重写<span>.</span></h2><p>同一套消息模型、状态流转和交互设计，在 Android、iOS 与 HarmonyOS 上共同运行。差异留给平台能力，产品体验保持一致。</p></div>
        <div className="platform-captures">
          {screenshots.map((shot, index) => <figure key={shot.name}><button type="button" className="capture-image" onClick={() => setZoomed(shot)} aria-label={'放大 ' + shot.name + ' 截图'}><img src={shot.src} alt={shot.alt} loading="lazy"/><span>查看大图</span></button><figcaption><span><i className={`platform-symbol platform-symbol-${index}`}/>{shot.name}</span><span>{shot.caption}</span></figcaption></figure>)}
        </div>
        <div className="platform-proof"><span><Icon name="check" size={16}/>同一套业务代码</span><span><Icon name="check" size={16}/>统一的主题与组件</span><span><Icon name="check" size={16}/>平台能力按需适配</span><span><Icon name="check" size={16}/>实际应用运行画面</span></div>
        <div className="native-adaptation">
          <div className="native-copy">
            <span className="native-label"><Icon name="spark" size={17}/> 一致的底座，各不相同的精彩</span>
            <h3>跨端体验一致，原生特色自由生长<span>.</span></h3>
            <p>消息、状态、流式与交互由 KuiklyChatUI 跨端统一保障。你不需要为 Android、iOS、鸿蒙重复实现聊天逻辑，却可以让每个平台拥有最贴合系统的体验。</p>
            <div className="native-layers">
              <div className="native-layer"><span className="layer-number">01</span><div><strong>通用核心，跨端一致</strong><p>消息模型、流式状态、发送队列、回复与媒体交互，三端共享同一套行为。</p></div></div>
              <div className="native-layer"><span className="layer-number">02</span><div><strong>平台原生能力</strong><p>长按菜单可按平台适配。液态玻璃适用于 iOS 26+，不支持时回退为常规样式；相机、地图等能力由宿主接入。</p></div></div>
              <div className="native-layer"><span className="layer-number">03</span><div><strong>业务自定义，自由组合</strong><p>品牌视觉、消息卡片、业务操作与协议都由你决定；通用底座与平台特色随业务组合，不被默认 UI 限制。</p></div></div>
            </div>
            <a className="text-link" href={docs.glass}>了解原生适配与降级 <Icon name="arrow" size={16}/></a>
          </div>
          <div className="native-visual native-gallery">
            <figure className="native-phone"><img src="/images/ios-native-menu.webp" loading="lazy" alt="iOS 长按消息弹出的原生液态玻璃菜单，包含表情回应和业务操作"/><figcaption>iOS<span>液态玻璃菜单</span></figcaption></figure>
            <figure className="native-phone"><img src="/images/harmony-native-menu.webp" loading="lazy" alt="HarmonyOS 上的长按消息菜单，包含表情回应和业务操作"/><figcaption>HarmonyOS<span>长按消息菜单</span></figcaption></figure>
            <figure className="native-phone"><img src="/images/android-native-menu.webp" loading="lazy" alt="Android 上的长按消息菜单，包含表情回应和业务操作"/><figcaption>Android<span>长按消息菜单</span></figcaption></figure>
          </div>
        </div>
      </section>
      <section className="customize-section" id="customize"><div className="wrap"><Customization/></div></section>
      <section className="agent-section wrap" id="agent">
        <div className="agent-intro"><h2>从流式回答到 Agent 事件</h2><p>用同一个会话界面呈现长回复和任务状态。模型、工具执行和业务权限由宿主或服务端负责。</p><a className="text-link" href={docs.agent}>查看 Agent 数据接入 <Icon name="arrow" size={16}/></a></div>
        <div className="agent-capabilities">{agentCards.map(card => <div key={card.title}><Icon name={card.icon} size={22}/><h3>{card.title}</h3><p>{card.text}</p></div>)}</div>
        <div className="agent-showcase">
          <div className="agent-event-copy"><h3>在会话中查看任务进度</h3><p>用户可以展开工具调用查看命令和结果，也能从任务计划、文件差异和需要确认的请求中了解当前进度。</p><div className="event-types"><span>任务计划</span><span>工具调用</span><span>文件差异</span><span>人工确认</span></div></div>
          <div className="agent-shot"><img src="/images/agent-event-card.webp" alt="Agent 事件卡片实际界面" loading="lazy"/><span>实际界面 · iOS</span></div>
        </div>
      </section>
      <section className="core-section" id="core">
        <div className="wrap core-layout">
          <div className="core-copy"><h2>通用 Core，沉淀可复用的会话能力<span>.</span></h2><p>统一消息模型、会话状态、流式输出、发送队列与历史分页。业务接入数据源并决定渲染，跨端共享同一套逻辑；原生模块与平台交互留在宿主扩展边界。</p><a className="text-link" href={docs.core}>查看 Core API <Icon name="arrow" size={16}/></a><div className="core-flow"><span>业务数据源</span><Icon name="arrow" size={15}/><strong>ChatController</strong><Icon name="arrow" size={15}/><span>Compose UI</span></div></div>
          <div className="core-table">{coreRows.map(([name, role, detail]) => <div className="core-row" key={name}><div><code>{name}</code><span>{role}</span></div><p>{detail}</p></div>)}</div>
        </div>
      </section>
      <section className="features-section wrap" id="features">
        <div className="section-heading"><h2>常用对话能力<span>.</span></h2><p>从消息呈现到协作操作，从弱网恢复到 Agent 运行态。组件负责呈现与交互，宿主按需接入消息和媒体服务。</p></div>
        <div className="feature-grid">{features.map(feature => <article className={`feature ${feature.className} ${!showAll && feature.className === 'feature-resilience' ? 'feature-extra' : ''}`} key={feature.title}><div className="feature-icon"><Icon name={feature.icon} size={23}/></div><h3>{feature.title}</h3><p>{feature.desc}</p></article>)}</div>
        <button className="show-features" onClick={() => setShowAll(!showAll)}>{showAll ? '收起扩展能力' : '查看发送与恢复能力'} <Icon name="chevron" size={17}/></button>
      </section>
      <section className="final-cta wrap"><div className="cta-mark"><Icon name="cube" size={36}/></div><h2>把精力放在产品上，<br/>对话体验交给 KuiklyChatUI<span>.</span></h2><p>选择适合你平台的接入示例，先跑通一条消息。</p><div className="hero-actions"><a className="button button-primary" href="#quickstart">快速接入 <Icon name="arrow" size={17}/></a><a className="button button-quiet" href={repository}><Icon name="github" size={18}/> GitHub</a></div></section>
    </main>
    <dialog className="screenshot-dialog" ref={screenshotDialog} onClose={() => setZoomed(null)} aria-label={zoomed ? zoomed.name + ' 聊天截图' : undefined}>
      {zoomed && <>
        <div><strong>{zoomed.name} · 实际运行</strong><form method="dialog"><button type="submit">关闭</button></form></div>
        <img src={zoomed.src} alt={zoomed.alt}/>
      </>}
    </dialog>
    <footer className="site-footer"><div className="wrap"><Logo inverse/><p>基于 Kuikly 与 Kotlin Multiplatform 构建的跨端聊天与 Agent UI 组件库。</p><div className="footer-links"><a href={docs.usage}>开发文档</a><a href={repository}>GitHub</a><a href="#top">回到顶部 <Icon name="arrow" size={14}/></a></div><span className="copyright">KuiklyChatUI</span></div></footer>
  </div>
}

export default App
