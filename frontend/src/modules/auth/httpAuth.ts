// 认证模块的请求层接入 · 自注册到共享 http 实例（不改公共 http.ts）
// 本文件随认证模块加载时注册一次；其他模块暂不注入令牌，
// 待全项目统一接入 JWT 后由公共登录方案（耿旖谦·全局路由）收口。
import axios from 'axios'
import { http } from '../../api/http'

// 登录令牌持久化 key 与 stores/auth.ts 保持同一约定
const TOKEN_KEY = 'auth.token'
const USER_KEY = 'auth.user'

/** 401 时同步清空 Pinia 内存登录态的回调（由 stores/auth.ts 注册，避免本文件依赖 store） */
let authExpiryHandler: (() => void) | null = null
let handlingAuthExpiry = false
let registered = false

export function setAuthExpiryHandler(handler: (() => void) | null): void {
  authExpiryHandler = handler
}

/** 注册认证相关拦截器；幂等，重复调用不重复注册 */
export function ensureAuthInterceptors(): void {
  if (registered) return
  registered = true

  // 请求拦截：已登录时统一附带 Authorization: Bearer <token>。
  // 请求自身已显式指定 Authorization（如导诊聊天接口的本地联调身份）时不覆盖。
  // 注意：正式 JWT 后端就绪后需移除演示身份头及 VITE_USE_TRIAGE_AUTH 开关，
  // 届时所有请求统一由本拦截器附加当前登录令牌。
  http.interceptors.request.use((config) => {
    const token = localStorage.getItem(TOKEN_KEY)
    if (token && !config.headers.Authorization) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  })

  // 响应拦截：401（未登录或令牌过期）时清除登录态并跳转登录页。
  // - 登录接口自身的 401（账号或密码错误）由登录页展示，不触发全局登出
  // - handlingAuthExpiry 防止并发 401 重复清态/跳转；跳转为整页加载，完成后标志自然复位
  http.interceptors.response.use(
    (response) => response,
    (error) => {
      if (
        axios.isAxiosError(error)
        && error.response?.status === 401
        && !error.config?.url?.includes('/auth/login')
        && !handlingAuthExpiry
        && !location.pathname.startsWith('/login')
      ) {
        handlingAuthExpiry = true
        localStorage.removeItem(TOKEN_KEY)
        localStorage.removeItem(USER_KEY)
        authExpiryHandler?.()
        const redirect = encodeURIComponent(location.pathname + location.search)
        location.href = `/login?redirect=${redirect}`
      }
      return Promise.reject(error)
    },
  )
}
