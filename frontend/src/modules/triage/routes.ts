import type { RouteRecordRaw } from 'vue-router'

// 第一组 · AI 导诊，路径前缀 /triage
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
