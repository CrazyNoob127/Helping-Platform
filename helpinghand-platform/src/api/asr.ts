/* 语音识别接口：POST /api/asr/transcribe（multipart，字段名 file） */
import request, { type ApiResult } from './request'
import { toAiError } from './lid'
import type { AsrResult } from '@/types/ai'

/** 后端 ASR 读超时 240s（FunASR 首次加载权重约 160s），前端等待上限略高于其后 */
export const ASR_TIMEOUT_MS = 250000
export const ASR_MAX_BYTES = 10 * 1024 * 1024

export async function transcribeAudio(blob: Blob, filename = 'voice.wav'): Promise<AsrResult> {
  if (!blob || blob.size === 0) {
    throw toAiError({ apiCode: 400, messageKey: 'ai.asr.emptyFile' }, 'ai.asr.emptyFile')
  }
  if (blob.size > ASR_MAX_BYTES) {
    throw toAiError({ apiCode: 413, messageKey: 'ai.asr.tooLarge' }, 'ai.asr.tooLarge')
  }
  const form = new FormData()
  form.append('file', blob, filename)
  try {
    const { data } = await request.post<ApiResult<AsrResult>>('/asr/transcribe', form, {
      timeout: ASR_TIMEOUT_MS,
      silent: true,
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    return data.data
  } catch (error) {
    throw toAiError(error, 'ai.asr.unavailable')
  }
}