import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import router from './router'
import App from './App.vue'

// 注册 Element Plus：骨架未配置按需导入插件，各组页面均依赖全局注册。
// 注意：本文件为公共文件，本次改动需要在 PR 描述中说明。
createApp(App).use(createPinia()).use(router).use(ElementPlus).mount('#app')
