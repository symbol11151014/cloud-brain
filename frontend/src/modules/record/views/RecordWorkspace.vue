<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { records, desk, type Content, type Citation, type State, type Report, type Source, type EventRow, type S, type Revision, type HistoryDigest } from '../api/records'
import RevisionCompare from '../components/RevisionCompare.vue'

const route = useRoute()
const router = useRouter()
const drawer=ref<'history'|'tools'>()
const demo=location.host==='127.0.0.1:18043'
// 输入框里的编号可以随时改动。实际读写使用载入成功后的 visit，避免误写到别的就诊。
const entered = ref(String(route.query.encounterId || ''))
const user = ref<S['CurrentUserDTO']>()
const visit = ref<S['EncounterDTO']>()
const profile = ref<S['HealthProfileDTO']>()
const history = ref<S['MedicalRecordSummaryDTO'][]>([])
const preview = ref<S['RecordResult']>()
const patientReady = ref(false)
const locating = ref(false)
const flow = ref<S['WorkflowResult']>()
const note = ref<S['NoteResult']>()
const record = ref<S['RecordResult']>()
// 预览只切换查看对象，保留当前就诊正在编辑的表单。
const displayed = computed(() => preview.value ?? record.value)
const versions = ref<Revision[]>()
const digest = ref<HistoryDigest>()

watch(displayed, () => { versions.value = undefined })
const dx = ref<S['DiagnosisDTO'][]>([])
const rx = ref<S['PrescriptionDTO'][]>([])
const intent = ref('')
const rule = ref('STANDARD')
const clinical = ref<S['ClinicalInfoDTO']>({ encounterId: '', chiefComplaint: '', presentIllness: '' })
const assessment = ref('')
const saved = ref('')
const reviewed = ref(false)
const busy = ref(false)
const notice = ref('')
const error = ref('')
const doctor = computed(() => user.value?.role === 'DOCTOR')
const completionFailed = ref(false)
// 完成就诊只作用于当前接诊医生的本次归档，查看历史记录时隐藏该入口。
const ownArchive = computed(() => {
  const e = visit.value
  const s = record.value?.summary
  return !preview.value && doctor.value && !!e && s?.status === 'ARCHIVED'
    && e.doctorId === user.value?.doctorId && s.doctorId === e.doctorId
    && s.encounterId === e.encounterId && s.patientId === e.patientId
})
const frozen = computed(() => record.value?.summary.status === 'ARCHIVED' || visit.value?.status !== 'IN_PROGRESS')
// 把表单和诊疗意见一起比较。任何修改都会让上一次审核和质检结果失效。
const citations = ref<Citation[]>([])
const fingerprint = computed(() => JSON.stringify([clinical.value, assessment.value,citations.value]))
const dirty = computed(() => saved.value !== fingerprint.value)
const step = computed(() => record.value ? 3 : note.value ? 2 : flow.value?.status === 'SUCCEEDED' ? 1 : 0)
watch(fingerprint, () => { report.value=undefined; reviewed.value = false })
const keys = new Map<string, string>()
// 相同操作和内容重试时沿用原键，内容改变才生成新键。重新载入就诊时清空。
function key(op: string, payload: unknown) {
  const name = JSON.stringify([op, payload])
  if (!keys.has(name)) keys.set(name, crypto.randomUUID())
  return keys.get(name)!
}
const values = (items?: string[]) => items ? items.join('、') || '已核实无' : '未提供'
const names = (list: S['DiagnosisDTO'][]) => list.map(x => x.diagnosisName).join('、') || '暂无确认诊断'
const meds = (list: S['PrescriptionDTO'][]) => list.flatMap(p => p.items.map(i =>
  [i.drugName, i.dosage, i.frequency, i.route, i.duration, i.quantity + i.unit].join(' · ')))
const rxIds = () => rx.value.map(p => p.prescriptionId)

// 请求执行期间禁用重复点击。无论成功还是失败都恢复操作按钮。
async function run(task: () => Promise<void>) {
  if (busy.value) return
  busy.value = true
  error.value = notice.value = ''
  try { await task() }
  catch (e) {
    reviewed.value = false
    if(isAxiosError(e) && [401,403].includes(e.response?.status??0)){
      stopTimers()
      visit.value=preview.value=record.value=user.value=profile.value=undefined
      history.value=[];events.value=[];matches.value=[]
    }
    error.value = isAxiosError(e) ? e.response?.data?.message || '服务不可用，请检查登录状态、网络及跨组接口'
      : e instanceof Error ? e.message : '操作失败'
  } finally { busy.value = false }
}

// 以服务端返回的版本为准。复制临床字段后再编辑，避免改写已保存的数据。
function apply(r: S['RecordResult']) {
  record.value = r
  clinical.value = JSON.parse(JSON.stringify(r.clinicalInfo))
  assessment.value = r.assessment
  saved.value = fingerprint.value
  reviewed.value = false
}

