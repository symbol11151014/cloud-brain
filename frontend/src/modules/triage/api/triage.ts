// 第一组 · AI 导诊模块接口封装
// 接口路径与 docs/api/07-AI导诊接口文档.md 一致，基础路径 /api/v1 由 http.ts 统一配置。
// 后端业务未就绪时使用本地模拟规则引擎；切换 USE_MOCK 后页面调用方式不变。
import axios from 'axios'
import { http } from '../../../api/http'
import type { ApiResponse, PageResult } from '../../../types/shared'
import type {
  VisitSlot,
  BookingRequest,
  DepartmentDTO,
  DepartmentMatch,
  DoctorDTO,
  DoctorMatch,
  MessageResult,
  RecommendRequest,
  RegistrationDTO,
  ScheduleDTO,
  SessionResult,
  TriageSummaryDTO,
} from '../types/triage'

/**
 * 环境变量开关（frontend/.env.local 配置，均默认关闭，需要独立联调时再开启，示例见 .env.example）：
 * - VITE_USE_MOCK_BOOKING=1：科室/医生/排班/挂号使用本地模拟数据（真实挂号接口就绪后关闭）
 * - VITE_USE_TRIAGE_AUTH=1：导诊聊天接口挂载本地联调身份 Bearer demo-101
 *   （docs/development/triage-local.md 约定，正式登录/JWT 上线后关闭并删除本常量）
 */
export const USE_MOCK_BOOKING = import.meta.env.VITE_USE_MOCK_BOOKING === '1'

const USE_TRIAGE_AUTH = import.meta.env.VITE_USE_TRIAGE_AUTH === '1'

/** 聊天四接口（创建会话/发消息/历史/摘要）已对接张潇予的联调环境，未走模拟 */
const USE_MOCK_CHAT = false

const LOCAL_TRIAGE_HEADERS: Record<string, string> = USE_TRIAGE_AUTH
  ? { Authorization: 'Bearer demo-101' }
  : {}

/** 统一解包 ApiResponse：code != 0 视为业务失败 */
function unwrap<T>(payload: ApiResponse<T>): T {
  if (payload.code !== 0 || payload.data === null) {
    throw new Error(payload.message || '请求失败，请稍后重试')
  }
  return payload.data
}

/** 业务错误：携带后端错误码与 HTTP 状态，供页面区分提示（如 10009 号源已满、10022 时段已截止） */
export class TriageApiError extends Error {
  readonly code: number
  readonly httpStatus: number

  constructor(message: string, code: number, httpStatus: number) {
    super(message)
    this.name = 'TriageApiError'
    this.code = code
    this.httpStatus = httpStatus
  }
}

/** 把 axios 异常还原成带错误码的业务错误；后端 4xx/5xx 响应体里是 ApiResponse 结构 */
function toTriageError(error: unknown): Error {
  if (axios.isAxiosError(error)) {
    const body = error.response?.data as Partial<ApiResponse<unknown>> | undefined
    if (body && typeof body.code === 'number') {
      return new TriageApiError(body.message || '请求失败，请稍后重试', body.code, error.response?.status ?? 0)
    }
    if (!error.response) {
      // 网络层失败（断网/超时/DNS）：请求未到达后端，用中文固定文案，杜绝英文 "Network Error" 直出
      return new TriageApiError('网络连接异常，请检查网络后重试', 0, 0)
    }
    // 有响应但不是标准 ApiResponse 结构（网关错误页/代理故障等）
    return new TriageApiError('服务暂时不可用，请稍后重试', 0, error.response?.status ?? 0)
  }
  return error instanceof Error ? error : new Error('请求失败，请稍后重试')
}

function delay<T>(data: T, ms = 500): Promise<T> {
  return new Promise((resolve) => setTimeout(() => resolve(data), ms))
}

// 本地模拟数据拆分至独立文件：知识库/问诊模拟/排班模拟（仅 USE_MOCK 分支使用）
import { mockDepartments, mockReply, mockSummary } from './triageMockChat'
import { CATEGORIES } from './mockKnowledge'
import { buildMockDoctors, MOCK_REGISTRATION, mockLastBuilt, mockQuotaLedger, readMockBooking, recordMockBooking, scheduleSessionLabel as mockScheduleLabel } from './triageMockBooking'

/** 场次展示标签：仅 mock 模式查本地标签表；真实模式返回空串，调用方回退到后端 timeSlot 标签（上午/下午/晚间），避免 mock 标签与真实数据错位 */
export const scheduleSessionLabel = (scheduleId: string): string => (USE_MOCK_BOOKING ? mockScheduleLabel(scheduleId) : '')

