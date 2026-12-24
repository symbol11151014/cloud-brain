import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  // 本地联调：H2 环境后端跑在 8081（8080 被需正式登录的后端占用，会返回 403）。
  // 提交前如组里统一用 8080，把这里改回 http://localhost:8080 即可。
  server: { port: 5173, proxy: { '/api': 'http://localhost:8081' } },
})