// 就诊号不是病历号。仅从登录患者本人的归档列表中取得病历号，详情还要再次核对归属。
watch([patientReady, () => route.query.encounterId], async ([ready, id], _, onCleanup) => {
  if (!ready || user.value?.role !== 'PATIENT') return
  const patientId = user.value.patientId
  preview.value = undefined
  notice.value = error.value = ''
  if (id === undefined) return
  if (typeof id !== 'string' || !/^[1-9][0-9]{0,18}$/.test(id)) {
    notice.value = '就诊编号无效，请从历史列表选择病历。'
    return
  }
  const row = history.value.find(item => item.encounterId === id)
  if (!row) {
    notice.value = '该次就诊暂无可查看的已归档病历。'
    return
  }
  // 同页切换就诊时，先前请求即使更晚返回，也不能覆盖当前病历。
  let active = true
  locating.value = true
  onCleanup(() => { active = false; locating.value = false })
  try {
    const detail = await records.detail(row.recordId)
    if (!active) return
    const s = detail.summary
    if (s.patientId !== patientId || s.encounterId !== id || s.recordId !== row.recordId || s.status !== 'ARCHIVED') {
      error.value = '病历信息不匹配，已停止展示。'
      return
    }
    preview.value = detail
  } catch (e) {
    if (!active) return
    if (isAxiosError(e) && [401, 403].includes(e.response?.status ?? 0)) {
      patientReady.value = false
      history.value = []
      error.value = '访问权限已失效，请重新登录。'
    } else error.value = '病历详情加载失败，请稍后重试。'
  } finally {
    if (active) locating.value = false
  }
})

function selectRecord(row?: S['MedicalRecordSummaryDTO']) {
  if (user.value?.role === 'PATIENT') {
    if (row && row.encounterId === route.query.encounterId) {
      if (!preview.value) void run(load)
      return
    }
    void router.replace({ query: { ...route.query, encounterId: row?.encounterId }, hash: route.hash })
  } else if (row) void run(async () => { preview.value = await records.detail(row.recordId) })
  else preview.value = undefined
}

// 患者进入自己的病历列表。医生有病历就恢复原稿，没有才尝试预填导诊主诉。
async function load() {
  if(writing) await writing
  if (unsynced.value && !window.confirm('重新载入会放弃未保存内容，确定继续？')) return
  stopTimers()
  drawer.value=undefined
  incoming.value=source.value=report.value=undefined
  citations.value=[]; accepted.value=[]; suggestions.value=[]; matches.value=[]; events.value=[]; syncStatus.value=""
  dx.value=[]; rx.value=[]; reasons.value={}; action.value=outcome.value=""
  filters.value={start:"",end:"",word:"",diagnosis:"",page:1}
  visit.value = profile.value = preview.value = flow.value = note.value = record.value = undefined
  user.value = undefined
  digest.value = undefined
  intent.value = ''
  rule.value = 'STANDARD'
  patientReady.value = false
  history.value = []
  assessment.value = ''
  keys.clear()
  completionFailed.value = false
  const me = await records.me()
  user.value = me
  if (me.role === 'PATIENT') {
    if (!me.patientId) throw new Error('未获取患者身份，请重新登录。')
    history.value = (await records.history(me.patientId))
      .filter(row => row.status === 'ARCHIVED' && row.patientId === me.patientId)
    patientReady.value = true
    return
  }
  if (!entered.value) return
  if (!/^[1-9][0-9]{0,18}$/.test(entered.value)) throw new Error('请输入有效的就诊编号')
  const e = await records.encounter(entered.value)
  if(e.encounterId!==entered.value || e.doctorId!==me.doctorId) throw new Error('就诊身份不符')
  const state=await desk.load(e.encounterId)
  citations.value=state.references??[]
  revision.value=state.copy.revision
  source.value=state.source
  const [p, rows] = await Promise.all([records.profile(e.patientId), records.history(e.patientId)])
  const current = rows.find(x => x.encounterId === e.encounterId)
  if (current) {
    const found = await records.detail(current.recordId)
    apply(found)
    dx.value = found.diagnoses
    rx.value = found.prescriptions
  } else {
    const [diagnoses, prescriptions] = await clinicalSources(e.encounterId)
    dx.value = diagnoses
    rx.value = prescriptions
    clinical.value = { encounterId: e.encounterId, chiefComplaint: '', presentIllness: '' }
    const summary = await records.triage(e.encounterId)
    if (summary) clinical.value.chiefComplaint = summary.chiefComplaint
    notice.value = summary ? '已预填导诊主诉，请医生核对并补录现病史。' : '本次无导诊摘要，请手动填写。'
    saved.value = fingerprint.value
  }
  profile.value = p
  history.value = rows
  if(version()!==state.baseVersion) throw new Error('版本发生变化，请重新载入')
  visit.value = e
  synced.value=snapshot()
  pick.value=[...fields,'assessment','vitalSigns']
  if(state.copy.content) incoming.value=state
  if (e.status !== 'IN_PROGRESS' && !current) notice.value = '当前就诊未处于接诊中，暂不可填写。'
}

