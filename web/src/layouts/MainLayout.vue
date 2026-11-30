<template>
  <div class="layout">
    <aside class="sidebar">
      <div class="logo">
        <div class="name">Grain Shield</div>
        <div class="sub">基层小型粮仓基础管理系统 · 一期</div>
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
        <div class="group-title">环境与系统</div>
        <router-link class="nav-item" to="/env" :class="{active: route.path==='/env'}">环境数据</router-link>
        <router-link class="nav-item" to="/system" :class="{active: route.path==='/system'}">用户与备份</router-link>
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
