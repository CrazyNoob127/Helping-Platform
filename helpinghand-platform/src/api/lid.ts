/* 语种识别接口：POST /api/lid/recognize */
import request, { type ApiResult } from './request'
import { AiApiError, type LidResult } from '@/types/ai'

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