// 并行读取二组的诊断与处方。先核对所属就诊和确认状态，再交给表单。
async function clinicalSources(id: string) {
  const result = await Promise.all([records.diagnoses(id), records.prescriptions(id)])
  if (result.some(rows => rows.some(row => row.encounterId !== id || row.status !== 'CONFIRMED'))) {
    throw new Error('诊断或处方与当前就诊不符，请重新载入核对')
  }
  return result
}
// 已有流程可继续查询进度。失败后重新创建，避免重复启动仍在执行的流程。
async function execute() {
  const encounterId = visit.value!.encounterId
  if (!flow.value || flow.value.status === 'FAILED') {
    flow.value = await records.create(intent.value.trim() ? { encounterId, intent: intent.value.trim() } : { encounterId, ruleCode: rule.value })
  }
  const id = flow.value.workflowId
  if (flow.value.status === 'READY') flow.value = await records.execute(id, key('execute', id))
  flow.value = await records.flow(id)
  if (flow.value.status === 'FAILED') throw new Error(flow.value.failureReason || '流程失败，请重试')
}
function info() {
  const c = clinical.value
  if (!c.chiefComplaint.trim() || !c.presentIllness.trim()) throw new Error('请补录主诉和现病史')
  if (c.vitalSigns?.some(v => !v.name.trim() || !v.value.trim() || !v.unit.trim())) throw new Error('请完整填写每项体征')
  return { ...c, treatmentHistory: c.treatmentHistory?.trim() || undefined, physicalExamination: c.physicalExamination?.trim() || undefined }
}
async function generate() {
  const clinicalInfo = info()
  const [diagnoses, prescriptions] = await clinicalSources(visit.value!.encounterId)
  // 原文和来源一起更新，防止生成失败后旧原文混用新诊断。
  const generated = await records.note({ workflowId: flow.value!.workflowId, clinicalInfo,
    prescriptionIds: prescriptions.map(p => p.prescriptionId) })
  if (generated.encounterId !== visit.value!.encounterId) throw new Error('诊疗记录与当前就诊不符')
  note.value = generated
  propose("assessment",generated.content,"生成原文")
  notice.value = '请在辅助面板核对后采纳原文。'
}
const labels = {chiefComplaint:'主诉', presentIllness:'现病史', treatmentHistory:'治疗情况', physicalExamination:'体格检查'}
type Field = keyof typeof labels
const fields = Object.keys(labels) as Field[]

const accepted = ref<string[]>([])
const report = ref<Report>()
const reasons = ref<Record<string,string>>({})
const incoming = ref<State>()
const revision = ref(0)
const source = ref<Source>()
const synced = ref('')
const syncStatus = ref('')
const working = ref(false)
const vid = () => visit.value!.encounterId
const version = () => record.value?.summary.version ?? 0
const body = ():Content => ({clinicalInfo:clinical.value, assessment:assessment.value, references:citations.value, accepted:accepted.value})
const snapshot = () => JSON.stringify(body())
const unsynced = computed(()=>!!visit.value && !frozen.value && synced.value!==snapshot())
let timer:number|undefined, limit:number|undefined
let writing:Promise<void>|undefined
function stopTimers(){
  window.clearTimeout(timer)
  window.clearTimeout(limit)
  limit=undefined
}
function guard(event:BeforeUnloadEvent){
  if(unsynced.value){ event.preventDefault(); event.returnValue=true }
}
onBeforeRouteLeave(()=>!unsynced.value || window.confirm('还有未同步的输入，确定离开？'))
onBeforeUnmount(()=>{ stopTimers(); window.removeEventListener('beforeunload',guard) })
window.addEventListener('beforeunload',guard)

