<template>
  <div class="login-wrap">
    <div class="login-box">
      <h1>Grain Shield</h1>
      <div class="sub">基层小型粮仓基础管理系统 · 一期</div>

      <div v-if="err" class="msg error">{{ err }}</div>

      <div class="field">
        <label>用户名</label>
        <input v-model="form.username" placeholder="请输入用户名" @keyup.enter="login" />
      </div>
      <div class="field">
        <label>密码</label>
        <input v-model="form.password" type="password" placeholder="请输入密码" @keyup.enter="login" />
      </div>
      <button class="primary" :disabled="loading" @click="login">{{ loading ? '登录中…' : '登 录' }}</button>

      <div class="quick">
        演示账号（点一下自动填入）：
        <span @click="fill('admin')">管理员 admin</span>
        <span @click="fill('keeper')">仓管员 keeper</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { api, setSession } from '../api/index.js'

const router = useRouter()
const form = reactive({ username: 'admin', password: '123456' })
const err = ref('')
const loading = ref(false)

function fill(u) { form.username = u; form.password = '123456'; err.value = '' }

async function login() {
  err.value = ''
  loading.value = true
  try {
    const data = await api.post('/auth/login', { username: form.username, password: form.password })
    setSession(data.token, data.user)
    router.push('/dashboard')
  } catch (e) {
    err.value = e.message
  } finally {
    loading.value = false
  }
}
</script>
