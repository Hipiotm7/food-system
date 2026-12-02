<template>
  <div>
    <div class="page-head">
      <div><h2>用户与备份</h2></div>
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

        <div v-if="pwdTarget" style="margin-bottom:12px; padding:12px; background:var(--brand-light); border-radius:6px">
          <div class="form-row">
            <div class="field"><label>为 {{ pwdTarget.username }} 设置新密码</label><input type="password" v-model="newPwd" placeholder="至少 6 位" @keyup.enter="savePwd" /></div>
            <button class="primary" @click="savePwd">确认重置</button>
            <button class="sm" @click="closePwd">取消</button>
          </div>
          <div v-if="pwdErr" class="msg error" style="margin:8px 0 0">{{ pwdErr }}</div>
        </div>

        <table>
          <thead><tr><th>ID</th><th>用户名</th><th>姓名</th><th>角色</th><th>状态</th><th v-if="isAdmin">操作</th></tr></thead>
          <tbody>
            <tr v-for="u in users" :key="u.id">
              <td>{{ u.id }}</td><td>{{ u.username }}</td><td>{{ u.real_name }}</td>
              <td><span class="tag" :class="u.role_code === 'admin' ? 'green' : 'grey'">{{ u.role_code === 'admin' ? '管理员' : '仓管员' }}</span></td>
              <td><span class="tag" :class="u.status === 1 ? 'green' : 'red'">{{ u.status === 1 ? '启用' : '停用' }}</span></td>
              <td v-if="isAdmin">
                <button class="sm" style="margin-right:6px" @click="openPwd(u)">改密码</button>
                <button v-if="u.status !== 1" class="sm" style="margin-right:6px" @click="enable(u)">启用</button>
                <button v-else-if="!isSelf(u)" class="sm danger" @click="disable(u)">停用</button>
                <span v-else class="tag grey">当前账号</span>
              </td>
            </tr>
            <tr v-if="!users.length"><td colspan="6" class="empty">暂无用户</td></tr>
          </tbody>
        </table>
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
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { api, getUser } from '../api/index.js'

const me = computed(() => getUser())
const isAdmin = computed(() => me.value && me.value.role_code === 'admin')
const isSelf = (u) => !!me.value && me.value.id === u.id
const users = ref([])
const logs = ref([])
const nu = reactive({ username: '', real_name: '', role_code: 'keeper', password: '123456' })
const pwdTarget = ref(null)
const newPwd = ref('')
const pwdErr = ref('')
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
  err.value = ''; ok.value = ''
  try { await api.del('/users/' + u.id); ok.value = '已停用'; await load() } catch (e) { err.value = e.message }
}
async function enable(u) {
  err.value = ''; ok.value = ''
  try { await api.put('/users/' + u.id, { status: 1 }); ok.value = '已启用'; await load() } catch (e) { err.value = e.message }
}
function openPwd(u) {
  err.value = ''; ok.value = ''; pwdErr.value = ''
  pwdTarget.value = u
  newPwd.value = ''
}
function closePwd() {
  pwdTarget.value = null
  newPwd.value = ''
  pwdErr.value = ''
}
async function savePwd() {
  if (!pwdTarget.value) return
  const pwd = newPwd.value.trim()
  if (pwd.length < 6) { pwdErr.value = '新密码至少 6 位'; return }
  pwdErr.value = ''; err.value = ''
  try {
    await api.put('/users/' + pwdTarget.value.id, { password: pwd })
    ok.value = '密码已重置，下次登录请使用新密码'
    closePwd()
    await load()
  } catch (e) { err.value = e.message }
}
async function backup() {
  err.value = ''; ok.value = ''
  try { const b = await api.post('/backup'); ok.value = '备份完成：' + b.file_path; await load() }
  catch (e) { err.value = e.message }
}
onMounted(load)
</script>