// 任意时刻只向服务器发送一份快照。请求期间继续输入时，下一次发送最新内容。
function schedule(){
  if(!unsynced.value || incoming.value || !visit.value) return
  syncStatus.value='尚未同步'
  window.clearTimeout(timer)
  const send=()=>{ void flush().catch(()=>{}) }
  timer=window.setTimeout(send,2000)
  limit ??= window.setTimeout(send,15000)
}
watch(snapshot,schedule)
async function flush(force=false):Promise<void>{
  stopTimers()
  if(writing) return writing.then(()=>flush(force))
  if(incoming.value) throw new Error('请先处理服务器上的暂存')
  if(!visit.value || frozen.value || (!force && !unsynced.value)) return
  const value=snapshot(), v=vid(), seq=revision.value
  working.value=true
  syncStatus.value='正在同步…'
  writing=desk.save(v,seq,version(),JSON.parse(value),key('copy',[v,seq,value])).then(next=>{
    if(visit.value?.encounterId!==v) return
    revision.value=next
    synced.value=value
    syncStatus.value='已暂存 · '+new Date().toLocaleTimeString()
    schedule()
  }).catch(async e=>{
    if(visit.value?.encounterId!==v) throw e
    if(isAxiosError(e) && [401,403].includes(e.response?.status??0)){
      stopTimers()
      visit.value=preview.value=record.value=user.value=profile.value=undefined
      history.value=[];events.value=[];matches.value=[]
      error.value='访问权限已失效，请重新登录'
      throw e
    }
    syncStatus.value='同步失败，输入仍在本页'
    if(isAxiosError(e) && e.response?.status===409) {
      incoming.value=await desk.load(v)
      pick.value=[]
    }
    throw e
  }).finally(()=>{working.value=false; writing=undefined})
  return writing
}
const remote=computed<Content|undefined>(()=> {
  const state=incoming.value
  if(!state) return
  if(state.copy.content) return state.copy.content
  if(state.formal && state.baseVersion!==version()) return {
    clinicalInfo:state.formal.clinicalInfo,assessment:state.formal.assessment,references:state.references??[],accepted:[]
  }
})
const pick=ref<string[]>([])
async function resolveCopy(discard=false){
  const state=incoming.value!
  const other=remote.value
  if(state.baseVersion!==version()){
    if(discard) throw new Error("正式版本已更新，请逐项合并")
    const rows=await records.history(visit.value!.patientId)
    const row=rows.find(r=>r.encounterId===vid())
    if(!row || row.version!==state.baseVersion || row.status==='ARCHIVED') throw new Error('病历已锁定，请保留本地输入并重新载入')
    record.value=state.formal!
    saved.value=JSON.stringify([record.value.clinicalInfo,record.value.assessment, state.references??[]])
  }
  if(discard){
    if(!window.confirm('确认放弃服务器暂存，保留本页内容？')) return
    revision.value=await desk.discard(vid(),state.copy.revision)
  } else {
    revision.value=state.copy.revision
    if(other){
      for(const f of fields) if(pick.value.includes(f)){
        clinical.value[f]=other.clinicalInfo[f]??''
        citations.value=[...citations.value.filter(x=>x.field!==f),...other.references.filter(x=>x.field===f)]
      }
      if(pick.value.includes('assessment')) assessment.value=other.assessment
      if(pick.value.includes('vitalSigns')) clinical.value.vitalSigns=other.clinicalInfo.vitalSigns
      accepted.value=other.accepted.filter(f=>pick.value.includes(f))
    }
    synced.value=''
  }
  incoming.value=undefined
  syncStatus.value=discard?'已放弃服务器暂存':'已合并，请核对'
  report.value=undefined
  reviewed.value=false
  schedule()
}
const polishField=ref<Field|'assessment'>('presentIllness')
const suggestions=ref<{field:Field|'assessment'|'vitalSigns';before:string;after:string;mode:string}[]>([])
function current(f:Field|'assessment'|'vitalSigns'){
  return f==='assessment'?assessment.value:f==='vitalSigns'?JSON.stringify(clinical.value.vitalSigns??[]):clinical.value[f]??''
}
function propose(field:Field|'assessment'|'vitalSigns',after:string,mode:string){
  suggestions.value=suggestions.value.filter(s=>s.field!==field)
  if(after && after!==current(field)){
    suggestions.value.push({field,before:current(field),after,mode})
    drawer.value='tools'
  }
}
async function polish(){
  const field=polishField.value
  if(!current(field).trim()) throw new Error('先填写要润色的内容')
  const result=await desk.polish(vid(),field,current(field))
  propose(field,result.text,result.mock?'离线润色':'AI 润色')
  if(result.text===current(field)) notice.value='没有发现文字差异'
}
function adopt(i:number){
  const s=suggestions.value[i]
  if(current(s.field)!==s.before){error.value='该字段已经改动，请重新生成';return}
  if(s.field==='assessment') assessment.value=s.after
  else if(s.field==='vitalSigns') clinical.value.vitalSigns=JSON.parse(s.after)
  else clinical.value[s.field]=s.after
  accepted.value=[...new Set([...accepted.value,s.field])]
  suggestions.value.splice(i,1)
  if(!suggestions.value.length) drawer.value=undefined
}
async function extract(){
  const result=await records.extract({encounterId:vid(),text:assessment.value})
  for(const field of fields) propose(field,result[field]??'','结构化提取')
  if(result.vitalSigns?.length) propose('vitalSigns',JSON.stringify(result.vitalSigns),'结构化提取')
  notice.value=suggestions.value.length?'请在辅助面板逐项核对':'未发现字段差异'
}
async function refresh(){
  const state=await desk.load(vid())
  if(state.copy.revision!==revision.value || state.baseVersion!==version()){
    incoming.value=state
    throw new Error('其他窗口已修改，请核对差异')
  }
  if(!state.source) throw new Error('病历已归档，请重新载入')
  const next=state.source
  if(next.digest!==source.value?.digest || (record.value && JSON.stringify([dx.value,rx.value])!==JSON.stringify([next.diagnoses,next.prescriptions]))){
    report.value=undefined
    reviewed.value=false
    const old=names(dx.value)+' / '+(meds(rx.value).join('、')||'无确认处方')
    const fresh=names(next.diagnoses)+' / '+(meds(next.prescriptions).join('、')||'无确认处方')
    const p=await records.profile(visit.value!.patientId)
    const triage=await records.triage(vid())
    if(!window.confirm('来源发生变化，请核对后再保存。\n原：'+old+'\n现：'+fresh+'\n既往史：'+(p.pastHistory??'未知')+'\n过敏：'+values(p.allergies)+'\n用药：'+values(p.currentMedications)+'\n导诊：'+(triage?.chiefComplaint??'无'))) return false
    profile.value=p
  }
  source.value=next
  dx.value=next.diagnoses
  rx.value=next.prescriptions
  return true
}
async function save(){
  info()
  if(!assessment.value.trim()) throw new Error('请先填写诊疗意见')
  if(writing) await writing
  if(!await refresh()) return
  await flush(true)
  const result=await desk.commit(vid(),revision.value,version(),source.value!.digest,key('commit',[vid(),revision.value,source.value!.digest]))
  revision.value=result.revision
  accepted.value=[]
  apply(result.record)
  synced.value=snapshot()
  syncStatus.value='已保存正式版本'
  report.value=undefined
  const fresh=await desk.load(vid())
  citations.value=fresh.references??[]
  saved.value=fingerprint.value
  synced.value=snapshot()
  suggestions.value=[]
  notice.value='保存成功，请先质检再确认归档'
  history.value=await records.history(visit.value!.patientId)
}
async function checkQuality(manual=false){
  reviewed.value=false
  report.value=undefined
  reasons.value={}
  report.value=await desk.inspect(record.value!.summary.recordId,version(),manual)
}
const canApprove=computed(()=>!!report.value && report.value.issues.every((x,i)=>
  x.level==='TIP' || (x.level==='RISK' && reasons.value[i]?.trim())))
