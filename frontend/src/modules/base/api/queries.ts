import { http } from '../../../api/http'
import type { ApiResponse, PageResult, components } from '../../../types/shared'

export type S = components['schemas']

async function data<T>(request: Promise<{ data: ApiResponse<T> }>): Promise<T> {
  const { data: result } = await request
  if (result?.code !== 0 || !result.data) throw new Error(result?.message || '接口未返回有效数据，请检查登录和联调环境')
  return result.data
}

async function list<T>(url: string, params: Record<string, string> = {}): Promise<T[]> {
  const rows: T[] = []
  let pageNum = 1
  for (;;) {
    const page = await data<PageResult<T>>(http.get(url, { params: { ...params, pageNum, pageSize: 100 } }))
    rows.push(...page.records)
    if (rows.length >= page.total) return rows
    if (!page.records.length) throw new Error('分页数据不完整，请重新读取')
    pageNum++
  }
}

// 患者首页与医生候诊页共用的基础查询；挂号流程的选择组件也应复用这批接口。
export const queries = {
  patient: (id: string) => data<S['PatientDTO']>(http.get('/patients/' + id)),
  doctor: (id: string) => data<S['DoctorDTO']>(http.get('/doctors/' + id)),
  departments: () => list<S['DepartmentDTO']>('/departments'),
  encounters: (status?: string, visitDate?: string) =>
    list<S['EncounterQueueItemDTO']>('/encounters', {
      ...(status ? { status } : {}),
      ...(visitDate ? { visitDate } : {}),
    }),
  encounter: (id: string) => data<S['EncounterDTO']>(http.get('/encounters/' + id)),
  registration: (id: string) => data<S['RegistrationDTO']>(http.get('/triage/registrations/' + id)),
  sessions: () => list<S['SessionHistoryItem']>('/triage/sessions'),
  sessionSummary: (id: string) => data<S['TriageSummaryDTO']>(http.get('/triage/sessions/' + id + '/summary')),
  // 每次就诊只开始一次，重试仍复用同一键，后端按幂等语义返回。
  start: (id: string) => data<S['EncounterDTO']>(
    http.post('/encounters/' + id + '/start', null, { headers: { 'Idempotency-Key': 'encounter-start-' + id } })),
}
