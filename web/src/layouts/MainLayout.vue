<template>
  <div class="layout">
    <aside class="sidebar">
      <div class="gs-logo">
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
          <div class="name">粮盾</div>
          <div class="en">Grain Shield</div>
          <div class="sub">基层小型粮仓基础管理系统</div>
        </div>
      </div>

      <div class="nav-group">
        <div class="group-title">总览</div>
        <router-link class="nav-item" to="/dashboard" :class="{active: route.path==='/dashboard'}">首页看板</router-link>
      </div>
      <div class="nav-group">
        <div class="group-title">基础资料</div>
        <router-link class="nav-item" to="/granary" :class="{active: route.path==='/granary'}">粮仓台账</router-link>
        <router-link class="nav-item" to="/grain-type" :class="{active: route.path==='/grain-type'}">品种管理</router-link>
      </div>
      <div class="nav-group">
        <div class="group-title">业务流转</div>
        <router-link class="nav-item" to="/inbound" :class="{active: route.path==='/inbound'}">入库登记</router-link>
        <router-link class="nav-item" to="/outbound" :class="{active: route.path==='/outbound'}">出库登记</router-link>
        <router-link class="nav-item" to="/inventory" :class="{active: route.path==='/inventory'}">库存与预警</router-link>
      </div>
      <div class="nav-group">
        <div class="group-title">供应链数据</div>
        <router-link class="nav-item" to="/supply" :class="{active: route.path==='/supply'}">湖北粮食供应链</router-link>
      </div>
      <div class="nav-group">
        <div class="group-title">环境与系统</div>
        <router-link class="nav-item" to="/env" :class="{active: route.path==='/env'}">环境数据</router-link>
        <router-link class="nav-item" to="/system" :class="{active: route.path==='/system'}">用户与备份</router-link>
      </div>

      <div class="gs-side-foot">
        <svg viewBox="0 0 46 88" xmlns="http://www.w3.org/2000/svg">
          <path d="M23 84V18" stroke="#8FB79A" stroke-width="1.6" fill="none" stroke-linecap="round"/>
          <ellipse cx="23" cy="10" rx="3" ry="6" fill="#8FB79A"/>
          <ellipse cx="15" cy="20" rx="3" ry="5.6" fill="#8FB79A"/>
          <ellipse cx="31" cy="20" rx="3" ry="5.6" fill="#8FB79A"/>
          <ellipse cx="15" cy="31" rx="3" ry="5.6" fill="#8FB79A"/>
          <ellipse cx="31" cy="31" rx="3" ry="5.6" fill="#8FB79A"/>
          <ellipse cx="15" cy="42" rx="3" ry="5.6" fill="#8FB79A"/>
          <ellipse cx="31" cy="42" rx="3" ry="5.6" fill="#8FB79A"/>
          <ellipse cx="15" cy="53" rx="3" ry="5.6" fill="#8FB79A"/>
          <ellipse cx="31" cy="53" rx="3" ry="5.6" fill="#8FB79A"/>
          <path d="M23 62C15 60 9 64 7 70" stroke="#8FB79A" stroke-width="1.4" fill="none" stroke-linecap="round"/>
          <path d="M23 70C31 68 37 72 39 78" stroke="#8FB79A" stroke-width="1.4" fill="none" stroke-linecap="round"/>
        </svg>
        <span>GRAIN SHIELD</span>
      </div>
    </aside>

    <div class="main">
      <header class="topbar">
        <div class="crumb">Grain Shield / <b>{{ route.meta.title }}</b></div>
        <div class="user">
          <span class="badge">{{ user && user.role_code === 'admin' ? '管理员' : '仓管员' }}</span>
          <span>{{ user ? user.real_name : '未登录' }}</span>
          <button class="sm ghost" @click="logout">退出</button>
        </div>
      </header>
      <main class="content"><router-view /></main>
    </div>
  </div>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router'
import { computed } from 'vue'
import { getUser, clearSession, api } from '../api/index.js'

const route = useRoute()
const router = useRouter()
const user = computed(() => getUser())

async function logout() {
  try { await api.post('/auth/logout') } catch (e) { /* 忽略 */ }
  clearSession()
  router.push('/login')
}
</script>
