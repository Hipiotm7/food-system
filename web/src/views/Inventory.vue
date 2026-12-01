<template>
  <div>
    <div class="page-head">
      <div><h2>库存与预警</h2><div class="desc">老师必做「库存与记录查询」「库存预警」· P3 阮宇翔</div></div>
      <button @click="load">刷新</button>
    </div>
    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <div class="card">
      <h3>设置最低库存阈值（管理员）</h3>
      <div class="form-row">
        <div class="field"><label>粮仓</label>
          <select v-model.number="th.granary_id"><option v-for="g in granaries" :key="g.id" :value="g.id">{{ g.name }}</option></select>
        </div>
        <div class="field"><label>品种</label>
          <select v-model="th.grain_type"><option v-for="t in types" :key="t.id" :value="t.grain_type_name">{{ t.grain_type_name }}</option></select>
        </div>
        <div class="field"><label>阈值（吨）</label><input v-model.number="th.min_quantity" type="number" step="0.01" /></div>
        <button class="primary" @click="setThreshold">保存阈值</button>
      </div>
      <div class="note" style="margin-top:12px">选择粮仓与品种后自动回填当前阈值；仓管员点保存会被后端返回 403（越权测试 TC-05）；阈值边界与补货解除见 TC-22 / TC-23。</div>
    </div>

    <div class="card">
      <h3>当前库存 <span class="tag red" v-if="warnings.length">{{ warnings.length }} 条预警</span></h3>
      <table>
        <thead><tr><th>粮仓</th><th>品种</th><th>当前库存(吨)</th><th>预警阈值(吨)</th><th>状态</th><th>更新时间</th></tr></thead>
        <tbody>
          <tr v-for="(v,i) in list" :key="i">
            <td>{{ granaryName(v.granary_id) }}</td><td>{{ v.grain_type }}</td>
            <td>{{ v.quantity }}</td><td>{{ v.min_quantity }}</td>
            <td><span class="tag" :class="v.min_quantity > 0 && v.quantity < v.min_quantity ? 'red' : 'green'">{{ v.min_quantity > 0 && v.quantity < v.min_quantity ? '预警' : '正常' }}</span></td>
            <td>{{ v.updated_at }}</td>
          </tr>
          <tr v-if="!list.length"><td colspan="6" class="empty">暂无库存数据</td></tr>
        </tbody>
      </table>
    </div>

    <div class="card">
      <h3>库存预警明细</h3>
      <table>
        <thead><tr><th>粮仓编号</th><th>粮仓</th><th>品种</th><th>当前</th><th>阈值</th><th>缺口(吨)</th></tr></thead>
        <tbody>
          <tr v-for="(w,i) in warnings" :key="i">
            <td>{{ w.granary_code }}</td><td>{{ w.granary_name }}</td><td>{{ w.grain_type }}</td>
            <td>{{ w.quantity }}</td><td>{{ w.min_quantity }}</td>
            <td><span class="tag red">{{ w.shortage }}</span></td>
          </tr>
          <tr v-if="!warnings.length"><td colspan="6" class="empty">全部库存高于阈值，无预警</td></tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, watch } from 'vue'
import { api } from '../api/index.js'

const list = ref([])
const warnings = ref([])
const granaries = ref([])
const types = ref([])
const th = reactive({ granary_id: 1, grain_type: '稻谷', min_quantity: 200 })
const err = ref('')
const ok = ref('')

function granaryName(id) {
  const g = granaries.value.find(x => x.id === id)
  return g ? g.name : id
}
watch([() => th.granary_id, () => th.grain_type], async () => {
  if (!th.granary_id || !th.grain_type) return
  try {
    const rows = await api.get('/inventory/' + th.granary_id)
    const row = rows.find(x => x.grain_type === th.grain_type)
    th.min_quantity = row ? Number(row.min_quantity) : 0
  } catch (e) { /* 阈值回填失败不影响手工输入 */ }
})
async function load() {
  err.value = ''
  try {
    list.value = await api.get('/inventory')
    warnings.value = await api.get('/warnings')
  } catch (e) { err.value = e.message }
}
async function setThreshold() {
  err.value = ''; ok.value = ''
  try {
    await api.put('/inventory/threshold', th)
    ok.value = '阈值已保存，预警列表已重新计算'
    await load()
  } catch (e) { err.value = e.message }
}
onMounted(async () => {
  try {
    granaries.value = await api.get('/granaries')
    types.value = await api.get('/grain-types')
    await load()
  } catch (e) { err.value = e.message }
})
</script>
