import axios from 'axios'
import { clearToken, getToken } from './authToken'

// 认证实现由公共模块统一添加，模块内不重复创建实例。
export const http = axios.create({ baseURL: '/api/v1', timeout: 60000 })

// 已登录时自动携带令牌；未登录不附加，便于本地联调时按接口手动指定演示令牌。
http.interceptors.request.use(config => {
  const token = getToken()
  if (token) config.headers.Authorization = 'Bearer ' + token
  return config
})

// 令牌失效统一清除登录态并回登录页；登录接口本身的 401 是账号或密码错误，不在此列。
// 本地令牌与 Pinia Store 一起重置，避免守卫误判仍在登录；SSR/测试环境只清令牌不做跳转。
http.interceptors.response.use(
  response => response,
  error => {
    if (axios.isAxiosError(error) && error.response?.status === 401
      && error.config?.url !== '/auth/login') {
      clearToken()
      if (typeof window !== 'undefined') {
        void Promise.all([
          import('../modules/base/stores/auth'),
          import('../router'),
        ]).then(([{ useAuthStore }, { default: router }]) => {
          useAuthStore().logout()
          if (router.currentRoute.value.path !== '/login') {
            router.push('/login').catch(() => {})
          }
        })
      }
    }
    return Promise.reject(error)
  },
)
