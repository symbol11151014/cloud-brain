// 认证模块状态 · 登录令牌与当前用户，持久化到 localStorage
// 持久化 key 与 src/api/http.ts 拦截器保持同一约定（http.ts 不 import 本文件，避免循环依赖）
import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { ensureAuthInterceptors, setAuthExpiryHandler } from '../httpAuth'
import { fetchCurrentUser, login as loginApi } from '../api/auth'
import type { CurrentUserDTO, LoginRequest } from '../types/auth'

const TOKEN_KEY = 'auth.token'
const USER_KEY = 'auth.user'

/** 读取本地缓存的用户信息，并做最小结构校验，损坏数据直接清除 */
function readStoredUser(): CurrentUserDTO | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    const parsed = JSON.parse(raw) as CurrentUserDTO
    if (parsed && typeof parsed.userId === 'string' && typeof parsed.role === 'string') {
      return parsed
    }
  } catch {
    // 解析失败按无缓存处理
  }
  localStorage.removeItem(USER_KEY)
  return null
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const user = ref<CurrentUserDTO | null>(readStoredUser())

  /** 患者编号：患者角色登录后必填，用于会话隔离与挂号归属 */
  const patientId = computed(() => (user.value?.role === 'PATIENT' ? user.value?.patientId || '' : ''))

  async function login(request: LoginRequest): Promise<void> {
    const result = await loginApi(request)
    token.value = result.accessToken
    user.value = result.user
    localStorage.setItem(TOKEN_KEY, result.accessToken)
    localStorage.setItem(USER_KEY, JSON.stringify(result.user))
  }

  /** 用令牌重新拉取当前用户（如登录后需要确认身份时使用） */
  async function refreshCurrentUser(): Promise<void> {
    if (!token.value) return
    user.value = await fetchCurrentUser()
    localStorage.setItem(USER_KEY, JSON.stringify(user.value))
  }

  function logout(): void {
    token.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  // 首次使用认证模块时注册请求拦截器（token 注入与 401 处理），幂等
  ensureAuthInterceptors()

  // 请求层收到 401 时，同步清空本 store 的内存状态，避免“localStorage 已清、页面仍显示已登录”
  setAuthExpiryHandler(() => {
    token.value = ''
    user.value = null
  })

  return { token, user, patientId, login, refreshCurrentUser, logout }
})
