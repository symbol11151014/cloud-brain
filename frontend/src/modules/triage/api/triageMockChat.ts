// 模拟问诊状态机与追问/摘要构造器（仅演示用，从 triage.ts 拆出）
import { CATEGORIES, type Question, type QuestionKind, type SymptomCategory } from './mockKnowledge'
import type {
  DepartmentMatch,
  TriageSummaryDTO,
} from '../types/triage'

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

/**
 * 口语说法 → 知识库标准关键词的归一化表。
 * 用户怎么顺口怎么说，先统一成标准词再做匹配，覆盖面比纯关键词表大得多。
 */
const SYNONYMS: Array<[RegExp, string]> = [
  [/拉稀|窜稀|闹肚子|跑肚/g, '腹泻'],
  [/上吐下泻/g, '呕吐 腹泻'],
  [/大姨妈|例假/g, '月经'],
  [/长痘|起痘|爆痘/g, '痘痘'],
  [/没胃口|吃不下饭|不想吃饭/g, '食欲不振'],
  [/心口窝疼/g, '胃痛'],
  [/看不清东西|看东西模糊/g, '视力下降'],
  [/睡不着觉/g, '睡不着'],
]

/**
 * 组合式症状规则：捕捉「部位 + 不适」的口语表达，弥补关键词表覆盖不到的说法。
 * 中间间隔字符排除了「不/没」，避免把「头不疼」「胃没有痛」误判成阳性。
 */
const EXTRA_RULES: Array<{ id: string; label: string; pattern: RegExp }> = [
  { id: 'neurology', label: '头部不适', pattern: /(头|脑袋|太阳穴|后脑勺)[^。！？，,不没]{0,4}(疼|痛|晕|昏|迷糊|嗡嗡响)/ },
  { id: 'cardiac', label: '心前区不适', pattern: /(心口|心前区|胸口|胸部)[^。！？，,不没]{0,4}(疼|痛|闷|堵|发紧|压得慌)/ },
  { id: 'digestive', label: '腹部不适', pattern: /(肚子|胃|腹部|上腹|下腹|小腹|肝区)[^。！？，,不没]{0,4}(疼|痛|胀|难受|不舒服)/ },
  { id: 'ent_eye_dental', label: '五官不适', pattern: /(眼睛|耳朵|鼻子|嗓子|喉咙|牙|牙齿|咽喉|口腔)[^。！？，,不没]{0,4}(疼|痛|痒|干|堵|出血|看不清|听不清|不通气)/ },
  { id: 'orthopedics', label: '关节骨骼不适', pattern: /(脖子|颈椎|肩膀|腰|膝盖|腿|胳膊|手腕|脚踝|关节)[^。！？，,不没]{0,4}(疼|痛|酸|麻|扭到|抬不起来|直不起来)/ },
  { id: 'urinary', label: '排尿异常', pattern: /(尿|小便)[^。！？，,不没]{0,6}(频|急|疼|痛|血|不尽|失禁|浑浊)/ },
]

/** 应用口语归一化 */
function normalizeText(text: string): string {
  let result = text
  for (const [pattern, replacement] of SYNONYMS) {
    result = result.replace(pattern, replacement)
  }
  return result
}

/** 一次文本的归类结果 */
interface MatchResult {
  /** 命中关键词的类别 */
  keywordMatched: SymptomCategory[]
  /** 关键词 + 组合规则命中的全部类别（去重） */
  categories: SymptomCategory[]
  /** 仅由组合规则命中的类别 id → 展示标签 */
  extraHits: Record<string, string>
}

