<template>
  <div class="booking-page">
    <header class="page-header">
      <div>
        <div class="eyebrow">预约挂号 · 就诊安排</div>
        <h2>智能推荐与在线挂号</h2>
        <p class="sub">选择科室、医生和就诊时段，确认后提交预约</p>
      </div>
      <el-button @click="backToChat">返回 AI 导诊</el-button>
    </header>

    <el-alert
      v-if="!sessionId"
      type="info"
      show-icon
      :closable="false"
      title="直接挂号"
      description="您已跳过 AI 导诊，下方展示全部可预约科室；也可以返回 AI 导诊获取智能推荐。"
      class="booking-alert"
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
              <el-button type="primary" @click="viewRegistration">查看挂号详情</el-button>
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
      <p class="dialog-note">请按预约时间携带有效证件到院报到；如需改期，请提前取消后重新挂号。</p>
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
} from '../api/triage'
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
const patientLabel = '当前登录患者'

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
    deptError.value = error instanceof Error ? error.message : '获取推荐科室失败'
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

async function loadDoctors() {
  if (!pendingDepartmentId.value || !visitDate.value) return
  // 重新加载排班（换科室/换日期/重选日期）都意味着患者重新挑选号源，
  // 旧幂等键随之上一次挂号意图一并作废。
  bookingKey = ''
  docLoading.value = true
  docError.value = ''
  try {
    doctors.value = sessionId.value
      ? await recommendDoctors(sessionId.value, {
          departmentId: pendingDepartmentId.value,
          visitDate: visitDate.value,
        })
      // 直接挂号（无导诊会话）：走公共科室/医生/排班查询接口，不创建临时会话
      : await listPublicDoctorSchedules(pendingDepartmentId.value, visitDate.value)
  } catch (error) {
    docError.value = error instanceof Error ? error.message : '获取推荐医生失败'
  } finally {
    docLoading.value = false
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

async function confirmBooking() {
  if (!chosen.value || booking.value) return
  booking.value = true
  bookingError.value = ''
  if (!bookingKey) bookingKey = crypto.randomUUID()

  try {
    // TODO：契约更新后 BookingRequest.sessionId 将改为可选，届时移除此显式类型转换。
    const payload = (
      sessionId.value
        ? {
            sessionId: sessionId.value,
            scheduleId: chosen.value.schedule.scheduleId,
            confirmed: true as const,
          }
        : {
            scheduleId: chosen.value.schedule.scheduleId,
            confirmed: true as const,
          }
    ) as BookingRequest

    result.value = await registerPatient(payload, bookingKey)
    step.value = 3
    ElMessage.success('挂号成功')
  } catch (error) {
    bookingError.value = error instanceof Error
      ? error.message
      : '号源可能已满，请重试或返回重新选择。'
    // 失败保留 bookingKey；本次挂号重试复用同一个 Idempotency-Key。
    ElMessage.error(bookingError.value)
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
  if (detailMode.value === 'receipt') reset()
}

function reset() {
  step.value = 0
  result.value = null
  chosen.value = null
  bookingError.value = ''
  bookingKey = ''
  void loadDepartments()
}

function backToChat() {
  void router.push({ path: '/triage/chat' })
}
</script>

<style scoped>
.booking-page {
  --med-primary: #137c72;
  --med-primary-dark: #0f635d;
  --med-ink: #183b4b;
  --med-muted: #718793;
  --med-line: #e2eceb;
  --med-soft: #f2f8f7;
  --med-card-radius: 18px;
  max-width: 58rem;
  margin: 0 auto;
  padding: 1.5rem;
  display: flex;
  flex-direction: column;
  gap: 1.2rem;
  color: var(--med-ink);
}
.page-header { display: flex; justify-content: space-between; align-items: center; gap: 1rem; }
.eyebrow { color: var(--med-primary); font-size: .76rem; font-weight: 700; letter-spacing: .08em; }
.page-header h2 { margin: .25rem 0; font-size: 1.55rem; }
.sub { margin: 0; color: var(--med-muted); font-size: .9rem; }
.booking-alert { border-radius: 12px; }
.booking-steps { margin: .25rem 0 .7rem; }
.section-heading { display: flex; align-items: center; gap: .75rem; margin: .2rem 0 .6rem; }
.section-heading > div:last-child { display: flex; flex-direction: column; gap: .2rem; }
.section-heading span { color: var(--med-muted); font-size: .8rem; }
.step-icon { width: 2.35rem; height: 2.35rem; display: grid; place-items: center; border-radius: 12px; color: var(--med-primary); background: var(--med-soft); font-size: .78rem; font-weight: 800; }
.loading-area { min-height: 190px; }
.card-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(16rem, 1fr)); gap: .9rem; }
.pick-card { border: 1px solid var(--med-line); border-radius: var(--med-card-radius); cursor: pointer; transition: transform .18s ease, box-shadow .18s ease; }
.pick-card:hover { transform: translateY(-2px); box-shadow: 0 10px 26px #193f4d10; }
.department-top { display: flex; align-items: center; justify-content: space-between; margin-bottom: 1rem; }
.department-icon { width: 2.6rem; height: 2.6rem; display: grid; place-items: center; border-radius: 14px; color: var(--med-primary); background: var(--med-soft); font-weight: 800; }
.arrow-icon { color: #91aaa8; }
.card-title { font-size: 1.05rem; }
.description { min-height: 2.6rem; margin: .5rem 0; color: var(--med-muted); font-size: .84rem; line-height: 1.6; }
.reason-line { margin-top: .7rem; }
.filter-row { display: flex; align-items: center; justify-content: space-between; gap: .8rem; margin: .7rem 0; }
.date-switch { display: flex; flex-wrap: wrap; align-items: center; gap: .45rem; }
.doctor-list { display: grid; grid-template-columns: 1fr; gap: 1rem; }
.doctor-group-card { border: 1px solid var(--med-line); border-radius: var(--med-card-radius); }
.doctor-header { display: flex; align-items: center; gap: .6rem; padding-bottom: .6rem; border-bottom: 1px solid var(--med-line); }
.doctor-avatar { flex: 0 0 2.6rem; width: 2.6rem; height: 2.6rem; display: grid; place-items: center; border-radius: 50%; color: var(--med-primary-dark); background: #e5f2ef; font-weight: 700; }
.doctor-info { display: flex; flex: 1; flex-direction: column; gap: .2rem; }
.doctor-info b { font-size: 1rem; }
.doctor-info span { color: var(--med-muted); font-size: .78rem; }
.session-list { display: flex; flex-direction: column; }
.session-row { display: flex; align-items: center; gap: .8rem; padding: .65rem .2rem; border-bottom: 1px dashed var(--med-line); }
.session-row:last-child { border-bottom: none; }
.session-info { display: flex; flex: 1; flex-direction: column; gap: .15rem; min-width: 13rem; }
.session-name { font-weight: 600; font-size: .9rem; }
.session-date { color: var(--med-muted); font-size: .76rem; }
.confirm-card, .receipt-card { width: 100%; max-width: 38rem; margin: 0 auto; border: 1px solid var(--med-line); border-radius: var(--med-card-radius); }
.all-dept-collapse { margin-top: .9rem; border: 1px solid var(--med-line); border-radius: 14px; background: white; --el-collapse-border-color: var(--med-line); }
.all-dept-collapse :deep(.el-collapse-item__header) { padding: 0 .9rem; color: var(--med-primary-dark); font-weight: 600; }
.all-dept-collapse :deep(.el-collapse-item__content) { padding: .4rem .9rem 1rem; }
.all-dept-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(11rem, 1fr)); gap: .5rem; }
.all-dept-item { display: flex; flex-direction: column; gap: .25rem; padding: .6rem .7rem; border: 1px solid var(--med-line); border-radius: 10px; cursor: pointer; transition: border-color .15s ease, background .15s ease; }
.all-dept-item:hover { border-color: var(--med-primary); background: var(--med-soft); }
.all-dept-item b { font-size: .9rem; }
.all-dept-item span { color: var(--med-muted); font-size: .74rem; line-height: 1.5; }
.all-dept-note { margin: .7rem 0 0; color: var(--med-muted); font-size: .74rem; }
.confirm-note { margin: .8rem 0; color: var(--med-muted); font-size: .82rem; }
.dialog-note { margin: .9rem 0 0; color: var(--med-muted); font-size: .8rem; line-height: 1.6; }
.confirm-actions, .receipt-actions { display: flex; justify-content: flex-end; gap: .6rem; margin-top: 1rem; }
.error-actions { display: flex; align-items: center; justify-content: space-between; gap: .7rem; }
.success-section { padding: .5rem 0; }
.receipt-actions { justify-content: center; }
@media (max-width: 640px) {
  .booking-page { padding: 1rem; }
  .page-header { align-items: flex-start; }
  .filter-row { align-items: flex-start; flex-direction: column; }
  .filter-row .el-date-editor { width: 100%; }
  .date-switch { width: 100%; }
  .error-actions { align-items: flex-start; flex-direction: column; }
}
</style>
