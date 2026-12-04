/**
 * Grain Shield 云端演示镜像的数据层。
 * 与 server/src/main/java/com/grainshield/common/DemoDataStore.java（memory 模式）
 * 保持同一套 {code,message,data} 契约、同一份基线数据与同一套联动规则。
 *
 * 云端适配（重要）：
 *  - token 无状态自包含（gs.<userId>.<签名>），不依赖进程内 Map，
 *    因此即使平台按请求重启进程 / 多实例转发也不会「刚登录就 401」；
 *  - 业务状态持久化到 GS_STATE 指向的 JSON 文件，写操作跨请求、跨重启保持；
 *  - 同时接受 Authorization / X-GS-Token / Cookie gs_token 三种 token 载体，
 *    避免平台反向代理覆盖标准 Authorization 头。
 * 本地 serve.js 检测到 8080 可用时会自动改用真实 Spring Boot，不走这里。
 */
import fs from 'node:fs'
import path from 'node:path'
import crypto from 'node:crypto'
import { HUBEI_SUPPLY } from './supplyData.js'

const SECRET = 'grain-shield-demo-2026'
const STATE_FILE = process.env.GS_STATE || path.join(process.cwd(), '.gs_state.json')

const TS = () => {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}
const ok = (data = null) => ({ code: 200, message: 'ok', data })
const fail = (code, message) => ({ code, message, data: null })
const num = (v, d = 0) => { const n = Number(v); return Number.isFinite(n) ? n : d }
const publicUser = (u) => ({
  id: u.id, username: u.username, real_name: u.real_name,
  role_code: u.role_code, status: u.status, created_at: u.created_at
})

const signature = (uid) => crypto.createHash('sha256')
  .update(String(uid) + SECRET).digest('hex').slice(0, 16)
const sign = (uid) => `gs.${uid}.${signature(uid)}`
function verify(tk) {
  const m = /^gs\.(\d+)\.([0-9a-f]{16})$/.exec(String(tk || ''))
  if (!m || signature(m[1]) !== m[2]) return null
  return Number(m[1])
}

