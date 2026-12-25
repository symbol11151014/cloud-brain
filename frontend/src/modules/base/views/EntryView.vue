<script setup lang="ts">
// 全局入口：已登录用户按身份分流，未登录由路由守卫送往登录页。
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()

onMounted(() => {
  router.replace(auth.user?.role === 'DOCTOR' ? '/doctor/waiting' : '/patient/home')
})
</script>

<template>
  <main class="base">
    <section class="blank" aria-live="polite">正在进入您的工作台…</section>
  </main>
</template>

<style scoped src="./workspace.css"></style>