// 接口方法：每项标注对应契约条目
// ---------------------------------------------------------------------------

let mockSessionSeq = 701

/** 创建问诊会话 · 契约条目 createSession：POST /triage/sessions */
export async function createSession(): Promise<SessionResult> {
  if (USE_MOCK_CHAT) return delay({ sessionId: `${mockSessionSeq++}`, patientId: '101' })
  return unwrap((await http.post<ApiResponse<SessionResult>>('/triage/sessions', null, {
    headers: LOCAL_TRIAGE_HEADERS,
  })).data)
}

/** 智能问诊 · 契约条目 sendMessage：POST /triage/sessions/{id}/messages */
export async function sendMessage(sessionId: string, content: string): Promise<MessageResult> {
  if (USE_MOCK_CHAT) {
    return delay({
      messageId: `m-${Date.now()}`,
      sessionId,
      sender: 'ASSISTANT',
      content: mockReply(sessionId, content),
      createdAt: new Date().toISOString(),
    }, 750)
  }
  return unwrap((await http.post<ApiResponse<MessageResult>>(
    `/triage/sessions/${sessionId}/messages`,
    { content },
    { headers: LOCAL_TRIAGE_HEADERS },
  )).data)
}

/** 历史消息 · 契约条目 listMessages：GET /triage/sessions/{id}/messages */
export async function listMessages(
  sessionId: string,
  pageNum = 1,
  pageSize = 20,
): Promise<PageResult<MessageResult>> {
  if (USE_MOCK_CHAT) return delay({ records: [], total: 0, pageNum, pageSize })
  return unwrap((await http.get<ApiResponse<PageResult<MessageResult>>>(
    `/triage/sessions/${sessionId}/messages`,
    { params: { pageNum, pageSize }, headers: LOCAL_TRIAGE_HEADERS },
  )).data)
}

/** 信息提取 · 契约条目 sessionSummary：GET /triage/sessions/{id}/summary */
export async function getSummary(sessionId: string): Promise<TriageSummaryDTO> {
  if (USE_MOCK_CHAT) return delay(mockSummary(sessionId), 500)
  return unwrap((await http.get<ApiResponse<TriageSummaryDTO>>(
    `/triage/sessions/${sessionId}/summary`,
    { headers: LOCAL_TRIAGE_HEADERS },
  )).data)
}

/**
 * 全部科室目录（联调演示版）：从本地科室知识库生成完整列表，供挂号页「全部科室」折叠区展示。
 * 真实上线后此接口替换为师喏笛的科室查询（DepartmentQueryApi），页面代码不变。
 */
export async function listAllDepartments(): Promise<DepartmentDTO[]> {
  // 真实模式：公共科室列表（无需导诊会话）；模拟模式：本地科室目录
  if (!USE_MOCK_BOOKING) {
    const page = unwrap(
      (await http.get<ApiResponse<PageResult<DepartmentDTO>>>('/departments', {
        params: { pageNum: 1, pageSize: 50 },
      })).data,
    )
    return page.records
  }
  return delay(
    CATEGORIES.map((category) => ({
      departmentId: category.departmentId,
      code: category.departmentCode,
      name: category.departmentName,
      description: category.departmentDescription,
    })),
    200,
  )
}

/**
 * 直接挂号 · 公共医生排班查询（无需导诊会话）
 * GET /doctors?departmentId= 与 GET /schedules?departmentId=&visitDate=，按医生聚合排班
 */
export async function listPublicDoctorSchedules(departmentId: string, visitDate: string): Promise<DoctorMatch[]> {
  // 模拟模式：本地生成医生排班，与真实接口保持同一返回结构
  if (USE_MOCK_BOOKING) return delay(buildMockDoctors(departmentId, visitDate))

  const doctorPage = unwrap(
    (await http.get<ApiResponse<PageResult<DoctorDTO>>>('/doctors', {
      params: { departmentId, pageNum: 1, pageSize: 50 },
    })).data,
  )
  const schedulePage = unwrap(
    (await http.get<ApiResponse<PageResult<ScheduleDTO>>>('/schedules', {
      params: { departmentId, visitDate, pageNum: 1, pageSize: 100 },
    })).data,
  )

  const schedulesByDoctor = new Map<string, ScheduleDTO[]>()
  for (const schedule of schedulePage.records) {
    const list = schedulesByDoctor.get(schedule.doctorId) ?? []
    list.push(schedule)
    schedulesByDoctor.set(schedule.doctorId, list)
  }

  return doctorPage.records.flatMap((doctor) =>
    (schedulesByDoctor.get(doctor.doctorId) ?? []).map((schedule) => ({
      doctor,
      schedule,
      // 「可预约」不绑定日期：该标签出现在任意就诊日期的排班上，「当日」会造成歧义
      reason: schedule.remainingQuota > 0 ? '可预约' : '号源已满',
    })),
  )
}