function baseState() {
  const state = {
    users: [
      { id: 1, username: 'admin', real_name: '高兴', role_code: 'admin', status: 1, password: '123456', created_at: '2026-11-30 09:00:00' },
      { id: 2, username: 'keeper', real_name: '高兴', role_code: 'keeper', status: 1, password: '123456', created_at: '2026-11-30 09:00:00' },
      { id: 3, username: 'keeper2', real_name: '阮宇翔', role_code: 'keeper', status: 1, password: '123456', created_at: '2026-11-30 09:00:00' }
    ],
    granaries: [
      { id: 1, granary_code: 'G-001', name: '城东一号仓', address: '城东粮库 A 区', capacity: 5000, keeper_id: 2, created_at: '2026-11-30 09:00:00' },
      { id: 2, granary_code: 'G-002', name: '城东二号仓', address: '城东粮库 B 区', capacity: 3000, keeper_id: 2, created_at: '2026-11-30 09:00:00' },
      { id: 3, granary_code: 'G-003', name: '城西中心仓', address: '城西粮库 1 号', capacity: 8000, keeper_id: 3, created_at: '2026-11-30 09:00:00' }
    ],
    grainTypes: [
      { id: 1, grain_type_name: '稻谷', created_at: '2026-11-30 09:00:00' },
      { id: 2, grain_type_name: '小麦', created_at: '2026-11-30 09:00:00' },
      { id: 3, grain_type_name: '玉米', created_at: '2026-11-30 09:00:00' }
    ],
    inventory: [
      { id: 1, granary_id: 1, grain_type: '稻谷', quantity: 1200, min_quantity: 500, updated_at: '2026-11-30 09:00:00' },
      { id: 2, granary_id: 1, grain_type: '小麦', quantity: 800, min_quantity: 300, updated_at: '2026-11-30 09:00:00' },
      { id: 3, granary_id: 2, grain_type: '玉米', quantity: 50, min_quantity: 100, updated_at: '2026-11-30 09:00:00' },
      { id: 4, granary_id: 3, grain_type: '稻谷', quantity: 2000, min_quantity: 800, updated_at: '2026-11-30 09:00:00' }
    ],
    inbound: [
      { id: 3, order_no: 'IN-20261130003', granary_id: 3, grain_type: '稻谷', quantity: 2000, operator_id: 3, created_at: '2026-11-30 10:00:00' },
      { id: 2, order_no: 'IN-20261130002', granary_id: 1, grain_type: '小麦', quantity: 800, operator_id: 2, created_at: '2026-11-30 09:30:00' },
      { id: 1, order_no: 'IN-20261130001', granary_id: 1, grain_type: '稻谷', quantity: 1200, operator_id: 2, created_at: '2026-11-30 09:00:00' }
    ],
    outbound: [
      { id: 1, order_no: 'OUT-20261130001', granary_id: 2, grain_type: '玉米', quantity: 200, operator_id: 2, created_at: '2026-11-30 11:00:00' }
    ],
    envData: [],
    backups: [],
    supplyTraces: [],
    seq: { user: 4, granary: 4, grainType: 4, inventory: 5, inbound: 4, outbound: 2, env: 40, backup: 1 }
  }
  // 20 条基线环境数据，其中 2 条湿度超 65% 形成超限告警
  for (let i = 0; i < 20; i++) {
    const day = 20 + Math.floor(i / 2)
    const over = i === 16 || i === 17
    state.envData.push({
      id: 20 - i,
      granary_id: (i % 3) + 1,
      temperature: Number((17.2 + (i % 7) * 0.55).toFixed(1)),
      humidity: Number((over ? 66 + (i - 16) * 0.8 : 58 + (i % 9) * 0.7).toFixed(1)),
      pest_level: ['none', 'low', 'medium', 'none'][i % 4],
      recorded_at: `2026-11-${day} 0${(i % 8) + 1}:00:00`
    })
  }
  return state
}

