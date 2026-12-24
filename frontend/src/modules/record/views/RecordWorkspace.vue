<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { isAxiosError } from 'axios'
import { records, type S, type Revision, type Quality, type HistoryDigest } from '../api/records'
import RevisionCompare from '../components/RevisionCompare.vue'

const route = useRoute()
const entered = ref(String(route.query.encounterId || ''))
const user = ref<S['CurrentUserDTO']>()
const visit = ref<S['EncounterDTO']>()
const profile = ref<S['HealthProfileDTO']>()
const history = ref<S['MedicalRecordSummaryDTO'][]>([])
const preview = ref<S['RecordResult']>()
const flow = ref<S['WorkflowResult']>()
const note = ref<S['NoteResult']>()
const record = ref<S['RecordResult']>()
const displayed = computed(() => preview.value ?? record.value)
const versions = ref<Revision[]>()
const digest = ref<HistoryDigest>()
const quality = ref<Quality>()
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
const ownArchive = computed(() => {
  const e = visit.value
  const s = record.value?.summary
  return !preview.value && doctor.value && !!e && s?.status === 'ARCHIVED'
    && e.doctorId === user.value?.doctorId && s.doctorId === e.doctorId
    && s.encounterId === e.encounterId && s.patientId === e.patientId
})
const frozen = computed(() => record.value?.summary.status === 'ARCHIVED' || visit.value?.status !== 'IN_PROGRESS')
const fingerprint = computed(() => JSON.stringify([clinical.value, assessment.value]))
const dirty = computed(() => saved.value !== fingerprint.value)
const step = computed(() => record.value ? 3 : note.value ? 2 : flow.value?.status === 'SUCCEEDED' ? 1 : 0)
watch(fingerprint, () => { reviewed.value = false; quality.value = undefined })
const keys = new Map<string, string>()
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

async function run(task: () => Promise<void>) {
  if (busy.value) return
  busy.value = true
  error.value = notice.value = ''
  try { await task() }
  catch (e) {
    reviewed.value = false
    error.value = isAxiosError(e) ? e.response?.data?.message || '服务不可用，请检查登录状态、网络及跨组接口'
      : e instanceof Error ? e.message : '操作失败'
  } finally { busy.value = false }
}

function apply(r: S['RecordResult']) {
  quality.value = undefined
  record.value = r
  clinical.value = JSON.parse(JSON.stringify(r.clinicalInfo))
  assessment.value = r.assessment
  saved.value = fingerprint.value
  reviewed.value = false
}

async function load() {
  if (visit.value && !frozen.value && dirty.value && !window.confirm('重新载入会放弃未保存内容，确定继续？')) return
  visit.value = profile.value = preview.value = flow.value = note.value = record.value = undefined
  user.value = undefined
  digest.value = quality.value = undefined
  intent.value = ''
  rule.value = 'STANDARD'
  history.value = []
  assessment.value = ''
  keys.clear()
  completionFailed.value = false
  const me = await records.me()
  user.value = me
  if (me.role === 'PATIENT' && me.patientId) {
    history.value = await records.history(me.patientId)
    return
  }
  if (!entered.value) return
  if (!/^[1-9][0-9]{0,18}$/.test(entered.value)) throw new Error('请输入有效的就诊编号')
  const e = await records.encounter(entered.value)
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
    try {
      const summary = await records.triage(e.encounterId)
      if (summary && summary.encounterId !== e.encounterId) throw new Error('摘要与本次就诊不符')
      if (summary) clinical.value.chiefComplaint = summary.chiefComplaint
      notice.value = summary ? '已预填导诊主诉，请医生核对并补录现病史。' : '本次无导诊摘要，请手动填写。'
    } catch { error.value = '导诊摘要读取失败，请核实来源或由医生手动录入。' }
    saved.value = fingerprint.value
  }
  profile.value = p
  history.value = rows
  visit.value = e
  if (e.status !== 'IN_PROGRESS' && !current) notice.value = '当前就诊未处于接诊中，暂不可填写。'
}

