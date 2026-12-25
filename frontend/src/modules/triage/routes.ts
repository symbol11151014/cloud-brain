import type { RouteRecordRaw } from 'vue-router'

// 第一组 · AI 导诊，路径前缀 /triage
// 登录保护由全局守卫统一处理（src/router/index.ts），模块不再单独配置守卫。
export default [
  {
    path: '/triage/chat',
    name: 'triage-chat',
    component: () => import('./views/TriageChatView.vue'),
  },
  {
    path: '/triage/booking',
    name: 'triage-booking',
    component: () => import('./views/TriageBookingView.vue'),
  },
] satisfies RouteRecordRaw[]