export function createDemoApi() {
  let state = baseState()
  try {
    const saved = JSON.parse(fs.readFileSync(STATE_FILE, 'utf8'))
    if (saved && Array.isArray(saved.granaries) && Array.isArray(saved.users)) state = saved
  } catch (e) { /* 首次启动，用基线 */ }
  // 兼容旧状态文件：供应链溯源字段后加，缺失时补空数组
  if (!Array.isArray(state.supplyTraces)) state.supplyTraces = []
  const persist = () => {
    try { fs.writeFileSync(STATE_FILE, JSON.stringify(state)) } catch (e) { /* 只读沙箱则退化为进程内 */ }
  }

  const granary = (id) => state.granaries.find((g) => Number(g.id) === Number(id))
  const typeExists = (name) => state.grainTypes.some((t) => t.grain_type_name === name)
  const invRow = (gid, type) => state.inventory.find((r) => Number(r.granary_id) === Number(gid) && r.grain_type === type)
  const isAlarm = (r) => Number(r.temperature) > 26 || Number(r.humidity) > 65

  function warnings() {
    return state.inventory
      .filter((r) => Number(r.min_quantity) > 0 && Number(r.quantity) < Number(r.min_quantity))
      .map((r) => {
        const g = granary(r.granary_id) || {}
        return {
          granary_id: r.granary_id, granary_code: g.granary_code || '-', granary_name: g.name || '-',
          grain_type: r.grain_type, quantity: r.quantity, min_quantity: r.min_quantity,
          shortage: Number((Number(r.min_quantity) - Number(r.quantity)).toFixed(2)),
          warning_type: '库存低于阈值'
        }
      })
  }

  function summary() {
    const w = warnings()
    const alarms = state.envData.filter(isAlarm)
    const trend = [...state.envData]
      .sort((a, b) => String(b.recorded_at).localeCompare(String(a.recorded_at)))
      .slice(0, 10)
      .map((r) => ({ recorded_at: r.recorded_at, temperature: r.temperature, humidity: r.humidity }))
    return {
      granary_count: state.granaries.length,
      inventory_total: Number(state.inventory.reduce((s, r) => s + Number(r.quantity), 0).toFixed(2)),
      env_record_count: state.envData.length,
      env_trend: trend,
      backup_count: state.backups.length,
      warning_count: w.length,
      env_alarm_count: alarms.length,
      temperature_max: 26,
      humidity_max: 65
    }
  }

  function currentUser(token) {
    const uid = verify(token)
    const u = uid && state.users.find((x) => x.id === uid)
    return u && u.status === 1 ? u : null
  }

  function addInventory(gid, type, delta) {
    let row = invRow(gid, type)
    if (!row) {
      row = { id: state.seq.inventory++, granary_id: Number(gid), grain_type: type, quantity: 0, min_quantity: 0, updated_at: TS() }
      state.inventory.push(row)
    }
    row.quantity = Number((Number(row.quantity) + delta).toFixed(2))
    row.updated_at = TS()
    return row
  }

  // ---- 湖北粮食供应链（与 Spring Boot SupplyService 同数据、同契约） ----
  const S = HUBEI_SUPPLY
  const supplyKpi = () => {
    const annual = S.province_annual
    const latest = annual[annual.length - 1]
    const v = S.province_by_variety_2024
    const c = S.derived_concentration_2024
    const p = S.procurement_2024
    return {
      latest_year: latest.year, grain_output: latest.grain_output, grain_output_yoy: latest.yoy_pct,
      rice_output: v.rice, rice_share_pct: v.rice_share_pct,
      top6_sum: c.top6_sum, top6_share_pct: c.share_pct,
      procurement_100m_jin: p.cumulative_mid_late_rice_100m_jin,
      procurement_yoy: p.yoy_increase_100m_jin, procurement_forecast: p.full_year_forecast_100m_jin
    }
  }
  const supplyChain = () => {
    const origins = S.city_output_2024.map((c) => c.city + ' ' + c.grain_output).join(' / ')
    const p = S.procurement_2024
    const log = S.logistics[S.logistics.length - 1]
    const node = (step, label, title, text, core) => ({ step, label, title, text, core })
    return [
      node(1, '上游产地', '六大主产市州', origins + ' 万吨（2024 年各市州统计公报）', false),
      node(2, '收购与仓容', '中晚稻收购', '全省准备仓容 ' + p.prepared_capacity_100m_jin + ' 亿斤；最低收购价 '
        + p.min_purchase_price_yuan_per_jin + ' 元/斤；国标三等及以上 ' + p.grade3_or_above_pct + '%', false),
      node(3, '本仓库存', '现有系统核心', '入库单关联来源市州、品种、等级与收购价；温湿度 26℃ / 65% 阈值预警', true),
      node(4, '加工与外销', '大米加工 / 鄂粮外销', '粮食交易大会达成合作 ' + p.grain_trade_fair_cooperations
        + ' 项；港口吞吐 ' + log.port_throughput_100m_t + ' 亿吨', false)
    ]
  }
  const supplyTrace = () => state.inbound.map((o) => {
    const t = state.supplyTraces.find((x) => x.order_no === o.order_no)
    const g = state.granaries.find((x) => Number(x.id) === Number(o.granary_id))
    return {
      order_no: o.order_no, granary_id: o.granary_id, granary_name: g ? g.name : String(o.granary_id),
      grain_type: o.grain_type, quantity: o.quantity,
      origin_city: t ? t.origin_city : '', grade: t ? t.grade : '',
      purchase_price: t ? t.purchase_price : '', destination: t ? t.destination : '',
      created_at: o.created_at, traced: !!t
    }
  })
  const csvCell = (v) => {
    const s = v == null ? '' : String(v)
    return /[",\n]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s
  }
  const supplyCsv = () => {
    const L = []
    L.push('湖北粮食供应链真实数据导出')
    L.push('数据来源,湖北省统计局历年统计公报 / 国家统计局湖北调查总队 / 湖北省粮食局 / 武汉国家粮食交易中心')
    L.push('')
    L.push('一、全省粮食产量年度序列')
    L.push('年份,粮食产量(万吨),同比(%),播种面积(千公顷)')
    S.province_annual.forEach((r) => L.push([r.year, r.grain_output, r.yoy_pct, r.sown_area_kha].join(',')))
    L.push('')
    L.push('二、2024 年六大主产市州产量')
    L.push('市州,粮食产量(万吨),同比(%),播种面积(千公顷)')
    S.city_output_2024.forEach((r) => L.push([r.city, r.grain_output, r.yoy_pct, r.sown_area_kha].join(',')))
    L.push('')
    L.push('三、本仓批次溯源')
    L.push('单据号,粮仓,品种,数量(吨),来源市州,等级,收购价,去向,登记时间')
    supplyTrace().forEach((r) => L.push([r.order_no, r.granary_name, r.grain_type, r.quantity,
      r.origin_city, r.grade, r.purchase_price, r.destination, r.created_at].map(csvCell).join(',')))
    L.push('')
    L.push('四、数据来源清单')
    L.push('编号,发布机构,标题,发布日期,URL')
    S.sources.forEach((r) => L.push([r.id, r.org, r.title, r.date, r.url].map(csvCell).join(',')))
    return '\uFEFF' + L.join('\r\n') + '\r\n'
  }
  const supplyOverview = () => ({
    meta: S.meta, kpi: supplyKpi(), chain: supplyChain(),
    province_annual: S.province_annual,
    province_by_variety_2024: S.province_by_variety_2024,
    province_by_variety_2025: S.province_by_variety_2025,
    province_sown_area_by_variety_2024: S.province_sown_area_by_variety_2024,
    province_by_season_2024: S.province_by_season_2024,
    city_output_2024: S.city_output_2024,
    city_annual_xiaogan: S.city_annual_xiaogan,
    derived_concentration_2024: S.derived_concentration_2024,
    procurement_2024: S.procurement_2024,
    price_monitor_2024_03: S.price_monitor_2024_03,
    reserve_trades: S.reserve_trades,
    purchase_field_survey_2024_09: S.purchase_field_survey_2024_09,
    logistics: S.logistics, sources: S.sources, trace: supplyTrace()
  })

  function handleInner(method, pathname, query, body, token) {
    const b = body || {}
    const parts = pathname.split('/').filter(Boolean)
    const p = '/' + parts.slice(1).join('/')

    // ---- 登录 / 登出 ----
    if (p === '/auth/login' && method === 'POST') {
      const u = state.users.find((x) => x.username === b.username)
      if (!u || u.password !== String(b.password || '')) return fail(400, '用户名或密码错误')
      if (u.status !== 1) return fail(400, '账号已停用')
      return ok({ token: sign(u.id), user: publicUser(u) })
    }
    if (p === '/auth/logout' && method === 'POST') return ok(null)

    const me = currentUser(token)
    if (!me) return fail(401, '未登录或登录已过期')
    const write = method !== 'GET'
    if (write && me.role_code !== 'admin') return fail(403, '无权限执行该操作')

    // 演示环境复位：把状态恢复到基线，方便汇报前重来一遍
    if (p === '/demo/reset' && method === 'POST') {
      state = baseState()
      return ok({ reset: true })
    }

    if (p === '/roles') return ok([
      { role_id: 1, role_code: 'admin', role_name: '管理员' },
      { role_id: 2, role_code: 'keeper', role_name: '仓管员' }
    ])

    // ---- 用户与备份 ----
    if (p === '/users' && method === 'GET') return ok(state.users.map(publicUser))
    if (p === '/users' && method === 'POST') {
      if (!b.username) return fail(400, '用户名不能为空')
      if (state.users.some((u) => u.username === b.username)) return fail(400, '用户名已存在')
      const u = {
        id: state.seq.user++, username: b.username, real_name: b.real_name || b.username,
        role_code: b.role_code === 'admin' ? 'admin' : 'keeper', status: 1,
        password: String(b.password || '123456'), created_at: TS()
      }
      state.users.push(u)
      return ok(publicUser(u))
    }
    let m = p.match(/^\/users\/(\d+)$/)
    if (m) {
      const u = state.users.find((x) => x.id === Number(m[1]))
      if (!u) return fail(404, '用户不存在')
      if (method === 'PUT') {
        if (b.status !== undefined) u.status = num(b.status, u.status)
        if (b.password !== undefined) {
          if (String(b.password).length < 6) return fail(400, '新密码至少 6 位')
          u.password = String(b.password)
        }
        return ok(publicUser(u))
      }
      if (method === 'DELETE') { u.status = 0; return ok(null) }
    }
    if (p === '/backup/logs' && method === 'GET') return ok(state.backups)
    if (p === '/backup' && method === 'POST') {
      const item = {
        id: state.seq.backup++, file_path: `backup/backup-${Date.now()}.sql`,
        size: 18432 + state.backups.length * 137, operator_id: me.id, created_at: TS()
      }
      state.backups.unshift(item)
      return ok(item)
    }

    // ---- 粮仓台账 ----
    if (p === '/granaries' && method === 'GET') {
      const kw = (query.get('keyword') || '').trim()
      return ok(state.granaries.filter((g) => !kw || g.granary_code.includes(kw) || g.name.includes(kw)))
    }
    if (p === '/granaries' && method === 'POST') {
      if (!b.granary_code || !b.name) return fail(400, '粮仓编号与名称不能为空')
      if (state.granaries.some((g) => g.granary_code === b.granary_code)) return fail(400, '粮仓编号已存在')
      const g = {
        id: state.seq.granary++, granary_code: b.granary_code, name: b.name,
        address: b.address || '', capacity: num(b.capacity), keeper_id: num(b.keeper_id, 2),
        created_at: TS()
      }
      state.granaries.push(g)
      return ok(g)
    }
    m = p.match(/^\/granaries\/(\d+)$/)
    if (m) {
      const g = granary(m[1])
      if (!g) return fail(404, '粮仓不存在')
      if (method === 'PUT') {
        Object.assign(g, {
          granary_code: b.granary_code ?? g.granary_code, name: b.name ?? g.name,
          address: b.address ?? g.address, capacity: b.capacity !== undefined ? num(b.capacity) : g.capacity,
          keeper_id: b.keeper_id !== undefined ? num(b.keeper_id) : g.keeper_id
        })
        return ok(g)
      }
      if (method === 'DELETE') {
        if (state.inventory.some((r) => Number(r.granary_id) === g.id && Number(r.quantity) > 0))
          return fail(400, '该粮仓尚有库存，禁止删除')
        state.granaries = state.granaries.filter((x) => x.id !== g.id)
        return ok(null)
      }
    }

    // ---- 品种管理 ----
    if (p === '/grain-types' && method === 'GET') return ok(state.grainTypes)
    if (p === '/grain-types' && method === 'POST') {
      if (!b.grain_type_name) return fail(400, '品种名称不能为空')
      const t = { id: state.seq.grainType++, grain_type_name: b.grain_type_name, created_at: TS() }
      state.grainTypes.push(t)
      return ok(t)
    }
    m = p.match(/^\/grain-types\/(\d+)$/)
    if (m && method === 'PUT') {
      const t = state.grainTypes.find((x) => x.id === Number(m[1]))
      if (!t) return fail(404, '品种不存在')
      if (b.grain_type_name) {
        const old = t.grain_type_name
        t.grain_type_name = b.grain_type_name
        state.inventory.forEach((r) => { if (r.grain_type === old) r.grain_type = t.grain_type_name })
      }
      return ok(t)
    }

    // ---- 出入库 ----
    function filterOrders(list) {
      const gid = query.get('granary_id'), gt = query.get('grain_type')
      const sd = query.get('start_date'), ed = query.get('end_date')
      return list.filter((o) => {
        if (gid && Number(o.granary_id) !== Number(gid)) return false
        if (gt && o.grain_type !== gt) return false
        const day = String(o.created_at).slice(0, 10)
        if (sd && day < sd) return false
        if (ed && day > ed) return false
        return true
      })
    }
    if (p === '/inbound' && method === 'GET') return ok(filterOrders(state.inbound))
    if (p === '/inbound' && method === 'POST') {
      if (!granary(b.granary_id)) return fail(400, '粮仓不存在')
      if (!typeExists(b.grain_type)) return fail(400, '粮食品种不存在')
      const q = num(b.quantity)
      if (!(q > 0)) return fail(400, '入库数量必须大于 0')
      const o = {
        id: state.seq.inbound++, order_no: 'IN-' + Date.now().toString().slice(-10) + String(state.seq.inbound).padStart(2, '0'),
        granary_id: Number(b.granary_id), grain_type: b.grain_type, quantity: q,
        operator_id: me.id, created_at: TS()
      }
      state.inbound.unshift(o)
      addInventory(o.granary_id, o.grain_type, q)
      return ok(o)
    }
    if (p === '/outbound' && method === 'GET') return ok(filterOrders(state.outbound))
    if (p === '/outbound' && method === 'POST') {
      if (!granary(b.granary_id)) return fail(400, '粮仓不存在')
      if (!typeExists(b.grain_type)) return fail(400, '粮食品种不存在')
      const q = num(b.quantity)
      if (!(q > 0)) return fail(400, '出库数量必须大于 0')
      const row = invRow(b.granary_id, b.grain_type)
      const available = row ? Number(row.quantity) : 0
      if (q > available) return fail(400, '库存不足，当前库存 ' + available + ' 吨')
      const o = {
        id: state.seq.outbound++, order_no: 'OUT-' + Date.now().toString().slice(-10) + String(state.seq.outbound).padStart(2, '0'),
        granary_id: Number(b.granary_id), grain_type: b.grain_type, quantity: q,
        operator_id: me.id, created_at: TS()
      }
      state.outbound.unshift(o)
      addInventory(o.granary_id, o.grain_type, -q)
      return ok(o)
    }

    // ---- 库存与预警 ----
    if (p === '/inventory' && method === 'GET') return ok(state.inventory)
    m = p.match(/^\/inventory\/(\d+)$/)
    if (m && method === 'GET') return ok(state.inventory.filter((r) => Number(r.granary_id) === Number(m[1])))
    if (p === '/inventory/threshold' && method === 'PUT') {
      if (!granary(b.granary_id)) return fail(400, '粮仓不存在')
      if (!typeExists(b.grain_type)) return fail(400, '粮食品种不存在')
      addInventory(b.granary_id, b.grain_type, 0).min_quantity = num(b.min_quantity)
      return ok(null)
    }
    if (p === '/warnings' && method === 'GET') return ok(warnings())

    // ---- 环境数据 ----
    function envFilter() {
      const gid = query.get('granary_id'), sd = query.get('start_date'), ed = query.get('end_date')
      return state.envData.filter((r) => {
        if (gid && Number(r.granary_id) !== Number(gid)) return false
        const day = String(r.recorded_at).slice(0, 10)
        if (sd && day < sd) return false
        if (ed && day > ed) return false
        return true
      }).sort((a, b2) => String(b2.recorded_at).localeCompare(String(a.recorded_at)))
    }
    if (p === '/env-data' && method === 'GET') return ok(envFilter())
    if (p === '/env-data/alarms' && method === 'GET') return ok(state.envData.filter(isAlarm))
    function oneEnv(raw) {
      if (!granary(raw.granary_id)) return { error: '粮仓不存在' }
      if (!raw.recorded_at || !/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(String(raw.recorded_at)))
        return { error: '记录时间格式须为 yyyy-MM-dd HH:mm:ss' }
      if (!['none', 'low', 'medium', 'high'].includes(raw.pest_level)) return { error: '虫害等级不合法' }
      const r = {
        id: state.seq.env++, granary_id: Number(raw.granary_id),
        temperature: num(raw.temperature), humidity: num(raw.humidity),
        pest_level: raw.pest_level, recorded_at: String(raw.recorded_at).replace('T', ' ')
      }
      state.envData.push(r)
      return { row: r }
    }
    if (p === '/env-data' && method === 'POST') {
      const r = oneEnv(b)
      if (r.error) return fail(400, r.error)
      return ok(r.row)
    }
    if (p === '/env-data/batch' && method === 'POST') {
      const list = Array.isArray(b) ? b : []
      if (!list.length) return fail(400, '请先填写要导入的数据')
      if (list.length > 20) return fail(400, '单次批量导入最多 20 条')
      let success = 0
      const failed = []
      list.forEach((raw, i) => {
        const r = oneEnv(raw)
        if (r.error) failed.push({ index: i + 1, granary_id: raw.granary_id, recorded_at: raw.recorded_at || '—', reason: r.error })
        else success++
      })
      return ok({ success_count: success, failed_count: failed.length, failed_details: failed })
    }

    // ---- 湖北粮食供应链 · 真实公开数据 ----
    if (p === '/supply/overview' && method === 'GET') return ok(supplyOverview())
    if (p === '/supply/kpi' && method === 'GET') return ok(supplyKpi())
    if (p === '/supply/chain' && method === 'GET') return ok(supplyChain())
    if (p === '/supply/annual' && method === 'GET') return ok(S.province_annual)
    if (p === '/supply/cities' && method === 'GET') return ok(S.city_output_2024)
    if (p === '/supply/varieties' && method === 'GET') return ok(Number(query.get('year')) === 2025 ? S.province_by_variety_2025 : S.province_by_variety_2024)
    if (p === '/supply/procurement' && method === 'GET') return ok(S.procurement_2024)
    if (p === '/supply/prices' && method === 'GET') return ok(S.price_monitor_2024_03)
    if (p === '/supply/trades' && method === 'GET') return ok(S.reserve_trades)
    if (p === '/supply/logistics' && method === 'GET') return ok(S.logistics)
    if (p === '/supply/sources' && method === 'GET') return ok(S.sources)
    if (p === '/supply/trace' && method === 'GET') return ok(supplyTrace())
    if (p === '/supply/trace' && method === 'POST') {
      const orderNo = String(b.order_no || '')
      if (!orderNo) return fail(400, '单据号不能为空')
      if (!state.inbound.some((o) => o.order_no === orderNo)) return fail(400, '入库单不存在：' + orderNo)
      const row = {
        order_no: orderNo, origin_city: String(b.origin_city || ''), grade: String(b.grade || ''),
        purchase_price: b.purchase_price == null ? '' : String(b.purchase_price),
        destination: String(b.destination || '')
      }
      const i = state.supplyTraces.findIndex((x) => x.order_no === orderNo)
      if (i >= 0) state.supplyTraces[i] = row
      else state.supplyTraces.push(row)
      return ok(row)
    }
    if (p === '/supply/export' && method === 'GET') return { csv: supplyCsv() }

    // ---- 看板 ----
    if (p === '/dashboard/summary' && method === 'GET') return ok(summary())
    if (p === '/dashboard/export' && method === 'GET') {
      const s = summary()
      const rows = [
        ['指标', '数值'],
        ['粮仓数量', s.granary_count], ['库存总量(吨)', s.inventory_total],
        ['库存预警', s.warning_count], ['温湿度超限告警', s.env_alarm_count],
        ['环境记录', s.env_record_count], ['备份次数', s.backup_count],
        ['温度阈值(℃)', s.temperature_max], ['湿度阈值(%RH)', s.humidity_max]
      ]
      return { csv: '\uFEFF' + rows.map((r) => r.join(',')).join('\n') }
    }

    return fail(404, '接口不存在: ' + p)
  }

  function handle(method, pathname, query, body, token) {
    const out = handleInner(method, pathname, query, body, token)
    if (method !== 'GET' && out && out.code === 200) persist()
    return out
  }

  return { handle }
}
