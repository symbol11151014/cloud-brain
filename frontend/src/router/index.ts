import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

const modules = import.meta.glob<RouteRecordRaw[]>('../modules/*/routes.ts', {
  eager: true, import: 'default',
})

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: () => import('../layouts/Workspace.vue') },
    ...Object.values(modules).flat(),
  ],
})

// 登录守卫 · 仅约束 AI 导诊模块（/triage/*）：
// 未登录访问导诊页面时跳转登录页，登录成功后回跳原页面；
// 其余模块暂不强制登录，待全项目统一接入 JWT 后再扩大守卫范围。
router.beforeEach((to) => {
  const loggedIn = Boolean(localStorage.getItem('auth.token'))

  if (to.path === '/login') {
    return loggedIn ? { path: '/triage/chat' } : true
  }

  if (to.path.startsWith('/triage') && !loggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  return true
})

export default router
