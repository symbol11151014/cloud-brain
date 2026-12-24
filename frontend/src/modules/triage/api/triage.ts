// 第一组 · AI 导诊模块接口封装
// 接口路径与 docs/api/07-AI导诊接口文档.md 一致，基础路径 /api/v1 由 http.ts 统一配置。
// 后端业务未就绪时使用本地模拟规则引擎；切换 USE_MOCK 后页面调用方式不变。
import { http } from '../../../api/http'
import type { ApiResponse, PageResult } from '../../../types/shared'
import type {
  BookingRequest,
  DepartmentDTO,
  DepartmentMatch,
  DoctorMatch,
  MessageResult,
  RecommendRequest,
  RegistrationDTO,
  SessionResult,
  TriageSummaryDTO,
} from '../types/triage'

/**
 * 联调开关（拆两组）：
 * - USE_MOCK_CHAT：聊天四接口（创建会话/发消息/历史/摘要）。false = 已对接张潇予的本地联调环境
 *   （H2 内存库，无需 MySQL/登录认证，对接文档见 docs/development/triage-local.md）。
 * - USE_MOCK_BOOKING：科室/医生推荐与挂号。后端尚未提供，保持 true 走模拟数据。
 * 正式登录认证上线后：删除 LOCAL_TRIAGE_HEADERS，身份由公共拦截器统一处理。
 */
const USE_MOCK_CHAT = false
const USE_MOCK_BOOKING = true

/**
 * 本地联调专用身份头（docs/development/triage-local.md 约定 Bearer demo-101）。
 * 仅挂在导诊聊天四接口上，不改动公共拦截器；正式环境启用后整体移除。
 */
const LOCAL_TRIAGE_HEADERS = { Authorization: 'Bearer demo-101' }

/** 统一解包 ApiResponse：code != 0 视为业务失败 */
function unwrap<T>(payload: ApiResponse<T>): T {
  if (payload.code !== 0 || payload.data === null) {
    throw new Error(payload.message || '请求失败，请稍后重试')
  }
  return payload.data
}

function delay<T>(data: T, ms = 500): Promise<T> {
  return new Promise((resolve) => setTimeout(() => resolve(data), ms))
}

// ---------------------------------------------------------------------------
// 模拟分诊知识库
// 不做疾病诊断，只用于演示症状采集、危险信号提示与就诊科室分流。
// ---------------------------------------------------------------------------

type QuestionKind = 'location' | 'quality' | 'associated' | 'duration' | 'history'

interface Question {
  kind: QuestionKind
  text: string
  /** 患者明确否定此项后，不再重复追问 */
  negativeKeys?: string[]
}

interface SymptomCategory {
  id: string
  name: string
  keywords: string[]
  departmentId: string
  departmentName: string
  departmentCode: string
  departmentDescription: string
  questions: Question[]
}

