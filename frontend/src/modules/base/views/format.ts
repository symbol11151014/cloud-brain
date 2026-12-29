// 患者端与医生端共用的展示格式化工具。
export const STATUS_LABEL: Record<string, string> = {
  WAITING: '候诊中', IN_PROGRESS: '接诊中', COMPLETED: '已完成',
}
export const SLOT_LABEL: Record<string, string> = { MORNING: '上午', AFTERNOON: '下午', EVENING: '晚诊' }
export const REG_STATUS_LABEL: Record<string, string> = { BOOKED: '已预约', CHECKED_IN: '已签到接诊' }
export const SESSION_STATUS_LABEL: Record<string, string> = { COLLECTING: '采集中', SUMMARIZED: '已出摘要' }

// 展示状态与后端枚举解耦：WAITING 按预约日期（上海时区）细分，联调方案 2026-12-28 与刘佳昕对齐。
const PAST_WAITING_LABEL = '未就诊（已过期）'
const TODAY_WAITING_LABEL = '候诊中'
const FUTURE_WAITING_LABEL = '已预约'

// 上海时区当天（YYYY-MM-DD）。固定 UTC+8 计算，不随浏览器时区漂移，可直接与 visitDate 字典序比较。
export function shanghaiToday(): string {
  return new Date(Date.now() + 8 * 3600 * 1000).toISOString().slice(0, 10)
}

export function displayStatus(visitDate: string, status: string): string {
  if (status === 'IN_PROGRESS') return STATUS_LABEL.IN_PROGRESS
  if (status === 'COMPLETED') return STATUS_LABEL.COMPLETED
  if (status === 'WAITING') {
    const today = shanghaiToday()
    if (visitDate < today) return PAST_WAITING_LABEL
    if (visitDate === today) return TODAY_WAITING_LABEL
    return FUTURE_WAITING_LABEL
  }
  return status
}

// 与 displayStatus 一一对应的状态标签配色类（workspace.css 中定义公共 badge 样式）。
export function statusBadgeClass(visitDate: string, status: string): string {
  if (status === 'IN_PROGRESS') return 'badge-progress'
  if (status === 'COMPLETED') return 'badge-done'
  if (status === 'WAITING') {
    const today = shanghaiToday()
    if (visitDate < today) return 'badge-expired'
    if (visitDate === today) return 'badge-waiting'
    return 'badge-booked'
  }
  return 'badge'
}

// 仅"当天 + 候诊中"允许开始接诊；过去/未来的 WAITING 只作记录展示，已接诊记录不受影响。
export function canStart(visitDate: string, status: string): boolean {
  return status === 'WAITING' && visitDate === shanghaiToday()
}

export function fmtDateTime(iso?: string) {
  if (!iso) return '—'
  return iso.replace('T', ' ').slice(0, 19)
}

export function genderLabel(gender?: string) {
  return gender === 'MALE' ? '男' : gender === 'FEMALE' ? '女' : '未知'
}

export function ageOf(birthDate?: string) {
  if (!birthDate) return '未知'
  const born = new Date(birthDate)
  if (Number.isNaN(born.getTime())) return '未知'
  const now = new Date()
  let years = now.getFullYear() - born.getFullYear()
  if (now.getMonth() < born.getMonth() || (now.getMonth() === born.getMonth() && now.getDate() < born.getDate())) years--
  return years >= 0 && years < 130 ? years + ' 岁' : '未知'
}

export function slotText(visitDate: string, timeSlot: string) {
  return `${visitDate} ${SLOT_LABEL[timeSlot] ?? timeSlot}`
}
