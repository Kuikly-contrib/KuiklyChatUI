import { useState } from 'react'
import { demos } from './siteLinks'

type Demo = keyof typeof demos

const scenes = ['streaming', 'im'] as const

const previews = {
  streaming: {
    name: 'Agent 对话',
    api: 'ChatScreen',
    action: '体验流式 Markdown',
    description: '看标题、嵌套列表、表格和代码块随回复逐段出现。可以中途停止，再用同一个问题重新生成。',
    title: 'Agent 流式 Markdown',
    hint: '发送输入框里的示例问题，看完整文档逐段生成。',
  },
  im: {
    name: '通用 IM',
    api: 'ChatImScreen',
    action: '体验通用 IM',
    description: '进入体验群发送消息，或长按已有消息试试引用、表情回应和编辑。',
    title: '通用 IM',
    hint: '在体验群发送消息，或长按已有消息试试引用和表情回应。',
  },
}

export default function Experience() {
  const [{ active, visited }, setExperience] = useState<{ active: Demo | null; visited: Demo[] }>({ active: null, visited: [] })
  const current = active ? previews[active] : null

  function select(demo: Demo) {
    setExperience(previous => previous.active === demo ? previous : {
      active: demo,
      visited: previous.visited.includes(demo) ? previous.visited : [...previous.visited, demo],
    })
  }

  return <section className="experience wrap" id="experience">
    <div className="section-heading">
      <h2>发一条消息，看看实际效果</h2>
      <p>在浏览器里试用 KuiklyChatUI。示例使用本地数据，无需登录。</p>
    </div>
    <div className="experience-grid" data-active={active ?? undefined} role="group" aria-label="选择体验场景">
      <span className="experience-indicator" aria-hidden="true" />
      {scenes.map(demo => {
        const scene = previews[demo]
        return <article key={demo} className="experience-case" data-selected={active === demo}>
          <h3>{scene.name} <code>{scene.api}</code></h3>
          <p>{scene.description}</p>
          <div className="experience-actions">
            <button className="button experience-select" type="button" aria-controls="experience-preview" aria-pressed={active === demo} onClick={() => select(demo)}>{scene.action}</button>
            {demo === 'streaming' && <a className="text-link" href="#agent">了解 Agent 对话能力</a>}
          </div>
        </article>
      })}
    </div>
    <div className="experience-preview" id="experience-preview" hidden={!current}>
      {active && current && <>
        <div className="preview-header">
          <div aria-live="polite"><h3>{current.title}</h3><p>{current.hint}</p></div>
          <a href={demos[active]} target="_blank" rel="noopener noreferrer" className="text-link">在新标签页打开</a>
        </div>
        <div className="preview-stage">
          {visited.map(demo => <div key={demo} className="preview-scene" data-visible={active === demo} inert={active !== demo}>
            <iframe title={'KuiklyChatUI · ' + previews[demo].title} src={demos[demo]} />
          </div>)}
        </div>
        <div className="preview-footer">
          <span>使用本地示例数据。</span>
          {active === 'streaming' && <a className="text-link" href="/demo/runtime/assets/markdown_full_syntax.md" download>下载 Markdown 示例</a>}
        </div>
      </>}
    </div>
  </section>
}
