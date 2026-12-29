// 模拟医生排班与号源台账（仅演示用，从 triage.ts 拆出）
import { CATEGORIES } from './mockKnowledge'
import type {
  VisitSlot,
  DoctorMatch,
  RegistrationDTO,
} from '../types/triage'

const SCHEDULE_SESSIONS: Record<string, string> = {
  '401': '上午 · 第1场（08:00–10:30）',
  '402': '上午 · 第2场（10:30–12:00）',
  '403': '下午 · 第1场（13:30–15:30）',
  '404': '下午 · 第2场（15:30–17:30）',
  '405': '夜间加急场（17:30–21:00）',
  '406': '上午 · 第1场（08:00–10:30）',
  '407': '上午 · 第2场（10:30–12:00）',
  '408': '下午 · 第1场（13:30–15:30）',
  '409': '下午 · 第2场（15:30–17:30）',
  '410': '夜间加急场（17:30–21:00）',
}

/** 场次展示文案：查不到细分时返回空串，调用方回退到 timeSlot 标签 */
export function scheduleSessionLabel(scheduleId: string): string {
  return SCHEDULE_SESSIONS[scheduleId] ?? ''
}

/**
 * 模拟医生池：每个科室两位医生（主任医师 + 副主任医师），姓名与擅长方向按科室区分，
 * 避免"全国医院都是同一批医生"的出戏感。后端医生接口就绪后整块替换。
 */
const MOCK_DOCTOR_POOL: Record<string, { chief: string; associate: string; specialties: [string, string] }> = {
  '301': { chief: '王志远', associate: '李晓芸', specialties: ['常见病初步评估与分诊', '多发病综合管理'] },
  '302': { chief: '陈建国', associate: '周雅琴', specialties: ['肺部感染与慢阻肺诊治', '哮喘与呼吸道过敏性疾病'] },
  '303': { chief: '刘德平', associate: '赵敏之', specialties: ['消化道出血与肝病', '胃肠疾病与消化内镜评估'] },
  '304': { chief: '孙国华', associate: '钱雅雯', specialties: ['脑血管病与头痛', '睡眠障碍与神经免疫疾病'] },
  '305': { chief: '吴天明', associate: '郑淑芬', specialties: ['冠心病与高血压', '心律失常与心力衰竭'] },
  '306': { chief: '冯建军', associate: '许静怡', specialties: ['脊柱与关节疾病', '运动损伤与骨折修复'] },
  '307': { chief: '蒋丽华', associate: '韩志强', specialties: ['过敏性皮肤病与湿疹', '痤疮与色素性疾病'] },
  '308': { chief: '沈立群', associate: '曹雪梅', specialties: ['耳鼻咽喉疾病', '眼科与口腔常见病'] },
  '309': { chief: '孟宪红', associate: '杜若楠', specialties: ['妇科内分泌与月经管理', '妇科炎症与宫颈疾病'] },
  '310': { chief: '林春梅', associate: '高翔宇', specialties: ['儿童呼吸与消化疾病', '儿童保健与生长发育'] },
  '311': { chief: '崔永刚', associate: '石晓琳', specialties: ['泌尿系结石与前列腺疾病', '排尿异常与泌尿感染'] },
  '312': { chief: '范卫国', associate: '彭静姝', specialties: ['焦虑抑郁与情绪障碍', '青少年心理与睡眠问题'] },
  '313': { chief: '程志刚', associate: '邱少华', specialties: ['急危重症抢救', '创伤与中毒救治'] },
  '314': { chief: '潘慧敏', associate: '袁春生', specialties: ['糖尿病与代谢性疾病', '甲状腺疾病诊治'] },
  '315': { chief: '丁文博', associate: '汪雅婷', specialties: ['肾炎与肾功能不全', '水肿与尿检异常'] },
  '316': { chief: '侯丽娟', associate: '姜涛', specialties: ['类风湿关节炎与红斑狼疮', '强直性脊柱炎'] },
}

/**
 * 演示用号源台账：挂号成功后在当前浏览器会话内扣减余号，让"约完号变少、约满后不可再约"
 * 在演示中真实可见。仅存内存（刷新页面即还原），后端排班接口就绪后整块删除。
 */
const MOCK_QUOTA_BASE: Record<string, number> = {
  '401': 2,
  '403': 1,
  '405': 3,
  '406': 8,
  '407': 0,
  '409': 5,
  '410': 2,
}
export const mockQuotaLedger = new Map<string, number>()
/** 最近一次生成排班的号源记录，挂号时据此定位要扣减的场次 */
export let mockLastBuilt: Array<{ key: string; scheduleId: string }> = []

function quotaKey(departmentId: string, visitDate: string, scheduleId: string): string {
  return `${departmentId}:${visitDate}:${scheduleId}`
}

