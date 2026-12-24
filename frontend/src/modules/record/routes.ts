import type { RouteRecordRaw } from 'vue-router'

// 第三组 · 病历助手，路径前缀 /record
export default [
  { path: '/record', name: 'record-workspace', component: () => import('./views/RecordWorkspace.vue') },
] satisfies RouteRecordRaw[]