const CATEGORIES: SymptomCategory[] = [
  {
    id: 'respiratory',
    name: '咳嗽/发热',
    keywords: ['咳嗽', '咳痰', '咽痛', '嗓子', '喉咙', '发烧', '发热', '鼻塞', '流涕', '气短'],
    departmentId: '302',
    departmentName: '呼吸内科',
    departmentCode: 'RESP',
    departmentDescription: '呼吸道及发热相关症状评估',
    questions: [
      { kind: 'associated', text: '听起来确实不太舒服。有没有气短、胸闷或咳痰？如果没有也可以直接告诉我。', negativeKeys: ['气短', '胸闷', '咳痰'] },
      { kind: 'duration', text: '我先帮您记录。症状从什么时候开始，发热的话量过体温吗？' },
      { kind: 'history', text: '谢谢补充。最近有接触感冒患者吗？是否有哮喘等既往病史或药物过敏？' },
    ],
  },
  {
    id: 'cardiac',
    name: '胸闷/胸痛/心悸',
    keywords: ['胸闷', '胸痛', '心悸', '心慌', '心跳快', '心跳不齐', '胸口疼'],
    departmentId: '305',
    departmentName: '心血管内科',
    departmentCode: 'CARD',
    departmentDescription: '胸部不适及心悸相关症状评估',
    questions: [
      { kind: 'location', text: '胸部不适时，主要在胸口哪个位置？会不会放射到肩背或手臂？', negativeKeys: ['放射痛'] },
      { kind: 'associated', text: '我很重视您的感受。现在有没有气短、出汗、恶心或头晕？', negativeKeys: ['气短', '出汗', '恶心', '头晕'] },
      { kind: 'history', text: '请问这种情况持续多久、活动后会加重吗？有没有心血管病史？' },
    ],
  },
  {
    id: 'digestive',
    name: '胃肠不适',
    keywords: ['胃痛', '胃疼', '腹痛', '肚子痛', '恶心', '呕吐', '腹泻', '拉肚子', '便秘', '胃胀'],
    departmentId: '303',
    departmentName: '消化内科',
    departmentCode: 'DIG',
    departmentDescription: '胃肠道不适及消化症状评估',
    questions: [
      { kind: 'location', text: '不舒服主要在上腹、下腹还是其他位置？', negativeKeys: ['上腹', '下腹'] },
      { kind: 'quality', text: '疼痛或不适是什么感觉，程度如何？和进食有没有关系？' },
      { kind: 'associated', text: '有没有呕吐、腹泻、便血或发热？没有的话也请告诉我。', negativeKeys: ['呕吐', '腹泻', '便血', '发热'] },
      { kind: 'duration', text: '症状持续多久了？最近有没有变重？' },
      { kind: 'history', text: '最近饮食或用药有变化吗？以前是否有胃肠疾病或药物过敏？' },
    ],
  },
  {
    id: 'neurology',
    name: '头痛/头晕/睡眠',
    keywords: ['头痛', '头疼', '头晕', '眩晕', '失眠', '睡不着', '多梦', '睡眠差'],
    departmentId: '304',
    departmentName: '神经内科',
    departmentCode: 'NEU',
    departmentDescription: '头痛、头晕及睡眠相关症状评估',
    questions: [
      { kind: 'quality', text: '头痛或头晕是什么感觉、程度如何？是突然出现还是逐渐加重？' },
      { kind: 'associated', text: '有没有恶心呕吐、视物异常、肢体无力或说话不清？', negativeKeys: ['恶心', '呕吐', '视物异常', '肢体无力'] },
      { kind: 'duration', text: '症状从什么时候开始？是持续存在还是间歇出现？' },
      { kind: 'history', text: '最近睡眠、情绪或用药有变化吗？以前有类似情况吗？' },
    ],
  },
  {
    id: 'orthopedics',
    name: '外伤/关节/腰背痛',
    keywords: ['外伤', '摔倒', '扭伤', '关节痛', '关节疼', '腰痛', '腰疼', '背痛', '骨折', '肿胀'],
    departmentId: '306',
    departmentName: '骨科',
    departmentCode: 'ORTH',
    departmentDescription: '骨骼、关节及运动损伤评估',
    questions: [
      { kind: 'location', text: '主要是哪个部位受伤或疼痛？有没有明显肿胀、变形？', negativeKeys: ['肿胀', '变形'] },
      { kind: 'quality', text: '疼痛程度如何？活动或承重时会不会加重？' },
      { kind: 'history', text: '大约什么时候发生的、当时怎么受伤？以前这个部位受过伤吗？' },
    ],
  },
  {
    id: 'skin',
    name: '皮肤不适',
    keywords: ['皮疹', '红疹', '瘙痒', '痒', '皮肤红', '水疱', '荨麻疹', '脱皮'],
    departmentId: '307',
    departmentName: '皮肤科',
    departmentCode: 'DERM',
    departmentDescription: '皮疹、瘙痒及皮肤问题评估',
    questions: [
      { kind: 'location', text: '皮肤变化主要出现在哪个部位？范围有没有扩大？' },
      { kind: 'quality', text: '主要是瘙痒、疼痛还是起疱？程度如何？', negativeKeys: ['瘙痒', '疼痛'] },
      { kind: 'history', text: '最近接触过新的食物、药品或护肤品吗？以前出现过类似情况吗？' },
    ],
  },
  {
    id: 'ent_eye_dental',
    name: '五官不适',
    keywords: ['牙痛', '牙疼', '眼红', '结膜炎', '眼痛', '耳痛', '耳鸣', '咽痛', '喉咙痛'],
    departmentId: '308',
    departmentName: '五官科',
    departmentCode: 'ENT',
    departmentDescription: '眼、耳、鼻、咽喉及口腔相关症状评估',
    questions: [
      { kind: 'location', text: '不舒服具体是眼、耳、鼻、咽喉还是牙齿？主要在一侧还是两侧？' },
      { kind: 'associated', text: '有没有视力变化、分泌物、听力变化或吞咽困难？', negativeKeys: ['视力变化', '分泌物', '听力变化', '吞咽困难'] },
      { kind: 'duration', text: '症状持续多久了？最近有加重吗？' },
      { kind: 'history', text: '近期有接触刺激物、受伤或使用新药吗？' },
    ],
  },
  {
    id: 'gynecology',
    name: '妇科不适',
    keywords: ['月经', '经期', '痛经', '阴道出血', '白带', '下腹坠痛', '妇科'],
    departmentId: '309',
    departmentName: '妇科',
    departmentCode: 'GYN',
    departmentDescription: '女性生殖健康相关症状评估',
    questions: [
      { kind: 'location', text: '不适主要在下腹还是其他部位？有没有异常出血或分泌物？', negativeKeys: ['异常出血', '分泌物'] },
      { kind: 'duration', text: '症状从什么时候开始？和月经周期有关系吗？' },
      { kind: 'history', text: '既往有类似情况或妇科病史吗？如果方便，也请说明是否可能怀孕。' },
    ],
  },
  {
    id: 'pediatrics',
    name: '儿童不适',
    keywords: ['孩子', '宝宝', '小朋友', '儿童', '小孩'],
    departmentId: '310',
    departmentName: '儿科',
    departmentCode: 'PED',
    departmentDescription: '儿童常见症状评估',
    questions: [
      { kind: 'location', text: '我来帮您一起梳理。孩子目前最明显的不舒服是什么？' },
      { kind: 'associated', text: '孩子精神、进食和饮水怎么样？有没有发热、呼吸急促或抽搐？', negativeKeys: ['发热', '呼吸急促', '抽搐'] },
      { kind: 'duration', text: '症状出现多久了？孩子大约几岁？' },
      { kind: 'history', text: '近期接种、用药或接触史如何？孩子有没有基础疾病？' },
    ],
  },
  {
    id: 'urinary',
    name: '泌尿不适',
    keywords: ['尿频', '尿急', '尿痛', '血尿', '排尿困难', '腰侧痛'],
    departmentId: '311',
    departmentName: '泌尿外科',
    departmentCode: 'URO',
    departmentDescription: '排尿异常及泌尿系统相关症状评估',
    questions: [
      { kind: 'associated', text: '排尿时有没有疼痛、血尿或发热？没有的话也可以直接说没有。', negativeKeys: ['疼痛', '血尿', '发热'] },
      { kind: 'duration', text: '这种排尿变化持续多久了？' },
      { kind: 'history', text: '最近饮水、用药有变化吗？以前有泌尿系统病史吗？' },
    ],
  },
  {
    id: 'mental_health',
    name: '情绪与睡眠困扰',
    keywords: ['焦虑', '抑郁', '心情低落', '情绪低落', '紧张', '压力大', '不想活', '自伤'],
    departmentId: '312',
    departmentName: '心理门诊',
    departmentCode: 'PSY',
    departmentDescription: '情绪、压力及睡眠困扰评估',
    questions: [
      { kind: 'quality', text: '听起来这段时间不容易。最近最困扰您的是什么，影响日常生活了吗？' },
      { kind: 'duration', text: '这种感受持续多久了？最近有没有明显加重？' },
      { kind: 'history', text: '身边有没有可以支持您的人？以前是否接受过相关帮助或治疗？' },
    ],
  },
  {
    id: 'toxic_injury',
    name: '中毒或意外伤害',
    keywords: ['误服', '中毒', '吞下', '吸入毒气', '农药', '煤气', '烧伤', '烫伤', '割伤', '大出血'],
    departmentId: '313',
    departmentName: '急诊科',
    departmentCode: 'ER',
    departmentDescription: '意外伤害及急症评估',
    questions: [
      { kind: 'location', text: '请先确保自己处于安全位置。具体发生了什么、涉及什么物品？' },
      { kind: 'duration', text: '大约什么时候发生的？目前是否仍在接触相关物品？' },
      { kind: 'history', text: '是否已经联系急救或身边的人？请不要等待线上回复再寻求急救。' },
    ],
  },
]

