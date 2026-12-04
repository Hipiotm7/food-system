<template>
  <div>
    <div class="hero-banner">
      <div class="hero-left">
        <div class="hero-mark">
          <svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg">
            <path d="M12 21V6" stroke="#3F7D4E" stroke-width="1.6" stroke-linecap="round" fill="none"/>
            <ellipse cx="12" cy="3.6" rx="1.7" ry="2.5" fill="#3F7D4E"/>
            <ellipse cx="8.6" cy="7.6" rx="1.7" ry="2.4" fill="#3F7D4E"/>
            <ellipse cx="15.4" cy="7.6" rx="1.7" ry="2.4" fill="#3F7D4E"/>
            <ellipse cx="8.6" cy="12.1" rx="1.7" ry="2.4" fill="#3F7D4E"/>
            <ellipse cx="15.4" cy="12.1" rx="1.7" ry="2.4" fill="#3F7D4E"/>
            <ellipse cx="8.6" cy="16.6" rx="1.7" ry="2.4" fill="#3F7D4E"/>
            <ellipse cx="15.4" cy="16.6" rx="1.7" ry="2.4" fill="#3F7D4E"/>
          </svg>
        </div>
        <div>
          <div class="hero-title">湖北粮食供应链</div>
          <div class="hero-sub">以仓储为核心 · 向上追溯产地与收购，向下衔接加工与外销</div>
        </div>
      </div>
      <div class="hero-right">
        <span class="hero-badge">真实数据快照 · 截至 {{ k.latest_year }} 年公报</span>
        <button class="primary" @click="exportCsv">导出分析 CSV</button>
      </div>
    </div>

    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <!-- 数据来源徽标 -->
    <div class="sup-src-line">
      <span v-for="(s, i) in sourceChips" :key="i" class="sup-src-chip">{{ s }}</span>
    </div>

    <!-- 四张指标卡：全部由 /api/supply/kpi 派生 -->
    <div class="grid grid-4">
      <div class="stat">
        <div class="label">{{ k.latest_year }} 全省粮食产量</div>
        <div class="value">{{ k.grain_output }}<span class="stat-unit">万吨</span></div>
        <div class="stat-bar"></div>
        <div class="stat-foot">同比 +{{ k.grain_output_yoy }}% · 连续 12 年超 500 亿斤</div>
      </div>
      <div class="stat">
        <div class="label">稻谷占粮食总产</div>
        <div class="value">{{ k.rice_share_pct }}<span class="stat-unit">%</span></div>
        <div class="stat-bar"></div>
        <div class="stat-foot">{{ k.rice_output }} 万吨 · 典型稻作区</div>
      </div>
      <div class="stat">
        <div class="label">六大主产市州集中度</div>
        <div class="value">{{ k.top6_share_pct }}<span class="stat-unit">%</span></div>
        <div class="stat-bar"></div>
        <div class="stat-foot">襄荆荆黄孝随合计 {{ k.top6_sum }} 万吨</div>
      </div>
      <div class="stat">
        <div class="label">2024 中晚稻累计收购</div>
        <div class="value">{{ k.procurement_100m_jin }}<span class="stat-unit">亿斤</span></div>
        <div class="stat-bar"></div>
        <div class="stat-foot">同比 +{{ k.procurement_yoy }} 亿斤 · 全年预计 {{ k.procurement_forecast }} 亿斤</div>
      </div>
    </div>

    <!-- 四段链路 -->
    <div class="card sup-card" style="margin-top:16px">
      <h3>供应链链路 · 从田间到粮仓到外销</h3>
      <div class="sup-desc">绿色节点为现有仓库系统承载环节；每一段数据均来自官方公开统计</div>
      <div class="sup-chain">
        <div v-for="(n, i) in chain" :key="i" class="sup-node" :class="{core: n.core}">
          <div class="sup-step">{{ String(n.step).padStart(2, '0') }} · {{ n.label }}</div>
          <div class="sup-node-title">{{ n.title }}</div>
          <div class="sup-node-text">{{ n.text }}</div>
          <span v-if="n.core" class="sup-core-tag">现有系统核心</span>
        </div>
      </div>
    </div>

    <!-- 图表区：折线 + 分品种 -->
    <div class="sup-grid-32" style="margin-top:16px">
      <div class="card sup-card">
        <h3>全省粮食产量趋势（{{ annualYears }}）</h3>
        <div class="sup-desc">单位：万吨 · 数据源：历年湖北省国民经济和社会发展统计公报</div>
        <svg class="sup-svg" viewBox="0 0 620 210" preserveAspectRatio="xMidYMid meet">
          <line v-for="(y, i) in gridLines" :key="'g'+i" x1="46" :y1="y" x2="600" :y2="y" stroke="#E7EDE2"/>
          <line x1="46" y1="175" x2="600" y2="175" stroke="#D8E2D2"/>
          <text v-for="(t, i) in gridLabels" :key="'t'+i" x="8" :y="gridLines[i] + 4" font-size="10" fill="#6B7A6B">{{ t }}</text>
          <polygon :points="areaPoints" fill="#3F7D4E" opacity="0.08"/>
          <polyline :points="linePoints" fill="none" stroke="#3F7D4E" stroke-width="2.5" stroke-linejoin="round"/>
          <circle v-for="(p, i) in points" :key="'c'+i" :cx="p.x" :cy="p.y" r="4" fill="#3F7D4E"/>
          <text v-for="(p, i) in points" :key="'v'+i" :x="p.x" :y="p.y - 9" font-size="10.5"
                fill="#1E3326" font-weight="600" text-anchor="middle">{{ p.value }}</text>
          <text v-for="(p, i) in points" :key="'y'+i" :x="p.x" y="196" font-size="11"
                fill="#6B7A6B" text-anchor="middle">{{ p.year }}</text>
        </svg>
        <div class="sup-legend"><span><i></i>全省粮食总产量</span><span>2022 小幅回落，2023 起重回增产通道</span></div>
      </div>

      <div class="card sup-card">
        <h3>2024 分品种产量结构</h3>
        <div class="sup-desc">稻谷主导，与「鱼米之乡」粮源结构一致</div>
        <div class="sup-bars">
          <div v-for="(b, i) in varietyBars" :key="i" class="sup-bar-row">
            <span class="sup-bar-nm">{{ b.name }}</span>
            <div class="sup-bar-track"><div class="sup-bar-fill" :style="{width: b.pct + '%'}"></div></div>
            <span class="sup-bar-v">{{ b.value }}</span>
          </div>
        </div>
        <div class="sup-note">合计 {{ v.grain_total }} 万吨；谷物 {{ v.cereal_total }} 万吨。稻谷占比 {{ v.rice_share_pct }}%，决定了本仓以籼稻收储为主的品种配置。</div>
      </div>
    </div>

    <!-- 市州 + 价格传导 -->
    <div class="grid grid-2" style="margin-top:16px">
      <div class="card sup-card">
        <h3>六大主产市州 · 2024 粮食产量</h3>
        <div class="sup-desc">单位：万吨 · 各市州 2024 年统计公报</div>
        <div class="sup-bars">
          <div v-for="(c, i) in cityBars" :key="i" class="sup-bar-row">
            <span class="sup-bar-nm">{{ c.city }}</span>
            <div class="sup-bar-track"><div class="sup-bar-fill" :style="{width: c.pct + '%'}"></div></div>
            <span class="sup-bar-v">{{ c.grain_output }}</span>
          </div>
        </div>
        <div class="sup-note">六市合计 {{ conc.top6_sum }} 万吨，占全省 {{ conc.share_pct }}%（按各市州公报加总）。襄阳小麦、玉米产量全省第一；荆门总产增量全省第一。</div>
      </div>

      <div class="card sup-card">
        <h3>价格传导 · 原粮 → 成品 → 零售</h3>
        <div class="sup-desc">湖北省粮食局 {{ price.as_of }} 粮油市场平均价格监测</div>
        <table>
          <thead><tr><th>环节</th><th>品种</th><th style="text-align:right">价格</th><th>单位</th></tr></thead>
          <tbody>
            <tr v-for="(r, i) in priceRows" :key="i">
              <td><span class="tag" :class="r.cls">{{ r.stage }}</span></td>
              <td>{{ r.name }}</td><td style="text-align:right">{{ r.value }}</td><td>{{ r.unit }}</td>
            </tr>
            <tr v-if="!priceRows.length"><td colspan="4" class="empty">暂无价格数据</td></tr>
          </tbody>
        </table>
        <div class="sup-note">同一品种由原粮到成品存在加工与流通增值，可用于解释「为什么仓库要分品种、分等级核算」。</div>
      </div>
    </div>

    <!-- 下游流转单据 -->
    <div class="card sup-card" style="margin-top:16px">
      <h3>下游流转 · 地方储备粮交易（武汉国家粮食交易中心）</h3>
      <div class="sup-desc">真实成交记录，可作为「出库 / 调拨」业务单据的外部参照</div>
      <table>
        <thead><tr><th>周期</th><th>成交总量</th><th>成交比率</th><th>2024 中晚籼稻采购</th><th>采购均价</th><th>状态</th></tr></thead>
        <tbody>
          <tr v-for="(t, i) in trades" :key="i">
            <td>{{ t.week }}</td>
            <td>{{ fmtNum(t.deal_ton) }} 吨</td>
            <td>{{ t.deal_rate_pct }}%</td>
            <td>{{ t.purchase_2024_mid_late_rice_ton ? fmtNum(t.purchase_2024_mid_late_rice_ton) + ' 吨' : (t.plan_ton ? '—' : '—') }}</td>
            <td>{{ t.purchase_avg_price ? t.purchase_avg_price + ' 元/吨' : (t.purchase_2024_mid_late_rice_avg ? t.purchase_2024_mid_late_rice_avg + ' 元/吨' : '—') }}</td>
            <td><span class="tag green">{{ t.purchase_deal_rate_pct === 100 ? '100% 成交' : '已成交' }}</span></td>
          </tr>
          <tr v-if="!trades.length"><td colspan="6" class="empty">暂无流转记录</td></tr>
        </tbody>
      </table>
    </div>

    <!-- 与仓库打通：本仓批次溯源 -->
    <div class="card sup-card" style="margin-top:16px">
      <h3>本仓批次溯源 · 产地 → 粮仓 → 去向</h3>
      <div class="sup-desc">左侧为系统内真实入库单，右侧为上游产地 / 等级 / 收购价（在「入库登记」中补充）</div>
      <table>
        <thead><tr><th>单据号</th><th>粮仓</th><th>品种</th><th>数量(吨)</th><th>来源市州</th><th>等级</th><th>收购价</th><th>去向</th><th>登记时间</th></tr></thead>
        <tbody>
          <tr v-for="(t, i) in trace" :key="i">
            <td>{{ t.order_no }}</td><td>{{ t.granary_name }}</td><td>{{ t.grain_type }}</td>
            <td>{{ t.quantity }}</td>
            <td><span v-if="t.origin_city" class="tag green">{{ t.origin_city }}</span><span v-else class="sup-muted">待补录</span></td>
            <td>{{ t.grade || '—' }}</td><td>{{ t.purchase_price || '—' }}</td>
            <td>{{ t.destination || '—' }}</td><td>{{ t.created_at }}</td>
          </tr>
          <tr v-if="!trace.length"><td colspan="9" class="empty">暂无入库记录</td></tr>
        </tbody>
      </table>
      <div class="sup-note">
        已溯源 {{ tracedCount }} / {{ trace.length }} 张入库单。在「入库登记」中填写来源市州等信息后，本表实时联动 —— 这就是外部真实数据落进已有仓储业务的位置。
      </div>
    </div>

    <!-- 数据来源清单 -->
    <div class="card sup-card" style="margin-top:16px">
      <h3>数据来源与口径 <button class="sup-toggle" @click="showSources = !showSources">{{ showSources ? '收起' : '展开逐条核对' }}</button></h3>
      <div class="sup-desc">{{ meta.principle }}</div>
      <div v-if="showSources" class="sup-sources">
        <div v-for="(s, i) in sources" :key="i" class="sup-source-row">
          <span class="sup-source-id">{{ s.id }}</span>
          <span class="sup-source-org">{{ s.org }}</span>
          <a :href="s.url" target="_blank" rel="noopener noreferrer" class="sup-source-title">{{ s.title }}</a>
          <span class="sup-source-date">{{ s.date }}</span>
        </div>
      </div>
      <div class="sup-note">
        全部为官方公开数据快照，系统内附出处 URL 与发布日期，可逐条核对；本板块不改动现有 9 个页面的业务数据。
        {{ meta.scope_note }}
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { api, downloadCsv } from '../api/index.js'

