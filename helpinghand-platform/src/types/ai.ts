/** 本地 AI 相关类型：LID / ASR / 平台客服 */

/** POST /api/lid/recognize 返回 */
export interface LidResult {
  text: string
  languageCode: string
  languageName: string
  confidence: number
  lowConfidence: boolean
  raw?: Record<string, unknown>
}

/** POST /api/asr/transcribe 返回 */
export interface AsrResult {
  text: string
  languageCode: string
  languageName: string
  confidence?: number
  lowConfidence?: boolean
  durationMs?: number
}

export type SupportRole = 'user' | 'support'

/** 平台客服消息（历史接口与流式过程中共用） */
export interface SupportMessage {
  id: string
  role: SupportRole
  /** 完整文本：用户侧为 文字（语种），客服侧为模型原文 */
  content: string
  /** 用户侧去掉语种后缀的正文 */
  text?: string
  languageCode?: string
  languageName?: string
  createdAt?: string
  /** 本地流式状态（不来自后端） */
  streaming?: boolean
  /** 用户主动停止：保留已生成内容 */
  stopped?: boolean
  /** 本轮生成失败 */
  failed?: boolean
}

/** SSE meta 事件 */
export interface SupportChatMeta {
  userContent: string
  text: string
  languageCode: string
  languageName: string
  languageFallback: boolean
}

/** SSE done 事件 */
export interface SupportChatDone {
  userMessageId: string
  messageId: string
  content: string
  complete: boolean
}

/** 统一错误结构（后端 BusinessException → Result{code,messageKey,message} 或 SSE error 事件） */
export interface AiErrorPayload {
  code: number
  messageKey?: string
  message?: string
}

export class AiApiError extends Error {
  code: number
  messageKey: string
  constructor(payload: AiErrorPayload) {
    super(payload.message || payload.messageKey || 'AI service error')
    this.name = 'AiApiError'
    this.code = payload.code ?? 500
    this.messageKey = payload.messageKey ?? ''
  }
}