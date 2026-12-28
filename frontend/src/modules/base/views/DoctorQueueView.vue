<script setup lang="ts">
// 医生候诊列表：按状态筛选就诊，展示挂号快照信息与导诊摘要（200/204/404 契约），一键开始接诊。
// 候诊数据使用列表快照字段（patientName/medicalRecordNo/departmentName/visitDate），不转调患者档案接口；
// 患者完整档案仅在接诊中（IN_PROGRESS）按需读取，后端 fail-closed。
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { useAuthStore } from '../stores/auth'
import { queries, type S } from '../api/queries'
import { loadTriageSummary } from '../../../api/triageSummary'
import { ageOf, canStart, displayStatus, genderLabel, shanghaiToday, slotText } from './format'

const router = useRouter()
const auth = useAuthStore()

const STATUSES = [
  { value: 'WAITING', label: '候诊中' },
  { value: 'IN_PROGRESS', label: '接诊中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: '', label: '全部' },
]

const status = ref('WAITING')
// 默认只看上海时区当天，可切换指定日期（visitDate 为契约新增的可选参数）。
const visitDate = ref(shanghaiToday())
const rows = ref<S['EncounterQueueItemDTO'][]>([])
const patients = ref<Record<string, S['PatientDTO']>>({})
const departments = ref<Record<string, string>>({})
const doctorName = ref('')
const selected = ref<S['EncounterQueueItemDTO']>()
const summary = ref<S['TriageSummaryDTO']>()
const summaryMissing = ref(false)
const summaryError = ref('')
const summaryBusy = ref(false)
const profileBusy = ref(false)
const profileNote = ref('')
const busy = ref(false)
const error = ref('')
const notice = ref('')
const starting = ref(false)

const patientOf = (row: S['EncounterQueueItemDTO']) => patients.value[row.patientId]
const slotOf = (row: S['EncounterQueueItemDTO']) => slotText(row.visitDate, row.timeSlot)
const deptName = (id?: string) => id ? departments.value[id] || id : '未推荐'

const queueEmpty = computed(() => !busy.value && !rows.value.length)

// 快速切换就诊或筛选时丢弃过期响应：序号不匹配的旧结果一律不落地，防止摘要串位与列表错配。
let selectSeq = 0
let loadSeq = 0

async function load() {
  const seq = ++loadSeq
  selectSeq++ // 列表刷新时，未完成的选中与摘要请求一并失效
  busy.value = true
  error.value = notice.value = ''
  try {
    // 接诊中不限日期：含此前未完成的记录，今天可继续处理（组长 2026-12-28 方案第 2 条）。
    const items = await queries.encounters(
      status.value || undefined,
      status.value === 'IN_PROGRESS' ? undefined : (visitDate.value || undefined))
    if (seq !== loadSeq) return
    rows.value = items
    selected.value = undefined
    summary.value = undefined
  } catch (e) {
    if (seq !== loadSeq) return
    error.value = isAxiosError(e)
      ? e.response?.data?.message || '候诊列表读取失败，请检查登录状态与联调环境'
      : e instanceof Error ? e.message : '操作失败'
    if (isAxiosError(e) && e.response?.status === 404) {
      error.value += '（就诊接口可能尚未合入，待挂号/就诊模块合并后即可展示）'
    }
  } finally {
    if (seq === loadSeq) busy.value = false
  }
}

// 患者档案仅接诊中可读（IN_PROGRESS），候诊/已完成由后端 403 拒绝，这里按需加载。
async function loadProfile(row: S['EncounterQueueItemDTO'], seq: number) {
  if (row.status !== 'IN_PROGRESS' || patients.value[row.patientId]) return
  profileBusy.value = true
  profileNote.value = ''
  try {
    const profile = await queries.patient(row.patientId)
    if (seq !== selectSeq) return
    patients.value[row.patientId] = profile
  } catch {
    if (seq !== selectSeq) return
    profileNote.value = '患者档案暂不可读，已按快照信息展示（需与该患者存在接诊中记录）。'
  } finally {
    if (seq === selectSeq) profileBusy.value = false
  }
}

async function select(row: S['EncounterQueueItemDTO']) {
  const seq = ++selectSeq
  selected.value = row
  summary.value = undefined
  summaryMissing.value = false
  summaryError.value = ''
  profileNote.value = ''
  void loadProfile(row, seq)
  summaryBusy.value = true
  try {
    // 复用统一的导诊摘要契约适配：200 返回摘要，204 无摘要，404 报错。
    const found = await loadTriageSummary(row.encounterId)
    if (seq !== selectSeq) return
    if (found) summary.value = found
    else summaryMissing.value = true
  } catch (e) {
    if (seq !== selectSeq) return
    summaryError.value = e instanceof Error ? e.message : '导诊摘要读取失败'
  } finally {
    if (seq === selectSeq) summaryBusy.value = false
  }
}

async function start(row: S['EncounterQueueItemDTO']) {
  if (starting.value) return
  // 仅当天候诊可接诊；过去/未来的 WAITING 只作记录展示（双保险，按钮已禁用）。
  if (!canStart(row.visitDate, row.status)) return
  if (!window.confirm(`确认为「${row.patientName}」开始接诊？接诊后将进入问诊工作台。`)) return
  starting.value = true
  error.value = notice.value = ''
  try {
    await queries.start(row.encounterId)
    notice.value = '已开始接诊，正在进入问诊工作台…'
    await router.push('/prescription/' + row.encounterId)
  } catch (e) {
    // 幂等约定：409 多为该就诊已被开始。复核详情，接诊中直接进入工作台，否则提示并刷新列表。
    if (!isAxiosError(e) || e.response?.status !== 409) {
      error.value = isAxiosError(e)
        ? e.response?.data?.message || '开始接诊失败，请稍后重试'
        : e instanceof Error ? e.message : '操作失败'
      return
    }
    try {
      const detail = await queries.encounter(row.encounterId)
      if (detail.status === 'IN_PROGRESS') {
        notice.value = '该就诊已在接诊中，正在进入问诊工作台…'
        await router.push('/prescription/' + row.encounterId)
        return
      }
      error.value = `就诊状态已变为「${detail.status === 'COMPLETED' ? '已完成' : '候诊中'}」，已刷新候诊列表。`
    } catch {
      error.value = '就诊状态冲突，已刷新候诊列表，请重试。'
    }
    await load()
  } finally { starting.value = false }
}

function leave() {
  auth.logout()
  router.replace('/login')
}

onMounted(async () => {
  if (auth.user?.doctorId) {
    try { doctorName.value = (await queries.doctor(auth.user.doctorId)).name } catch { doctorName.value = '' }
  }
  try {
    departments.value = Object.fromEntries((await queries.departments()).map(d => [d.departmentId, d.name]))
  } catch { departments.value = {} }
  await load()
})
</script>

<template>
  <main class="base">
    <header>
      <div class="line">
        <div class="brand"><span aria-hidden="true">医</span></div>
        <h1>医生候诊工作台</h1>
        <small v-if="doctorName">{{ doctorName }}</small>
      </div>
      <button @click="leave">退出登录</button>
    </header>

    <div v-if="error" class="banner error" role="alert">{{ error }}</div>
    <div v-else-if="notice" class="banner" role="status">{{ notice }}</div>

    <div class="layout">
      <section>
        <h2>就诊名单</h2>
        <div class="line filter">
          <button v-for="item in STATUSES" :key="item.label" class="row"
            :class="{ selected: status === item.value }" @click="status = item.value; load()">
            {{ item.label }}
          </button>
          <button class="row" :disabled="busy" @click="load">刷 新</button>
        </div>
        <div class="line filter">
          <label class="date">就诊日期
            <input v-model="visitDate" type="date" :disabled="status === 'IN_PROGRESS'" @change="load">
          </label>
          <button class="row" :disabled="status === 'IN_PROGRESS'" @click="visitDate = shanghaiToday(); load()">今 天</button>
          <small v-if="status === 'IN_PROGRESS'" class="hint">接诊中不限日期，含此前未完成的记录</small>
        </div>
        <p v-if="busy" role="status">正在读取就诊列表…</p>
        <p v-else-if="queueEmpty" class="blank">当前日期与筛选下暂无就诊记录。</p>
        <button v-else v-for="row in rows" :key="row.encounterId" class="row"
          :class="{ selected: selected?.encounterId === row.encounterId }" @click="select(row)">
          #{{ row.encounterId }} · {{ row.departmentName }} · {{ row.patientName }} · {{ slotOf(row) }} ·
          {{ displayStatus(row.visitDate, row.status) }}
        </button>
      </section>

      <section v-if="selected">
        <h2>患者信息</h2>
        <dl>
          <dt>姓名</dt><dd>{{ selected.patientName }}</dd>
          <dt>性别</dt><dd>{{ patientOf(selected) ? genderLabel(patientOf(selected)?.gender) : '—' }}</dd>
          <dt>年龄</dt><dd>{{ patientOf(selected) ? ageOf(patientOf(selected)?.birthDate) : '—' }}</dd>
          <dt>病历号</dt><dd>{{ selected.medicalRecordNo }}</dd>
          <dt>科室</dt><dd>{{ selected.departmentName }}</dd>
          <dt>出诊</dt><dd>{{ slotOf(selected) }} · 第 {{ selected.queueNumber }} 号</dd>
          <dt>就诊编号</dt><dd>{{ selected.encounterId }}</dd>
          <dt>状态</dt><dd>{{ displayStatus(selected.visitDate, selected.status) }}</dd>
        </dl>
        <small v-if="selected.status === 'WAITING' && canStart(selected.visitDate, selected.status)" class="note">
          候诊中不开放患者完整档案（后端 fail-closed），开始接诊后即可查看。
        </small>
        <small v-else-if="selected.status === 'WAITING' && selected.visitDate < shanghaiToday()" class="note">
          该预约已过就诊日期且未就诊，不能开始接诊；如有需要请患者重新挂号。
        </small>
        <small v-else-if="selected.status === 'WAITING'" class="note">
          未来日期的预约暂不开放接诊，就诊当天可开始。
        </small>
        <small v-else-if="selected.status === 'COMPLETED'" class="note">
          仅接诊中可查看患者档案；已完成就诊请到病历模块查看。
        </small>
        <small v-else-if="profileBusy" class="note" role="status">正在读取患者档案…</small>
        <small v-else-if="profileNote" class="note" role="alert">{{ profileNote }}</small>

        <h3>导诊摘要</h3>
        <p v-if="summaryBusy" role="status">正在读取导诊摘要…</p>
        <template v-else-if="summary">
          <dl>
            <dt>主诉</dt><dd>{{ summary.chiefComplaint }}</dd>
            <dt>症状</dt><dd>{{ summary.symptoms.join('、') }}</dd>
            <dt>持续时间</dt><dd>{{ summary.duration || '未提供' }}</dd>
            <dt>建议科室</dt><dd>{{ deptName(summary.recommendedDepartmentId) }}</dd>
          </dl>
        </template>
        <p v-else-if="summaryMissing">本次就诊没有导诊摘要，可开始接诊后在问诊工作台手动录入。</p>
        <p v-else-if="summaryError" class="banner error" role="alert">{{ summaryError }}</p>

        <div class="actions">
          <button v-if="canStart(selected.visitDate, selected.status)" class="primary" :disabled="starting"
            @click="start(selected)">
            {{ starting ? '开始接诊中…' : '开始接诊' }}
          </button>
          <button v-else-if="selected.status === 'IN_PROGRESS'" @click="router.push('/prescription/' + selected.encounterId)">
            继续接诊
          </button>
        </div>
      </section>

      <section v-else class="blank">
        <p>请在左侧选择一条就诊记录查看患者信息与导诊摘要。</p>
      </section>
    </div>
  </main>
</template>

<style scoped>
.line.filter { margin-top:0; flex-wrap:wrap }
dl dt { min-width:64px }
.note { display:block; margin-top:10px }
.date { display:flex; align-items:center; gap:6px; font-size:13px; color:#58717e; white-space:nowrap }
.date input { width:auto }
.hint { font-size:12px; color:#58717e; white-space:nowrap }
</style>
<style scoped src="./workspace.css"></style>