const filters=ref({start:'',end:'',word:'',diagnosis:'',page:1})
const matches=ref<S['RecordResult'][]>([])
async function search(page=1){
  filters.value.page=page
  matches.value=await desk.search(vid(),filters.value)
  if(!matches.value.length) notice.value="没有符合条件的归档病历"
}
function cite(field:Field){
  const r=preview.value!
  if(!window.confirm('确认引用此项？本次该字段会替换为历史内容。')) return
  clinical.value[field]=r.clinicalInfo[field]??''
  citations.value=[...citations.value.filter(c=>c.field!==field),{field,sourceId:r.summary.recordId,version:r.summary.version}]
  preview.value=undefined
}
const events=ref<EventRow[]>([])
const action=ref(''), outcome=ref('')
async function audit(more=false){
  const rows=await desk.events(vid(),{action:action.value,result:outcome.value,before:more?events.value.at(-1)?.id:undefined})
  events.value=more?[...events.value,...rows]:rows
  if(!rows.length) notice.value="没有更多符合条件的事件"
}
watch(preview,()=>{drawer.value=undefined})
function focus(field:string){drawer.value=undefined;document.getElementById('emr-'+field)?.focus()}

async function summarize() {
  digest.value = undefined
  digest.value = await records.digest(visit.value!.encounterId)
}
async function compare() {
  versions.value = versions.value ? undefined : await records.revisions(displayed.value!.summary.recordId)
}
// 归档前必须已保存且医生已勾选复核。归档成功立即切换为只读并更新左侧列表。
async function archive() {
  if (!reviewed.value || dirty.value || !window.confirm('归档后病历只读。确认归档当前版本？')) return
  const { recordId, version } = record.value!.summary
  if(!report.value || !canApprove.value || incoming.value || writing) throw new Error('请先完成本版复核')
  await desk.review(recordId,report.value,reasons.value,key('review',[report.value.batch,reasons.value]))
  try {
    apply(await records.archive(recordId, version, key('archive', [recordId, version])))
  } catch (cause) {
    // 网络超时可能发生在提交之后，先核对实际状态，防止重复调用工具。
    const current=await records.detail(recordId).catch(()=>undefined)
    if(current?.summary.status!=='ARCHIVED') throw cause
    apply(current)
  }
  report.value=undefined
  notice.value = '归档成功，病历已锁定。请单独确认完成就诊。'
  const archived = record.value!.summary
  history.value = [archived, ...history.value.filter(row => row.recordId !== archived.recordId)]
}
// 归档和完成就诊分别提交。失败时保留归档结果，重试只请求一组的完成接口。
async function completeEncounter() {
  const e = visit.value
  if (!ownArchive.value || e?.status !== 'IN_PROGRESS') return
  if (!window.confirm('确认完成就诊 #' + e.encounterId + '？')) return
  try {
    const result = await records.complete(e.encounterId)
    if (result.encounterId !== e.encounterId || result.doctorId !== e.doctorId ||
        result.patientId !== e.patientId || result.status !== 'COMPLETED') {
      throw new Error('返回的就诊信息不符，请重新载入核对')
    }
    visit.value = result
    completionFailed.value = false
    notice.value = '就诊已完成，病历已归档。'
  } catch (cause) {
    completionFailed.value = true
    throw cause
  }
}
onMounted(() => run(load))
</script>

