import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '../api'

const routes = [
  { path: '/login', component: () => import('../views/Login.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    children: [
      { path: '', redirect: '/dashboard' },
      { path: 'dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '首页看板' } },
      { path: 'supply', component: () => import('../views/Supply.vue'), meta: { title: '湖北粮食供应链' } },
      { path: 'granary', component: () => import('../views/Granary.vue'), meta: { title: '粮仓台账' } },
      { path: 'grain-type', component: () => import('../views/GrainType.vue'), meta: { title: '品种管理' } },
      { path: 'inbound', component: () => import('../views/Inbound.vue'), meta: { title: '入库登记' } },
      { path: 'outbound', component: () => import('../views/Outbound.vue'), meta: { title: '出库登记' } },
      { path: 'inventory', component: () => import('../views/Inventory.vue'), meta: { title: '库存与预警' } },
      { path: 'env', component: () => import('../views/EnvData.vue'), meta: { title: '环境数据' } },
      { path: 'system', component: () => import('../views/System.vue'), meta: { title: '用户与备份' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({ history: createWebHistory(), routes })

router.beforeEach((to) => {
  if (!to.meta.public && !getToken()) return '/login'
  if (to.path === '/login' && getToken()) return '/dashboard'
  return true
})

export default router
