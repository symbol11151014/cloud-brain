// 模拟分诊知识库：症状分类目录与追问模板（仅演示用，从 triage.ts 拆出）
export type QuestionKind = 'location' | 'quality' | 'associated' | 'duration' | 'history'

export interface Question {
  kind: QuestionKind
  text: string
  /** 患者明确否定此项后，不再重复追问 */
  negativeKeys?: string[]
}

export interface SymptomCategory {
  id: string
  name: string
  keywords: string[]
  departmentId: string
  departmentName: string
  departmentCode: string
  departmentDescription: string
  questions: Question[]
}

export const CATEGORIES: SymptomCategory[] = [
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
