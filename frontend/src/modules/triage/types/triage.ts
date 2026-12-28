// 第一组 · AI 导诊模块本地类型
// 从公共契约（pnpm contracts 生成的 src/types/shared/openapi.ts）取别名，
// 规范要求生成文件不可手改，模块内只用别名，后续契约变更只需重新生成。
import type { components } from '../../../types/shared/openapi'

export type SessionResult = components['schemas']['SessionResult']
export type MessageRequest = components['schemas']['MessageRequest']
export type MessageResult = components['schemas']['MessageResult']
export type TriageSummaryDTO = components['schemas']['TriageSummaryDTO']
export type RecommendRequest = components['schemas']['RecommendRequest']
export type DepartmentMatch = components['schemas']['DepartmentMatch']
export type DepartmentDTO = components['schemas']['DepartmentDTO']
export type DoctorMatch = components['schemas']['DoctorMatch']
export type DoctorDTO = components['schemas']['DoctorDTO']
export type ScheduleDTO = components['schemas']['ScheduleDTO']
export type BookingRequest = components['schemas']['BookingRequest']
export type RegistrationDTO = components['schemas']['RegistrationDTO']
export type VisitSlot = components['schemas']['VisitSlot']

// 聊天界面使用的展示模型（仅前端本地，不进契约）
export interface ChatBubble {
  id: string
  sender: 'PATIENT' | 'ASSISTANT'
  content: string
  /** 打字机进行中的消息（流式输出效果用） */
  typing?: boolean
  /** 发送失败标记，界面据此显示重试按钮 */
  failed?: boolean
  /** 失败消息的原文：重试按钮按气泡各自保存的原文重发，多条失败互不干扰 */
  failedText?: string
}
