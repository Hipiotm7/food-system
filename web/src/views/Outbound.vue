<template>
  <div>
    <div class="page-head">
      <div><h2>出库登记</h2><div class="desc">老师必做「出入库登记」· P3 阮宇翔 · 库存不足会被后端拦截</div></div>
    </div>
    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <div class="card">
      <h3>新增出库单</h3>
      <div class="form-row">
        <div class="field"><label>粮仓 *</label>
          <select v-model.number="form.granary_id"><option v-for="g in granaries" :key="g.id" :value="g.id">{{ g.granary_code }} {{ g.name }}</option></select>
        </div>
        <div class="field"><label>品种 *</label>
          <select v-model="form.grain_type"><option v-for="t in types" :key="t.id" :value="t.grain_type_name">{{ t.grain_type_name }}</option></select>
        </div>
        <div class="field"><label>数量（吨）*</label><input v-model.number="form.quantity" type="number" step="0.01" min="0.01" /></div>
        <button class="primary" @click="submit">提交出库</button>
        <button @click="tryOver">试一下超量</button>
      </div>
      <div class="note" style="margin-top:12px">
        当前可用库存：<b>{{ stockText }}</b> 吨（提交超过该数量会被后端拦截，且不产生单据，TC-12）。
      </div>
    </div>

    <div class="card">
      <div class="form-row" style="margin-bottom:12px">
        <div class="field"><label>按粮仓筛选</label>
          <select v-model.number="q.granary_id" @change="load"><option value="">全部</option><option v-for="g in granaries" :key="g.id" :value="g.id">{{ g.name }}</option></select>
        </div>
        <div class="field"><label>按品种筛选</label>
          <select v-model="q.grain_type" @change="load"><option value="">全部</option><option v-for="t in types" :key="t.id" :value="t.grain_type_name">{{ t.grain_type_name }}</option></select>
        </div>
        <div class="field"><label>起始日期</label><input v-model="q.start_date" type="date" @change="load" /></div>
        <div class="field"><label>结束日期</label><input v-model="q.end_date" type="date" @change="load" /></div>
        <button @click="load">刷新</button>
      </div>
      <h3>出库单据</h3>
      <table>
        <thead><tr><th>单据号</th><th>粮仓</th><th>品种</th><th>数量(吨)</th><th>操作人</th><th>登记时间</th></tr></thead>
        <tbody>
          <tr v-for="o in list" :key="o.id">
            <td>{{ o.order_no }}</td><td>{{ granaryName(o.granary_id) }}</td>
            <td>{{ o.grain_type }}</td><td>{{ o.quantity }}</td>
            <td>{{ o.operator_id }}</td><td>{{ o.created_at }}</td>
          </tr>
          <tr v-if="!list.length"><td colspan="6" class="empty">暂无出库记录</td></tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, watch } from 'vue'
import { api } from '../api/index.js'

const granaries = ref([])
const types = ref([])
const list = ref([])
const stockText = ref('—')
const form = reactive({ granary_id: 1, grain_type: '稻谷', quantity: 50 })
const q = reactive({ granary_id: '', grain_type: '', start_date: '', end_date: '' })
const err = ref('')
const ok = ref('')

function granaryName(id) {
  const g = granaries.value.find(x => x.id === id)
  return g ? g.name : id
}

async function refreshStock() {
  if (!form.granary_id || !form.grain_type) { stockText.value = '—'; return }
  try {
    const rows = await api.get('/inventory/' + form.granary_id)
    const row = rows.find(x => x.grain_type === form.grain_type)
    stockText.value = row ? row.quantity : '0（尚无库存记录）'
  } catch (e) {
    stockText.value = '查询失败'
  }
}
watch([() => form.granary_id, () => form.grain_type], refreshStock)

function tryOver() {
  const n = Number(String(stockText.value).replace(/[^\d.]/g, ''))
  form.quantity = (isNaN(n) ? 0 : n) + 1
}

async function load() {
  try { list.value = await api.get('/outbound', q) } catch (e) { err.value = e.message }
}
async function submit() {
  err.value = ''; ok.value = ''
  if (!form.granary_id) { err.value = '请选择粮仓'; return }
  if (!form.grain_type) { err.value = '请选择品种'; return }
  if (!(Number(form.quantity) > 0)) { err.value = '出库数量必须大于 0'; return }
  try {
    const o = await api.post('/outbound', form)
    ok.value = '出库成功，单据号 ' + o.order_no + '，库存已自动扣减'
    await refreshStock()
    await load()
  } catch (e) { err.value = e.message; await refreshStock() }
}
onMounted(async () => {
  try {
    granaries.value = await api.get('/granaries')
    types.value = await api.get('/grain-types')
    await refreshStock()
    await load()
  } catch (e) { err.value = e.message }
})
</script>
