<template>
  <div>
    <div class="page-head">
      <div><h2>环境数据</h2><div class="desc">温湿度 / 虫害录入与查询 + 超限告警（加分 G-01）· P4 柳萤</div></div>
    </div>
    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <div class="card">
      <h3>录入环境数据</h3>
      <div class="form-row">
        <div class="field"><label>粮仓</label>
          <select v-model.number="form.granary_id"><option v-for="g in granaries" :key="g.id" :value="g.id">{{ g.name }}</option></select>
        </div>
        <div class="field"><label>温度 ℃</label><input v-model.number="form.temperature" type="number" step="0.1" /></div>
        <div class="field"><label>湿度 %RH</label><input v-model.number="form.humidity" type="number" step="0.1" /></div>
        <div class="field"><label>虫害等级</label>
          <select v-model="form.pest_level"><option value="none">无</option><option value="low">低</option><option value="medium">中</option><option value="high">高</option></select>
        </div>
        <button class="primary" @click="submit">提交</button>
        <button @click="form.temperature = 38; form.humidity = 85">填一组超限值</button>
      </div>
      <div class="note" style="margin-top:12px">阈值来自 application.yml：温度 &gt; 35℃ 或湿度 &gt; 80%RH 自动生成告警。</div>
    </div>

    <div class="card">
      <h3>批量导入</h3>
      <div class="form-row" style="align-items:flex-start">
        <div class="field" style="flex:1">
          <label>每行一条：粮仓ID,温度,湿度,虫害等级</label>
          <textarea v-model="batchText" rows="3" style="width:100%" placeholder="1,22.5,58,none&#10;2,24.0,61,low"></textarea>
        </div>
        <button @click="batchImport">导入</button>
      </div>
    </div>

    <div class="grid grid-2">
      <div class="card">
        <h3>环境记录</h3>
        <div class="form-row" style="margin-bottom:10px">
          <div class="field"><label>粮仓筛选</label>
            <select v-model.number="q.granary_id" @change="load"><option :value="0">全部</option><option v-for="g in granaries" :key="g.id" :value="g.id">{{ g.name }}</option></select>
          </div>
        </div>
        <table>
          <thead><tr><th>时间</th><th>粮仓</th><th>温度</th><th>湿度</th><th>虫害</th></tr></thead>
          <tbody>
            <tr v-for="e in list" :key="e.id">
              <td>{{ e.recorded_at }}</td><td>{{ granaryName(e.granary_id) }}</td>
              <td>{{ e.temperature }}</td><td>{{ e.humidity }}</td><td>{{ e.pest_level }}</td>
            </tr>
            <tr v-if="!list.length"><td colspan="5" class="empty">暂无记录</td></tr>
          </tbody>
        </table>
      </div>
      <div class="card">
        <h3>超限告警 <span class="tag amber" v-if="alarms.length">{{ alarms.length }} 条</span></h3>
        <table>
          <thead><tr><th>时间</th><th>粮仓</th><th>温度</th><th>湿度</th><th>原因</th></tr></thead>
          <tbody>
            <tr v-for="a in alarms" :key="a.id">
              <td>{{ a.recorded_at }}</td><td>{{ granaryName(a.granary_id) }}</td>
              <td>{{ a.temperature }}</td><td>{{ a.humidity }}</td>
              <td><span class="tag amber">{{ a.reason }}</span></td>
            </tr>
            <tr v-if="!alarms.length"><td colspan="5" class="empty">暂无超限告警</td></tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { api } from '../api/index.js'

const granaries = ref([])
const list = ref([])
const alarms = ref([])
const form = reactive({ granary_id: 1, temperature: 22.5, humidity: 58, pest_level: 'none' })
const q = reactive({ granary_id: 0 })
const batchText = ref('1,22.5,58,none\n2,24.0,61,low')
const err = ref('')
const ok = ref('')

function granaryName(id) {
  const g = granaries.value.find(x => x.id === id)
  return g ? g.name : id
}
async function load() {
  try {
    list.value = await api.get('/env-data', q)
    alarms.value = await api.get('/env-data/alarms')
  } catch (e) { err.value = e.message }
}
async function submit() {
  err.value = ''; ok.value = ''
  try {
    await api.post('/env-data', form)
    ok.value = '录入成功，超限检查已完成'
    await load()
  } catch (e) { err.value = e.message }
}
async function batchImport() {
  err.value = ''; ok.value = ''
  const rows = batchText.value.split('\n').map(l => l.trim()).filter(Boolean).map(l => {
    const p = l.split(',')
    return { granary_id: Number(p[0]), temperature: Number(p[1]), humidity: Number(p[2]), pest_level: p[3] || 'none' }
  })
  try {
    const out = await api.post('/env-data/batch', rows)
    ok.value = '成功导入 ' + out.length + ' 条'; await load()
  } catch (e) { err.value = e.message }
}
onMounted(async () => {
  try { granaries.value = await api.get('/granaries'); await load() } catch (e) { err.value = e.message }
})
</script>
