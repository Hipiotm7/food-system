<template>
  <div>
    <div class="page-head">
      <div><h2>用户与备份</h2><div class="desc">老师必做「登录与角色权限」· P1 高兴 / P5 王润泽</div></div>
      <button class="primary" @click="backup">手动备份</button>
    </div>
    <div v-if="err" class="msg error">{{ err }}</div>
    <div v-if="ok" class="msg ok">{{ ok }}</div>

    <div class="grid grid-2">
      <div class="card">
        <h3>系统用户</h3>
        <div v-if="isAdmin" class="form-row" style="margin-bottom:12px">
          <div class="field"><label>用户名</label><input v-model="nu.username" /></div>
          <div class="field"><label>姓名</label><input v-model="nu.real_name" /></div>
          <div class="field"><label>角色</label><select v-model="nu.role_code"><option value="admin">管理员</option><option value="keeper">仓管员</option></select></div>
          <button class="primary" @click="addUser">新增</button>
        </div>
        <table>
          <thead><tr><th>ID</th><th>用户名</th><th>姓名</th><th>角色</th><th>状态</th><th v-if="isAdmin">操作</th></tr></thead>
          <tbody>
            <tr v-for="u in users" :key="u.id">
              <td>{{ u.id }}</td><td>{{ u.username }}</td><td>{{ u.real_name }}</td>
              <td><span class="tag" :class="u.role_code === 'admin' ? 'green' : 'grey'">{{ u.role_code === 'admin' ? '管理员' : '仓管员' }}</span></td>
              <td><span class="tag" :class="u.status === 1 ? 'green' : 'red'">{{ u.status === 1 ? '启用' : '停用' }}</span></td>
              <td v-if="isAdmin"><button class="sm danger" @click="disable(u)">停用</button></td>
            </tr>
            <tr v-if="!users.length"><td colspan="6" class="empty">暂无用户</td></tr>
          </tbody>
        </table>
        <div class="note" style="margin-top:12px">越权测试：用 keeper 登录后调用新增用户 / 新增粮仓 / 设置阈值 / 备份，后端应返回 403。</div>
      </div>

      <div class="card">
        <h3>备份日志</h3>
        <table>
          <thead><tr><th>文件</th><th>大小(字节)</th><th>操作人</th><th>时间</th></tr></thead>
          <tbody>
            <tr v-for="b in logs" :key="b.id">
              <td>{{ b.file_path }}</td><td>{{ b.size }}</td><td>{{ b.operator_id }}</td><td>{{ b.created_at }}</td>
            </tr>
            <tr v-if="!logs.length"><td colspan="4" class="empty">暂无备份记录，点右上角「手动备份」生成</td></tr>
          </tbody>
        </table>
        <div class="note" style="margin-top:12px">备份为真实落盘：接库模式导出可恢复的 .sql（含全部 9 张表），内存模式写快照 .txt；日志里的「大小」是文件真实字节数。</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { api, getUser } from '../api/index.js'

const isAdmin = computed(() => getUser() && getUser().role_code === 'admin')
const users = ref([])
const logs = ref([])
const nu = reactive({ username: '', real_name: '', role_code: 'keeper', password: '123456' })
const err = ref('')
const ok = ref('')

async function load() {
  try { users.value = await api.get('/users'); logs.value = await api.get('/backup/logs') }
  catch (e) { err.value = e.message }
}
async function addUser() {
  err.value = ''; ok.value = ''
  try { await api.post('/users', nu); ok.value = '用户已创建（初始密码 123456）'; nu.username = ''; nu.real_name = ''; await load() }
  catch (e) { err.value = e.message }
}
async function disable(u) {
  err.value = ''
  try { await api.del('/users/' + u.id); ok.value = '已停用'; await load() } catch (e) { err.value = e.message }
}
async function backup() {
  err.value = ''; ok.value = ''
  try { const b = await api.post('/backup'); ok.value = '备份完成：' + b.file_path; await load() }
  catch (e) { err.value = e.message }
}
onMounted(load)
</script>
