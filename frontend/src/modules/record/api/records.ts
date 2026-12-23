import { http } from '../../../api/http'
import type { ApiResponse, PageResult, components } from '../../../types/shared'

export type S = components['schemas']
export type Revision = { snapshot: S['RecordResult']; savedAt: string }
export type HistoryDigest = { sources: S['MedicalRecordSummaryDTO'][]; summary: string; mock: boolean }
export type Quality = { findings: string[]; advice: string; mock: boolean; version: number }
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
  quality: (id: string, version: number) =>
    data<Quality>(http.post(root + '/' + id + '/quality', null, { params: { version } })),
  digest: (id: string) => data<HistoryDigest>(http.post(root + '/encounters/' + id + '/history-digest')),
  revisions: (id: string) => data<Revision[]>(http.get(root + '/' + id + '/revisions')),
  async exportPdf(id: string) {
    const response = await http.get<Blob>(root + '/' + id + '/pdf', { responseType: 'blob' })
    if (response.data.type !== 'application/pdf') throw new Error('未能获取归档文件，请检查权限')
    const url = URL.createObjectURL(response.data)
    const link = document.createElement('a')
    link.href = url
    link.download = '病历-' + id + '.pdf'
    link.click()
    setTimeout(() => URL.revokeObjectURL(url), 30000)
  },
  me: () => data<S['CurrentUserDTO']>(http.get('/auth/me')),
  encounter: (id: string) => data<S['EncounterDTO']>(http.get('/encounters/' + id)),
  // 每次就诊只完成一次，刷新页面后重试仍复用同一键。
  complete: (id: string) => data<S['EncounterDTO']>(
    http.post('/encounters/' + id + '/complete', null, keyHeader('emr-complete-' + id))),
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
