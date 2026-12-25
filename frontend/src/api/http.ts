import axios from 'axios'

// 认证实现由公共模块统一添加，模块内不重复创建实例。
export const http = axios.create({ baseURL: '/api/v1', timeout: 60000 })

// 登录令牌持久化 key 与 src/modules/auth/stores/auth.ts 保持同一约定
const TOKEN_KEY = 'auth.token'
const USER_KEY = 'auth.user'

// 请求拦截：已登录时统一附带 Authorization: Bearer <token>。
// 请求自身已显式指定 Authorization（如导诊聊天接口的本地联调身份）时不覆盖。
http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截：401（未登录或令牌过期）时清除登录态并跳转登录页
http.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      if (!location.pathname.startsWith('/login')) {
        const redirect = encodeURIComponent(location.pathname + location.search)
        location.href = `/login?redirect=${redirect}`
      }
    }
    return Promise.reject(error)
  },
)
