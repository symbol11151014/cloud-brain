import { createApp, markRaw } from 'vue'
import DemoOptions from './components/DemoOptions.vue'
import { createRouter, createWebHistory, RouterView } from 'vue-router'
import routes from './routes'
import DemoHome from './views/DemoHome.vue'

// 演示入口单独构建。联合项目没有此路由和样例提供者，也不依赖端口号判断身份。
const router = createRouter({
  history: createWebHistory(),
  routes: [...routes, { path: '/record-demo', alias: '/', component: DemoHome }]
})
const app = createApp(RouterView).use(router).provide('t43-example', {
  chiefComplaint: '复诊随访，间断咳嗽 3 天',
  presentIllness: '患者自述近 3 天偶有干咳，夜间较明显，今日来院复诊。',
  treatmentHistory: '本次就诊前未自行服药。',
  physicalExamination: '神志清楚，呼吸平稳。',
  vitalSigns: [{ name: '体温', value: '36.6', unit: '℃' }]
})

// 模式取自演示后端，不能由浏览器通过 URL 切换。
async function start() {
  const response = await fetch('/record-demo/mode', { cache: 'no-store', signal: AbortSignal.timeout(8000) })
  if (!response.ok) throw new Error()
  const { mode } = await response.json()
  if (mode !== 'mock' && mode !== 'deepseek') throw new Error()
  app.provide('t43-mode', mode).provide('t43-options', markRaw(DemoOptions)).mount('#app')
}
start().catch(() => {
  document.getElementById('app')!.textContent = '无法确认演示模式，请检查本机病历演示服务后刷新。'
})