interface MockState {
  turn: number
  symptoms: string[]
  categoryIds: string[]
  duration: string
  negativeTopics: string[]
  askedKinds: QuestionKind[]
  dangerSignals: string[]
  chiefDetails: string[]
}

const mockStates = new Map<string, MockState>()

/**
 * 危险信号规则。
 * 单独出现的一般症状（如单纯呕吐、单纯胸闷）不直接判定急诊，避免误伤正常问诊；
 * 需要立即急诊的独立事件（大出血、中毒、自伤）与组合信号分开维护。
 */
const DANGER_RULES: Array<{ keys: string[]; label: string }> = [
  { keys: ['大出血', '大量出血', '止不住血'], label: '大出血' },
  { keys: ['误服', '中毒', '吸入毒气', '煤气'], label: '疑似中毒' },
  { keys: ['不想活', '自杀', '自伤'], label: '自伤风险' },
]

/** 组合信号：多个症状同时出现才提示急诊（在当前一句话内匹配） */
function detectDanger(text: string): string[] {
  const labels: string[] = []
  const hasChest = ['胸痛', '胸口疼', '胸闷'].some((key) => text.includes(key) && !isNegated(text, key))
  const hasBreath = ['气短', '呼吸困难', '喘不上气'].some((key) => text.includes(key) && !isNegated(text, key))
  if (hasChest && hasBreath) labels.push('胸痛伴呼吸困难')
  const severeHeadache = ['剧烈头痛', '头痛剧烈', '炸裂样头痛'].some((key) => text.includes(key) && !isNegated(text, key))
  if (severeHeadache && text.includes('呕吐') && !isNegated(text, '呕吐')) labels.push('剧烈头痛伴呕吐')
  const hasFever = ['高热', '发烧', '发热'].some((key) => text.includes(key) && !isNegated(text, key))
  const hasConvulsion = ['惊厥', '抽搐'].some((key) => text.includes(key) && !isNegated(text, key))
  if (hasFever && hasConvulsion) labels.push('发热伴惊厥')
  return labels
}

