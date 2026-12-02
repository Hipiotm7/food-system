<template>
  <div class="login-wrap">
    <div class="login-bg"></div>

    <div class="login-topbar">
      <div class="login-top-left">
        <div class="gs-mark">
          <svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg">
            <path d="M12 21V6" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" fill="none"/>
            <ellipse cx="12" cy="3.6" rx="1.7" ry="2.5" fill="currentColor"/>
            <ellipse cx="8.6" cy="7.6" rx="1.7" ry="2.4" fill="currentColor"/>
            <ellipse cx="15.4" cy="7.6" rx="1.7" ry="2.4" fill="currentColor"/>
            <ellipse cx="8.6" cy="12.1" rx="1.7" ry="2.4" fill="currentColor"/>
            <ellipse cx="15.4" cy="12.1" rx="1.7" ry="2.4" fill="currentColor"/>
            <ellipse cx="8.6" cy="16.6" rx="1.7" ry="2.4" fill="currentColor"/>
            <ellipse cx="15.4" cy="16.6" rx="1.7" ry="2.4" fill="currentColor"/>
          </svg>
        </div>
        <div>
          <div class="login-top-name">粮盾</div>
          <div class="login-top-en">Grain Shield</div>
        </div>
      </div>
      <div class="login-top-right">
        <span>统一身份认证</span>
        <i class="login-top-divider"></i>
        <span>欢迎登录系统</span>
        <i class="login-top-divider"></i>
        <span class="login-capsule">2026 秋粮</span>
      </div>
    </div>

    <div class="login-left">
      <h1>从田间到粮仓<br />每一粒都看得见</h1>
      <div class="lead">粮食仓储智慧管理平台 · 粮情监测 / 出入库 / 库存预警</div>
      <div class="login-seasons">
        <span>稻谷</span><span>玉米</span><span>小麦</span>
      </div>
    </div>

    <div class="login-panel">
      <div class="login-card">
        <div class="login-eyebrow"><i></i>安全登录 · SIGN IN</div>
        <h1>欢迎回来</h1>
        <div class="sub">登录以继续管理您的粮仓</div>
        <div class="login-tabs"><span class="on">账号密码登录</span></div>

        <div v-if="err" class="msg error">{{ err }}</div>

        <div class="field">
          <label>用户名</label>
          <input v-model="form.username" placeholder="请输入用户名" @keyup.enter="login" />
        </div>
        <div class="field">
          <label>密码</label>
          <input v-model="form.password" type="password" placeholder="请输入密码" @keyup.enter="login" />
        </div>
        <button class="primary" :disabled="loading" @click="login">{{ loading ? '登录中…' : '进入工作台' }}</button>

        <div class="login-quick">
          演示账号（点一下自动填入）：
          <span @click="fill('admin')">管理员 admin</span>
          <span @click="fill('keeper')">仓管员 keeper</span>
        </div>
      </div>
    </div>

    <div class="login-foot">
      本平台为教学演示环境，数据运行于本地内存模式<br />
      <b>Grain Shield · 基层小型粮仓基础管理系统</b>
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