const d = ref({})
const err = ref('')
const ok = ref('')
const showSources = ref(false)

const k = computed(() => d.value.kpi || {})
const meta = computed(() => d.value.meta || {})
const chain = computed(() => d.value.chain || [])
const annual = computed(() => d.value.province_annual || [])
const v = computed(() => d.value.province_by_variety_2024 || {})
const cities = computed(() => d.value.city_output_2024 || [])
const conc = computed(() => d.value.derived_concentration_2024 || {})
const price = computed(() => d.value.price_monitor_2024_03 || {})
const trades = computed(() => d.value.reserve_trades || [])
const trace = computed(() => d.value.trace || [])
const sources = computed(() => d.value.sources || [])
const tracedCount = computed(() => trace.value.filter((t) => t.traced).length)

const sourceChips = [
  '湖北省统计局 · 历年统计公报', '国家统计局湖北调查总队', '湖北省粮食局',
  '武汉国家粮食交易中心', '襄阳 / 荆州 / 荆门 / 黄冈 / 孝感 / 随州 统计公报'
]

const fmtNum = (n) => (n == null ? '—' : Number(n).toLocaleString('zh-CN'))
const annualYears = computed(() => annual.value.length
  ? annual.value[0].year + '—' + annual.value[annual.value.length - 1].year : '—')

