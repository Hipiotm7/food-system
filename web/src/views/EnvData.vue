<template>
  <div class="env-page">
    <header class="hero">
      <div class="hero-main">
        <h1>环境数据管理</h1>
      </div>
      <div class="hero-tags">
        <span class="tag" :class="{ 'tag-danger': alarms.length > 0 }">告警 {{ alarms.length }} 条</span>
      </div>
    </header>

    <div class="layout">
      <section class="card">
        <div class="card-head">
          <h2>环境数据录入</h2>
          <span class="hint">单条录入</span>
        </div>

        <form class="form" @submit.prevent="submitForm">
          <label class="field">
            <span>粮仓 <i class="req">*</i></span>
            <select v-model="form.granary_id">
              <option disabled value="">请选择粮仓</option>
              <option v-for="item in granaries" :key="item.id" :value="item.id">
                {{ item.granary_code }} · {{ item.name }}
              </option>
            </select>
          </label>

          <div class="field-row">
            <label class="field">
              <span>温度（℃）<i class="req">*</i></span>
              <input v-model="form.temperature" type="number" step="0.1" placeholder="例如 26.5" />
            </label>
            <label class="field">
              <span>湿度（%）<i class="req">*</i></span>
              <input v-model="form.humidity" type="number" step="0.1" placeholder="例如 62" />
            </label>
          </div>

          <div class="field-row">
            <label class="field">
              <span>虫害等级 <i class="req">*</i></span>
              <select v-model="form.pest_level">
                <option value="none">none · 无虫害</option>
                <option value="low">low · 轻微</option>
                <option value="medium">medium · 中度</option>
                <option value="high">high · 严重</option>
              </select>
            </label>
            <label class="field">
              <span>记录时间 <i class="req">*</i></span>
              <input v-model="form.recorded_at" type="datetime-local" step="60" />
            </label>
          </div>

          <p v-if="formError" class="form-error">{{ formError }}</p>

          <div class="actions">
            <button class="primary" type="submit" :disabled="submitting">
              {{ submitting ? '保存中…' : '保存录入' }}
            </button>
            <button class="ghost" type="button" @click="resetForm">重置</button>
          </div>
        </form>

      </section>

      <section class="card">
        <div class="card-head">
          <h2>批量导入</h2>
          <span class="hint">单次最多 20 条</span>
        </div>
        <p class="tip">每行一条，逗号分隔：<code>granary_id,temperature,humidity,pest_level,recorded_at</code></p>
        <textarea
          v-model="batchText"
          class="batch-text"
          rows="8"
          spellcheck="false"
          placeholder="1,26.5,62,none,2026-11-30 09:00&#10;2,31.2,78,medium,2026-11-30 09:10"
        ></textarea>

        <div class="batch-meta">
          <span :class="{ danger: batchParsed.records.length > 20 }">
            已解析 {{ batchParsed.records.length }} 条
          </span>
          <div class="mini-actions">
            <button class="link" type="button" @click="fillBatchExample">填入示例</button>
            <button class="link" type="button" @click="clearBatch">清空</button>
          </div>
        </div>

        <p v-if="batchError" class="form-error">{{ batchError }}</p>
        <p v-if="batchParsed.errors.length" class="form-error">{{ batchParsed.errors[0] }}</p>

        <button class="primary wide" type="button" :disabled="batchLoading" @click="submitBatch">
          {{ batchLoading ? '导入中…' : '开始导入' }}
        </button>

        <div v-if="batchResult" class="batch-result">
          <div class="result-nums">
            <span class="ok">成功 {{ batchResult.success_count }} 条</span>
            <span class="bad">失败 {{ batchResult.failed_count }} 条</span>
          </div>
          <div v-if="batchResult.failed_details.length" class="failure-wrap">
            <table class="failure-table">
              <thead>
                <tr>
                  <th>行号</th>
                  <th>粮仓ID</th>
                  <th>记录时间</th>
                  <th>失败原因</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in batchResult.failed_details" :key="item.index">
                  <td>{{ item.index }}</td>
                  <td>{{ item.granary_id }}</td>
                  <td>{{ item.recorded_at || '—' }}</td>
                  <td>{{ item.reason }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>
    </div>

    <section class="card">
      <div class="card-head">
        <h2>数据查询</h2>
        <span class="hint">共 {{ list.length }} 条</span>
      </div>

      <div class="filters">
        <select v-model="filters.granary_id">
          <option value="">全部粮仓</option>
          <option v-for="item in granaries" :key="item.id" :value="String(item.id)">
            {{ item.granary_code }} · {{ item.name }}
          </option>
        </select>
        <input v-model="filters.start_date" type="date" />
        <input v-model="filters.end_date" type="date" />
        <button class="primary" type="button" @click="loadList">查询</button>
        <button class="ghost" type="button" @click="resetFilters">重置</button>
      </div>

      <div v-if="loading" class="empty">加载中…</div>
      <div v-else-if="!list.length" class="empty">暂无环境数据，请先录入或批量导入</div>
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>记录时间</th>
              <th>粮仓</th>
              <th>温度</th>
              <th>湿度</th>
              <th>虫害等级</th>
              <th>状态</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in list" :key="row.id">
              <td class="mono">{{ formatDateTime(row.recorded_at) }}</td>
              <td>{{ granaryName(row.granary_id) }}</td>
              <td>{{ formatNumber(row.temperature) }} ℃</td>
              <td>{{ formatNumber(row.humidity) }} %</td>
              <td>{{ pestLabel(row.pest_level) }}</td>
              <td>
                <span v-if="isAlarm(row)" class="badge danger">告警</span>
                <span v-else class="badge ok">正常</span>
                <div v-if="alarmTags(row).length" class="alarm-tags">
                  <span v-for="item in alarmTags(row)" :key="item">{{ item }}</span>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="card">
      <div class="card-head">
        <h2>超限告警</h2>
        <span class="hint">温度 &gt; 26℃ · 湿度 &gt; 65%（温湿度超限告警）</span>
      </div>
      <div v-if="alarms.length" class="alarm-list">
        <div v-for="item in alarms" :key="item.id" class="alarm-item">
          <div class="alarm-top">
            <b>{{ granaryName(item.granary_id) }}</b>
            <span class="mono">{{ formatDateTime(item.recorded_at) }}</span>
          </div>
          <div class="alarm-values">
            温度 {{ formatNumber(item.temperature) }} ℃ · 湿度 {{ formatNumber(item.humidity) }} % · 虫害
            {{ pestLabel(item.pest_level) }}
          </div>
          <div class="alarm-tags">
            <span v-for="tag in alarmTags(item)" :key="tag">{{ tag }}</span>
          </div>
        </div>
      </div>
      <div v-else class="empty small">当前没有超限记录</div>
    </section>

    <transition name="toast">
      <div v-if="toast.show" class="toast" :class="toast.type">{{ toast.message }}</div>
    </transition>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '../api/index.js'

// 全站唯一请求封装：token 由 api/index.js 统一带 gs_token，本页不自己写 fetch。
// 粮仓下拉走 /api/granaries，与后端粮仓列表保持同源。
const granaries = ref([])
function granaryName(id) {
  const g = granaries.value.find((x) => Number(x.id) === Number(id))
  return g ? g.name : `粮仓 #${id}`
}

const form = reactive({
  granary_id: 1,
  temperature: '',
  humidity: '',
  pest_level: 'none',
  recorded_at: nowLocal()
})
const formError = ref('')
const submitting = ref(false)

const filters = reactive({
  granary_id: '',
  start_date: '',
  end_date: ''
})

const list = ref([])
const alarms = ref([])
const loading = ref(false)

const batchText = ref('')
const batchError = ref('')
const batchLoading = ref(false)
const batchResult = ref(null)

const toast = reactive({ show: false, type: 'success', message: '', timer: null })

const batchParsed = computed(() => parseBatch(batchText.value))

function nowLocal() {
  // 与后端 EnvData.recorded_at 的 @JsonFormat、demo_data.sql、批量 CSV 同口径
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:00`
}

function formatNumber(value) {
  if (value === null || value === undefined || value === '') return '—'
  return Number(value).toFixed(2)
}

function formatDateTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ')
}

const PEST_LABELS = {
  none: 'none · 无虫害',
  low: 'low · 轻微',
  medium: 'medium · 中度',
  high: 'high · 严重'
}
// 与 openapi.yaml 的 temp_limit / humidity_limit 默认值、application.yml 的
// grainshield.temperature-max / humidity-max 三处同值，禁止单独改这里
const TEMP_LIMIT = 26
const HUMIDITY_LIMIT = 65

function pestLabel(level) {
  return PEST_LABELS[level] || level || '—'
}

function isAlarm(row) {
  return alarmTags(row).length > 0
}

function alarmTags(row) {
  const tags = []
  if (Number(row.temperature) > TEMP_LIMIT) tags.push(`温度超限(>${TEMP_LIMIT}℃)`)
  if (Number(row.humidity) > HUMIDITY_LIMIT) tags.push(`湿度超限(>${HUMIDITY_LIMIT}%)`)
  return tags
}

function showToast(message, type = 'success') {
  toast.message = message
  toast.type = type
  toast.show = true
  clearTimeout(toast.timer)
  toast.timer = setTimeout(() => {
    toast.show = false
  }, 2800)
}

async function loadList() {
  loading.value = true
  try {
    list.value = await api.get('/env-data', {
      granary_id: filters.granary_id,
      start_date: filters.start_date,
      end_date: filters.end_date
    })
  } catch (e) {
    showToast(e.message, 'error')
    list.value = []
  } finally {
    loading.value = false
  }
}

async function loadAlarms() {
  try {
    alarms.value = await api.get('/env-data/alarms')
  } catch (e) {
    showToast(e.message, 'error')
  }
}

function validateForm() {
  if (!form.granary_id) return '请选择粮仓'
  if (form.temperature === '' || form.temperature === null) return '温度不能为空'
  if (form.humidity === '' || form.humidity === null) return '湿度不能为空'
  if (!PEST_LABELS[form.pest_level]) return '虫害等级只能是 none/low/medium/high'
  if (!form.recorded_at) return '请选择记录时间'
  return ''
}

async function submitForm() {
  formError.value = validateForm()
  if (formError.value) return
  submitting.value = true
  try {
    await api.post('/env-data', {
      granary_id: Number(form.granary_id),
      temperature: Number(form.temperature),
      humidity: Number(form.humidity),
      pest_level: form.pest_level,
      recorded_at: form.recorded_at
    })
    showToast('环境数据录入成功')
    form.temperature = ''
    form.humidity = ''
    form.pest_level = 'none'
    form.recorded_at = nowLocal()
    await Promise.all([loadList(), loadAlarms()])
  } catch (e) {
    formError.value = e.message
  } finally {
    submitting.value = false
  }
}

function resetForm() {
  form.granary_id = 1
  form.temperature = ''
  form.humidity = ''
  form.pest_level = 'none'
  form.recorded_at = nowLocal()
  formError.value = ''
}

function resetFilters() {
  filters.granary_id = ''
  filters.start_date = ''
  filters.end_date = ''
  loadList()
}

function parseBatch(text) {
  const records = []
  const errors = []
  const lines = text.split(/\r?\n/).map((line) => line.trim()).filter(Boolean)
  lines.forEach((line, idx) => {
    if (idx === 0 && /granary/i.test(line)) return
    const cols = line.split(/[,，\t]/).map((item) => item.trim())
    if (cols.length < 5) {
      errors.push(`第 ${idx + 1} 行：需要 5 列（粮仓ID,温度,湿度,虫害等级,记录时间）`)
      return
    }
    const [granaryId, temperature, humidity, pestLevel, ...timeParts] = cols
    const recordedAt = timeParts.join(' ')
    if (!granaryId || !temperature || !humidity || !pestLevel || !recordedAt) {
      errors.push(`第 ${idx + 1} 行：字段不能为空`)
      return
    }
    if (Number.isNaN(Number(temperature)) || Number.isNaN(Number(humidity))) {
      errors.push(`第 ${idx + 1} 行：温度、湿度必须是数字`)
      return
    }
    if (!PEST_LABELS[pestLevel]) {
      errors.push(`第 ${idx + 1} 行：虫害等级只能是 none/low/medium/high`)
      return
    }
    records.push({
      granary_id: Number(granaryId),
      temperature: Number(temperature),
      humidity: Number(humidity),
      pest_level: pestLevel,
      recorded_at: recordedAt
    })
  })
  return { records, errors }
}

function fillBatchExample() {
  batchText.value = [
    'granary_id,temperature,humidity,pest_level,recorded_at',
    '1,26.5,62,none,2026-11-30 09:00:00',
    '2,31.2,78,medium,2026-11-30 09:10:00',
    '3,24.8,70,low,2026-11-30 09:20:00'
  ].join('\n')
  batchError.value = ''
  batchResult.value = null
}

function clearBatch() {
  batchText.value = ''
  batchError.value = ''
  batchResult.value = null
}

async function submitBatch() {
  batchError.value = ''
  if (batchParsed.value.errors.length) {
    batchError.value = batchParsed.value.errors[0]
    return
  }
  if (!batchParsed.value.records.length) {
    batchError.value = '请先填写要导入的数据'
    return
  }
  if (batchParsed.value.records.length > 20) {
    batchError.value = '单次批量导入最多 20 条'
    return
  }
  batchLoading.value = true
  try {
    batchResult.value = await api.post('/env-data/batch', batchParsed.value.records)
    if (batchResult.value.failed_count > 0) {
      showToast(`导入完成：成功 ${batchResult.value.success_count} 条，失败 ${batchResult.value.failed_count} 条`, 'warn')
    } else {
      showToast(`导入成功 ${batchResult.value.success_count} 条`)
    }
    await Promise.all([loadList(), loadAlarms()])
  } catch (e) {
    batchError.value = e.message
  } finally {
    batchLoading.value = false
  }
}

onMounted(async () => {
  try {
    granaries.value = await api.get('/granaries')
  } catch (e) {
    showToast(e.message, 'error')
  }
  loadList()
  loadAlarms()
})
</script>

<style scoped>
.env-page {
  max-width: 1180px;
  margin: 0 auto;
  padding: 26px 20px 60px;
  color: #1f2a24;
}

.hero {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}

.hero h1 {
  margin: 0 0 6px;
  font-size: 24px;
  letter-spacing: 0.5px;
}

.hero p {
  margin: 0;
  color: #5f6f66;
  font-size: 13px;
  line-height: 1.7;
}

.hero-tags {
  display: flex;
  gap: 8px;
  flex: none;
}

.tag {
  display: inline-block;
  padding: 4px 10px;
  border-radius: 20px;
  background: #e8f4ec;
  border: 1px solid #b9dfc7;
  color: #1f6b43;
  font-size: 12px;
  font-weight: 700;
}

.tag-danger {
  background: #fdecea;
  border-color: #f2b8b5;
  color: #b3261e;
}

.layout {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-bottom: 16px;
}

.card {
  background: #fff;
  border: 1px solid #dde7df;
  border-radius: 12px;
  padding: 18px 20px;
  margin-bottom: 16px;
  box-shadow: 0 1px 3px rgba(24, 60, 40, 0.05);
}

.layout .card {
  margin-bottom: 0;
}

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 14px;
}

.card-head h2 {
  margin: 0;
  font-size: 16px;
  border-left: 4px solid #2f855a;
  padding-left: 9px;
}

.hint {
  color: #77857c;
  font-size: 12px;
  white-space: nowrap;
}

.form {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #3c4a41;
  flex: 1;
}

.field-row {
  display: flex;
  gap: 12px;
}

.req {
  color: #c0392b;
  font-style: normal;
}

input,
select,
textarea {
  width: 100%;
  padding: 8px 10px;
  border: 1px solid #cfdcd3;
  border-radius: 7px;
  background: #fbfdfb;
  color: #1f2a24;
  font-size: 13px;
  outline: none;
  transition: border-color 0.15s, box-shadow 0.15s;
}

input:focus,
select:focus,
textarea:focus {
  border-color: #2f855a;
  box-shadow: 0 0 0 3px rgba(47, 133, 90, 0.12);
}

.actions {
  display: flex;
  gap: 10px;
  margin-top: 2px;
}

button {
  border: 1px solid transparent;
  border-radius: 7px;
  padding: 8px 16px;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: filter 0.15s, background 0.15s;
}

button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.primary {
  background: #2f855a;
  color: #fff;
}

.primary:hover:not(:disabled) {
  filter: brightness(0.95);
}

.ghost {
  background: #fff;
  border-color: #cfdcd3;
  color: #405147;
}

.ghost:hover {
  background: #f3f8f4;
}

.wide {
  width: 100%;
  margin-top: 4px;
}

.link {
  background: none;
  border: none;
  color: #2f855a;
  padding: 0;
  font-size: 12px;
  font-weight: 700;
}

.form-error {
  margin: 0;
  padding: 8px 10px;
  border-radius: 7px;
  background: #fdecea;
  border: 1px solid #f5c6c2;
  color: #b3261e;
  font-size: 12.5px;
  line-height: 1.5;
}

.note {
  margin: 14px 0 0;
  color: #7d8a81;
  font-size: 12px;
}

.tip {
  margin: 0 0 9px;
  color: #5f6f66;
  font-size: 12.5px;
  line-height: 1.6;
}

.tip code {
  background: #f1f6f2;
  border-radius: 4px;
  padding: 1px 5px;
  font-size: 11.5px;
  color: #1f6b43;
}

.batch-text {
  resize: vertical;
  font-family: Consolas, "Courier New", monospace;
  font-size: 12.5px;
  line-height: 1.6;
}

.batch-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 8px 0;
  color: #5f6f66;
  font-size: 12px;
}

.mini-actions {
  display: flex;
  gap: 12px;
}

.danger {
  color: #b3261e;
  font-weight: 700;
}

.batch-result {
  margin-top: 12px;
  border-top: 1px dashed #dde7df;
  padding-top: 12px;
}

.result-nums {
  display: flex;
  gap: 14px;
  font-size: 13px;
  font-weight: 700;
  margin-bottom: 8px;
}

.result-nums .ok {
  color: #1f7a45;
}

.result-nums .bad {
  color: #b3261e;
}

.failure-wrap {
  max-height: 180px;
  overflow: auto;
  border: 1px solid #f0d9d6;
  border-radius: 7px;
}

.failure-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}

.failure-table th,
.failure-table td {
  padding: 6px 8px;
  border-bottom: 1px solid #f2e6e4;
  text-align: left;
  vertical-align: top;
}

.failure-table th {
  background: #fdf3f2;
  color: #8a3b34;
  position: sticky;
  top: 0;
}

.filters {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  margin-bottom: 14px;
}

.filters select {
  width: 230px;
}

.filters input {
  width: 170px;
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

th,
td {
  padding: 9px 10px;
  border-bottom: 1px solid #e8efe9;
  text-align: left;
  vertical-align: top;
}

th {
  background: #f4f9f5;
  color: #405147;
  font-size: 12.5px;
  font-weight: 800;
  white-space: nowrap;
}

.mono {
  font-family: Consolas, "Courier New", monospace;
  font-size: 12.5px;
  white-space: nowrap;
}

.badge {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 20px;
  font-size: 11.5px;
  font-weight: 800;
}

.badge.ok {
  background: #e8f4ec;
  color: #1f6b43;
  border: 1px solid #b9dfc7;
}

.badge.danger {
  background: #fdecea;
  color: #b3261e;
  border: 1px solid #f2b8b5;
}

.alarm-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 5px;
}

.alarm-tags span {
  background: #fff4e8;
  border: 1px solid #f0d0ac;
  color: #9a5b12;
  border-radius: 4px;
  padding: 1px 6px;
  font-size: 11px;
  white-space: nowrap;
}

.empty {
  padding: 34px 10px;
  text-align: center;
  color: #8a978e;
  font-size: 13px;
  background: #fafcfa;
  border: 1px dashed #dbe6de;
  border-radius: 8px;
}

.empty.small {
  padding: 20px 10px;
}

.alarm-card .alarm-list {
  max-height: 300px;
  overflow: auto;
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.alarm-item {
  border: 1px solid #f0d9c2;
  background: #fffbf6;
  border-left: 4px solid #d97706;
  border-radius: 8px;
  padding: 10px 12px;
}

.alarm-top {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
  color: #4a3a28;
}

.alarm-values {
  margin-top: 4px;
  font-size: 12.5px;
  color: #6b5a45;
}

.alarm-top .mono {
  color: #8a7357;
  font-size: 12px;
}

.toast {
  position: fixed;
  right: 24px;
  bottom: 26px;
  z-index: 20;
  padding: 11px 16px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 700;
  color: #fff;
  box-shadow: 0 6px 24px rgba(20, 45, 30, 0.2);
}

.toast.success {
  background: #1f7a45;
}

.toast.warn {
  background: #b45309;
}

.toast.error {
  background: #b3261e;
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.2s, transform 0.2s;
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(8px);
}

@media (max-width: 900px) {
  .layout {
    grid-template-columns: 1fr;
  }

  .hero {
    flex-direction: column;
  }
}

@media (max-width: 620px) {
  .field-row {
    flex-direction: column;
  }

  .filters select,
  .filters input {
    width: 100%;
  }

  .filters button {
    flex: 1;
  }
}

/* ---- 粮食主题对齐：保留上面的结构，只把配色统一到全站设计变量 ---- */
.env-page { max-width: none; margin: 0; padding: 0; color: var(--text); }
.hero h1 { color: var(--forest); }
.hero p { color: var(--muted); }
.tag { background: #E8F2E2; border-color: #C8E0CC; color: var(--rice); }
.tag-danger { background: var(--danger-bg); border-color: #EBC9C5; color: var(--danger); }
.card { background: var(--paper); border-color: var(--line); border-radius: 14px; box-shadow: var(--shadow); }
.card-head h2 { border-left-color: var(--sprout); }
.hint, .tip, .note, .batch-meta { color: var(--muted); }
.field { color: var(--muted); }
input, select, textarea { background: #FCFDF9; border-color: #D6E0CE; color: var(--text); border-radius: 8px; }
input:focus, select:focus, textarea:focus { border-color: var(--rice); box-shadow: 0 0 0 3px rgba(63,125,78,.12); }
button { border-radius: 8px; }
button.primary { background: var(--rice); }
button.ghost { background: var(--paper); border-color: var(--line); color: var(--text); }
button.link { color: var(--rice); }
.form-error { background: var(--danger-bg); border-color: #EBC9C5; color: var(--danger); }
.tip code { background: #F1F6EE; color: var(--rice); }
.batch-text { border-color: #D6E0CE; }
.danger, .result-nums .bad { color: var(--danger); }
.result-nums .ok { color: var(--rice); }
.batch-result { border-top-color: var(--line); }
.failure-wrap { border-color: #EBC9C5; }
.failure-table th { background: #FDF4F2; color: #8A3B34; }
.failure-table th, .failure-table td { border-bottom-color: #F5E4E1; }
th, td { border-bottom-color: var(--line); }
th { background: var(--head-bg); color: #40564A; }
.badge.ok { background: #E8F2E2; color: var(--rice); border-color: #C8E0CC; }
.badge.danger { background: var(--danger-bg); color: var(--danger); border-color: #EBC9C5; }
.alarm-tags span { background: var(--harvest-bg); border-color: #F0D0AC; color: #9A5B12; }
.empty { background: #F7FAF3; border-color: var(--line); color: var(--muted); }
.alarm-item { border-color: #F0D9C2; background: #FFFCF7; border-left-color: var(--harvest); }
.alarm-top, .alarm-values { color: #5A4A34; }
.toast.success { background: var(--rice); }
.toast.warn { background: var(--harvest); }
.toast.error { background: var(--danger); }
</style>
