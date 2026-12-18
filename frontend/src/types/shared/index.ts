export type { components, paths, operations } from './openapi'
export type * from './models'
export interface ApiResponse<T> { code: number; message: string; data: T | null; traceId: string }
export interface PageResult<T> { records: T[]; total: number; pageNum: number; pageSize: number }
