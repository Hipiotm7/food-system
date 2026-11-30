<template>
  <div>
    <div class="page-head">
      <div><h2>粮仓台账</h2><div class="desc">老师必做「基础资料管理」· P2 范曦蓓</div></div>
      <button v-if="isAdmin" class="primary" @click="openForm()">+ 新增粮仓</button>
    </div>
    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <div class="card">
      <div class="form-row">
        <div class="field"><label>搜索</label><input v-model="q.keyword" placeholder="编号 / 名称" @keyup.enter="load" /></div>
        <button @click="load">查询</button>
        <span class="note" style="margin-left:auto">仓管员仅可查询，增删改由管理员执行</span>
      </div>
    </div>

    <div v-if="showForm" class="card">
      <h3>{{ form.id ? '编辑粮仓' : '新增粮仓' }}</h3>
      <div class="form-row">
        <div class="field"><label>粮仓编号 *</label><input v-model="form.granary_code" placeholder="如 G-004" /></div>
        <div class="field"><label>粮仓名称 *</label><input v-model="form.name" /></div>
        <div class="field"><label>地址</label><input v-model="form.address" /></div>
        <div class="field"><label>仓容（吨）</label><input v-model.number="form.capacity" type="number" /></div>
        <div class="field"><label>保管员 ID</label><input v-model.number="form.keeper_id" type="number" /></div>
        <button class="primary" @click="save">保存</button>
        <button @click="showForm=false">取消</button>
      </div>
    </div>

    <div class="card">
      <table>
        <thead><tr><th>ID</th><th>编号</th><th>名称</th><th>地址</th><th>仓容(吨)</th><th>保管员</th><th v-if="isAdmin">操作</th></tr></thead>
        <tbody>
          <tr v-for="g in list" :key="g.id">
            <td>{{ g.id }}</td><td>{{ g.granary_code }}</td><td>{{ g.name }}</td>
            <td>{{ g.address }}</td><td>{{ g.capacity }}</td><td>{{ g.keeper_id }}</td>
            <td v-if="isAdmin">
              <button class="sm" @click="openForm(g)">编辑</button>
              <button class="sm danger" @click="remove(g)">删除</button>
            </td>
          </tr>
          <tr v-if="!list.length"><td colspan="7" class="empty">暂无数据</td></tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { api, getUser } from '../api/index.js'

const isAdmin = computed(() => getUser() && getUser().role_code === 'admin')
const list = ref([])
const q = reactive({ keyword: '' })
const showForm = ref(false)
const form = reactive({})
const err = ref('')
const ok = ref('')

async function load() {
  err.value = ''
  try { list.value = await api.get('/granaries', q) } catch (e) { err.value = e.message }
}
function openForm(g) {
  Object.keys(form).forEach(k => delete form[k])
  Object.assign(form, g ? { ...g } : { granary_code: '', name: '', address: '', capacity: 0, keeper_id: 2 })
  showForm.value = true
}
async function save() {
  err.value = ''; ok.value = ''
  try {
    if (form.id) await api.put('/granaries/' + form.id, form)
    else await api.post('/granaries', form)
    ok.value = '保存成功'; showForm.value = false; await load()
  } catch (e) { err.value = e.message }
}
async function remove(g) {
  if (!confirm('确认删除粮仓「' + g.name + '」？')) return
  err.value = ''
  try { await api.del('/granaries/' + g.id); ok.value = '已删除'; await load() } catch (e) { err.value = e.message }
}
onMounted(load)
</script>