<template>
  <main class="emr" :aria-busy="busy || locating" :class="{ patient: patientReady && preview }">
    <header>

      <div class="brand"><span>✚</span><div><small>云脑诊疗　/　门诊工作台</small><h1>病历助手</h1></div></div>
      <div v-if="visit" class="identity">
        <strong>患者 {{ visit.patientId }}</strong> · 接诊医生 {{ visit.doctorId }} · {{ visit.status==='IN_PROGRESS'?'接诊中':visit.status==='COMPLETED'?'已完成':visit.status }}
        <small v-if="demo" class="demo">离线演示 · 虚构数据</small>
      </div>
      <form v-if="!user || doctor" @submit.prevent="run(load)">
        <input :disabled="busy" v-model.trim="entered" aria-label="就诊编号" placeholder="输入就诊编号" inputmode="numeric">
        <button class="primary" :disabled="busy">载入就诊</button>
      </form>
    </header>
    <p v-if="busy || locating || error || notice" class="banner" :class="{ error }" role="status">
      {{ busy || locating ? '正在处理，请稍候…' : error || notice }}
    </p>
    <div class="mobile" v-if="doctor && visit">
      <button @click="drawer=drawer==='history'?undefined:'history'">资料与历史</button>
      <button @click="drawer=drawer==='tools'?undefined:'tools'">辅助与审计 {{ suggestions.length||'' }}</button>
    </div>
    <div v-if="drawer" class="shade" @click="drawer=undefined"></div>
    <div class="layout" :class="{wide:doctor && visit}">
      <!-- 左侧显示患者信息和历史记录，摘要中的序号对应原始病历入口。 -->
      <aside :class="{side:doctor && visit,opened:drawer==='history'}">
        <button v-if="drawer" class="mobile" @click="drawer=undefined">关闭资料</button>
        <section v-if="visit && profile">
          <small>本次就诊 #{{ visit.encounterId }}</small><h2>患者 {{ visit.patientId }}</h2>
          <h3>既往史</h3>{{ profile.pastHistory || '未提供' }}
          <h3>过敏史</h3>{{ values(profile.allergies) }}
          <h3>当前用药</h3>{{ values(profile.currentMedications) }}
          <h3 v-if="doctor">既往归档病历 · 最近 5 份</h3>
          <button v-if="doctor" :disabled="busy" @click="run(summarize)">{{ digest ? '刷新历史摘要' : '生成历史摘要' }}</button>
          <template v-if="digest">
            <p><small>{{ digest.mock ? '离线整理' : 'AI 摘要' }} · 请核对原文</small></p>
            <pre>{{ digest.summary }}</pre>
            <button v-for="(row,i) in digest.sources" :key="row.recordId" class="row" :disabled="busy"
              @click="run(async () => { preview = await records.detail(row.recordId) })">
              [{{ i + 1 }}] 查看病历 #{{ row.recordId }} ↗
            </button>
          </template>
        </section>
        <section v-if="doctor && visit">
          <h2>历史检索</h2>
          <input type="date" v-model="filters.start" aria-label="起始日期">
          <input type="date" v-model="filters.end" aria-label="结束日期">
          <input v-model="filters.diagnosis" placeholder="诊断名称">
          <input v-model="filters.word" placeholder="病历关键词">
          <button class="row" :disabled="busy" @click="run(()=>search())">检索归档记录</button>
          <button v-for="row in matches" class="row" :disabled="busy" @click="preview=row">{{ row.summary.archivedAt?.slice(0,10) }} · {{ row.clinicalInfo.chiefComplaint }}</button>
          <button v-if="filters.page>1" :disabled="busy" @click="run(()=>search(filters.page-1))">上一页</button>
          <button v-if="matches.length===10" :disabled="busy" @click="run(()=>search(filters.page+1))">下一页</button>
        </section>
        <section>
          <h2>病历列表 <small>{{ history.length }} 份</small></h2>
          <p v-if="!history.length">暂无可显示病历</p>
          <button v-for="row in history" :key="row.recordId" class="row" :disabled="busy"
            :aria-current="preview?.summary.recordId === row.recordId ? 'true' : undefined"
            @click="selectRecord(row)">
            {{ row.archivedAt?.slice(0,10) }} 就诊 {{ row.encounterId }} · {{ row.status === 'DRAFT' ? '草稿' : '已归档' }} ↗
          </button>
        </section>
      </aside>
      <article>
        <!-- 完成就诊和下载放在只读表单外，归档后仍然可以操作。 -->
        <section v-if="ownArchive && visit" role="status">
          <h2>病历已归档 · 就诊 #{{ visit.encounterId }}</h2>
          <template v-if="visit.status === 'IN_PROGRESS'">
            <p v-if="completionFailed">暂未确认就诊完成。归档结果已保留，重试只会提交完成就诊请求。</p>
            <button class="primary" :disabled="busy" @click="run(completeEncounter)">
              {{ completionFailed ? '重试完成就诊' : '完成就诊' }}
            </button>
          </template>
          <strong v-else-if="visit.status === 'COMPLETED'">就诊已完成</strong>
        </section>
        <section v-if="displayed && (doctor || displayed.summary.status === 'ARCHIVED')">
          <div class="actions">
            <button v-if="doctor" :disabled="busy" @click="run(compare)">{{ versions ? '收起对比' : '对比已保存版本' }}</button>
            <button v-if="displayed.summary.status === 'ARCHIVED'" :disabled="busy"
              @click="run(() => records.exportPdf(displayed!.summary.recordId))">下载 PDF 供打印</button>
          </div>
          <RevisionCompare v-if="versions" :versions="versions" />
        </section>
        <section v-if="preview">
          <button class="close" :disabled="busy" @click="selectRecord()">关闭预览</button>
          <small v-if="patientReady">就诊 {{ preview.summary.encounterId }} · 已归档</small>
          <h2>病历 #{{ preview.summary.recordId }} · 第 {{ preview.summary.version }} 版</h2>
          <p>主诉　{{ preview.clinicalInfo.chiefComplaint }}</p>
          <p>现病史　{{ preview.clinicalInfo.presentIllness }}</p>
          <p>治疗情况　{{ preview.clinicalInfo.treatmentHistory || '未提供' }}</p>
          <p>体格检查　{{ preview.clinicalInfo.physicalExamination || '未提供' }}</p>
          <p v-for="v in preview.clinicalInfo.vitalSigns">{{ v.name }}　{{ v.value }} {{ v.unit }}</p>
          <strong>{{ names(preview.diagnoses) }}</strong>
          <p v-for="line in meds(preview.prescriptions)">{{ line }}</p>
          <pre>{{ preview.assessment }}</pre>
          <template v-if="doctor && visit && preview.summary.encounterId!==visit.encounterId && preview.summary.status==='ARCHIVED'">
            <h3>跨次对比 · 历史 / 本次</h3>
            <div v-for="f in fields" class="event"><strong>{{ labels[f] }}</strong>
              <div class="grid"><pre>{{ preview.clinicalInfo[f] || '—' }}</pre><pre>{{ clinical[f] || '—' }}</pre></div>
              <button v-if="!frozen && preview.clinicalInfo[f]" :disabled="busy || !!incoming" @click="cite(f)">引用{{ labels[f] }}</button>
            </div>
          </template>
        </section>
        <section v-else-if="!visit" class="blank">
          <h2>{{ user?.role === 'PATIENT' ? '我的病历' : '选择本次就诊' }}</h2>
          <p>{{ user?.role === 'PATIENT' ? '点击列表中的已归档病历查看详情。' : '载入接诊中的就诊编号，即可开始记录。' }}</p>
        </section>
        <template v-else-if="!frozen || record">
          <nav><span v-for="(label,i) in ['诊疗流程','临床资料','生成记录','审核归档']" :class="{ active: step >= i }">0{{ i+1 }}　{{ label }}</span></nav>
          <!-- 请求处理中或病历锁定时禁用编辑区，服务端仍会独立校验权限和状态。 -->
          <section v-if="incoming" class="restore">
            <h2>服务器有另一份内容 · {{ incoming.copy.savedAt }}</h2>
            <p>勾选要从服务器恢复的字段，其余保留本页输入。正式基线 V{{ incoming.baseVersion }}。</p>
            <template v-if="remote">
              <label v-for="f in [...fields,'assessment','vitalSigns'] as const">
                <input type="checkbox" v-model="pick" :value="f"> {{ f==='assessment'?'诊疗意见':f==='vitalSigns'?'体征':labels[f] }}
                <div class="grid"><pre>本页　{{ current(f) }}</pre><pre>暂存　{{ f==='assessment'?remote.assessment:remote.clinicalInfo[f] }}</pre></div>
              </label>
            </template>
            <button :disabled="busy" @click="run(()=>resolveCopy())">合并所选</button>
            <button :disabled="busy" @click="run(()=>resolveCopy(true))">放弃暂存</button>
          </section>
          <section v-if="citations.length">
            <h2>引用来源</h2>
            <div v-for="(c,i) in citations">
              <button :disabled="busy" @click="run(async()=>{preview=await records.detail(c.sourceId)})">{{ labels[c.field as Field] }} · #{{ c.sourceId }} V{{ c.version }} {{ c.modified?'引用后修改':'' }} ↗</button>
              <button v-if="!frozen" :disabled="busy || !!incoming" @click="citations.splice(i,1)">移除关联</button>
            </div>
          </section>
          <fieldset :disabled="busy || frozen || !!incoming">
            <section v-if="!record">
              <h2>诊疗流程</h2>
              <div v-if="!flow || flow.status === 'FAILED'" class="grid">
                <label>预设规则<select v-model="rule" :disabled="!!intent.trim()"><option value="STANDARD">常规初诊</option><option value="FOLLOW_UP">复诊随访</option></select></label>
                <label>或输入医生意图<input v-model="intent" placeholder="例如，复诊并回顾历史病历"></label>
              </div>
              <p v-if="flow">{{ flow.steps.join(' → ') }} · {{ flow.status }}</p>
              <button v-if="flow?.status !== 'SUCCEEDED'" @click="run(execute)">{{ flow?.status === 'RUNNING' ? '刷新进度' : '执行流程' }}</button>
            </section>
            <section>
              <h2>临床资料 <small v-if="frozen">{{ record?.summary.status === 'ARCHIVED' ? '已归档' : '当前就诊不可编辑' }} · 只读</small></h2>
              <div class="grid">
                <label>主诉 *<textarea id="emr-chiefComplaint" v-model="clinical.chiefComplaint" placeholder="症状及持续时间" /></label>
                <label>现病史 *<textarea id="emr-presentIllness" v-model="clinical.presentIllness" placeholder="由医生核对并补录" /></label>
                <label>现病治疗情况<textarea id="emr-treatmentHistory" v-model="clinical.treatmentHistory" /></label>
                <label>体格检查<textarea id="emr-physicalExamination" v-model="clinical.physicalExamination" /></label>
              </div>
              <div v-for="(v,i) in clinical.vitalSigns" class="line">
                <input v-model="v.name" placeholder="体征项目"><input v-model="v.value" placeholder="数值">
                <input v-model="v.unit" placeholder="单位"><button @click="clinical.vitalSigns?.splice(i,1)">移除</button>
              </div>
              <button v-if="!frozen" @click="(clinical.vitalSigns ??= []).push({ name:'',value:'',unit:'' })">＋ 添加体征</button>
              <h3 tabindex="-1" id="emr-sources">已确认诊断</h3>{{ names(dx) }}
              <h3>已确认处方</h3>
              <div v-for="line in meds(rx)">{{ line }}</div>
              <span v-if="!(rx).length">暂无已确认处方</span>
              <div class="actions" v-if="!record">
                <button class="primary" :disabled="flow?.status !== 'SUCCEEDED'" @click="run(generate)">{{ note ? '重新生成' : '生成诊疗记录' }}</button>
              </div>
            </section>
            <section>
              <h2>诊疗意见 <small>可直接手写或采纳生成的原文</small></h2>
              <textarea class="large" id="emr-assessment" maxlength="16000" v-model="assessment" aria-label="诊疗意见" />
              <div class="actions" v-if="!frozen">
                <button :disabled="!assessment.trim()" @click="run(extract)">从当前原文提取</button>
                <button @click="run(async()=>{await refresh()})">刷新来源</button>
              </div>
            </section>
            <section v-if="record && !frozen">
              <h2>归档前质检</h2>
              <button :disabled="dirty" @click="run(()=>checkQuality())">分级质检</button>
              <button :disabled="dirty" @click="run(()=>checkQuality(true))">人工接管</button>
              <p v-if="dirty">请先保存正式版本。</p>
              <template v-if="report">
                <h3>{{ report.mode==='MOCK'?'离线规则':report.mode==='AI'?'在线 AI':'人工接管' }} · 第 {{ report.version }} 版</h3>
                <p v-if="!report.issues.length">未发现提示项，仍需医生确认。</p>
                <div v-for="(issue,i) in report.issues" class="event">
                  <button class="row" :class="issue.level" @click="focus(issue.field)">{{ {BLOCK:'阻断',RISK:'需复核',TIP:'建议'}[issue.level] }} · {{ issue.message }} ↗</button>
                  <input v-if="issue.level==='RISK'" v-model="reasons[i]" maxlength="500" placeholder="填写保留原文或人工接管理由">
                </div>
                <label class="confirm"><input type="checkbox" v-model="reviewed" :disabled="!canApprove">我已核对本版病历、诊断与处方</label>
              </template>
            </section>
            <section v-if="!frozen" class="dock">
              <small role="status">{{ syncStatus || '已载入' }} · V{{ version() }} {{ dirty?'· 未正式保存':'' }}</small>
              <div class="actions">
                <button v-if="unsynced" :disabled="working" @click="run(()=>flush())">立即暂存</button>
                <button @click="run(save)">保存版本</button>
                <button class="primary" :disabled="dirty || !reviewed || !canApprove || working" @click="run(archive)">确认归档</button>
              </div>
            </section>
          </fieldset>
        </template>
      </article>
      <aside v-if="doctor && visit" class="tools side" :class="{opened:drawer==='tools'}">
        <button class="mobile" @click="drawer=undefined">关闭辅助</button>
        <section v-if="!frozen && !preview">
          <small>临床文书 · 第 {{ version() }} 版</small>
          <h2>辅助编辑</h2>
          <select v-model="polishField" aria-label="选择润色栏目">
            <option v-for="f in fields" :value="f">{{ labels[f] }}</option><option value="assessment">诊疗意见</option>
          </select>
          <button class="row" :disabled="busy" @click="run(polish)">润色所选字段</button>
          <p><small>逐项核对事实、数字和否定表述，采纳后仍需保存。</small></p>
          <div class="suggest" v-for="(s,i) in suggestions" :key="s.field">
            <strong>{{ s.mode }} · {{ s.field==='assessment'?'诊疗意见':s.field==='vitalSigns'?'体征':labels[s.field] }}</strong>
            <pre>原文　{{ s.before || '空' }}</pre><pre class="after">建议　{{ s.after }}</pre>
            <button :disabled="busy" @click="adopt(i)">采纳</button>
            <button :disabled="busy" @click="suggestions.splice(i,1)">略过</button>
          </div>
        </section>
        <section>
          <h2>操作审计</h2>
          <select v-model="outcome" aria-label="操作结果"><option value="">全部结果</option><option value="OK">成功</option><option value="FAILED">失败</option></select>
          <input v-model="action" aria-label="操作名" placeholder="操作名，如保存版本">
          <button :disabled="busy" class="row" @click="run(()=>audit())">查询时间轴</button>
          <div class="event" v-for="item in events" :key="item.id">
            <small>{{ item.eventTime }} · 账号 {{ item.actor }}</small><br>
            <strong>{{ item.action }}</strong> <span :class="{risk:item.code}">{{ item.code || '成功' }}</span>
            <div v-if="item.fields"><small>{{ item.fields }}</small></div>
            <button v-if="item.recordId && item.version" :disabled="busy" @click="run(async()=>{preview=await records.detail(item.recordId!);await compare()})">版本 {{ item.version }} ↗</button>
            <details><summary>追踪编号</summary>{{ item.trace }}</details>
          </div>
          <button v-if="events.length && events.length%30===0" :disabled="busy" @click="run(()=>audit(true))">加载更早事件</button>
        </section>
      </aside>
    </div>
  </main>
</template>

<style scoped src="./workspace.css"></style>