function getState(sessionId: string): MockState {
  const existing = mockStates.get(sessionId)
  if (existing) return existing
  const created: MockState = {
    turn: 0,
    symptoms: [],
    categoryIds: [],
    duration: '',
    negativeTopics: [],
    askedKinds: [],
    dangerSignals: [],
    chiefDetails: [],
  }
  mockStates.set(sessionId, created)
  return created
}

function isNegated(text: string, key: string): boolean {
  const index = text.indexOf(key)
  if (index < 0) return false
  const before = text.slice(Math.max(0, index - 5), index)
  return /没有|不|未|否认|从未|并无/.test(before)
}

function extractDuration(text: string): string {
  const match = text.match(/(今天|昨天|前天|昨晚|今早|最近|半个多月|\d+|[一二两三四五六七八九十几]+)\s*(天|周|星期|个月|月|小时|分钟|年)/)
  return match?.[0].replace(/\s+/g, '') ?? ''
}

function findQuestion(state: MockState, text: string): Question | undefined {
  const categories = state.categoryIds
    .map((id) => CATEGORIES.find((category) => category.id === id))
    .filter((category): category is SymptomCategory => Boolean(category))

  const candidates = categories.flatMap((category) => category.questions)
  const unanswered = candidates.filter((question) => {
    if (state.askedKinds.includes(question.kind)) return false
    return !(question.negativeKeys ?? []).some((key) => state.negativeTopics.includes(key))
  })

  if (unanswered.length === 0) return undefined

  // 回答中提到的关键信息会优先跳过对应追问，让下一问更贴合当前内容。
  const matched = unanswered.find((question) =>
    (question.negativeKeys ?? []).some((key) => text.includes(key) && !isNegated(text, key)),
  )
  return matched ?? unanswered[0]
}

