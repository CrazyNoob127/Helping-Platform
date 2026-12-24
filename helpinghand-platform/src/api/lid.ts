/* 语种识别接口：
 * - 文本：POST /api/lid/recognize（规则引擎）
 * - 音频：POST /api/lid/recognize-audio（wav2vec2 声学模型，multipart，字段名 file）
 */
import request, { type ApiResult } from './request'
import { AiApiError, type LidResult } from '@/types/ai'

/** 后端音频 LID 读超时 120s（首次加载声学权重较慢），前端等待上限略高于其后 */
export const LID_AUDIO_TIMEOUT_MS = 130000
export const LID_AUDIO_MAX_BYTES = 10 * 1024 * 1024

export async function recognizeText(text: string): Promise<LidResult> {
  try {
    const { data } = await request.post<ApiResult<LidResult>>(
      '/lid/recognize',
      { text },
      { timeout: 10000, silent: true }
    )
    return data.data
  } catch (error) {
    throw toAiError(error, 'ai.lid.unavailable')
  }
}

export async function recognizeAudio(blob: Blob, filename = 'audio.wav'): Promise<LidResult> {
  if (!blob || blob.size === 0) {
    throw toAiError({ apiCode: 400, messageKey: 'ai.lid.emptyFile' }, 'ai.lid.emptyFile')
  }
  if (blob.size > LID_AUDIO_MAX_BYTES) {
    throw toAiError({ apiCode: 413, messageKey: 'ai.lid.tooLarge' }, 'ai.lid.tooLarge')
  }
  const form = new FormData()
  form.append('file', blob, filename)
  try {
    const { data } = await request.post<ApiResult<LidResult>>('/lid/recognize-audio', form, {
      timeout: LID_AUDIO_TIMEOUT_MS,
      silent: true,
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    return data.data
  } catch (error) {
    throw toAiError(error, 'ai.lid.unavailable')
  }
}

/** 把 axios 拦截器抛出的错误统一成 AiApiError，保留后端 code / messageKey */
export function toAiError(error: unknown, fallbackKey: string): AiApiError {
  if (error instanceof AiApiError) return error
  const e = error as { message?: string; apiCode?: number; messageKey?: string; code?: string }
  return new AiApiError({
    code: e?.apiCode ?? 500,
    messageKey: e?.messageKey || fallbackKey,
    message: e?.message
  })
}