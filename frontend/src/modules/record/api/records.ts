import { http } from '../../../api/http'
import { loadTriageSummary } from '../../../api/triageSummary'
import type { ApiResponse, PageResult, components } from '../../../types/shared'

// 公共接口直接引用生成的类型。版本、摘要和质检结果仅在病历页面使用。
export type S = components['schemas']
export type Revision = { snapshot: S['RecordResult']; savedAt: string }
export type HistoryDigest = { sources: S['MedicalRecordSummaryDTO'][]; summary: string; mock: boolean }
export type Quality = { findings: string[]; advice: string; mock: boolean; version: number }
const root = '/records'
const keyHeader = (key: string) => ({ headers: { 'Idempotency-Key': key } })

// 普通接口同时检查业务码和数据。无摘要的 204 响应、PDF 文件在各自的方法里处理。
async function data<T>(request: Promise<{ data: ApiResponse<T> }>): Promise<T> {
  const { data: result } = await request
  if (result?.code !== 0 || !result.data) throw new Error(result?.message || '接口未返回有效数据，请检查登录和联调环境')
  return result.data
}

// 按页读取完整列表。若总数未满足却读到空页，停止请求并提示重新读取。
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
  // 后端返回文件流。临时下载地址在浏览器开始下载后释放，避免持续占用内存。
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
  // 直接挂号可能正常返回 204。其他错误继续抛出，避免把服务故障误认为没有摘要。
  triage: loadTriageSummary,
  profile: (id: string) => data<S['HealthProfileDTO']>(http.get(root + '/health-profiles/' + id)),
  // 诊断和处方来自二组。处方只取已确认项，未处理草稿由后端在归档前单独检查。
  diagnoses: (encounterId: string) => list<S['DiagnosisDTO']>('/prescriptions/diagnoses', { encounterId }),
  prescriptions: (encounterId: string) => list<S['PrescriptionDTO']>('/prescriptions', { encounterId, status: 'CONFIRMED' }),
  history: (patientId: string) => list<S['MedicalRecordSummaryDTO']>(root, { patientId }),
  create: (body: S['WorkflowRequest']) => data<S['WorkflowResult']>(http.post(root + '/workflows', body)),
  execute: (id: string, key: string) =>
    data<S['WorkflowResult']>(http.post(root + '/workflows/' + id + '/execute', null, keyHeader(key))),
  flow: (id: string) => data<S['WorkflowResult']>(http.get(root + '/workflows/' + id)),
  note: (body: S['NoteRequest']) => data<S['NoteResult']>(http.post(root + '/clinical-notes', body)),
  extract: (body: S['ExtractionRequest']) => data<S['ClinicalInfoDTO']>(http.post(root + '/extractions', body)),
  // 建档与归档使用幂等键防止重复写入，编辑通过版本号检测覆盖冲突。
  draft: (body: S['RecordDraftRequest'], key: string) =>
    data<S['RecordResult']>(http.post(root + '/drafts', body, keyHeader(key))),
  edit: (id: string, body: S['RecordEdit']) => data<S['RecordResult']>(http.put(root + '/' + id, body)),
  detail: (id: string) => data<S['RecordResult']>(http.get(root + '/' + id)),
  archive: (id: string, version: number, key: string) =>
    data<S['RecordResult']>(http.post(root + '/' + id + '/archive', { version, confirmed: true }, keyHeader(key))),
}

export type Citation = { field: string; sourceId: string; version: number; modified?: boolean }
export type Content = { clinicalInfo: S['ClinicalInfoDTO']; assessment: string; references: Citation[]; accepted: string[] }
export type Copy = { revision: number; baseVersion: number; content?: Content; savedAt?: string }
export type Source = { diagnoses: S['DiagnosisDTO'][]; prescriptions: S['PrescriptionDTO'][]; digest: string }
export type State = { formal?: S['RecordResult']; copy: Copy; baseVersion: number; source?: Source; references?: Citation[] }
export type Report = { batch: string; mode: string; version: number; issues: { level: 'BLOCK'|'RISK'|'TIP'; field: string; message: string }[] }
export type EventRow = { id: string; eventTime: string; actor: string; version?: number; recordId?: string; action: string; result: string; code: number; trace: string; fields: string }

const visitPath = (v: string) => root + '/encounters/' + v
export const desk = {
  load: (v:string) => data<State>(http.get(visitPath(v)+'/working-copy')),
  save: (v:string, expectedRevision:number, baseVersion:number, content:Content, key:string) =>
    data<number>(http.put(visitPath(v)+'/working-copy',{ expectedRevision, baseVersion, content },keyHeader(key))),
  discard: (v:string, expectedRevision:number) => data<number>(http.delete(visitPath(v)+'/working-copy',
    { params:{expectedRevision}, ...keyHeader(crypto.randomUUID()) })),
  commit: (v:string, expectedRevision:number, baseVersion:number, sourceDigest:string, key:string) =>
    data<{record:S['RecordResult']; revision:number}>(http.post(visitPath(v)+'/commit',
      {expectedRevision,baseVersion,sourceDigest},keyHeader(key))),
  polish: (v:string,field:string,text:string) => data<{text:string;mock:boolean}>(http.post(visitPath(v)+'/polish',{field,text})),
  inspect: (id:string,version:number,manual:boolean) => data<Report>(http.post(root+'/'+id+'/inspection',null,{params:{version,manual}})),
  review: (id:string,report:Report,reasons:Record<string,string>,key:string) =>
    data<string>(http.post(root+'/'+id+'/reviews',{batch:report.batch,version:report.version,reasons},keyHeader(key))),
  search: (v:string,params:object) => data<S['RecordResult'][]>(http.get(visitPath(v)+'/history',{params})),
  events: (v:string,params:object) => data<EventRow[]>(http.get(visitPath(v)+'/audit-events',{params})),
}
