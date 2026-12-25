import { http } from '../../../api/http'
import type { ApiResponse, components } from '../../../types/shared'

export type S = components['schemas']

async function data<T>(request: Promise<{ data: ApiResponse<T> }>): Promise<T> {
  const { data: result } = await request
  if (result?.code !== 0 || !result.data) throw new Error(result?.message || '接口未返回有效数据，请检查登录和联调环境')
  return result.data
}

export const auth = {
  // 公共基础模块负责签发令牌，页面一律经 stores/auth.ts 使用登录态。
  login: (body: S['LoginRequest']) => data<S['LoginResult']>(http.post('/auth/login', body)),
  me: () => data<S['CurrentUserDTO']>(http.get('/auth/me')),
}
