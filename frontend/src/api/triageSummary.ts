import { isAxiosError } from 'axios'
import { http } from './http'
import type { ApiResponse, components } from '../types/shared'

type Summary = components['schemas']['TriageSummaryDTO']

export async function loadTriageSummary(id: string): Promise<Summary | undefined> {
  const response = await http.get<ApiResponse<Summary>>('/triage/encounters/' + id + '/summary')
    .catch(error => {
      if (isAxiosError(error) && error.response?.status === 404) {
        throw new Error('就诊不存在，请核对就诊编号后重新载入。')
      }
      throw error
    })
  if (response.status === 204) return undefined
  const result = response.data
  if (response.status !== 200 || result?.code !== 0 || !result.data) {
    throw new Error('导诊摘要响应异常，请重新载入。')
  }
  if (result.data.encounterId !== id) throw new Error('导诊摘要与本次就诊不匹配。')
  return result.data
}
