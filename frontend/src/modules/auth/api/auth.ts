// 认证模块接口封装 · 与 docs/api/06-公共接口文档.md 的登录/当前用户定义一致
import { http } from '../../../api/http'
import type { ApiResponse } from '../../../types/shared'
import type { CurrentUserDTO, LoginRequest, LoginResult } from '../types/auth'

/**
 * 本地演示开关（frontend/.env.local 配置，默认关闭，示例见 .env.example）：
 * VITE_USE_MOCK_AUTH=1：后端 /auth/login 未就绪时本地模拟登录（仅接受演示账号），
 * 后端登录接口上线后关闭并删除本开关。
 */
export const USE_MOCK_AUTH = import.meta.env.VITE_USE_MOCK_AUTH === '1'

/** 统一解包 ApiResponse：code != 0 视为业务失败 */
function unwrap<T>(payload: ApiResponse<T>): T {
  if (payload.code !== 0 || payload.data === null) {
    throw new Error(payload.message || '请求失败，请稍后重试')
  }
  return payload.data
}

/** 本地演示登录结果 · 字段与 LoginResult 合同示例一致 */
const MOCK_LOGIN_RESULT: LoginResult = {
  accessToken: 'demo-token',
  expiresIn: 3600,
  user: { userId: '1201', role: 'PATIENT', patientId: '101' },
}

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

/** POST /auth/login · 公开接口，账号验证通过后签发访问令牌 */
export async function login(request: LoginRequest): Promise<LoginResult> {
  if (USE_MOCK_AUTH) {
    await sleep(300)
    // 与合同示例账号一致；其余账号按 401/20002 账号或密码错误处理
    if (request.username === 'demo_patient' && request.password === 'demo-only') {
      return MOCK_LOGIN_RESULT
    }
    throw new Error('账号或密码错误')
  }
  const payload = await http.post<ApiResponse<LoginResult>>('/auth/login', request)
  return unwrap(payload.data)
}

/** GET /auth/me · 返回当前登录用户，Bearer 令牌由 http.ts 请求拦截器统一附带 */
export async function fetchCurrentUser(): Promise<CurrentUserDTO> {
  const payload = await http.get<ApiResponse<CurrentUserDTO>>('/auth/me')
  return unwrap(payload.data)
}

