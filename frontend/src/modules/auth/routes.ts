import type { RouteRecordRaw } from 'vue-router'

// 认证模块 · 登录页（导诊页面的登录守卫在 src/modules/triage/routes.ts 模块内配置）
export default [
  {
    path: '/login',
    name: 'login',
    component: () => import('./views/LoginView.vue'),
    meta: { public: true },
    // 已登录访问登录页时直接进入导诊聊天页
    beforeEnter: () => (localStorage.getItem('auth.token') ? { path: '/triage/chat' } : true),
  },
] satisfies RouteRecordRaw[]