// 折线图：y 轴 2740→2800 映射到 175→20 px
const gridLines = [20, 65, 110, 155, 175]
const gridLabels = ['2800', '2780', '2760', '2740', '']
const points = computed(() => {
  const a = annual.value
  if (!a.length) return []
  const n = a.length
  return a.map((r, i) => ({
    x: 80 + (500 / Math.max(1, n - 1)) * i,
    y: 175 - ((Number(r.grain_output) - 2740) / 60) * 155,
    value: r.grain_output,
    year: r.year
  }))
})
const linePoints = computed(() => points.value.map((p) => `${p.x},${p.y}`).join(' '))
const areaPoints = computed(() => {
  const p = points.value
  return p.length ? `${linePoints.value} ${p[p.length - 1].x},175 ${p[0].x},175` : ''
})

const varietyBars = computed(() => {
  const max = Number(v.value.rice) || 1
  return [
    { name: '稻谷', value: v.value.rice }, { name: '小麦', value: v.value.wheat },
    { name: '玉米', value: v.value.corn }, { name: '大豆', value: v.value.soybean }
  ].map((b) => ({ ...b, pct: Math.max(1.5, (Number(b.value) / max) * 100) }))
})

const cityBars = computed(() => {
  const max = Math.max(1, ...cities.value.map((c) => Number(c.grain_output)))
  return cities.value.map((c) => ({ ...c, pct: (Number(c.grain_output) / max) * 100 }))
})

