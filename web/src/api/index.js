/**
 * P6 公共件：全站唯一请求封装。
 * 统一按 {code, message, data} 解包，token 走 Authorization 头（与 openapi.yaml 一致）。
 * 组员写页面时只调 api.get/post/put/del，禁止自己写 fetch，防止又出现两套字段。
 */
const TOKEN_KEY = 'gs_token'
const USER_KEY = 'gs_user'

export function getToken() { return localStorage.getItem(TOKEN_KEY) || '' }
export function setSession(token, user) {
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}
export function getUser() {
  try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null') } catch (e) { return null }
}
export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

async function request(method, path, body) {
  const headers = { 'Content-Type': 'application/json' }
  const t = getToken()
  if (t) headers['Authorization'] = t
  const res = await fetch('/api' + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body)
  })
  let json
  try { json = await res.json() } catch (e) { throw new Error('服务端返回不是合法 JSON') }
  if (json.code !== 200) throw new Error(json.message || '请求失败')
  return json.data
}

export const api = {
  get: (path, params) => {
    let url = path
    if (params) {
      const q = Object.entries(params)
        .filter(([, v]) => v !== '' && v !== null && v !== undefined)
        .map(([k, v]) => encodeURIComponent(k) + '=' + encodeURIComponent(v))
        .join('&')
      if (q) url += '?' + q
    }
    return request('GET', url)
  },
  post: (path, body) => request('POST', path, body),
  put: (path, body) => request('PUT', path, body),
  del: (path) => request('DELETE', path)
}

/** 加分功能 G-02：CSV 导出走 Blob，不能按 JSON 解包 */
export async function downloadCsv(path, filename) {
  const res = await fetch('/api' + path, {
    headers: { 'Authorization': getToken() }
  })
  if (!res.ok) throw new Error('导出失败')
  const blob = await res.blob()
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = filename
  a.click()
  URL.revokeObjectURL(a.href)
}
