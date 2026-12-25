import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

const modules = import.meta.glob<RouteRecordRaw[]>('../modules/*/routes.ts', {
  eager: true, import: 'default',
})

export default createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: () => import('../layouts/Workspace.vue') },
    ...Object.values(modules).flat(),
  ],
})