async function clinicalSources(id: string) {
  const result = await Promise.all([records.diagnoses(id), records.prescriptions(id)])
  if (result.some(rows => rows.some(row => row.encounterId !== id || row.status !== 'CONFIRMED'))) {
    throw new Error('诊断或处方与当前就诊不符，请重新载入核对')
  }
  return result
}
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
  dx.value = diagnoses
  rx.value = prescriptions
  note.value = generated
  notice.value = '诊疗记录已生成，请核对后提取或直接建立草稿。'
}
async function extract() {
  if (!window.confirm('使用原文提取的临床资料替换当前表单？')) return
  clinical.value = await records.extract({ encounterId: visit.value!.encounterId, text: note.value!.content })
  notice.value = '已提取，请复核表单后建立草稿。'
}
async function save() {
  const clinicalInfo = info()
  const before = record.value
  if (before) {
    if (!assessment.value.trim()) throw new Error('请填写诊疗意见')
    const [, prescriptions] = await clinicalSources(visit.value!.encounterId)
    const next = await records.edit(before.summary.recordId, {
      clinicalInfo, assessment: assessment.value, version: before.summary.version,
      prescriptionIds: prescriptions.map(p => p.prescriptionId),
    })
    const changed = JSON.stringify([before.diagnoses, before.prescriptions]) !== JSON.stringify([next.diagnoses, next.prescriptions])
    apply(next)
    notice.value = changed ? '诊断或处方已变化，请核对新版本。原诊断为 ' + names(before.diagnoses) : '修改已保存，请重新审核。'
  } else {
    const body = { clinicalInfo, encounterId: clinicalInfo.encounterId, noteId: note.value!.noteId,
      diagnosisIds: dx.value.map(d => d.diagnosisId), prescriptionIds: rxIds() }
    apply(await records.draft(body, key('draft', body)))
    notice.value = '已生成草稿，请核对诊疗意见。'
  }
  history.value = await records.history(visit.value!.patientId)
}
async function checkQuality() {
  if (!record.value || dirty.value || frozen.value) return
  reviewed.value = false
  quality.value = undefined
  const { recordId, version } = record.value.summary
  quality.value = await records.quality(recordId, version)
}
async function summarize() {
  digest.value = undefined
  digest.value = await records.digest(visit.value!.encounterId)
}
async function compare() {
  versions.value = versions.value ? undefined : await records.revisions(displayed.value!.summary.recordId)
}
async function archive() {
  if (!reviewed.value || dirty.value || !window.confirm('归档后病历只读。确认归档当前版本？')) return
  const { recordId, version } = record.value!.summary
  apply(await records.archive(recordId, version, key('archive', [recordId, version])))
  notice.value = '归档成功，病历已锁定。请单独确认完成就诊。'
  const archived = record.value!.summary
  history.value = [archived, ...history.value.filter(row => row.recordId !== archived.recordId)]
}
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
  <main class="emr" :aria-busy="busy">
    <header>
      <div class="brand"><span>✚</span><div><small>云脑诊疗　/　门诊工作台</small><h1>病历助手</h1></div></div>
      <form v-if="!user || doctor" @submit.prevent="run(load)">
        <input v-model.trim="entered" aria-label="就诊编号" placeholder="输入就诊编号" inputmode="numeric">
        <button class="primary" :disabled="busy">载入就诊</button>
      </form>
    </header>
    <p v-if="busy || error || notice" class="banner" :class="{ error }" role="status">
      {{ busy ? '正在处理，请稍候…' : error || notice }}
    </p>
    <div class="layout">
      <aside>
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
        <section>
          <h2>病历列表 <small>{{ history.length }} 份</small></h2>
          <p v-if="!history.length">暂无可显示病历</p>
          <button v-for="row in history" :key="row.recordId" class="row" :disabled="busy"
            @click="run(async () => { preview = await records.detail(row.recordId) })">
            就诊 {{ row.encounterId }} · {{ row.status === 'DRAFT' ? '草稿' : '已归档' }} ↗
          </button>
        </section>
      </aside>
      <article>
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
          <button class="close" :disabled="busy" @click="preview = undefined">关闭预览</button>
          <h2>病历 #{{ preview.summary.recordId }} · 第 {{ preview.summary.version }} 版</h2>
          <p>主诉　{{ preview.clinicalInfo.chiefComplaint }}</p>
          <p>现病史　{{ preview.clinicalInfo.presentIllness }}</p>
          <p>治疗情况　{{ preview.clinicalInfo.treatmentHistory || '未提供' }}</p>
          <p>体格检查　{{ preview.clinicalInfo.physicalExamination || '未提供' }}</p>
          <p v-for="v in preview.clinicalInfo.vitalSigns">{{ v.name }}　{{ v.value }} {{ v.unit }}</p>
          <strong>{{ names(preview.diagnoses) }}</strong>
          <p v-for="line in meds(preview.prescriptions)">{{ line }}</p>
          <pre>{{ preview.assessment }}</pre>
        </section>
        <section v-else-if="!visit" class="blank">
          <h2>{{ user?.role === 'PATIENT' ? '我的病历' : '选择本次就诊' }}</h2>
          <p>{{ user?.role === 'PATIENT' ? '点击列表中的已归档病历查看详情。' : '载入接诊中的就诊编号，即可开始记录。' }}</p>
        </section>
        <template v-else-if="!frozen || record">
          <nav><span v-for="(label,i) in ['诊疗流程','临床资料','生成记录','审核归档']" :class="{ active: step >= i }">0{{ i+1 }}　{{ label }}</span></nav>
          <fieldset :disabled="busy || frozen">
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
                <label>主诉 *<textarea v-model="clinical.chiefComplaint" placeholder="症状及持续时间" /></label>
                <label>现病史 *<textarea v-model="clinical.presentIllness" placeholder="由医生核对并补录" /></label>
                <label>现病治疗情况<textarea v-model="clinical.treatmentHistory" /></label>
                <label>体格检查<textarea v-model="clinical.physicalExamination" /></label>
              </div>
              <div v-for="(v,i) in clinical.vitalSigns" class="line">
                <input v-model="v.name" placeholder="体征项目"><input v-model="v.value" placeholder="数值">
                <input v-model="v.unit" placeholder="单位"><button @click="clinical.vitalSigns?.splice(i,1)">移除</button>
              </div>
              <button v-if="!frozen" @click="(clinical.vitalSigns ??= []).push({ name:'',value:'',unit:'' })">＋ 添加体征</button>
              <h3>已确认诊断</h3>{{ names(record?.diagnoses ?? dx) }}
              <h3>已确认处方</h3>
              <div v-for="line in meds(record?.prescriptions ?? rx)">{{ line }}</div>
              <span v-if="!(record?.prescriptions ?? rx).length">暂无已确认处方</span>
              <div class="actions" v-if="!record">
                <button class="primary" :disabled="flow?.status !== 'SUCCEEDED'" @click="run(generate)">{{ note ? '重新生成' : '生成诊疗记录' }}</button>
              </div>
            </section>
            <section v-if="note && !record">
              <h2>诊疗记录原文</h2><pre>{{ note.content }}</pre>
              <div class="actions"><button @click="run(extract)">提取结构化字段</button><button class="primary" @click="run(save)">建立病历草稿</button></div>
            </section>
            <section v-if="record">
              <h2>诊疗意见 <small>版本 {{ record.summary.version }} {{ dirty ? '· 未保存' : '' }}</small></h2>
              <textarea class="large" v-model="assessment" aria-label="诊疗意见" />
              <template v-if="!frozen">
                <div class="actions">
                  <button :disabled="dirty" @click="run(checkQuality)">病历质检</button>
                  <small v-if="dirty">保存后可质检</small>
                </div>
                <div v-if="quality" role="status">
                  <h3>第 {{ quality.version }} 版 · {{ quality.mock ? '离线规则检查' : '规则与 AI 质检' }}</h3>
                  <ul v-if="quality.findings.length"><li v-for="(item,i) in quality.findings" :key="i">{{ item }}</li></ul>
                  <p v-else>规则检查未发现问题，仍需医生核对。</p>
                  <pre>{{ quality.advice }}</pre>
                </div>
                <label class="confirm"><input type="checkbox" v-model="reviewed" :disabled="dirty">我已核对本版病历、诊断与处方</label>
                <div class="actions">
                  <button @click="run(save)">保存并刷新诊断与处方</button>
                  <button class="primary" :disabled="dirty || !reviewed" @click="run(archive)">确认归档</button>
                </div>
              </template>
            </section>
          </fieldset>
        </template>
      </article>
    </div>
  </main>
</template>

<style scoped src="./workspace.css"></style>