function mockReply(sessionId: string, content: string): string {
  const state = getState(sessionId)
  state.turn += 1

  const matched = CATEGORIES.filter((category) =>
    category.keywords.some((keyword) => content.includes(keyword) && !isNegated(content, keyword)),
  )
  for (const category of matched) {
    if (!state.categoryIds.includes(category.id)) state.categoryIds.push(category.id)
    if (!state.symptoms.includes(category.name)) state.symptoms.push(category.name)
  }

  for (const category of CATEGORIES) {
    for (const keyword of category.keywords) {
      if (isNegated(content, keyword) && !state.negativeTopics.includes(keyword)) {
        state.negativeTopics.push(keyword)
      }
    }
  }

  const duration = extractDuration(content)
  if (duration) state.duration = duration

  for (const rule of DANGER_RULES) {
    if (rule.keys.some((key) => content.includes(key) && !isNegated(content, key))) {
      if (!state.dangerSignals.includes(rule.label)) state.dangerSignals.push(rule.label)
    }
  }
  for (const signal of detectDanger(content)) {
    if (!state.dangerSignals.includes(signal)) state.dangerSignals.push(signal)
  }

  if (/加重|越来越|更严重|变重/.test(content)) state.chiefDetails.push('加重')
  if (/发烧|发热/.test(content) && !state.chiefDetails.includes('伴发热')) state.chiefDetails.push('伴发热')
  if (/咳痰/.test(content) && !state.chiefDetails.includes('咳痰')) state.chiefDetails.push('咳痰')

  if (state.dangerSignals.length > 0) {
    return `听到您提到${state.dangerSignals.join('、')}，我很担心您的安全。建议立即急诊就医，线上问诊不能替代急救；请联系急救服务或请身边的人陪同，不要独自等待线上回复。`
  }

  const category = matched[0] ?? CATEGORIES.find((item) => state.categoryIds.includes(item.id))
  if (!category && state.categoryIds.length === 0) {
    return '听起来您现在不太舒服，我会陪您一步步梳理。方便先说说最主要的不适是什么、从什么时候开始的吗？如果症状突然严重，请及时线下就医。'
  }

  const question = findQuestion(state, content)
  if (question) {
    state.askedKinds.push(question.kind)
    return `${question.text} 您可以按自己的情况回答；不确定也没关系。`
  }

  return `谢谢您耐心补充，我已记录${state.symptoms.join('、') || category?.name || '相关不适'}${state.duration ? `，持续${state.duration}` : ''}。我不能在线诊断，建议结合症状选择线下就诊科室；如有加重或危险信号，请及时就医。`
}

function mockSummary(sessionId: string): TriageSummaryDTO {
  const state = mockStates.get(sessionId)
  if (!state || state.symptoms.length === 0) {
    return {
      chiefComplaint: '症状信息尚不完整，请补充主要不适及持续时间',
      symptoms: [],
      duration: '',
      recommendedDepartmentId: '301',
    }
  }

  const chiefComplaint = [
    state.symptoms.join('、'),
    state.chiefDetails.join('，'),
    state.duration,
  ].filter(Boolean).join(' ')

  const symptoms = [...state.symptoms]
  for (const signal of state.dangerSignals) {
    if (!symptoms.includes(`危险信号：${signal}`)) symptoms.push(`危险信号：${signal}`)
  }

  const firstCategory = CATEGORIES.find((category) => category.id === state.categoryIds[0])
  return {
    chiefComplaint,
    symptoms,
    duration: state.duration,
    recommendedDepartmentId: state.dangerSignals.length > 0
      ? '313'
      : firstCategory?.departmentId ?? '301',
  }
}

/**
 * 演示推荐（联调过渡版）：聊天四接口已走真实后端，但推荐接口尚未提供。
 * 改从真实摘要接口获取症状关键词，匹配本地科室库生成推荐列表，
 * 保证推荐结果跟着用户实际聊的症状走；后端推荐接口就绪后整个函数由真实调用替换。
 */
