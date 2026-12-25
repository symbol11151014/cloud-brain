import type { RouteRecordRaw } from 'vue-router'

// 第一组 · AI 导诊，路径前缀 /triage
// 登录守卫放在模块内（beforeEnter），不改动全局路由文件；
// 待全项目统一接入 JWT 后由公共登录方案收口。
function requireLogin(): boolean {
  return Boolean(localStorage.getItem('auth.token'))
}

export default [
  {
    path: '/triage/chat',
    name: 'triage-chat',
    component: () => import('./views/TriageChatView.vue'),
    beforeEnter: (to) => (requireLogin() ? true : { path: '/login', query: { redirect: to.fullPath } }),
  },
  {
    path: '/triage/booking',
    name: 'triage-booking',
    component: () => import('./views/TriageBookingView.vue'),
    beforeEnter: (to) => (requireLogin() ? true : { path: '/login', query: { redirect: to.fullPath } }),
  },
] satisfies RouteRecordRaw[]
