<template>
  <div>
    <div class="page-head">
      <div><h2>入库登记</h2></div>
    </div>
    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <div class="card">
      <h3>新增入库单</h3>
      <div class="form-row">
        <div class="field"><label>粮仓 *</label>
          <select v-model.number="form.granary_id"><option v-for="g in granaries" :key="g.id" :value="g.id">{{ g.granary_code }} {{ g.name }}</option></select>
        </div>
        <div class="field"><label>品种 *</label>
          <select v-model="form.grain_type"><option v-for="t in types" :key="t.id" :value="t.grain_type_name">{{ t.grain_type_name }}</option></select>
        </div>
        <div class="field"><label>数量（吨）*</label><input v-model.number="form.quantity" type="number" step="0.01" min="0.01" /></div>
        <button class="primary" @click="submit">提交入库</button>
      </div>

      <div class="trace-box">
        <div class="trace-title">供应链溯源信息（选填）</div>
        <div class="trace-desc">
          填写粮源上游信息，提交入库后自动登记到「湖北粮食供应链」板块，与本表实时联动；留空不影响正常入库。
          市州清单与等级口径来自湖北省统计局、湖北省粮食局公开数据。
        </div>
        <div class="trace-grid">
          <div class="field"><label>来源市州</label>
            <select v-model="form.origin_city">
              <option value="">未填写</option>
              <option v-for="c in cities" :key="c" :value="c">{{ c }}</option>
              <option value="省外调入">省外调入</option>
            </select>
          </div>
          <div class="field"><label>等级</label>
            <select v-model="form.grade">
              <option value="">未填写</option>
              <option v-for="g in grades" :key="g" :value="g">{{ g }}</option>
            </select>
          </div>
          <div class="field"><label>收购价（元/斤）</label>
            <input v-model="form.purchase_price" type="number" step="0.01" min="0" placeholder="如 1.29" />
          </div>
          <div class="field"><label>去向</label>
            <input v-model="form.destination" placeholder="如 本仓储存 / 大米加工" />
          </div>
        </div>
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
      <table>
        <thead><tr><th>单据号</th><th>粮仓</th><th>品种</th><th>数量(吨)</th><th>来源市州</th><th>等级</th><th>收购价</th><th>去向</th><th>操作人</th><th>登记时间</th></tr></thead>
        <tbody>
          <tr v-for="o in list" :key="o.id">
            <td>{{ o.order_no }}</td><td>{{ granaryName(o.granary_id) }}</td>
            <td>{{ o.grain_type }}</td><td>{{ o.quantity }}</td>
            <td><span v-if="traceOf(o.order_no).origin_city" class="tag green">{{ traceOf(o.order_no).origin_city }}</span><span v-else class="muted-cell">待补录</span></td>
            <td>{{ traceOf(o.order_no).grade || '—' }}</td>
            <td>{{ traceOf(o.order_no).purchase_price || '—' }}</td>
            <td>{{ traceOf(o.order_no).destination || '—' }}</td>
            <td>{{ o.operator_id }}</td><td>{{ o.created_at }}</td>
          </tr>
          <tr v-if="!list.length"><td colspan="10" class="empty">暂无入库记录</td></tr>
        </tbody>
      </table>
      <div class="trace-foot">已溯源 {{ tracedCount }} / {{ list.length }} 张入库单 · 上游信息与「湖北粮食供应链」板块共用同一份登记数据</div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { api } from '../api/index.js'

const granaries = ref([])
const types = ref([])
const list = ref([])
const stockText = ref('—')
const traceMap = ref({})
const cities = ref(['襄阳市', '荆州市', '荆门市', '黄冈市', '孝感市', '随州市'])
const grades = ['国标一等', '国标二等', '国标三等', '国标四等', '国标五等', '等外']
const form = reactive({
  granary_id: 1, grain_type: '稻谷', quantity: 100,
  origin_city: '', grade: '', purchase_price: '', destination: ''
})
const q = reactive({ granary_id: '', grain_type: '', start_date: '', end_date: '' })
const err = ref('')
const ok = ref('')

const tracedCount = computed(() => list.value.filter((o) => !!traceMap.value[o.order_no]).length)

function granaryName(id) {
  const g = granaries.value.find(x => x.id === id)
  return g ? g.name : id
}
function traceOf(no) { return traceMap.value[no] || {} }
function hasTrace() {
  return !!(form.origin_city || form.grade || form.purchase_price || form.destination)
}
function clearTrace() {
  form.origin_city = ''; form.grade = ''; form.purchase_price = ''; form.destination = ''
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

async function loadBase() {
  granaries.value = await api.get('/granaries')
  types.value = await api.get('/grain-types')
}
async function loadCities() {
  try {
    const rows = await api.get('/supply/cities')
    if (Array.isArray(rows) && rows.length) {
      const names = rows.map((r) => r.city || r.name).filter(Boolean)
      if (names.length) cities.value = names
    }
  } catch (e) { /* 接口不可用时用默认六大主产市州 */ }
}
async function loadTrace() {
  try {
    const rows = await api.get('/supply/trace')
    const m = {}
    ;(rows || []).forEach((r) => { if (r && r.traced) m[r.order_no] = r })
    traceMap.value = m
  } catch (e) { traceMap.value = {} }
}
async function load() {
  try { list.value = await api.get('/inbound', q) } catch (e) { err.value = e.message }
  await loadTrace()
}
async function submit() {
  err.value = ''; ok.value = ''
  if (!form.granary_id) { err.value = '请选择粮仓'; return }
  if (!form.grain_type) { err.value = '请选择品种'; return }
  if (!(Number(form.quantity) > 0)) { err.value = '入库数量必须大于 0'; return }
  try {
    // 只提交既有 /api/inbound 契约的三个字段，不改动原入库接口
    const o = await api.post('/inbound', {
      granary_id: form.granary_id,
      grain_type: form.grain_type,
      quantity: Number(form.quantity)
    })
    let traceMsg = ''
    if (hasTrace()) {
      try {
        await api.post('/supply/trace', {
          order_no: o.order_no,
          origin_city: form.origin_city,
          grade: form.grade,
          purchase_price: form.purchase_price === '' ? '' : String(form.purchase_price),
          destination: form.destination
        })
        traceMsg = '，产地溯源已登记'
      } catch (e) { traceMsg = '（溯源登记失败：' + e.message + '）' }
    }
    await refreshStock()
    ok.value = '入库成功，单据号 ' + o.order_no + '，当前库存 ' + stockText.value + ' 吨' + traceMsg
    clearTrace()
    await load()
  } catch (e) { err.value = e.message }
}
onMounted(async () => {
  try { await loadBase(); await loadCities(); await refreshStock(); await load() }
  catch (e) { err.value = e.message }
})
</script>

<style scoped>
.trace-box {
  margin-top: 16px; padding: 14px 16px 16px;
  background: var(--head-bg); border: 1px dashed var(--line); border-radius: 9px;
}
.trace-title { font-size: 12.5px; font-weight: 700; color: var(--rice-dark); margin-bottom: 4px; }
.trace-desc { font-size: 10.5px; color: var(--muted); line-height: 1.65; margin-bottom: 12px; }
.trace-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.muted-cell { color: var(--muted); font-style: italic; }
.trace-foot { font-size: 10.5px; color: var(--muted); margin-top: 11px; padding-top: 10px; border-top: 1px dashed var(--line); }
@media (max-width: 900px) { .trace-grid { grid-template-columns: repeat(2, 1fr); } }
@media (max-width: 620px) { .trace-grid { grid-template-columns: 1fr; } }
</style>
