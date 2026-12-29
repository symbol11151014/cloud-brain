<template>
  <div class="booking-page">
    <PageHeader title="智能挂号" :user-name="`患者 ${auth.user?.patientId ?? '—'}`">
      <template #actions>
        <el-button @click="backToChat">返回 AI 导诊</el-button>
      </template>
    </PageHeader>

    <el-alert v-if="!sessionId" type="info" show-icon :closable="false" class="booking-alert"
      title="直接挂号"
      description="您已跳过 AI 导诊，下方展示全部可预约科室；也可以返回 AI 导诊获取智能推荐。"
    />

    <el-steps :active="step" align-center finish-status="success" class="booking-steps">
      <el-step title="选择科室" description="查看推荐科室" />
      <el-step title="医生与排班" description="选择日期和号源" />
      <el-step title="确认挂号" description="核对预约信息" />
      <el-step title="完成" description="查看挂号回执" />
    </el-steps>

    <section v-if="step === 0">
      <div class="section-heading">
        <div class="step-icon">01</div>
        <div><b>选择就诊科室</b><span>根据当前需要选择合适科室</span></div>
      </div>
      <el-alert v-if="deptError" type="error" :title="deptError" show-icon class="booking-alert" @close="deptError = ''" />
      <div v-if="deptLoading" v-loading="true" class="loading-area" />
      <div v-else-if="departments.length" class="card-grid">
        <el-card
          v-for="match in departments"
          :key="match.department.departmentId"
          shadow="hover"
          class="pick-card"
          @click="pickDepartment(match.department.departmentId, match.department.name)"
        >
          <div class="department-top">
            <div class="department-icon">✚</div>
            <span class="arrow-icon">→</span>
          </div>
          <b class="card-title">{{ match.department.name }}</b>
          <p class="description">{{ match.department.description }}</p>
          <div class="reason-line"><el-tag type="success" effect="plain" round>{{ match.reason }}</el-tag></div>
        </el-card>
      </div>
      <el-empty v-else-if="!deptLoading && !deptError" description="暂无推荐科室，请稍后重试">
        <el-button type="primary" @click="loadDepartments">重新加载</el-button>
      </el-empty>

      <el-collapse v-if="sessionId" class="all-dept-collapse">
        <el-collapse-item :title="`没找到合适的？查看全部科室（${allDepartments.length} 个）`" name="all">
          <div class="all-dept-grid">
            <div
              v-for="item in allDepartments"
              :key="item.departmentId"
              class="all-dept-item"
              @click="pickDepartment(item.departmentId, item.name)"
            >
              <b>{{ item.name }}</b>
              <span>{{ item.description }}</span>
            </div>
          </div>
          <p class="all-dept-note">推荐结果基于 AI 问诊的症状摘要；也可以直接从目录中选择任意科室挂号。</p>
        </el-collapse-item>
      </el-collapse>
    </section>

    <section v-if="step === 1">
      <div class="section-heading">
        <div class="step-icon">02</div>
        <div><b>选择医生与排班</b><span>{{ pendingDepartmentName }} · 选择就诊日期和可用时段</span></div>
      </div>

      <div class="filter-row">
        <el-button text @click="step = 0">← 返回选择科室</el-button>
        <div class="date-switch">
          <el-button
            v-for="quick in quickDates"
            :key="quick.value"
            size="small"
            :type="visitDate === quick.value ? 'primary' : 'default'"
            @click="changeVisitDate(quick.value)"
          >
            {{ quick.label }}
          </el-button>
          <el-date-picker
            v-model="visitDate"
            type="date"
            value-format="YYYY-MM-DD"
            :disabled-date="disabledDate"
            placeholder="更多日期"
            style="width: 8.2rem"
            @change="loadDoctors"
          />
        </div>
      </div>

      <el-alert v-if="docError" type="error" :title="docError" show-icon class="booking-alert" @close="docError = ''" />
      <div v-if="docLoading" v-loading="true" class="loading-area" />
      <div v-else-if="doctors.length" class="doctor-list">
        <el-card
          v-for="group in doctorGroups"
          :key="group.doctor.doctorId"
          shadow="hover"
          class="doctor-group-card"
        >
          <div class="doctor-header">
            <div class="doctor-avatar">{{ group.doctor.name.slice(-1) }}</div>
            <div class="doctor-info">
              <b>{{ group.doctor.name }} · {{ group.doctor.title }}</b>
              <span>{{ pendingDepartmentName }} · 擅长：{{ group.doctor.specialty || '—' }}</span>
            </div>
          </div>
          <div class="session-list">
            <div
              v-for="match in group.matches"
              :key="match.schedule.scheduleId"
              class="session-row"
            >
              <div class="session-info">
                <span class="session-name">{{ scheduleSessionLabel(match.schedule.scheduleId) || slotLabel(match.schedule.timeSlot) }}</span>
                <span class="session-date">{{ match.schedule.visitDate }}</span>
              </div>
              <el-tag size="small" effect="plain">{{ match.reason }}</el-tag>
              <el-tag
                size="small"
                :type="match.schedule.remainingQuota > 0 ? 'success' : 'danger'"
                effect="light"
                round
              >
                {{ match.schedule.remainingQuota > 0 ? `余 ${match.schedule.remainingQuota}` : '约满' }}
              </el-tag>
              <el-button
                size="small"
                type="primary"
                :disabled="match.schedule.remainingQuota <= 0"
                @click="chooseDoctor(match)"
              >
                选择该时段
              </el-button>
            </div>
          </div>
        </el-card>
      </div>
      <el-empty v-else-if="!docLoading && !docError" description="该日期暂无可用号源，请更换日期">
        <el-button @click="step = 0">重新选择科室</el-button>
      </el-empty>
    </section>

    <section v-if="step === 2 && chosen">
      <div class="section-heading">
        <div class="step-icon">03</div>
        <div><b>确认挂号信息</b><span>提交前请核对科室、医生与就诊时段</span></div>
      </div>
      <el-alert
        v-if="bookingError"
        type="error"
        title="挂号未成功"
        :description="bookingError"
        show-icon
        class="booking-alert"
      >
        <template #default>
          <div class="error-actions">
            <span>您可以重试，或返回重新选择日期和号源。</span>
            <el-button size="small" @click="step = 1">重新选择</el-button>
          </div>
        </template>
      </el-alert>
      <el-card shadow="never" class="confirm-card">
        <template #header><b>预约信息</b></template>
        <el-descriptions :column="1" border>
          <el-descriptions-item label="就诊科室">{{ chosen.departmentName }}</el-descriptions-item>
          <el-descriptions-item label="医生">{{ chosen.doctor.name }}（{{ chosen.doctor.title }}）</el-descriptions-item>
          <el-descriptions-item label="就诊日期">{{ chosen.schedule.visitDate }}</el-descriptions-item>
          <el-descriptions-item label="预约时段">{{ scheduleSessionLabel(chosen.schedule.scheduleId) || slotLabel(chosen.schedule.timeSlot) }}</el-descriptions-item>
          <el-descriptions-item label="患者">{{ patientLabel }}</el-descriptions-item>
        </el-descriptions>
        <p class="confirm-note">请确保预约信息准确。挂号是否成功以提交后的系统回执为准。</p>
        <div class="confirm-actions">
          <el-button @click="step = 1">返回重选</el-button>
          <el-button type="primary" :loading="booking" @click="confirmBooking">确认挂号</el-button>
        </div>
      </el-card>
    </section>

    <section v-if="step === 3 && result" class="success-section">
      <el-result icon="success" title="挂号成功" :sub-title="`挂号编号：${result.registrationId}`">
        <template #extra>
          <el-card shadow="never" class="receipt-card">
            <el-descriptions :column="1" border>
              <el-descriptions-item label="就诊编号">{{ result.encounterId || '待分配' }}</el-descriptions-item>
              <el-descriptions-item label="科室">{{ chosen?.departmentName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="医生">{{ chosen?.doctor.name || '—' }}</el-descriptions-item>
              <el-descriptions-item label="就诊日期">{{ chosen?.schedule.visitDate || '—' }}</el-descriptions-item>
              <el-descriptions-item label="预约时段">{{ chosen ? (scheduleSessionLabel(chosen.schedule.scheduleId) || slotLabel(chosen.schedule.timeSlot)) : '—' }}</el-descriptions-item>
              <el-descriptions-item label="状态">{{ statusLabel(result.status) }}</el-descriptions-item>
            </el-descriptions>
            <div class="receipt-actions">
              <el-button type="primary" @click="router.push('/patient/visits')">进入我的就诊</el-button>
              <el-button @click="viewRegistration">查看挂号详情</el-button>
              <el-button @click="finishBooking">完成</el-button>
            </div>
          </el-card>
        </template>
      </el-result>
    </section>

    <el-dialog
      v-model="detailVisible"
      :title="detailMode === 'receipt' ? '挂号回执' : '挂号详情'"
      width="26rem"
      @closed="onDetailClosed"
    >
      <el-descriptions :column="1" border>
        <el-descriptions-item label="挂号编号">{{ detail?.registrationId || '—' }}</el-descriptions-item>
        <el-descriptions-item label="就诊编号">{{ detail?.encounterId || '待分配' }}</el-descriptions-item>
        <el-descriptions-item label="就诊科室">{{ chosen?.departmentName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="医生">{{ chosen ? `${chosen.doctor.name}（${chosen.doctor.title}）` : '—' }}</el-descriptions-item>
        <el-descriptions-item label="就诊日期">{{ chosen?.schedule.visitDate || '—' }}</el-descriptions-item>
        <el-descriptions-item label="预约时段">{{ chosen ? (scheduleSessionLabel(chosen.schedule.scheduleId) || slotLabel(chosen.schedule.timeSlot)) : '—' }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail ? statusLabel(detail.status) : '—' }}</el-descriptions-item>
      </el-descriptions>
      <p class="dialog-note">请按预约时间携带有效证件到院报到。如需调整预约，请咨询医院工作人员。</p>
      <template #footer>
        <el-button type="primary" @click="detailVisible = false">好的，我知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  getRegistrationDetail,
  listAllDepartments,
  listPublicDoctorSchedules,
  recommendDepartments,
  recommendDoctors,
  registerPatient,
  scheduleSessionLabel,
  TriageApiError,
} from '../api/triage'
import { apiMessage, isNetworkError } from '../utils/apiError'
import { useAuthStore } from '../../base/stores/auth'
import PageHeader from '../../base/components/PageHeader.vue'
import type {
  BookingRequest,
  DepartmentDTO,
  DepartmentMatch,
  DoctorMatch,
  RegistrationDTO,
  VisitSlot,
} from '../types/triage'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const sessionId = ref(String(route.query.sessionId ?? ''))

const step = ref(0)
const departments = ref<DepartmentMatch[]>([])
const allDepartments = ref<DepartmentDTO[]>([])
const doctors = ref<DoctorMatch[]>([])
const deptLoading = ref(false)
const docLoading = ref(false)
const deptError = ref('')
const docError = ref('')
const bookingError = ref('')
const visitDate = ref('')
const booking = ref(false)
const result = ref<RegistrationDTO | null>(null)
const detailVisible = ref(false)
const detailMode = ref<'receipt' | 'detail'>('receipt')
const detail = ref<RegistrationDTO | null>(null)
const chosen = ref<(DoctorMatch & { departmentName: string }) | null>(null)
const pendingDepartmentId = ref('')
const pendingDepartmentName = ref('')
const patientLabel = '当前就诊人'

function formatDate(date: Date): string {
  const year = date.getFullYear()
  const month = `${date.getMonth() + 1}`.padStart(2, '0')
  const day = `${date.getDate()}`.padStart(2, '0')
  return `${year}-${month}-${day}`
}

/** 快捷日期切换：今天/明天/后天，一步到位，日期选择器仍可选更远的日期 */
const quickDates = computed(() =>
  [0, 1, 2].map((offset) => {
    const date = new Date()
    date.setDate(date.getDate() + offset)
    return {
      label: offset === 0 ? '今天' : offset === 1 ? '明天' : '后天',
      value: formatDate(date),
    }
  }),
)

/** 医生分组：同一医生的多场次归到一张卡片里，按医院放号的样式展示 */
const doctorGroups = computed(() => {
  const map = new Map<string, { doctor: DoctorMatch['doctor']; matches: DoctorMatch[] }>()
  for (const match of doctors.value) {
    const id = match.doctor.doctorId
    if (!map.has(id)) map.set(id, { doctor: match.doctor, matches: [] })
    map.get(id)?.matches.push(match)
  }
  return [...map.values()]
})

const SLOT_LABELS: Record<VisitSlot, string> = {
  MORNING: '上午',
  AFTERNOON: '下午',
  EVENING: '晚间',
}
const slotLabel = (slot: VisitSlot) => SLOT_LABELS[slot] ?? slot
const STATUS_LABELS: Record<string, string> = { BOOKED: '已挂号', CHECKED_IN: '已报到' }
const statusLabel = (status: string) => STATUS_LABELS[status] ?? status

function disabledDate(date: Date): boolean {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return date < today
}

onMounted(async () => {
  visitDate.value = quickDates.value[0].value
  await loadDepartments()
  try {
    allDepartments.value = await listAllDepartments()
  } catch {
    // 目录加载失败不影响推荐主流程，折叠区显示空列表
  }
})

async function loadDepartments() {
  deptLoading.value = true
  deptError.value = ''
  try {
    departments.value = sessionId.value
      ? await recommendDepartments(sessionId.value)
      // 直接挂号：不经过 AI 导诊，展示全部可预约科室目录
      : (await listAllDepartments()).map((department) => ({
          department,
          reason: '直接挂号 · 可预约',
        }))
  } catch (error) {
    deptError.value = isNetworkError(error)
      ? '网络连接异常，请检查网络后重试'
      : apiMessage(error) || '获取推荐科室失败，请稍后重试'
  } finally {
    deptLoading.value = false
  }
}

function pickDepartment(departmentId: string, departmentName: string) {
  chosen.value = null
  pendingDepartmentId.value = departmentId
  pendingDepartmentName.value = departmentName
  step.value = 1
  void loadDoctors()
}

/** 快捷日期切换：切换后重新加载对应日期的排班 */
async function changeVisitDate(date: string) {
  if (!date || date === visitDate.value || docLoading.value) return
  visitDate.value = date
  await loadDoctors()
}

let doctorRequestId = 0

async function loadDoctors() {
  if (!pendingDepartmentId.value || !visitDate.value) return
  // 竞态防护：快速切换日期/科室时只有最新一次请求的结果允许落地，旧响应直接丢弃
  const requestId = ++doctorRequestId
  const departmentId = pendingDepartmentId.value
  // 重新加载排班（换科室/换日期/重选）意味着患者重新挑号源，旧幂等键一并作废。
  bookingKey = ''
  docLoading.value = true
  docError.value = ''
  try {
    const next = sessionId.value
      ? await recommendDoctors(sessionId.value, { departmentId, visitDate: visitDate.value })
      // 直接挂号（无导诊会话）：走公共科室/医生/排班查询接口，不创建临时会话
      : await listPublicDoctorSchedules(departmentId, visitDate.value)
    if (requestId === doctorRequestId) doctors.value = next
  } catch (error) {
    if (requestId === doctorRequestId) {
      docError.value = isNetworkError(error)
        ? '网络连接异常，请检查网络后重试'
        : apiMessage(error) || '获取推荐医生失败，请稍后重试'
    }
  } finally {
    if (requestId === doctorRequestId) docLoading.value = false
  }
}

function chooseDoctor(match: DoctorMatch) {
  // 重新选择场次 = 新的挂号意图，废弃旧幂等键，避免与上次失败请求冲突；
  // 仅"失败后不换号源原地重试"才复用同一个键。
  bookingKey = ''
  chosen.value = { ...match, departmentName: pendingDepartmentName.value }
  bookingError.value = ''
  step.value = 2
}

let bookingKey = ''

// 幂等键兼容：crypto.randomUUID 仅在安全上下文（https/localhost）可用，局域网 IP 的 HTTP 下不存在；
// 降级 getRandomValues，浏览器过旧再兜底时间戳+随机数（后端仅要求非空且 ≤128 字符，无 UUID 格式校验）。
function makeIdempotencyKey(): string {
  try {
    if (typeof crypto?.randomUUID === 'function') return crypto.randomUUID()
    const bytes = crypto?.getRandomValues?.(new Uint8Array(16))
    if (bytes) return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('')
  } catch { /* 走兜底 */ }
  return `bk-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
}

async function confirmBooking() {
  if (!chosen.value || booking.value) return
  booking.value = true
  bookingError.value = ''
  try {
    // 键的生成放在 try 内：即使生成失败也走统一错误处理复位按钮，不会卡在加载态。
    if (!bookingKey) bookingKey = makeIdempotencyKey()
    // 直接挂号省略 sessionId（契约可选字段），类型标注即可校验，无需 as 强转掩盖漏写。
    const payload: BookingRequest = sessionId.value
      ? { sessionId: sessionId.value, scheduleId: chosen.value.schedule.scheduleId, confirmed: true }
      : { scheduleId: chosen.value.schedule.scheduleId, confirmed: true }

    result.value = await registerPatient(payload, bookingKey)
    step.value = 3
    ElMessage.success('挂号成功')
  } catch (error) {
    // 后端 409/10009 有多种含义（约满/重复预约/幂等冲突），422/10022 也不止「截止」一种：
    // 一律优先展示后端业务提示，禁止凭错误码编造文案；仅在后端原始消息明确指向「约满」或「截止」时
    // 才自动回选号步骤刷新排班（号源状态确实变了），重复预约、幂等冲突等原地展示避免误导。
    // 判断依据用后端原始消息而非展示文案，网络异常提示不会误触发刷新。
    const code = error instanceof TriageApiError ? error.code : 0
    const backendMessage = apiMessage(error) || (error instanceof TriageApiError ? error.message : '')
    bookingError.value = isNetworkError(error)
      ? '网络连接异常，请检查网络后重试。'
      : backendMessage || '号源状态可能已变化，请重试或返回重新选择。'
    const shouldReload =
      (code === 10009 && backendMessage.includes('约满')) || (code === 10022 && backendMessage.includes('截止'))
    if (shouldReload) {
      step.value = 1
      await loadDoctors()
    }
  } finally {
    booking.value = false
  }
}

async function viewRegistration() {
  if (!result.value) return
  try {
    detail.value = await getRegistrationDetail(result.value.registrationId)
  } catch {
    // 详情接口异常时退回挂号时保存的回执数据，保证弹窗一定有内容
    detail.value = result.value
  }
  detailMode.value = 'detail'
  detailVisible.value = true
}

/** 点「完成」：先弹挂号回执，用户看完关闭弹窗后再回到选科室页面 */
function finishBooking() {
  detail.value = result.value
  detailMode.value = 'receipt'
  detailVisible.value = true
}

function onDetailClosed() {
  // 挂号回执关闭后回 AI 导诊聊天页，并带上挂号结果（挂号编号/就诊编号/场次信息）：
  // 聊天页据此展示挂号成功卡片并把报告按钮切为「已挂号 · 查看就诊详情」，避免患者重复预约；
  // 不再停留在选科室步骤，避免患者误以为要再挂一次
  if (detailMode.value !== 'receipt') return
  const booked = result.value
  const chosenInfo = chosen.value
  if (!booked?.registrationId || !booked?.encounterId) {
    backToChat()
    return
  }
  const slotText = chosenInfo
    ? (scheduleSessionLabel(chosenInfo.schedule.scheduleId) || slotLabel(chosenInfo.schedule.timeSlot))
    : ''
  const label = chosenInfo
    ? `${chosenInfo.departmentName} ${chosenInfo.doctor.name} ${chosenInfo.schedule.visitDate} ${slotText}`.trim()
    : '本次挂号'
  // 回执本地持久化（按「患者+会话」隔离，与聊天页 receiptCacheKey 口径一致）：
  // 聊天页刷新/返回后仍能恢复挂号成功卡片与「已挂号」按钮状态
  const receiptPatientId = auth.user?.role === 'PATIENT' ? auth.user?.patientId || '' : ''
  const receiptContent = `挂号成功：${label}。挂号编号：${booked.registrationId}，就诊编号：${booked.encounterId}。`
  try {
    localStorage.setItem(`triage-receipt-${receiptPatientId}-${String(route.query.sessionId ?? '')}`, receiptContent)
  } catch { /* 隐私模式等场景 localStorage 不可用时忽略，回跳参数仍生效 */ }
  void router.push({
    path: '/triage/chat',
    query: {
      booked: '1',
      registrationId: String(booked.registrationId),
      encounterId: String(booked.encounterId),
      label,
    },
  })
}

function backToChat() {
  void router.push({ path: '/triage/chat' })
}
</script>

<style scoped src="../../base/views/workspace.css"></style>
<style scoped src="../styles/triage-booking.css"></style>
