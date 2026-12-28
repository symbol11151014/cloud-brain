/**
 * 从 axios 错误中提取后端返回的中文业务消息。
 * axios 默认 error.message 是英文（如 "Request failed with status code 409"），
 * 不能直接展示给患者；后端的人话提示在响应体 message 字段里。
 */
export function apiMessage(error: unknown): string {
  return (error as { response?: { data?: { message?: string } } } | null)?.response?.data?.message ?? ''
}