const priceRows = computed(() => {
  const p = price.value
  const raw = p.raw_grain || {}, whole = p.processed_wholesale || {}, retail = p.supermarket_retail || {}
  return [
    { stage: '原粮收购', name: '中晚籼稻', value: raw.mid_late_indica_rice, unit: '元/吨', cls: 'green' },
    { stage: '原粮收购', name: '早籼稻', value: raw.early_indica_rice, unit: '元/吨', cls: 'green' },
    { stage: '原粮收购', name: '小麦', value: raw.wheat, unit: '元/吨', cls: 'green' },
    { stage: '成品批发', name: '中晚籼米', value: whole.mid_late_indica_milled_rice, unit: '元/吨', cls: 'amber' },
    { stage: '成品批发', name: '早籼米', value: whole.early_indica_milled_rice, unit: '元/吨', cls: 'amber' },
    { stage: '超市零售', name: '中晚籼米', value: retail.mid_late_indica_milled_rice, unit: '元/百斤', cls: '' }
  ].filter((r) => r.value != null)
})

async function load() {
  try { d.value = await api.get('/supply/overview') } catch (e) { err.value = e.message }
}
async function exportCsv() {
  err.value = ''; ok.value = ''
  try {
    await downloadCsv('/supply/export', 'hubei_supply_report.csv')
    ok.value = '湖北供应链分析报表已导出'
  } catch (e) { err.value = e.message }
}
onMounted(load)
</script>

