import { http } from '../../../api/http'
import type { ApiResponse, PageResult, components } from '../../../types/shared'

export type S = components['schemas']
const root = '/records'
const keyHeader = (key: string) => ({ headers: { 'Idempotency-Key': key } })

async function data<T>(request: Promise<{ data: ApiResponse<T> }>): Promise<T> {
  const { data: result } = await request
  if (result?.code !== 0 || !result.data) throw new Error(result?.message || '接口未返回有效数据，请检查登录和联调环境')
  return result.data
}

async function list<T>(url: string, params: Record<string, string>) {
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

export const records = {
  me: () => data<S['CurrentUserDTO']>(http.get('/auth/me')),
  encounter: (id: string) => data<S['EncounterDTO']>(http.get('/encounters/' + id)),
  async triage(id: string) {
    const response = await http.get('/triage/encounters/' + id + '/summary')
    if (response.status === 204) return undefined
    return data<S['TriageSummaryDTO']>(Promise.resolve(response))
  },
  profile: (id: string) => data<S['HealthProfileDTO']>(http.get(root + '/health-profiles/' + id)),
  diagnoses: (encounterId: string) => list<S['DiagnosisDTO']>('/prescriptions/diagnoses', { encounterId }),
  prescriptions: (encounterId: string) => list<S['PrescriptionDTO']>('/prescriptions', { encounterId, status: 'CONFIRMED' }),
  history: (patientId: string) => list<S['MedicalRecordSummaryDTO']>(root, { patientId }),
  create: (body: S['WorkflowRequest']) => data<S['WorkflowResult']>(http.post(root + '/workflows', body)),
  execute: (id: string, key: string) =>
    data<S['WorkflowResult']>(http.post(root + '/workflows/' + id + '/execute', null, keyHeader(key))),
  flow: (id: string) => data<S['WorkflowResult']>(http.get(root + '/workflows/' + id)),
  note: (body: S['NoteRequest']) => data<S['NoteResult']>(http.post(root + '/clinical-notes', body)),
  extract: (body: S['ExtractionRequest']) => data<S['ClinicalInfoDTO']>(http.post(root + '/extractions', body)),
  draft: (body: S['RecordDraftRequest'], key: string) =>
    data<S['RecordResult']>(http.post(root + '/drafts', body, keyHeader(key))),
  edit: (id: string, body: S['RecordEdit']) => data<S['RecordResult']>(http.put(root + '/' + id, body)),
  detail: (id: string) => data<S['RecordResult']>(http.get(root + '/' + id)),
  archive: (id: string, version: number, key: string) =>
    data<S['RecordResult']>(http.post(root + '/' + id + '/archive', { version, confirmed: true }, keyHeader(key))),
}
