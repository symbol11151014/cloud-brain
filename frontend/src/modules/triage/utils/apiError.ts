/**
 * 从 axios 错误中提取后端返回的中文业务消息。
 * axios 默认 error.message 是英文（如 "Request failed with status code 409"），
 * 不能直接展示给患者；后端的人话提示在响应体 message 字段里。
 */
export function apiMessage(error: unknown): string {
  const err = error as {
    response?: { data?: { message?: string } }
    name?: string
    message?: string
  } | null
  // 响应体里的后端中文消息优先；其次取 TriageApiError 已还原的 message（封装层保证是中文）
  if (err?.response?.data?.message) return err.response.data.message
  if (err?.name === 'TriageApiError' && err.message) return err.message
  return ''
}

/** 网络层失败（断网/超时/DNS）：请求未到达后端，与业务错误区分展示 */
export function isNetworkError(error: unknown): boolean {
  const err = error as { isAxiosError?: boolean; response?: unknown } | null
  return Boolean(err?.isAxiosError) && !err?.response
}
