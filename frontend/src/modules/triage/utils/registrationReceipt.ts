import type { components } from '../../../types/shared'
import { getRegistrationDetail, USE_MOCK_BOOKING } from '../api/triage'
import { queries } from '../../base/api/queries'
import { buildMockDoctors, mockLastBuilt } from '../api/triageMockBooking'
import { CATEGORIES } from '../api/mockKnowledge'

type VisitSlot = components['schemas']['VisitSlot']

const SLOT_LABELS: Record<VisitSlot, string> = {
  MORNING: '上午',
  AFTERNOON: '下午',
  EVENING: '晚间',
}

export interface VerifiedReceipt {
  /** 完整回执文本（气泡展示用） */
  text: string
  /** 展示明细「科室 医生 日期 时段」；仅编号时为空串 */
  detail: string
}

/** 演示模式：按挂号返回的排班编号还原展示明细，数据与挂号时页面所见同源（同一 mock 生成逻辑） */
function mockReceiptDetail(scheduleId: string): string {
  const entry = mockLastBuilt.find((item) => item.scheduleId === scheduleId)
  if (!entry) return ''
  const [departmentId, visitDate] = entry.key.split(':')
  const departmentName = CATEGORIES.find((c) => c.departmentId === departmentId)?.departmentName ?? ''
  const match = buildMockDoctors(departmentId, visitDate).find((m) => m.schedule.scheduleId === scheduleId)
  if (!match) return ''
  const slot = match.schedule.timeSlot
  const parts = [
    departmentName,
    match.doctor.name,
    match.schedule.visitDate,
    slot ? (SLOT_LABELS[slot] ?? slot) : '',
  ]
  return parts.filter(Boolean).join(' ')
}

export interface VerifiedReceiptOptions {
  /** 期望的就诊编号一致（回跳防伪用） */
  expectedEncounterId?: string
  /**
   * 期望关联的导诊会话编号。传入时以挂号记录的服务端 sessionId 为最终关联依据：
   * 导诊后挂号必须返回真实 sessionId 且与期望一致；直接挂号无 sessionId，
   * 不得关联任何导诊会话（组长验收要求）
   */
  expectedSessionId?: string
  /** 展示明细兜底（仅展示用，不影响核验结论） */
  fallbackDetail?: string
}

/**
 * 核验并组装挂号成功回执（数据可信性统一收口）：
 * - 必须通过后端挂号详情接口核实记录存在且归属指定患者；
 * - 会话关联以服务端返回的 sessionId 为准（数据库真实关联，不信任前端传值）；
 * - 展示明细（科室/医生/日期/时段）优先取后端就诊数据；关联不到时使用调用方
 *   传入的 fallbackDetail（仅作展示兜底，不影响核验结论），仍无则退化为仅展示编号。
 * 返回 null 表示核验未通过（记录不存在/归属不符/会话关联不符），不应展示挂号成功卡片。
 */
export async function buildVerifiedReceipt(
  registrationId: string,
  patientId: string,
  options: VerifiedReceiptOptions = {},
): Promise<VerifiedReceipt | null> {
  let record: components['schemas']['RegistrationDTO']
  try {
    record = await getRegistrationDetail(registrationId)
  } catch {
    return null
  }
  if (record.patientId !== patientId) return null
  if (options.expectedEncounterId && record.encounterId !== options.expectedEncounterId) return null
  if (options.expectedSessionId !== undefined && (!record.sessionId || record.sessionId !== options.expectedSessionId)) {
    return null
  }

  let detail = ''
  if (USE_MOCK_BOOKING) {
    detail = mockReceiptDetail(record.scheduleId)
  } else {
    // 真实模式：就诊列表按 encounterId 匹配，医生名按 doctorId 关联，全部以后端为准
    try {
      const queue = await queries.encounters()
      const item = queue.find((row) => row.encounterId === record.encounterId)
      if (item) {
        const parts: string[] = [item.departmentName]
        if (item.doctorId) {
          try {
            parts.push((await queries.doctor(item.doctorId)).name)
          } catch { /* 医生名缺失时跳过，不影响其余字段 */ }
        }
        if (item.visitDate) parts.push(item.visitDate)
        if (item.timeSlot) parts.push(SLOT_LABELS[item.timeSlot] ?? item.timeSlot)
        detail = parts.filter(Boolean).join(' ')
      }
    } catch { /* 就诊列表不可用时使用兜底明细 */ }
  }
  if (!detail) detail = options.fallbackDetail ?? ''

  const prefix = detail ? `挂号成功：${detail}` : '挂号成功'
  return {
    text: `${prefix}。挂号编号：${record.registrationId}，就诊编号：${record.encounterId}。`,
    detail,
  }
}
