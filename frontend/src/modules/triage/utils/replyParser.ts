// 自然语言挂号聊天协议解析（对接后端 BookingDialog / ScheduleAssistant 文本协议）
// 后端约定见 modules/triage/service/BookingDialog.java 与 ScheduleAssistant.java：
// 查号回复 → 患者回复"第N个" → 回复"请核对：…" → 回复"确认挂号"/"放弃本次选择" → 回执

export type ReplyKind =
  | 'plain' // 普通对话
  | 'schedule-options' // 排班候选列表（可快捷选择）
  | 'confirm-pending' // 已选定排班，等待确认/放弃
  | 'booking-success' // 挂号成功回执
  | 'booking-cancelled' // 已放弃本次选择

export interface ScheduleOption {
  index: number
  period: string
  doctor: string
  title: string
  specialty: string
  remaining: number
}

export interface ParsedReply {
  kind: ReplyKind
  /** 排班列表前的引导文字（含日期与科室） */
  intro: string
  options: ScheduleOption[]
  /** 列表后的补充说明（如"可回复…""余号以挂号页为准"） */
  outro: string
  /** 挂号成功回执：挂号内容摘要 */
  bookingLabel: string
  registrationId: string
  encounterId: string
  /** 模型降级标记：后端 DeepSeek 不可用时回复带「智能问诊暂不可用」前缀（见 DeepSeekInterview.java） */
  degraded: boolean
}

const EMPTY: ParsedReply = {
  kind: 'plain',
  intro: '',
  options: [],
  outro: '',
  bookingLabel: '',
  registrationId: '',
  encounterId: '',
  degraded: false,
}

// "挂号成功：呼吸内科 张三 2026-12-26 上午。挂号编号：801，就诊编号：301。"
const SUCCESS = /^挂号成功：(.+?)。挂号编号：([1-9][0-9]*)，就诊编号：([1-9][0-9]*)。?$/

// 排班候选行："1. 上午 张三（主任医师），擅长：慢性咳嗽，余号 5。"
const OPTION_LINE = /^([1-6])\. (上午|下午|晚上) (.+?)（(.+?)），擅长：(.+?)，余号 (\d+)。?$/m

// 待确认："请核对：呼吸内科 张三 2026-12-26 上午（直接挂号，不含导诊摘要）。尚未扣号，请回复"确认挂号"或"放弃本次选择"。"
const CONFIRM = /^请核对：(.+?)（([^（）]+)）。尚未扣号/

/** 解析助手回复，识别自然语言挂号协议的四种结构化消息；不匹配则按普通文本处理 */
export function parseAssistantReply(content: string): ParsedReply {
  // 降级标记独立于消息种类判断：后端降级回复 = 固定前缀 + 离线规则回复
  const parsed = parseReplyBody(content)
  parsed.degraded = content.trim().startsWith('智能问诊暂不可用')
  return parsed
}

function parseReplyBody(content: string): ParsedReply {
  const text = content.trim()

  const success = SUCCESS.exec(text)
  if (success) {
    return {
      ...EMPTY,
      kind: 'booking-success',
      bookingLabel: success[1],
      registrationId: success[2],
      encounterId: success[3],
    }
  }

  if (CONFIRM.test(text)) {
    return { ...EMPTY, kind: 'confirm-pending', bookingLabel: CONFIRM.exec(text)?.[1] ?? '' }
  }

  if (text.includes('已放弃本次选择')) {
    return { ...EMPTY, kind: 'booking-cancelled' }
  }

  // 排班候选列表：首行为"日期 科室 排班："，中间若干候选行，末行为补充说明
  if (OPTION_LINE.test(text)) {
    const lines = text.split('\n')
    const options: ScheduleOption[] = []
    let introEnd = 0
    let outroStart = lines.length
    for (let i = 0; i < lines.length; i += 1) {
      const match = OPTION_LINE.exec(lines[i])
      if (!match) continue
      if (options.length === 0) introEnd = i
      options.push({
        index: Number(match[1]),
        period: match[2],
        doctor: match[3],
        title: match[4],
        specialty: match[5],
        remaining: Number(match[6]),
      })
      outroStart = i + 1
    }
    // 每条候选行下方可能紧跟擅长说明等附加行，仅按连续块切分首尾
    return {
      ...EMPTY,
      kind: 'schedule-options',
      intro: lines.slice(0, introEnd).join('\n'),
      options,
      outro: lines.slice(outroStart).join('\n'),
    }
  }

  return { ...EMPTY, kind: 'plain' }
}
