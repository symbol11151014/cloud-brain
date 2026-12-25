import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '../modules/base/stores/auth'

declare module 'vue-router' {
  interface RouteMeta { roles?: string[] }
}

const modules = import.meta.glob<RouteRecordRaw[]>('../modules/*/routes.ts', {
  eager: true, import: 'default',
})

const router = createRouter({
  history: createWebHistory(),
  routes: [
    ...Object.values(modules).flat(),
  ],
})

export default router

// 全局入口守卫：未登录去登录页并记录去向，角色不符回各自首页。
router.beforeEach(async to => {
  const auth = useAuthStore()
  if (to.path === '/login') {
    if (!auth.token) return true
    try {
      await auth.ensureUser()
      return auth.user?.role === 'DOCTOR' ? { path: '/doctor/waiting' } : { path: '/patient/home' }
    } catch {
      auth.logout()
      return true
    }
  }
  if (!auth.token) return { path: '/login', query: { redirect: to.fullPath } }
  try {
    await auth.ensureUser()
  } catch {
    auth.logout()
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  const roles = to.meta.roles
  if (roles?.length && auth.user && !roles.includes(auth.user.role)) {
    return auth.user.role === 'DOCTOR' ? { path: '/doctor/waiting' } : { path: '/patient/home' }
  }
  return true
})
