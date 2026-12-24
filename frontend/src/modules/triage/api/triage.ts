// 第一组 · AI 导诊模块接口封装
// 接口路径与 docs/api/07-AI导诊接口文档.md 一致，基础路径 /api/v1 由 http.ts 统一配置。
// 后端业务未就绪时使用本地模拟规则引擎；切换 USE_MOCK 后页面调用方式不变。
import { http } from '../../../api/http'
import type { ApiResponse, PageResult } from '../../../types/shared'
import type {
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
  VisitSlot,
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
    keywords: ['咳嗽', '咳痰', '有痰', '干咳', '咽痛', '嗓子疼', '喉咙痛', '喉咙痒', '声音嘶哑', '发烧', '发热', '低烧', '高烧', '鼻塞', '流鼻涕', '打喷嚏', '气短', '哮喘', '喘不上气', '呼吸困难', '支气管炎', '肺炎'],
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
    keywords: ['胸闷', '胸痛', '胸口疼', '心悸', '心慌', '心跳快', '心跳慢', '心跳不齐', '心律不齐', '早搏', '心绞痛', '心前区疼', '血压高', '高血压', '血压低'],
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
    keywords: ['胃痛', '胃疼', '胃胀', '胃酸', '反酸', '烧心', '嗳气', '打嗝', '腹痛', '肚子痛', '腹胀', '胀气', '恶心', '呕吐', '想吐', '腹泻', '拉肚子', '便秘', '大便不成形', '便血', '黑便', '呕血', '食欲不振', '消化不良', '痔疮'],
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
    keywords: ['头痛', '头疼', '偏头痛', '头晕', '头昏', '眩晕', '天旋地转', '失眠', '睡不着', '多梦', '睡眠差', '嗜睡', '记忆力减退', '手麻', '脚麻', '手脚发麻', '面部发麻', '面瘫', '口齿不清', '说话不清', '走路不稳', '意识模糊'],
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
    keywords: ['外伤', '摔倒', '摔伤', '扭伤', '崴脚', '关节痛', '关节疼', '关节肿胀', '腰痛', '腰疼', '背痛', '脖子疼', '颈椎疼', '颈椎病', '肩膀疼', '落枕', '膝盖疼', '腿疼', '胳膊疼', '手腕疼', '脚踝疼', '骨折', '骨质疏松', '腰椎间盘突出', '坐骨神经痛', '肿胀'],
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
    keywords: ['皮疹', '红疹', '起疹子', '瘙痒', '痒', '皮肤红', '水疱', '荨麻疹', '湿疹', '皮炎', '脱皮', '脱发', '掉头发', '皮肤干燥', '痘痘', '粉刺', '脚气', '灰指甲', '皮肤过敏'],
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
    keywords: ['牙痛', '牙疼', '牙龈出血', '牙龈肿痛', '智齿', '口腔溃疡', '眼红', '眼痛', '眼睛疼', '眼干', '眼痒', '视力下降', '看东西模糊', '结膜炎', '流泪', '耳痛', '耳朵疼', '耳鸣', '听力下降', '中耳炎', '流鼻血', '鼻出血', '鼻炎', '鼻窦炎', '嗅觉失灵', '扁桃体发炎', '吞咽困难'],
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
    keywords: ['月经', '例假', '大姨妈', '经期', '痛经', '月经不调', '闭经', '阴道出血', '异常出血', '白带异常', '白带', '下腹坠痛', '妇科', '怀孕', '更年期', '乳房胀痛', '乳房肿块', '乳腺'],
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
    keywords: ['孩子', '宝宝', '小朋友', '儿童', '小孩', '婴儿', '幼儿'],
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
    keywords: ['尿频', '尿急', '尿痛', '尿不尽', '血尿', '尿血', '排尿困难', '尿失禁', '尿液浑浊', '尿泡沫', '蛋白尿', '尿量减少', '腰侧痛', '前列腺', '睾丸疼'],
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
    keywords: ['焦虑', '抑郁', '心情低落', '情绪低落', '紧张', '压力大', '心烦', '焦躁', '精神崩溃', '厌学', '强迫', '恐惧', '惊恐发作', '幻听', '幻觉', '神经衰弱', '不想活', '自伤', '自杀'],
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
    keywords: ['误服', '中毒', '吞下', '吸入毒气', '农药', '煤气', '烧伤', '烫伤', '割伤', '大出血', '晕倒', '昏迷', '意识不清', '休克', '溺水', '触电', '车祸', '咯血', '吐血', '高烧不退', '剧烈腹痛'],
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
  {
    id: 'endocrine',
    name: '内分泌不适',
    keywords: ['血糖高', '糖尿病', '血糖低', '低血糖', '甲状腺', '甲亢', '甲减', '甲状腺结节', '多饮多尿', '吃得多还瘦', '体重骤降', '怕热多汗', '手抖', '脖子粗'],
    departmentId: '314',
    departmentName: '内分泌科',
    departmentCode: 'ENDO',
    departmentDescription: '血糖、甲状腺及代谢相关症状评估',
    questions: [
      { kind: 'quality', text: '这些变化持续多久了？最近食量、饮水量和体重有明显变化吗？' },
      { kind: 'associated', text: '有没有心慌、手抖、怕热多汗？还是相反特别怕冷、总是没精神？', negativeKeys: ['心慌', '手抖', '怕热多汗'] },
      { kind: 'history', text: '以前查过血糖或甲状腺功能吗？家里有人有糖尿病、甲状腺疾病吗？' },
    ],
  },
  {
    id: 'nephrology',
    name: '肾脏不适',
    keywords: ['水肿', '浮肿', '眼睑浮肿', '腿肿', '肾炎', '肌酐高', '肾疼'],
    departmentId: '315',
    departmentName: '肾内科',
    departmentCode: 'NEPH',
    departmentDescription: '水肿、尿检异常及肾脏相关症状评估',
    questions: [
      { kind: 'location', text: '水肿主要在眼睑、脸部还是双腿？按压后会凹下去吗？' },
      { kind: 'associated', text: '最近尿量有没有减少？尿里泡沫多不多？', negativeKeys: ['尿泡沫', '尿量减少'] },
      { kind: 'history', text: '以前有肾炎、糖尿病或高血压病史吗？最近有没有用新的药物？' },
    ],
  },
  {
    id: 'rheumatology',
    name: '风湿免疫不适',
    keywords: ['晨僵', '类风湿', '风湿', '红斑狼疮', '关节晨僵', '关节变形', '反复口腔溃疡', '不明原因低热'],
    departmentId: '316',
    departmentName: '风湿免疫科',
    departmentCode: 'RHEU',
    departmentDescription: '关节晨僵、反复炎症及免疫相关症状评估',
    questions: [
      { kind: 'quality', text: '关节不适是对称的吗？早晨起床会发僵吗，活动后能缓解吗？' },
      { kind: 'associated', text: '有没有低热、乏力、皮疹或反复口腔溃疡？', negativeKeys: ['低热', '乏力', '皮疹'] },
      { kind: 'duration', text: '症状持续多久了？有没有越来越重？' },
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

function mockReply(sessionId: string, content: string): string {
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
const mockQuotaLedger = new Map<string, number>()
/** 最近一次生成排班的号源记录，挂号时据此定位要扣减的场次 */
let mockLastBuilt: Array<{ key: string; scheduleId: string }> = []

function quotaKey(departmentId: string, visitDate: string, scheduleId: string): string {
  return `${departmentId}:${visitDate}:${scheduleId}`
}

/** 按科室生成模拟医生排班：主任医师场次少号源紧；副主任医师场次多，含一个约满场次演示约满状态 */
function buildMockDoctors(departmentId: string, visitDate: string): DoctorMatch[] {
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
    { doctor: associateDoctor, scheduleId: '409', timeSlot: 'AFTERNOON', reason: '当日有号' },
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
      reason: schedule.remainingQuota > 0 ? '当日有号' : '号源已满',
    })),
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
