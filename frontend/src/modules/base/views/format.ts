// 患者端与医生端共用的展示格式化工具。
export const STATUS_LABEL: Record<string, string> = {
  WAITING: '候诊中', IN_PROGRESS: '接诊中', COMPLETED: '已完成',
}
export const SLOT_LABEL: Record<string, string> = { MORNING: '上午', AFTERNOON: '下午', EVENING: '晚诊' }
export const REG_STATUS_LABEL: Record<string, string> = { BOOKED: '已预约', CHECKED_IN: '已签到接诊' }
export const SESSION_STATUS_LABEL: Record<string, string> = { COLLECTING: '采集中', SUMMARIZED: '已出摘要' }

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
