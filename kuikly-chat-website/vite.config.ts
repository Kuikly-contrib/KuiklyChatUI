import react from '@vitejs/plugin-react'
import { cp, readFile } from 'node:fs/promises'
import { extname, resolve, sep } from 'node:path'
import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vite'
import type { Plugin } from 'vite'

function demoRuntime(): Plugin {
  const source = fileURLToPath(new URL('../demo-site/runtime', import.meta.url))
  const mimeTypes: Record<string, string> = {
    '.html': 'text/html; charset=utf-8',
    '.js': 'text/javascript; charset=utf-8',
    '.json': 'application/json; charset=utf-8',
    '.md': 'text/markdown; charset=utf-8',
    '.png': 'image/png',
    '.svg': 'image/svg+xml',
    '.txt': 'text/plain; charset=utf-8',
  }

  return {
    name: 'kuikly-demo-runtime',
    configureServer(server) {
      server.middlewares.use('/demo/runtime', async (req, res) => {
        if (req.method !== 'GET' && req.method !== 'HEAD') {
          res.writeHead(405, { Allow: 'GET, HEAD' }).end()
          return
        }
        try {
          const pathname = decodeURIComponent(new URL(req.url ?? '/', 'http://localhost').pathname)
          const file = resolve(source, '.' + pathname)
          const mimeType = mimeTypes[extname(file)]
          if (file.startsWith(source + sep) && mimeType) {
            const contents = await readFile(file)
            res.writeHead(200, { 'Content-Type': mimeType, 'Cache-Control': 'no-cache' })
            res.end(req.method === 'HEAD' ? undefined : contents)
            return
          }
        } catch {
          // Keep missing demo assets out of the landing page's HTML fallback.
        }
        res.writeHead(404).end()
      })
    },
    async writeBundle({ dir }) {
      await cp(source, resolve(dir ?? 'dist', 'demo/runtime'), { recursive: true })
    },
  }
}

export default defineConfig({
  plugins: [react(), demoRuntime()],
})
