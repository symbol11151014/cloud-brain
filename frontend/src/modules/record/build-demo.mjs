// 独立演示不加载联合项目的登录页和路由守卫，产物与正式 dist 分开。
import { fileURLToPath } from 'node:url'
import { build } from 'vite'
import vue from '@vitejs/plugin-vue'

await build({
  root: fileURLToPath(new URL('.', import.meta.url)),
  configFile: false,
  plugins: [vue()],
  build: { outDir: '../../../dist-record' }
})
