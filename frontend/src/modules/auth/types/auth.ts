// 认证模块类型 · LoginRequest/LoginResult 为请求/响应模型（非 DTO 后缀），
// 团队约定 models.ts 仅导出 DTO 与枚举，因此从生成的 openapi schema 直接取型。
import type { components } from '../../../types/shared/openapi'
import type { CurrentUserDTO } from '../../../types/shared'

export type LoginRequest = components['schemas']['LoginRequest']
export type LoginResult = components['schemas']['LoginResult']
export type { CurrentUserDTO }
