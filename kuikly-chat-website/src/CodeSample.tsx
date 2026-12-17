import { useEffect, useRef, useState } from 'react'

export default function CodeSample({ filename, code }: { filename: string; code: string }) {
  const codeRef = useRef<HTMLElement>(null)
  const [status, setStatus] = useState('')
  const [showImports, setShowImports] = useState(false)
  const hasImports = code.startsWith('import ')
  const displayCode = hasImports && !showImports ? code.slice(code.indexOf('\n\n') + 2) : code

  useEffect(() => {
    if (!status) return
    const timer = window.setTimeout(() => setStatus(''), 2800)
    return () => window.clearTimeout(timer)
  }, [status])

  useEffect(() => {
    if (status !== '请手动复制选中的代码') return
    const selection = window.getSelection()
    if (!codeRef.current || !selection) return
    const range = document.createRange()
    range.selectNodeContents(codeRef.current)
    selection.removeAllRanges()
    selection.addRange(range)
  }, [status, displayCode])

  async function copy() {
    try {
      await navigator.clipboard.writeText(code)
      setStatus('已复制')
    } catch {
      setShowImports(true)
      setStatus('请手动复制选中的代码')
    }
  }

  return <div className="sample">
    <div className="sample-header">
      <span>{filename}</span>
      <span className="sample-status" role="status">{status}</span>
      <button type="button" onClick={copy} aria-label={'复制 ' + filename + ' 代码'}>复制全部</button>
    </div>
    {hasImports && <button type="button" className="sample-imports" aria-expanded={showImports} onClick={() => setShowImports(!showImports)}>{showImports ? '隐藏 import' : '显示 import'}</button>}
    <pre tabIndex={0} aria-label={filename}><code ref={codeRef}>{displayCode}</code></pre>
  </div>
}
