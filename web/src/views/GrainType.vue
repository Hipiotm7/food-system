<template>
  <div>
    <div class="page-head">
      <div><h2>品种管理</h2><div class="desc">老师必做「基础资料管理」补齐项 · P2 范曦蓓</div></div>
      <button v-if="isAdmin" class="primary" @click="showAdd = !showAdd">+ 新增品种</button>
    </div>
    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <div v-if="showAdd" class="card">
      <div class="form-row">
        <div class="field"><label>品种名称</label><input v-model="newName" placeholder="如 大豆" @keyup.enter="add" /></div>
        <button class="primary" @click="add">保存</button>
      </div>
    </div>

    <div class="card">
      <h3>粮食品种列表</h3>
      <table>
        <thead><tr><th>ID</th><th>品种名称</th><th>说明</th><th v-if="isAdmin">操作</th></tr></thead>
        <tbody>
          <tr v-for="t in list" :key="t.id">
            <td>{{ t.id }}</td>
            <td>
              <input v-if="editing === t.id" v-model="editName" style="min-width:120px" />
              <b v-else>{{ t.grain_type_name }}</b>
            </td>
            <td><span class="tag green">出入库下拉数据源</span></td>
            <td v-if="isAdmin">
              <template v-if="editing === t.id">
                <button class="sm primary" @click="save(t)">保存</button>
                <button class="sm" @click="editing = 0">取消</button>
              </template>
              <template v-else>
                <button class="sm" @click="startEdit(t)">改名</button>
              </template>
            </td>
          </tr>
          <tr v-if="!list.length"><td colspan="4" class="empty">暂无品种，请先新增</td></tr>
        </tbody>
      </table>
      <div class="note" style="margin-top:12px">出入库表单的品种下拉必须调 <code>GET /api/grain-types</code>，禁止前端写死数组。</div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { api, getUser } from '../api/index.js'

const isAdmin = computed(() => getUser() && getUser().role_code === 'admin')
const list = ref([])
const showAdd = ref(false)
const newName = ref('')
const editing = ref(0)
const editName = ref('')
const err = ref('')
const ok = ref('')

async function load() {
  try { list.value = await api.get('/grain-types') } catch (e) { err.value = e.message }
}
async function add() {
  err.value = ''; ok.value = ''
  if (!newName.value.trim()) { err.value = '品种名称不能为空'; return }
  try {
    await api.post('/grain-types', { grain_type_name: newName.value.trim() })
    newName.value = ''; showAdd.value = false; ok.value = '新增成功'; await load()
  } catch (e) { err.value = e.message }
}
function startEdit(t) { editing.value = t.id; editName.value = t.grain_type_name }
async function save(t) {
  err.value = ''
  try {
    await api.put('/grain-types/' + t.id, { grain_type_name: editName.value })
    editing.value = 0; ok.value = '修改成功'; await load()
  } catch (e) { err.value = e.message }
}
onMounted(load)
</script>
