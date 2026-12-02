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
        <i class="login-top-divider"></i>
        <span class="login-auth">统一身份认证</span>
      </div>
      <div class="login-top-right">
        <span class="login-welcome">欢迎登录系统</span>
        <span class="login-lang">中文</span>
      </div>
    </div>

    <div class="login-left">
      <div class="login-left-eyebrow"><i></i>FROM FIELD TO GRANARY</div>
      <h1>从田间到粮仓<br />每一粒都看得见</h1>
      <div class="lead">粮食仓储智慧管理平台&nbsp; · &nbsp;2026 秋粮</div>
    </div>

    <div class="login-panel">
      <div class="login-card">
        <div class="login-eyebrow"><i></i>安全登录&nbsp;&nbsp;SIGN IN</div>
        <h1>欢迎回来</h1>
        <div class="sub">登录以继续管理您的粮仓</div>
        <div class="login-tabs">
          <span class="on">账号密码登录</span>
          <span class="login-tabs-note">2026 秋粮</span>
        </div>

        <div v-if="err" class="msg error">{{ err }}</div>

        <div class="field">
          <div class="input-wrap">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round">
              <circle cx="12" cy="8" r="3.3"/>
              <path d="M5.5 20c0-3.7 2.9-6.2 6.5-6.2s6.5 2.5 6.5 6.2"/>
            </svg>
            <input v-model="form.username" placeholder="请输入用户名" aria-label="用户名" @keyup.enter="login" />
          </div>
        </div>
        <div class="field">
          <div class="input-wrap">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round">
              <rect x="5" y="10" width="14" height="10" rx="2"/>
              <path d="M8 10V7a4 4 0 0 1 8 0v3"/>
            </svg>
            <input v-model="form.password" type="password" placeholder="请输入密码" aria-label="密码" @keyup.enter="login" />
          </div>
        </div>
        <div class="login-options">
          <label class="remember"><input type="checkbox" v-model="remember" /> 记住我</label>
          <span class="forgot">忘记密码？</span>
        </div>
        <button class="primary" :disabled="loading" @click="login">{{ loading ? '登录中…' : '进入工作台' }}</button>

        <div class="login-demo"><i></i>演示账号 admin&nbsp; · &nbsp;密码 123456</div>
        <div class="login-card-foot">粮盾 Grain Shield&nbsp; · &nbsp;2026 秋粮</div>
      </div>
    </div>

    <div class="login-foot">
      <span class="l1">粮盾 Grain Shield&nbsp; · &nbsp;粮食仓储智慧管理平台&nbsp;&nbsp;&nbsp;&nbsp;2026 秋粮</span><br />
      <span class="l2">本平台为教学演示环境，数据运行于本地内存模式</span>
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
const remember = ref(false)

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
