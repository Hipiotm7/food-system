<template>
  <div>
    <div class="page-head">
      <div>
        <h2>首页看板</h2>
      </div>
      <button class="primary" @click="exportCsv">导出统计报表 CSV</button>
    </div>
    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <div class="grid grid-4">
      <div class="stat"><div class="label">粮仓数量</div><div class="value">{{ s.granary_count ?? 0 }}</div></div>
      <div class="stat"><div class="label">库存总量（吨）</div><div class="value">{{ s.inventory_total ?? 0 }}</div></div>
      <div class="stat" :class="{danger: s.warning_count > 0}"><div class="label">库存预警</div><div class="value">{{ s.warning_count ?? 0 }}</div></div>
      <div class="stat" :class="{warn: s.env_alarm_count > 0}"><div class="label">温湿度超限告警</div><div class="value">{{ s.env_alarm_count ?? 0 }}</div></div>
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
        <h3>温湿度趋势（最近 10 条）· 阈值 {{ tMax }}℃ / {{ hMax }}%RH</h3>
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
import { ref, computed, onMounted } from 'vue'
import { api, downloadCsv } from '../api/index.js'

const s = ref({})
const warnings = ref([])
const err = ref('')
const ok = ref('')

// 超限判定与后端告警、env_alarm_count 同源：后端下发什么阈值就按什么判定，
// 仅在接口暂未返回时兜底 26/65，页面不再另写死一套数字。
const tMax = computed(() => s.value.temperature_max ?? 26)
const hMax = computed(() => s.value.humidity_max ?? 65)
function over(t) {
  return Number(t.temperature) > tMax.value || Number(t.humidity) > hMax.value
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
    ok.value = '统计报表已导出'
  } catch (e) { err.value = e.message }
}
onMounted(load)
</script>
