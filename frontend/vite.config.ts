import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  // 本地联调：代理到正式登录后端（默认 8080，与 Apifox 契约文档一致）。
  // 显式写 127.0.0.1：部分环境下 localhost 会被解析成 ::1，导致代理 ECONNREFUSED。
  // 需要临时指向其他端口（如本地 H2 环境）时改这里，勿提交。
  server: { port: 5173, proxy: { '/api': 'http://127.0.0.1:8080' } },
})