async function mockDepartments(sessionId: string): Promise<DepartmentMatch[]> {
  const fallback: DepartmentMatch = {
    department: {
      departmentId: '301',
      code: 'GP',
      name: '全科门诊',
      description: '综合门诊，适用于暂时难以判断具体科室的情况',
    },
    reason: '症状信息尚不充分，可先由全科门诊进行初步评估',
  }

  let text = ''
  try {
    // USE_MOCK_CHAT = false，这里拿到的就是联调后端的真实摘要
    const summary = await getSummary(sessionId)
    text = `${summary.chiefComplaint ?? ''} ${(summary.symptoms ?? []).join(' ')}`
  } catch {
    return [fallback]
  }
  if (!text.trim()) return [fallback]

  const scored = CATEGORIES.map((category) => ({
    category,
    hits: category.keywords.filter((keyword) => text.includes(keyword)).length,
    matched: category.keywords.filter((keyword) => text.includes(keyword)),
  }))
    .filter((item) => item.hits > 0)
    .sort((a, b) => b.hits - a.hits)
    .slice(0, 3)

  if (scored.length === 0) return [fallback]

  return scored.map((item, index) => ({
    department: {
      departmentId: item.category.departmentId,
      code: item.category.departmentCode,
      name: item.category.departmentName,
      description: item.category.departmentDescription,
    },
    reason: index === 0
      ? `根据你描述的「${item.matched.join('、')}」等症状匹配`
      : `同时提到${item.matched.join('、')}相关表现，可作备选科室参考`,
  }))
}

const MOCK_DOCTORS: DoctorMatch[] = [
  {
    doctor: { doctorId: '201', name: '演示医生', departmentId: '301', title: '主治医师', specialty: '常见病初步评估' },
    schedule: { scheduleId: '401', doctorId: '201', departmentId: '301', visitDate: '', timeSlot: 'MORNING', remainingQuota: 6 },
    reason: '当日有号',
  },
  {
    doctor: { doctorId: '202', name: '演示医生二', departmentId: '301', title: '副主任医师', specialty: '综合门诊' },
    schedule: { scheduleId: '402', doctorId: '202', departmentId: '301', visitDate: '', timeSlot: 'AFTERNOON', remainingQuota: 2 },
    reason: '号源较充足',
  },
]

const MOCK_REGISTRATION: RegistrationDTO = {
  registrationId: '501',
  patientId: '101',
  scheduleId: '401',
  encounterId: '601',
  status: 'BOOKED',
}

// ---------------------------------------------------------------------------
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

/** 推荐科室 · 契约条目 recommendDepartments：POST /triage/sessions/{id}/departments */
export async function recommendDepartments(sessionId: string): Promise<DepartmentMatch[]> {
  if (USE_MOCK_BOOKING) return delay(await mockDepartments(sessionId))
  return unwrap((await http.post<ApiResponse<DepartmentMatch[]>>(
    `/triage/sessions/${sessionId}/departments`,
  )).data)
}

/** 推荐医生 · 契约条目 recommendDoctors：POST /triage/sessions/{id}/doctors */
export async function recommendDoctors(sessionId: string, req: RecommendRequest): Promise<DoctorMatch[]> {
  if (USE_MOCK_BOOKING) {
    return delay(MOCK_DOCTORS.map((match) => ({
      ...match,
      doctor: { ...match.doctor, departmentId: req.departmentId },
      schedule: { ...match.schedule, departmentId: req.departmentId, visitDate: req.visitDate },
    })))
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
    return delay({ ...MOCK_REGISTRATION, scheduleId: booking.scheduleId }, 800)
  }
  return unwrap((await http.post<ApiResponse<RegistrationDTO>>(
    '/triage/registrations',
    booking,
    { headers: { 'Idempotency-Key': idempotencyKey } },
  )).data)
}

/** 挂号详情 · 契约条目 registrationDetail：GET /triage/registrations/{id} */
export async function getRegistrationDetail(registrationId: string): Promise<RegistrationDTO> {
  if (USE_MOCK_BOOKING) return delay({ ...MOCK_REGISTRATION, registrationId })
  return unwrap((await http.get<ApiResponse<RegistrationDTO>>(
    `/triage/registrations/${registrationId}`,
  )).data)
}
