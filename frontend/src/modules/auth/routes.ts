import type { RouteRecordRaw } from 'vue-router'

// 认证模块 · 登录页（受保护范围与跳转规则见 src/router/index.ts 的全局守卫）
export default [
  {
    path: '/login',
    name: 'login',
    component: () => import('./views/LoginView.vue'),
    meta: { public: true },
  },
] satisfies RouteRecordRaw[]
