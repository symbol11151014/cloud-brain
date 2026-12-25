import type { RouteRecordRaw } from 'vue-router'

// 第一组 · 公共基础：登录、全局分流、患者端页面、医生候诊与建设中占位页。
export default [
  { path: '/', name: 'base-entry', component: () => import('./views/EntryView.vue') },
  { path: '/login', name: 'base-login', component: () => import('./views/LoginView.vue') },
  {
    path: '/patient/home', name: 'base-patient-home',
    component: () => import('./views/PatientHomeView.vue'), meta: { roles: ['PATIENT'] },
  },
  {
    path: '/patient/visits', name: 'base-patient-visits',
    component: () => import('./views/PatientVisitsView.vue'), meta: { roles: ['PATIENT'] },
  },
  {
    path: '/patient/visits/:encounterId', name: 'base-patient-visit-detail',
    component: () => import('./views/PatientVisitDetailView.vue'),
    props: true, meta: { roles: ['PATIENT'] },
  },
  {
    path: '/patient/profile', name: 'base-patient-profile',
    component: () => import('./views/PatientProfileView.vue'), meta: { roles: ['PATIENT'] },
  },
  {
    path: '/patient/triage-history', name: 'base-patient-triage-history',
    component: () => import('./views/PatientTriageHistoryView.vue'), meta: { roles: ['PATIENT'] },
  },
  {
    path: '/doctor/waiting', name: 'base-doctor-waiting',
    component: () => import('./views/DoctorQueueView.vue'), meta: { roles: ['DOCTOR'] },
  },
  { path: '/building', name: 'base-building', component: () => import('./views/BuildingView.vue') },
] satisfies RouteRecordRaw[]
