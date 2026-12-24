import type { RouteRecordRaw } from 'vue-router'

// 第三组 · 病历助手，路径前缀 /record
// 按需加载工作台。可通过 /record?encounterId=601 进入指定就诊，访问权限由后端校验。
export default [
  { path: '/record', name: 'record-workspace', component: () => import('./views/RecordWorkspace.vue') },
] satisfies RouteRecordRaw[]
