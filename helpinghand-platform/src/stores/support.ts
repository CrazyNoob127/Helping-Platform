/**
 * 平台固定客服会话状态（Pinia）。
 * - 会话保存在后端 cs_support_message，页面切换 / 刷新后从 /api/customer-service/history 恢复；
 * - 面板展开状态与流式过程放在内存 store，切换路由不丢；
 * - 发送流程：文本（或语音转写文字）→ 后端 LID 补语种 → 文字（语种）→ Ollama 流式回复。
 */
import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { AiApiError, type SupportMessage } from '@/types/ai'
import {
  clearSupportHistory,
  fetchSupportHistory,
  streamSupportChat,
  type SupportStreamPayload
} from '@/api/support'
import { toAiError } from '@/api/lid'
import { formatRecognizedText, lidDisplayName, parseRecognizedText } from '@/utils/lidFormat'
import { currentLocale, translate } from '@/i18n'

export type SupportStage = 'idle' | 'transcribing' | 'recognizing' | 'thinking' | 'generating'

export interface SupportErrorState {
  code: number
  messageKey: string
  detail?: string
}

const MAX_TEXT = 500

function localId(prefix: string): string {
  return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 7)}`
}

function errorText(err: SupportErrorState | null): string {
  if (!err) return ''
  const key = err.messageKey || fallbackKeyByCode(err.code)
  const text = translate(key)
  if (text && text !== key) return text
  return err.detail || translate('support.errorGeneric')
}

function fallbackKeyByCode(code: number): string {
  if (code === 504) return 'support.timeout'
  if (code === 502) return 'support.badResponse'
  if (code === 503) return 'support.unavailable'
  return 'support.errorGeneric'
}

export const useSupportStore = defineStore('support', () => {
  const messages = ref<SupportMessage[]>([])
  const loaded = ref(false)
  const loadingHistory = ref(false)
  const open = ref(false)
  /** 面板是否曾被打开过（首次打开才懒加载历史） */
  const touched = ref(false)
  const stage = ref<SupportStage>('idle')
  const error = ref<SupportErrorState | null>(null)
  /** LID 不可用时后端 meta.languageFallback=true，界面上给出“按默认语言继续”提示 */
  const languageFallback = ref(false)

  let controller: AbortController | null = null
  let activeAssistantId = ''
  const lastPayload = ref<SupportStreamPayload | null>(null)

  const busy = computed(() => stage.value !== 'idle')
  const canRetry = computed(() => Boolean(lastPayload.value) && stage.value === 'idle')
  const generating = computed(() => stage.value === 'thinking' || stage.value === 'generating')
  const errorMessage = computed(() => errorText(error.value))
  const lastMessagePreview = computed(() => {
    const last = messages.value[messages.value.length - 1]
    if (!last) return ''
    return last.role === 'user' ? last.content : (last.content || '').replace(/\s+/g, ' ').slice(0, 60)
  })

  function normalizeHistory(list: SupportMessage[]): SupportMessage[] {
    return list.map((m) => {
      if (m.role === 'user') {
        const parsed = parseRecognizedText(m.content)
        const code = m.languageCode || ''
        const displayName = code || m.languageName
          ? lidDisplayName(code, m.languageName, currentLocale.value)
          : parsed.languageName
        const text = m.text || parsed.text
        const name = displayName || parsed.languageName
        return {
          ...m,
          text,
          languageName: name,
          content: formatRecognizedText(text, name)
        }
      }
      return { ...m, content: m.content ?? '' }
    })
  }

  async function loadHistory(force = false): Promise<void> {
    if (loadingHistory.value) return
    if (loaded.value && !force) return
    loadingHistory.value = true
    try {
      const list = await fetchSupportHistory()
      // 若加载期间用户已开始新对话，避免把新消息覆盖掉
      if (!busy.value) messages.value = normalizeHistory(list)
      loaded.value = true
      error.value = null
    } catch (e) {
      const err = toAiError(e, 'support.historyUnavailable')
      error.value = { code: err.code, messageKey: err.messageKey, detail: err.message }
    } finally {
      loadingHistory.value = false
    }
  }

  function openPanel(): void {
    open.value = true
    touched.value = true
    if (!loaded.value) void loadHistory()
  }

  function closePanel(): void {
    open.value = false
  }

  function togglePanel(): void {
    if (open.value) closePanel()
    else openPanel()
  }

  function retryLoad(): void {
    error.value = null
    void loadHistory(true)
  }

  function setLocalError(key: string, code = 400): void {
    error.value = { code, messageKey: key }
  }

  function clearError(): void {
    error.value = null
  }

  function stop(): void {
    if (controller) {
      controller.abort()
      controller = null
    }
    const target = messages.value.find((m) => m.id === activeAssistantId)
    if (target) {
      target.streaming = false
      target.stopped = true
      if (!target.content) target.content = ''
    }
    activeAssistantId = ''
    stage.value = 'idle'
  }

  /**
   * 发送一条消息。
   * @param rawText 用户正文（不含语种后缀）
   * @param pre 若刚做过语音识别，可带上已识别的语种，避免后端重复识别
   */
  async function send(rawText: string, pre?: { languageCode?: string; languageName?: string }): Promise<boolean> {
    const text = rawText.replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/g, '').trim()
    if (!text) {
      setLocalError('support.emptyText')
      return false
    }
    if (Array.from(text).length > MAX_TEXT) {
      setLocalError('support.tooLong')
      return false
    }
    if (busy.value) return false

    error.value = null
    languageFallback.value = false
    lastPayload.value = {
      text,
      languageCode: pre?.languageCode || '',
      languageName: pre?.languageName || ''
    }
    const payload = lastPayload.value
    const assistantId = localId('s')
    activeAssistantId = assistantId
    const abort = new AbortController()
    controller = abort
    stage.value = payload.languageCode || payload.languageName ? 'thinking' : 'recognizing'

    let userAdded = false
    let assistantAdded = false
    const ensureUserBubble = (meta?: { userContent?: string; text?: string; languageCode?: string; languageName?: string }) => {
      if (userAdded) return
      userAdded = true
      const code = meta?.languageCode ?? payload.languageCode ?? ''
      const name = meta?.languageName
        ? lidDisplayName(code, meta.languageName, currentLocale.value)
        : payload.languageName || ''
      const body = meta?.text || payload.text
      messages.value.push({
        id: localId('u'),
        role: 'user',
        text: body,
        languageCode: code,
        languageName: code || meta?.languageName ? name : '',
        content: meta?.userContent || formatRecognizedText(body, name),
        createdAt: ''
      })
    }
    const ensureAssistantBubble = () => {
      if (assistantAdded) return
      assistantAdded = true
      messages.value.push({ id: assistantId, role: 'support', content: '', streaming: true })
    }

    try {
      await streamSupportChat(
        payload,
        {
          onMeta: (meta) => {
            languageFallback.value = Boolean(meta.languageFallback)
            ensureUserBubble(meta)
            // 语音输入已带语种时 stage 可能已是 thinking
            if (stage.value === 'recognizing') stage.value = 'thinking'
          },
          onStatus: (s) => {
            if (s === 'thinking') stage.value = 'thinking'
            else if (s === 'generating') stage.value = 'generating'
          },
          onDelta: (piece) => {
            ensureUserBubble()
            ensureAssistantBubble()
            stage.value = 'generating'
            const bubble = messages.value.find((m) => m.id === assistantId)
            if (bubble) bubble.content += piece
          },
          onDone: (done) => {
            ensureUserBubble()
            ensureAssistantBubble()
            const bubble = messages.value.find((m) => m.id === assistantId)
            if (bubble) {
              bubble.id = done.messageId || bubble.id
              bubble.content = done.content || bubble.content
              bubble.streaming = false
              if (!done.complete) bubble.stopped = true
            }
            stage.value = 'idle'
            controller = null
            activeAssistantId = ''
          },
          onError: (err: AiApiError) => {
            ensureUserBubble()
            const bubble = messages.value.find((m) => m.id === assistantId)
            if (bubble && bubble.content) {
              bubble.streaming = false
              bubble.stopped = true
            } else {
              // 没收到任何增量：移除空气泡，仅在面板底部展示错误与重试
              messages.value = messages.value.filter((m) => m.id !== assistantId)
            }
            error.value = { code: err.code, messageKey: err.messageKey, detail: err.message }
            stage.value = 'idle'
            controller = null
            activeAssistantId = ''
          }
        },
        abort.signal
      )
    } catch (e) {
      if ((e as Error)?.name !== 'AbortError') {
        const err = toAiError(e, 'support.unavailable')
        error.value = { code: err.code, messageKey: err.messageKey, detail: err.message }
      }
    } finally {
      const bubble = messages.value.find((m) => m.id === assistantId)
      if (bubble) bubble.streaming = false
      stage.value = 'idle'
      if (controller === abort) controller = null
      activeAssistantId = ''
    }
    return true
  }

  /** 重试上一条用户消息（带原语种） */
  async function retryLast(): Promise<boolean> {
    const payload = lastPayload.value
    if (busy.value || !payload) return false
    error.value = null
    // 去掉上一条失败 / 被停止的客服气泡，避免重复
    const last = messages.value[messages.value.length - 1]
    if (last && last.role === 'support') messages.value.pop()
    const lastUserIndex = [...messages.value].reverse().findIndex((m) => m.role === 'user')
    if (lastUserIndex >= 0) {
      const idx = messages.value.length - 1 - lastUserIndex
      messages.value.splice(idx, 1)
    }
    return send(payload.text, {
      languageCode: payload.languageCode,
      languageName: payload.languageName
    })
  }

  async function clear(): Promise<void> {
    if (busy.value) stop()
    try {
      await clearSupportHistory()
      messages.value = []
      error.value = null
      languageFallback.value = false
      loaded.value = true
    } catch (e) {
      const err = toAiError(e, 'support.clearFailed')
      error.value = { code: err.code, messageKey: err.messageKey, detail: err.message }
    }
  }

  return {
    messages,
    loaded,
    loadingHistory,
    open,
    touched,
    stage,
    error,
    languageFallback,
    busy,
    canRetry,
    generating,
    errorMessage,
    lastMessagePreview,
    loadHistory,
    openPanel,
    closePanel,
    togglePanel,
    retryLoad,
    clearError,
    setLocalError,
    send,
    stop,
    retryLast,
    clear
  }
})