/** 推荐科室 · 契约条目 recommendDepartments：POST /triage/sessions/{id}/departments */
export async function recommendDepartments(sessionId: string): Promise<DepartmentMatch[]> {
  if (USE_MOCK_BOOKING) return delay(await mockDepartments(sessionId, getSummary))
  return unwrap((await http.post<ApiResponse<DepartmentMatch[]>>(
    `/triage/sessions/${sessionId}/departments`,
  )).data)
}

/** 推荐医生 · 契约条目 recommendDoctors：POST /triage/sessions/{id}/doctors */
export async function recommendDoctors(sessionId: string, req: RecommendRequest): Promise<DoctorMatch[]> {
  if (USE_MOCK_BOOKING) {
    return delay(buildMockDoctors(req.departmentId, req.visitDate))
  }
  return unwrap((await http.post<ApiResponse<DoctorMatch[]>>(
    `/triage/sessions/${sessionId}/doctors`,
    req,
  )).data)
}

/**
 * 智能挂号 · 契约条目 registerPatient：POST /triage/registrations
 * 每次挂号操作携带 Idempotency-Key；失败重试须复用同一 key。
 */
export async function registerPatient(
  booking: BookingRequest,
  idempotencyKey: string,
): Promise<RegistrationDTO> {
  if (USE_MOCK_BOOKING) {
    // 演示扣减：从最近生成的排班里定位场次，余号减一（减到 0 即约满，页面会显示"约满"）
    const entry = mockLastBuilt.find((item) => item.scheduleId === booking.scheduleId)
    if (entry) {
      const current = mockQuotaLedger.get(entry.key)
      if (current !== undefined && current > 0) mockQuotaLedger.set(entry.key, current - 1)
    }
    // 演示挂号同样保持服务端关联语义：导诊后挂号记录发起会话并写入登记表
    // （localStorage 持久化，刷新后详情接口仍能返回真实关联）；直接挂号
    // （无 sessionId）则不关联任何会话
    recordMockBooking({
      registrationId: MOCK_REGISTRATION.registrationId,
      patientId: MOCK_REGISTRATION.patientId,
      scheduleId: booking.scheduleId,
      sessionId: booking.sessionId || undefined,
    })
    return delay({ ...MOCK_REGISTRATION, scheduleId: booking.scheduleId, sessionId: booking.sessionId || undefined }, 800)
  }
  try {
    return unwrap((await http.post<ApiResponse<RegistrationDTO>>(
      '/triage/registrations',
      booking,
      { headers: { 'Idempotency-Key': idempotencyKey } },
    )).data)
  } catch (error) {
    // 4xx 失败走 axios 异常路径（unwrap 收不到响应体），在这里还原出错误码供页面区分提示
    throw toTriageError(error)
  }
}

/** 挂号详情 · 契约条目 registrationDetail：GET /triage/registrations/{id} */
export async function getRegistrationDetail(registrationId: string): Promise<RegistrationDTO> {
  if (USE_MOCK_BOOKING) {
    // 演示模式仅认可 mock 挂号流程产生的编号：伪造编号直接报错，
    // 防止通过 URL 参数伪造挂号成功状态（组长 PR #34 审查意见 2）；
    // 挂号记录从持久化登记表读取（模拟服务端数据库），无记录视为挂号不存在，
    // 会话关联以登记时记录的 sessionId 为准（与真实模式服务端关联语义一致）
    if (registrationId !== MOCK_REGISTRATION.registrationId) {
      throw new TriageApiError('挂号记录不存在', 10001, 404)
    }
    const record = readMockBooking(registrationId)
    if (!record) {
      throw new TriageApiError('挂号记录不存在', 10001, 404)
    }
    return delay({
      ...MOCK_REGISTRATION,
      registrationId,
      scheduleId: record.scheduleId ?? MOCK_REGISTRATION.scheduleId,
      sessionId: record.sessionId || undefined,
    })
  }
  return unwrap((await http.get<ApiResponse<RegistrationDTO>>(
    `/triage/registrations/${registrationId}`,
  )).data)
}
