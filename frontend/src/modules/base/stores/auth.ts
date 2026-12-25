import { defineStore } from 'pinia'
import { ref } from 'vue'
import { auth, type S } from '../api/auth'
import { clearToken, getToken, setToken } from '../../../api/authToken'

// 全局唯一登录态：令牌持久化在本地，用户身份来自 /auth/me。
export const useAuthStore = defineStore('base-auth', () => {
  const token = ref(getToken())
  const user = ref<S['CurrentUserDTO']>()

  async function login(username: string, password: string) {
    const result = await auth.login({ username, password })
    setToken(result.accessToken)
    token.value = result.accessToken
    user.value = result.user
  }

  // 刷新页面后恢复身份；401 由 http 拦截器统一清令牌并回登录页。
  async function ensureUser() {
    if (!token.value || user.value) return
    user.value = await auth.me()
  }

  function logout() {
    clearToken()
    token.value = ''
    user.value = undefined
  }

  return { token, user, login, ensureUser, logout }
})
