/**
 * Grain Shield 单端口入口：同一个 HTTP 服务同时提供
 *   1) 前端静态资源（dist/ 或 site/，含 SPA history 回退）
 *   2) /api/* —— 优先反向代理到真实的 Spring Boot 后端（默认 127.0.0.1:8080）；
 *      后端不可达时（例如云端沙箱没有 Java 运行时）自动切换到 demoApi.js，
 *      它实现了完全相同的 {code,message,data} 契约、基线与联动逻辑，用于公网演示站。
 * 环境变量：
 *   PORT      监听端口（默认 4173）
 *   GS_API    后端地址（默认 http://127.0.0.1:8080）
 *   GS_MODE   =demo 时强制使用内置镜像；留空则自动探测
 *   GS_DIST   静态目录（默认自动选 site/ 或 dist/）
 */
import http from 'node:http'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { createDemoApi } from './demoApi.js'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const DIST = process.env.GS_DIST
  ? path.resolve(process.env.GS_DIST)
  : (fs.existsSync(path.join(__dirname, 'site'))
    ? path.join(__dirname, 'site')
    : path.join(__dirname, 'dist'))
const PORT = Number(process.env.PORT || 4173)
const API_ORIGIN = new URL(process.env.GS_API || 'http://127.0.0.1:8080')
const demoApi = createDemoApi()

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.ico': 'image/x-icon',
  '.woff': 'font/woff',
  '.woff2': 'font/woff2',
  '.csv': 'text/csv; charset=utf-8'
}

function sendFile(res, file) {
  const ext = path.extname(file).toLowerCase()
  const name = path.basename(file)
  // 入口 HTML 与固定名资源（图片等）永不缓存：否则发布新版本后，
  // 浏览器仍可能拿着旧 index.html 去加载历史 CSS，造成「页面根本没改」。
  const hashed = /-[A-Za-z0-9_-]{8,}\.(js|css|woff2?|svg|png|jpe?g)$/.test(name)
  const headers = { 'Content-Type': MIME[ext] || 'application/octet-stream' }
  if (hashed) {
    // 文件名带内容 hash，名字变了就是新内容，可长期缓存
    headers['Cache-Control'] = 'public, max-age=31536000, immutable'
  } else {
    headers['Cache-Control'] = 'no-store, no-cache, must-revalidate, s-maxage=0'
    headers['Pragma'] = 'no-cache'
    headers['Expires'] = '0'
  }
  res.writeHead(200, headers)
  fs.createReadStream(file).pipe(res)
}

// 当前构建的权威入口资源，直接从 index.html 解析，
// 不依赖磁盘上是否残留历史文件，也不依赖文件修改时间。
const ENTRY = {}
try {
  const html = fs.readFileSync(path.join(DIST, 'index.html'), 'utf8')
  const css = /href="[^"]*\/assets\/(index-[^"]+\.css)"/.exec(html)
  const js = /src="[^"]*\/assets\/(index-[^"]+\.js)"/.exec(html)
  ENTRY.css = css ? css[1] : null
  ENTRY.js = js ? js[1] : null
} catch (e) { ENTRY.css = null; ENTRY.js = null }

// 入口 CSS/JS 一律回落到当前构建的权威版本：
// 即便浏览器缓存了旧版 index.html、里面引用的还是历史 hash 文件名，
// 拿到的也永远是最新样式与脚本，彻底避免「发布了新版，页面还是旧样子」。
function resolveEntryAsset(rel) {
  const m = /^\/assets\/index-[A-Za-z0-9_-]+\.(css|js)$/.exec(rel)
  if (!m) return null
  const name = m[1] === 'css' ? ENTRY.css : ENTRY.js
  if (!name) return null
  const file = path.join(DIST, 'assets', name)
  return fs.existsSync(file) ? file : null
}

function serveStatic(res, pathname) {
  let rel
  try { rel = decodeURIComponent(pathname) } catch (e) { rel = '/' }
  if (rel === '/' || rel === '') rel = '/index.html'
  const file = path.resolve(DIST, '.' + rel)
  if (!file.startsWith(path.resolve(DIST))) {
    res.writeHead(403).end('Forbidden')
    return
  }
  const entry = resolveEntryAsset(rel)
  if (entry) { sendFile(res, entry); return }
  if (fs.existsSync(file) && fs.statSync(file).isFile()) {
    sendFile(res, file)
    return
  }
  // SPA history 模式：非静态资源一律回退到 index.html
  const index = path.join(DIST, 'index.html')
  if (fs.existsSync(index)) sendFile(res, index)
  else res.writeHead(404).end('index.html not found, run npm run build first')
}

function proxyApi(req, res) {
  const upstream = http.request({
    hostname: API_ORIGIN.hostname,
    port: API_ORIGIN.port || 80,
    path: req.url,
    method: req.method,
    headers: { ...req.headers, host: API_ORIGIN.host }
  }, (up) => {
    res.writeHead(up.statusCode || 502, up.headers)
    up.pipe(res)
  })
  upstream.on('error', (e) => {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' })
    res.end(JSON.stringify({ code: 502, message: '后端服务不可用：' + e.message, data: null }))
  })
  req.pipe(upstream)
}

function handleDemo(req, res) {
  let raw = ''
  req.on('data', (c) => { raw += c })
  req.on('end', () => {
    let body = null
    if (raw) {
      try { body = JSON.parse(raw) } catch (e) {
        res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' })
        res.end(JSON.stringify({ code: 400, message: '请求体不是合法 JSON', data: null }))
        return
      }
    }
    const u = new URL(req.url, 'http://localhost')
    const cookie = req.headers.cookie || ''
    const cm = /(?:^|;\s*)gs_token=([^;]+)/.exec(cookie)
    const token = req.headers['x-gs-token'] || req.headers.authorization
      || (cm ? decodeURIComponent(cm[1]) : '') || ''
    let out
    try { out = demoApi.handle(req.method, u.pathname, u.searchParams, body, token) }
    catch (e) { out = { code: 500, message: '服务内部错误：' + e.message, data: null } }
    if (out && out.csv) {
      res.writeHead(200, {
        'Content-Type': 'text/csv; charset=utf-8',
        'Content-Disposition': 'attachment; filename="grain_shield_report.csv"'
      })
      res.end(out.csv)
      return
    }
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' })
    res.end(JSON.stringify(out))
  })
}

async function probeBackend() {
  return new Promise((resolve) => {
    const req = http.request({
      hostname: API_ORIGIN.hostname,
      port: API_ORIGIN.port || 80,
      path: '/api/roles',
      method: 'GET',
      timeout: 1200
    }, (r) => { r.resume(); resolve(true) })
    req.on('error', () => resolve(false))
    req.on('timeout', () => { req.destroy(); resolve(false) })
    req.end()
  })
}

const backendUp = await probeBackend()
const useDemo = process.env.GS_MODE === 'demo' || !backendUp

http.createServer((req, res) => {
  const pathname = new URL(req.url, 'http://localhost').pathname
  if (pathname.startsWith('/api/')) {
    if (useDemo) handleDemo(req, res)
    else proxyApi(req, res)
  } else {
    serveStatic(res, pathname)
  }
}).listen(PORT, '0.0.0.0', () => {
  console.log(`Grain Shield 单端口服务: http://0.0.0.0:${PORT}`)
  console.log(`  静态目录: ${DIST}`)
  console.log(`  数据模式: ${useDemo ? '内置演示镜像（同契约内存数据）' : '真实 Spring Boot -> ' + API_ORIGIN.origin}`)
})
