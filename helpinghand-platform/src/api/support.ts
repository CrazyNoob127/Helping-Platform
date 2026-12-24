/* 平台固定客服接口：历史、清空、SSE 流式对话 */
import request, { type ApiResult } from './request'
import { currentLocale } from '@/i18n'
import {
  AiApiError,
  type SupportChatDone,
  type SupportChatMeta,
  type SupportMessage
} from '@/types/ai'

export async function fetchSupportHistory(): Promise<SupportMessage[]> {
  const { data } = await request.get<ApiResult<SupportMessage[]>>('/customer-service/history', {
    timeout: 10000,
    silent: true
  })
  return data.data ?? []
}

export async function clearSupportHistory(): Promise<void> {
  await request.delete<ApiResult<void>>('/customer-service/history', { timeout: 10000, silent: true })
}

export interface SupportStreamPayload {
  text: string
  languageCode?: string
  languageName?: string
}

export interface SupportStreamHandlers {
  onMeta?: (meta: SupportChatMeta) => void
  onStatus?: (stage: string) => void
  onDelta?: (piece: string) => void
  onDone?: (done: SupportChatDone) => void
  onError?: (error: AiApiError) => void
}

function authToken(): string {
  try {
    const raw = localStorage.getItem('dashou-user')
    return raw ? (JSON.parse(raw) as { token?: string }).token ?? '' : ''
  } catch {
    return ''
  }
}

/**
 * 调用 POST /api/customer-service/chat 并解析 SSE（meta / status / delta / done / error）。
 * - 支持 AbortSignal 停止生成（调用方 catch 时判断 signal.aborted）；
 * - 若后端在流开始前就返回普通 JSON 错误体（如空文本 400），按 error 事件回调。
 */
export async function streamSupportChat(
  payload: SupportStreamPayload,
  handlers: SupportStreamHandlers,
  signal?: AbortSignal
): Promise<void> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    Accept: 'text/event-stream',
    'Accept-Language': currentLocale.value
  }
  const token = authToken()
  if (token) headers.Authorization = `Bearer ${token}`

  let response: Response
  try {
    response = await fetch('/api/customer-service/chat', {
      method: 'POST',
      headers,
      body: JSON.stringify(payload),
      signal
    })
  } catch (error) {
    if ((error as Error)?.name === 'AbortError') throw error
    const err = new AiApiError({ code: 503, messageKey: 'support.unavailable' })
    handlers.onError?.(err)
    return
  }

  const contentType = response.headers.get('content-type') || ''
  if (!response.ok || !contentType.includes('text/event-stream')) {
    // 统一 JSON 错误
    let body: { code?: number; messageKey?: string; message?: string } = {}
    try {
      body = await response.json()
    } catch {
      body = {}
    }
    handlers.onError?.(
      new AiApiError({
        code: body.code ?? response.status ?? 500,
        messageKey: body.messageKey || 'support.unavailable',
        message: body.message
      })
    )
    return
  }

  const reader = response.body?.getReader()
  if (!reader) {
    handlers.onError?.(new AiApiError({ code: 502, messageKey: 'support.badResponse' }))
    return
  }
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  const dispatch = (block: string) => {
    let event = 'message'
    const dataLines: string[] = []
    for (const rawLine of block.split('\n')) {
      const line = rawLine.replace(/\r$/, '')
      if (line.startsWith('event:')) event = line.slice(6).trim()
      else if (line.startsWith('data:')) dataLines.push(line.slice(5).trimStart())
    }
    if (!dataLines.length) return
    let data: unknown = null
    try {
      data = JSON.parse(dataLines.join('\n'))
    } catch {
      return
    }
    if (event === 'meta') handlers.onMeta?.(data as SupportChatMeta)
    else if (event === 'status') handlers.onStatus?.((data as { stage?: string }).stage || '')
    else if (event === 'delta') handlers.onDelta?.((data as { content?: string }).content || '')
    else if (event === 'done') handlers.onDone?.(data as SupportChatDone)
    else if (event === 'error') handlers.onError?.(new AiApiError(data as { code: number; messageKey?: string; message?: string }))
  }

  try {
    for (;;) {
      const { value, done } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      let boundary = buffer.indexOf('\n\n')
      while (boundary >= 0) {
        const block = buffer.slice(0, boundary)
        buffer = buffer.slice(boundary + 2)
        if (block.trim()) dispatch(block)
        boundary = buffer.indexOf('\n\n')
      }
    }
    if (buffer.trim()) dispatch(buffer)
  } catch (error) {
    if ((error as Error)?.name === 'AbortError') throw error
    handlers.onError?.(new AiApiError({ code: 503, messageKey: 'support.badResponse' }))
  }
}