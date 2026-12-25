import type { RouteRecordRaw } from 'vue-router'

// 第一组 · 公共基础：登录、全局分流、患者首页、医生候诊与建设中占位页。
export default [
  { path: '/', name: 'base-entry', component: () => import('./views/EntryView.vue') },
  { path: '/login', name: 'base-login', component: () => import('./views/LoginView.vue') },
  {
    path: '/patient/home', name: 'base-patient-home',
    component: () => import('./views/PatientHomeView.vue'), meta: { roles: ['PATIENT'] },
  },
  {
    path: '/doctor/waiting', name: 'base-doctor-waiting',
    component: () => import('./views/DoctorQueueView.vue'), meta: { roles: ['DOCTOR'] },
  },
  { path: '/building', name: 'base-building', component: () => import('./views/BuildingView.vue') },
] satisfies RouteRecordRaw[]