<style scoped>
.sup-card h3 { margin-bottom: 3px; }
.sup-desc { font-size: 11px; color: var(--muted); margin-bottom: 12px; line-height: 1.6; }
.sup-note { font-size: 10.5px; color: var(--muted); line-height: 1.75; margin-top: 11px; padding-top: 10px; border-top: 1px dashed var(--line); }
.sup-src-line { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 16px; }
.sup-src-chip { background: var(--head-bg); border: 1px solid var(--line); color: var(--rice-dark); font-size: 10.5px; padding: 3px 9px; border-radius: 5px; }
.stat-foot { font-size: 10.5px; color: var(--muted); margin-top: 8px; line-height: 1.5; }

.sup-chain { display: grid; grid-template-columns: repeat(4, 1fr); gap: 0; margin: 4px 0 2px; }
.sup-node { position: relative; background: var(--head-bg); border: 1px solid var(--line); border-radius: 9px; padding: 13px 13px 12px; margin-right: 19px; }
.sup-node:last-child { margin-right: 0; }
.sup-node::after { content: "›"; position: absolute; right: -15px; top: 50%; transform: translateY(-50%); font-size: 21px; color: var(--rice); font-weight: 700; }
.sup-node:last-child::after { display: none; }
.sup-node.core { background: #EAF3E6; border-color: #B9D6AE; }
.sup-step { font-size: 10px; color: var(--rice); letter-spacing: .6px; font-weight: 700; margin-bottom: 6px; }
.sup-node.core .sup-step { color: var(--rice-dark); }
.sup-node-title { font-size: 12.5px; font-weight: 700; margin-bottom: 7px; }
.sup-node-text { font-size: 10.5px; color: var(--muted); line-height: 1.65; }
.sup-core-tag { display: inline-block; background: var(--rice); color: #fff; font-size: 9.5px; padding: 2px 7px; border-radius: 4px; margin-top: 7px; }

.sup-grid-32 { display: grid; grid-template-columns: 1.15fr .85fr; gap: 16px; }
.sup-svg { display: block; width: 100%; height: auto; }
.sup-legend { display: flex; gap: 14px; flex-wrap: wrap; font-size: 10.5px; color: var(--muted); margin-top: 8px; }
.sup-legend i { display: inline-block; width: 9px; height: 9px; border-radius: 2px; margin-right: 5px; vertical-align: -1px; background: var(--rice); }

.sup-bars { margin-top: 6px; }
.sup-bar-row { display: flex; align-items: center; gap: 9px; margin: 8px 0; font-size: 11px; }
.sup-bar-nm { width: 52px; flex: 0 0 52px; }
.sup-bar-track { flex: 1; height: 15px; background: var(--head-bg); border-radius: 4px; overflow: hidden; }
.sup-bar-fill { height: 100%; border-radius: 4px; background: linear-gradient(90deg, var(--rice), var(--sprout)); transition: width .3s; }
.sup-bar-v { width: 62px; flex: 0 0 62px; text-align: right; color: var(--muted); font-variant-numeric: tabular-nums; }
.sup-muted { color: var(--muted); font-style: italic; }

.sup-toggle { background: none; border: 0; color: var(--rice); font-size: 11px; cursor: pointer; margin-left: 10px; padding: 0; }
.sup-toggle:hover { text-decoration: underline; }
.sup-sources { margin-top: 10px; }
.sup-source-row { display: flex; align-items: center; gap: 10px; padding: 6px 4px; border-bottom: 1px solid #EEF2E9; font-size: 11px; }
.sup-source-row:last-child { border-bottom: 0; }
.sup-source-id { flex: 0 0 30px; color: var(--rice-dark); font-weight: 700; }
.sup-source-org { flex: 0 0 190px; color: var(--muted); }
.sup-source-title { flex: 1; color: var(--rice); text-decoration: none; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.sup-source-title:hover { text-decoration: underline; }
.sup-source-date { flex: 0 0 84px; color: var(--muted); text-align: right; }

@media (max-width: 900px) {
  .sup-grid-32 { grid-template-columns: 1fr; }
  .sup-chain { grid-template-columns: 1fr 1fr; gap: 10px; }
  .sup-node { margin-right: 0; }
  .sup-node::after { display: none; }
}
@media (max-width: 620px) {
  .sup-chain { grid-template-columns: 1fr; }
  .sup-source-row { flex-wrap: wrap; gap: 4px 8px; }
  .sup-source-org { flex-basis: auto; }
  .sup-source-title { flex-basis: 100%; white-space: normal; }
  .sup-source-date { flex-basis: 100%; text-align: left; }
}
</style>
