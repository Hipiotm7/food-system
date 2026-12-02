<template>
  <div>
    <div class="page-head">
      <div>
        <h2>首页看板</h2>
        <div class="desc">一期全链路数据总览 · 演示数据已预置，可直接采集原型截图</div>
      </div>
      <button class="primary" @click="exportCsv">导出统计报表 CSV</button>
    </div>
    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <div class="grid grid-4">
      <div class="stat"><div class="label">粮仓数量</div><div class="value">{{ s.granary_count ?? 0 }}</div><div class="hint">基础资料 · P2 范曦蓓</div></div>
      <div class="stat"><div class="label">库存总量（吨）</div><div class="value">{{ s.inventory_total ?? 0 }}</div><div class="hint">出入库联动 · P3 阮宇翔</div></div>
      <div class="stat" :class="{danger: s.warning_count > 0}"><div class="label">库存预警</div><div class="value">{{ s.warning_count ?? 0 }}</div><div class="hint">低于阈值自动触发</div></div>
      <div class="stat" :class="{warn: s.env_alarm_count > 0}"><div class="label">温湿度超限告警</div><div class="value">{{ s.env_alarm_count ?? 0 }}</div><div class="hint">加分功能 G-01 · P4 柳萤</div></div>
    </div>

    <div class="grid grid-2" style="margin-top:16px">
      <div class="card">
        <h3>库存预警列表</h3>
        <table>
          <thead><tr><th>粮仓</th><th>品种</th><th>当前</th><th>阈值</th><th>缺口</th></tr></thead>
          <tbody>
            <tr v-for="(w,i) in warnings" :key="i">
              <td>{{ w.granary_name }}</td><td>{{ w.grain_type }}</td>
              <td>{{ w.quantity }}</td><td>{{ w.min_quantity }}</td>
              <td><span class="tag red">缺 {{ w.shortage }} 吨</span></td>
            </tr>
            <tr v-if="!warnings.length"><td colspan="5" class="empty">暂无库存预警</td></tr>
          </tbody>
        </table>
      </div>
      <div class="card">
        <h3>温湿度趋势（最近 10 条）</h3>
        <table>
          <thead><tr><th>时间</th><th>温度 ℃</th><th>湿度 %RH</th><th>状态</th></tr></thead>
          <tbody>
            <tr v-for="(t,i) in s.env_trend || []" :key="i">
              <td>{{ t.recorded_at }}</td><td>{{ t.temperature }}</td><td>{{ t.humidity }}</td>
              <td><span class="tag" :class="over(t) ? 'amber' : 'green'">{{ over(t) ? '超限' : '正常' }}</span></td>
            </tr>
            <tr v-if="!(s.env_trend || []).length"><td colspan="4" class="empty">暂无环境数据</td></tr>
          </tbody>
        </table>
        <div class="note" style="margin-top:12px">环境记录 {{ s.env_record_count ?? 0 }} 条 · 备份 {{ s.backup_count ?? 0 }} 次</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { api, downloadCsv } from '../api/index.js'

const s = ref({})
const warnings = ref([])
const err = ref('')
const ok = ref('')

// 阈值不写死：随 /dashboard/summary 一起下发（来自 application.yml 的 temperature-max / humidity-max），
// 保证趋势表的「超限/正常」与后端 env_alarm_count 同口径
function over(t) {
  const tMax = s.value.temperature_max ?? 26
  const hMax = s.value.humidity_max ?? 65
  return t.temperature > tMax || t.humidity > hMax
}

async function load() {
  try {
    s.value = await api.get('/dashboard/summary')
    warnings.value = await api.get('/warnings')
  } catch (e) { err.value = e.message }
}
async function exportCsv() {
  err.value = ''; ok.value = ''
  try {
    await downloadCsv('/dashboard/export', 'grain_shield_report.csv')
    ok.value = '统计报表已导出（加分功能 G-02）'
  } catch (e) { err.value = e.message }
}
onMounted(load)
</script>
