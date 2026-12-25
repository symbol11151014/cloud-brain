// 登录令牌统一存取：http 实例与 base 模块共用，避免相互依赖。
// 环境无可用 localStorage（SSR、Node 测试）时静默降级为空令牌。
const KEY = 'cloud-hospital-access-token'

function store(): Storage | undefined {
  try {
    return typeof localStorage?.getItem === 'function' ? localStorage : undefined
  } catch {
    return undefined
  }
}

export function getToken(): string {
  return store()?.getItem(KEY) || ''
}

export function setToken(token: string): void {
  store()?.setItem(KEY, token)
}

export function clearToken(): void {
  store()?.removeItem(KEY)
}
