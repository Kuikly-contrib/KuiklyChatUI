import assert from 'node:assert/strict'
import { mkdir } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { chromium, expect } from '@playwright/test'

const origin = process.env.SHOWCASE_ORIGIN ?? 'http://127.0.0.1:5173'
const screenshots = join(tmpdir(), 'kuikly-showcase-check')
await mkdir(screenshots, { recursive: true })
const browser = await chromium.launch()

try {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 1000 },
    permissions: ['clipboard-read', 'clipboard-write'],
    reducedMotion: 'reduce',
  })
  const page = await context.newPage()
  const errors = []
  const failed = []
  const demoRequests = []
  page.on('pageerror', error => errors.push(error.message))
  page.on('request', request => {
    if (new URL(request.url()).pathname.startsWith('/demo/runtime/')) demoRequests.push(request.url())
  })
  page.on('response', response => {
    const url = new URL(response.url())
    if (url.origin === origin && response.status() >= 400 && url.pathname.startsWith('/demo/runtime/')) failed.push(url.pathname)
  })
  await page.goto(origin)
  await expect(page.locator('.hero h1')).toContainText('构建三端对话')
  await page.screenshot({ path: join(screenshots, 'desktop.png') })
  assert.deepEqual(demoRequests, [], 'Landing page should only load the demo after a visitor opts in')

  await page.locator('.hero').getByRole('link', { name: '在线体验' }).click()
  await expect(page).toHaveURL(/#experience$/)
  await page.getByRole('button', { name: '体验通用 IM' }).click()
  const im = page.frameLocator('iframe[title$="通用 IM"]')
  await expect(im.getByText('Kuikly ChatUI 体验群', { exact: true })).toBeVisible()
  const imInput = im.locator('textarea, input:not([type="hidden"]), [contenteditable="true"]').filter({ visible: true }).first()
  await expect(imInput).toBeVisible()
  await imInput.fill('宣传站 IM 验证')
  await im.locator('[aria-label="输入消息"] ~ div').last().click()
  await expect(im.getByText('宣传站 IM 验证', { exact: true })).toBeVisible()

  await expect(page.getByText('体验 A2UI 卡片', { exact: true })).toHaveCount(0)
  await expect(page.getByText('查看审批流程', { exact: true })).toHaveCount(0)
  await page.getByRole('button', { name: '体验流式 Markdown' }).click()
  const stream = page.frameLocator('iframe[title$="Agent 流式 Markdown"]')
  const prompt = '请展示完整的 Markdown 语法测试文档'
  const streamInput = stream.locator('textarea:visible').first()
  await expect(streamInput).toHaveValue(prompt)
  await stream.locator('[aria-label="发送"]').click()
  const opening = stream.getByText('Markdown 语法测试文档', { exact: true })
  const closing = stream.getByText('嵌套引用 中也支持所有行内样式！', { exact: false }).last()
  const regenerate = stream.getByText('↻ 重新生成', { exact: true })
  await expect(opening).toBeVisible()
  await expect(closing).toHaveCount(0)
  await stream.locator('[aria-label="停止"]').click()
  await expect(regenerate).toBeVisible()
  await expect(closing).toHaveCount(0)
  await regenerate.click()
  await expect(stream.locator('[aria-label="停止"]')).toBeVisible()
  await expect(stream.getByText('九、表格', { exact: true })).toBeVisible({ timeout: 20_000 })
  await expect(stream.getByText('十三、综合测试段落', { exact: true })).toBeVisible({ timeout: 25_000 })
  await expect(regenerate).toHaveCount(1, { timeout: 10_000 })
  await expect(stream.getByText('优先级', { exact: true }).first()).toBeVisible()
  await expect(stream.getByText('objc', { exact: true }).first()).toBeVisible()
  await expect(stream.locator('img[src$="/markdown-example.svg"]').first()).toBeVisible()
  await expect(stream.getByText(prompt, { exact: true })).toHaveCount(1)
  for (const action of ['复制', '复制代码', '👍', '👎']) {
    await expect(stream.getByText(action, { exact: true })).toHaveCount(0)
  }
  await expect(closing).toBeVisible()
  await page.screenshot({ path: join(screenshots, 'agent-markdown.png') })

  const quickstart = page.locator('#quickstart')
  const gradle = quickstart.getByLabel('Gradle Kotlin DSL', { exact: true })
  await expect(gradle).toContainText('1.2.9-2.1.21')
  await quickstart.getByRole('button', { name: 'HarmonyOS' }).click()
  await expect(gradle).toContainText('1.2.9-2.0.21-KBA-010')
  await quickstart.getByRole('button', { name: '复制 Gradle Kotlin DSL 代码' }).click()
  await expect.poll(() => page.evaluate(() => navigator.clipboard.readText())).toContain('1.2.9-2.0.21-KBA-010')
  await expect(quickstart.getByLabel('ChatExample.kt', { exact: true })).toContainText('ChatImScreen(controller = controller)')
  await quickstart.getByRole('button', { name: 'Agent 对话' }).click()
  await quickstart.getByRole('button', { name: '显示 import' }).click()
  const agentCode = await quickstart.getByLabel('ChatExample.kt', { exact: true }).textContent()
  assert.match(agentCode, /import .*ChatScreenPreset\nimport kotlinx\.coroutines/)
  assert.match(agentCode, /ChatScreen\(controller = controller, preset = ChatScreenPreset\.AGENT\)/)
  await quickstart.getByRole('button', { name: '隐藏 import' }).click()
  await quickstart.scrollIntoViewIfNeeded()
  await page.locator('#quickstart h2').evaluate(el => el.scrollIntoView({ block: 'start' }))
  await page.screenshot({ path: join(screenshots, 'quickstart.png') })

  await page.locator('#customize h2').evaluate(el => el.scrollIntoView({ block: 'start' }))
  await page.screenshot({ path: join(screenshots, 'customization.png') })
  await page.getByRole('button', { name: '复制 SupportChat.kt 代码' }).click()
  await expect.poll(() => page.evaluate(() => navigator.clipboard.readText())).toContain('customMessageBuilder')

  await page.setViewportSize({ width: 390, height: 844 })
  await page.goto(origin)
  await page.screenshot({ path: join(screenshots, 'mobile.png') })
  await page.getByRole('button', { name: '体验流式 Markdown' }).click()
  await expect(streamInput).toHaveValue(prompt)
  await stream.locator('[aria-label="发送"]').click()
  await expect(opening).toBeVisible()
  await stream.locator('[aria-label="停止"]').click()
  await expect(regenerate).toBeVisible()
  await page.screenshot({ path: join(screenshots, 'agent-markdown-mobile.png') })
  await page.getByRole('button', { name: '展开导航' }).click()
  await page.getByRole('navigation').getByRole('link', { name: '快速接入' }).click()
  await expect(page).toHaveURL(/#quickstart$/)
  await expect(page.getByRole('button', { name: '展开导航' })).toBeVisible()
  await page.getByRole('button', { name: '放大 HarmonyOS 截图' }).click()
  await expect(page.getByRole('dialog')).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('dialog')).toBeHidden()
  await expect(page.getByRole('button', { name: '放大 HarmonyOS 截图' })).toBeFocused()
  assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), 390)
  assert.deepEqual(failed, [], 'Demo runtime assets should resolve on the same server')
  assert.deepEqual(errors, [], 'The landing page and demo frames should render without browser errors')
  process.stdout.write('Showcase interactions passed; screenshots: ' + screenshots + '\n')
} finally {
  await browser.close()
}