function matchCategories(text: string): MatchResult {
  const keywordMatched = CATEGORIES.filter((category) =>
    category.keywords.some((keyword) => text.includes(keyword) && !isNegated(text, keyword)),
  )
  const categories = [...keywordMatched]
  const extraHits: Record<string, string> = {}
  for (const rule of EXTRA_RULES) {
    if (!rule.pattern.test(text)) continue
    const category = CATEGORIES.find((item) => item.id === rule.id)
    if (!category) continue
    if (!categories.some((item) => item.id === category.id)) categories.push(category)
    extraHits[category.id] = rule.label
  }
  return { keywordMatched, categories, extraHits }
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

// —— 自然语言挂号演示协议（与后端 BookingDialog/ScheduleAssistant 文本协议逐字一致，仅 mock 演示用）——

interface MockBookingOption {
  department: string
  doctor: string
  date: string
  period: string
  remaining: number
}

interface MockBookingState {
  options: MockBookingOption[]
  chosen: MockBookingOption | null
}

const mockBookings = new Map<string, MockBookingState>()

// 与后端 BookingDialog.SELECT 相同的选择指令格式："第一个"/"选第2个"/"就选第三位就行"
const MOCK_SELECT = /^(?:就选|选)?第([一二三四五六1-6])(?:个|位)(?:就行)?[。！!]?$/

function mockBookingDate(): string {
  const date = new Date()
  date.setDate(date.getDate() + 1)
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

/** 判断患者消息是否为挂号意图，返回协议回复；非挂号消息返回 null 走正常问诊流程 */
function mockBookingReply(sessionId: string, content: string): string | null {
  const text = content.trim()
  const state = mockBookings.get(sessionId)

  // 指令类消息：选择/确认/放弃（与后端 BookingDialog.command 一致，无待选时引导重新查号）
  const selectMatch = MOCK_SELECT.exec(text)
  if (selectMatch || text === '确认挂号' || text === '放弃本次选择') {
    if (!state || state.options.length === 0) {
      return '没有有效的待选排班，请重新查号。'
    }
    if (text === '放弃本次选择') {
      mockBookings.delete(sessionId)
      return '已放弃本次选择，未提交挂号。'
    }
    if (text === '确认挂号') {
      const chosen = state.chosen
      if (!chosen) return '尚未选择排班，请重新查号后先选择医生。'
      mockBookings.delete(sessionId)
      const receiptId = 900 + (mockBookings.size % 40)
      return `挂号成功：${chosen.department} ${chosen.doctor} ${chosen.date} ${chosen.period}。挂号编号：${receiptId}，就诊编号：${receiptId - 500}。`
    }
    const index = '一二三四五六123456'.indexOf(selectMatch![1]) % 6
    if (index >= state.options.length) return '序号超出范围，请重新查号。'
    const chosen = state.options[index]
    state.chosen = chosen
    return `请核对：${chosen.department} ${chosen.doctor} ${chosen.date} ${chosen.period}（直接挂号，不含导诊摘要）。尚未扣号，请回复"确认挂号"或"放弃本次选择"。`
  }

  // 查号意图：生成候选排班列表（演示数据，真实号源以挂号页为准）
  if (/挂号|查号|排班|预约|哪个医生|有什么医生/.test(text)) {
    const normalized = normalizeText(text)
    const department = matchCategories(normalized).categories[0]?.name ?? '内科'
    const date = mockBookingDate()
    const options: MockBookingOption[] = [
      { department, doctor: '陈志明', date, period: '上午', remaining: 5 },
      { department, doctor: '刘晓芳', date, period: '下午', remaining: 3 },
      { department, doctor: '周建国', date, period: '晚上', remaining: 8 },
    ]
    mockBookings.set(sessionId, { options, chosen: null })
    const slots = options
      .map((option, i) => `${i + 1}. ${option.period} ${option.doctor}（${i === 0 ? '主任医师' : i === 1 ? '副主任医师' : '主治医师'}），擅长：${department}常见病诊疗，余号 ${option.remaining}。`)
      .join('\n')
    return `${date} ${department} 排班：\n${slots}\n可回复"第一个"选择排班。余号以挂号页为准，尚未为您挂号。`
  }

  return null
}

export function mockReply(sessionId: string, content: string): string {
  // 挂号协议消息不进入问诊症状收集（与后端一致：指令消息不推进问诊状态）
  const bookingReply = mockBookingReply(sessionId, content)
  if (bookingReply) return bookingReply

  const state = getState(sessionId)
  state.turn += 1

  const normalized = normalizeText(content)
  const { keywordMatched, categories: matched, extraHits } = matchCategories(normalized)
  for (const category of matched) {
    if (!state.categoryIds.includes(category.id)) state.categoryIds.push(category.id)
    if (!state.symptoms.includes(category.name)) state.symptoms.push(category.name)
  }
  for (const [id, label] of Object.entries(extraHits)) {
    const viaKeyword = keywordMatched.some((category) => category.id === id)
    if (!viaKeyword && !state.symptoms.includes(label)) state.symptoms.push(label)
  }

  for (const category of CATEGORIES) {
    for (const keyword of category.keywords) {
      if (isNegated(normalized, keyword) && !state.negativeTopics.includes(keyword)) {
        state.negativeTopics.push(keyword)
      }
    }
  }

  const duration = extractDuration(normalized)
  if (duration) state.duration = duration

  for (const rule of DANGER_RULES) {
    if (rule.keys.some((key) => normalized.includes(key) && !isNegated(normalized, key))) {
      if (!state.dangerSignals.includes(rule.label)) state.dangerSignals.push(rule.label)
    }
  }
  for (const signal of detectDanger(normalized)) {
    if (!state.dangerSignals.includes(signal)) state.dangerSignals.push(signal)
  }

  if (/加重|越来越|更严重|变重/.test(normalized)) state.chiefDetails.push('加重')
  if (/发烧|发热/.test(normalized) && !state.chiefDetails.includes('伴发热')) state.chiefDetails.push('伴发热')
  if (/咳痰/.test(normalized) && !state.chiefDetails.includes('咳痰')) state.chiefDetails.push('咳痰')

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

export function mockSummary(sessionId: string): TriageSummaryDTO {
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
export async function mockDepartments(
  sessionId: string,
  fetchSummary: (id: string) => Promise<TriageSummaryDTO>,
): Promise<DepartmentMatch[]> {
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
    const summary = await fetchSummary(sessionId)
    text = `${summary.chiefComplaint ?? ''} ${(summary.symptoms ?? []).join(' ')}`
  } catch {
    return [fallback]
  }
  if (!text.trim()) return [fallback]

  const normalized = normalizeText(text)
  const { keywordMatched, categories: allMatched, extraHits } = matchCategories(normalized)

  const scored = keywordMatched
    .map((category) => {
      const matched = category.keywords.filter(
        (keyword) => normalized.includes(keyword) && !isNegated(normalized, keyword),
      )
      return { category, hits: matched.length, matched }
    })
    .sort((a, b) => b.hits - a.hits)
    .slice(0, 3)

  // 组合规则（部位+不适）命中但关键词没覆盖到的说法，也纳入推荐
  for (const [id, label] of Object.entries(extraHits)) {
    if (scored.some((item) => item.category.id === id)) continue
    const category = allMatched.find((item) => item.id === id)
    if (category && scored.length < 3) scored.push({ category, hits: 1, matched: [label] })
  }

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

/**
 * 模拟排班的场次细分：上午两场、下午两场、晚上一个夜间加急场。
 * 契约里 timeSlot 只有 MORNING/AFTERNOON/EVENING 三档，不可改动；
 * 场次细分属于展示信息，由前端按 scheduleId 查表，后端排班接口就绪后可换成真实字段。
 */