/** 按科室生成模拟医生排班：主任医师场次少号源紧；副主任医师场次多，含一个约满场次演示约满状态 */
export function buildMockDoctors(departmentId: string, visitDate: string): DoctorMatch[] {
  const departmentName = CATEGORIES.find((category) => category.departmentId === departmentId)?.departmentName ?? '门诊'
  const pool = MOCK_DOCTOR_POOL[departmentId] ?? {
    chief: '王志远',
    associate: '李晓芸',
    specialties: [`${departmentName}疑难疾病评估`, `${departmentName}常见病规范化诊疗`] as [string, string],
  }

  const chiefDoctor = { doctorId: `${departmentId}-C`, name: pool.chief, departmentId, title: '主任医师', specialty: pool.specialties[0] }
  const associateDoctor = { doctorId: `${departmentId}-A`, name: pool.associate, departmentId, title: '副主任医师', specialty: pool.specialties[1] }

  // 按日期生成稳定的余号偏移（-1/0/1），让不同日期的号源有差异，同一天刷新结果不变
  const dateSeed = Number(visitDate.slice(-2)) + visitDate.length
  const dateOffset = (dateSeed % 3) - 1

  const quotaOf = (scheduleId: string): number => {
    const key = quotaKey(departmentId, visitDate, scheduleId)
    if (!mockQuotaLedger.has(key)) {
      const base = MOCK_QUOTA_BASE[scheduleId] ?? 0
      // 407 保留为约满演示场次；其余场次按日期偏移，且不小于 0
      const seeded = scheduleId === '407' ? 0 : Math.max(0, base + dateOffset)
      mockQuotaLedger.set(key, seeded)
    }
    return mockQuotaLedger.get(key) as number
  }

  const makeSchedule = (doctorId: string, scheduleId: string, timeSlot: VisitSlot) => ({
    scheduleId,
    doctorId,
    departmentId,
    visitDate,
    timeSlot,
    remainingQuota: quotaOf(scheduleId),
  })

  const entries: Array<{ doctor: typeof chiefDoctor; scheduleId: string; timeSlot: VisitSlot; reason: string }> = [
    { doctor: chiefDoctor, scheduleId: '401', timeSlot: 'MORNING', reason: '专家门诊 · 号源紧张' },
    { doctor: chiefDoctor, scheduleId: '403', timeSlot: 'AFTERNOON', reason: '仅剩少量号源' },
    { doctor: chiefDoctor, scheduleId: '405', timeSlot: 'EVENING', reason: '夜间加急 · 白天没时间可约' },
    { doctor: associateDoctor, scheduleId: '406', timeSlot: 'MORNING', reason: '号源充足' },
    { doctor: associateDoctor, scheduleId: '407', timeSlot: 'MORNING', reason: '该场次已约满，可约同日下午' },
    { doctor: associateDoctor, scheduleId: '409', timeSlot: 'AFTERNOON', reason: '可预约' },
    { doctor: associateDoctor, scheduleId: '410', timeSlot: 'EVENING', reason: '夜间加急 · 白天没时间可约' },
  ]

  mockLastBuilt = entries.map((entry) => ({
    key: quotaKey(departmentId, visitDate, entry.scheduleId),
    scheduleId: entry.scheduleId,
  }))

  return entries.map((entry) => ({
    doctor: entry.doctor,
    schedule: makeSchedule(entry.doctor.doctorId, entry.scheduleId, entry.timeSlot),
    reason: entry.reason,
  }))
}

export const MOCK_REGISTRATION: RegistrationDTO = {
  registrationId: '501',
  patientId: '101',
  scheduleId: '401',
  encounterId: '601',
  status: 'BOOKED',
}

// ---------------------------------------------------------------------------

// ---------------------------------------------------------------------------
// 演示挂号登记表（localStorage 持久化）：模拟服务端挂号记录的会话关联。
// mock 模块内存随页面刷新重建，登记表持久化后详情接口才能在刷新后
// 仍返回挂号发起时记录的 sessionId（与真实模式服务端关联语义一致）。
// ---------------------------------------------------------------------------

const MOCK_REG_STORE_KEY = 'triage-mock-registration'

interface MockRegistrationRecord {
  registrationId: string
  patientId: string
  scheduleId?: string
  sessionId?: string
}

export function recordMockBooking(record: MockRegistrationRecord): void {
  try {
    localStorage.setItem(MOCK_REG_STORE_KEY, JSON.stringify(record))
  } catch { /* localStorage 不可用时跳过，演示流程仍可用 */ }
}

export function readMockBooking(registrationId: string): MockRegistrationRecord | null {
  try {
    const raw = localStorage.getItem(MOCK_REG_STORE_KEY)
    if (!raw) return null
    const record = JSON.parse(raw) as MockRegistrationRecord
    return record.registrationId === registrationId ? record : null
  } catch {
    return null
  }
}
