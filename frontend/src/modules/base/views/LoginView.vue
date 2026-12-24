<script setup lang="ts">
// 登录页：公共基础模块统一签发令牌，成功后按身份分流到对应工作台。
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const username = ref('')
const password = ref('')
const busy = ref(false)
const error = ref('')

async function submit() {
  if (busy.value) return
  if (!username.value.trim() || !password.value) { error.value = '请输入账号和密码。'; return }
  busy.value = true
  error.value = ''
  try {
    await auth.login(username.value.trim(), password.value)
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
      ? route.query.redirect
      : ''
    await router.replace(redirect || (auth.user?.role === 'DOCTOR' ? '/doctor/waiting' : '/patient/home'))
  } catch (e) {
    error.value = isAxiosError(e)
      ? e.response?.status === 401 ? '账号或密码错误，请重新输入。'
        : e.response?.data?.message || '登录服务不可用，请检查后端联调环境。'
      : e instanceof Error ? e.message : '登录失败，请稍后重试。'
  } finally { busy.value = false }
}
</script>

<template>
  <main class="base login">
    <section>
      <header>
        <div class="brand"><span aria-hidden="true">医</span></div>
        <h1>东软云医院 · 云脑诊疗</h1>
      </header>
      <p>患者登录后可导诊与挂号，医生登录后进入候诊工作台。</p>
      <div v-if="error" class="banner error" role="alert">{{ error }}</div>
      <form @submit.prevent="submit">
        <label>账号
          <input v-model.trim="username" name="username" autocomplete="username" placeholder="请输入账号">
        </label>
        <label>密码
          <input v-model="password" type="password" name="password" autocomplete="current-password" placeholder="请输入密码">
        </label>
        <div class="actions">
          <button class="primary" type="submit" :disabled="busy || !username.trim() || !password">
            {{ busy ? '登录中…' : '登 录' }}
          </button>
        </div>
      </form>
    </section>
  </main>
</template>

<style scoped>
.login section { max-width:420px; margin:12vh auto }
</style>
<style scoped src="./workspace.css"></style>
