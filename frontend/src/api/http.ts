import axios from 'axios'

// 认证实现由公共模块统一添加，模块内不重复创建实例。
export const http = axios.create({ baseURL: '/api/v1', timeout: 60000 })

// 登录令牌持久化 key 与 src/modules/auth/stores/auth.ts 保持同一约定
const TOKEN_KEY = 'auth.token'
const USER_KEY = 'auth.user'

// 401 时同步清空 Pinia 内存登录态的回调。
// 由认证模块（stores/auth.ts）注册，http.ts 不直接依赖 store，避免循环依赖；
// store 尚未初始化时仅清理 localStorage，页面刷新后状态自然一致。
let authExpiryHandler: (() => void) | null = null
let handlingAuthExpiry = false

export function setAuthExpiryHandler(handler: (() => void) | null): void {
  authExpiryHandler = handler
}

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
