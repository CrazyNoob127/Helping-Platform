/* Axios 实例与拦截器：统一注入语言参数，并做可翻译的错误提示。 */
import axios, { type AxiosResponse, type InternalAxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import { currentLocale, translate } from '@/i18n'

/** 是否处于 mock 模式：.env 中 VITE_USE_MOCK=true 时开启 */
export const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

/** 扩展 axios 配置：silent=true 时不弹全局错误提示，由调用方（LID / ASR / 客服面板）自行展示 */
declare module 'axios' {
  export interface AxiosRequestConfig {
    silent?: boolean
  }
}

/** 拦截器抛出的业务错误：保留后端 code / messageKey，供 silent 调用方做降级判断 */
export interface ApiBusinessError extends Error {
  apiCode?: number
  messageKey?: string
}

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '/api',
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' }
})

/** 统一响应结构：code=200 成功；messageKey 为可选的多语言 key（后端改造后返回） */
export interface ApiResult<T> {
  code: number
  message: string
  data: T
  messageKey?: string
}

/** 后端文案 → 当前语言：优先用 messageKey 做前端映射，其次使用后端已本地化的 message */
function localizeResult(body: { message?: string; messageKey?: string } | undefined): string {
  if (!body) return translate('error.requestFailed')
  if (body.messageKey) {
    const text = translate(body.messageKey)
    // translate 缺 key 时会原样返回 key，此时回退到后端文案
    if (text && text !== body.messageKey) return text
  }
  return body.message || translate('error.requestFailed')
}

request.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    try {
      const raw = localStorage.getItem('dashou-user')
      const token = raw ? (JSON.parse(raw) as { token?: string }).token : ''
      if (token) config.headers.Authorization = `Bearer ${token}`
    } catch {
      // 本地存储不可用时按未登录处理
    }
    // 语言协商：接口路径与业务参数不变，仅追加语言标识
    config.headers['Accept-Language'] = currentLocale.value
    config.params = { ...(config.params ?? {}), lang: currentLocale.value }
    return config
  },
  (error: unknown) => Promise.reject(error)
)

request.interceptors.response.use(
  (response: AxiosResponse<ApiResult<unknown>>) => {
    const body = response.data
    // 后端约定 code=200 表示成功，兼容早期 mock 的 code=0
    if (body && typeof body === 'object' && 'code' in body && body.code !== 0 && body.code !== 200) {
      const message = localizeResult(body)
      if (!response.config?.silent) ElMessage.error(message)
      const businessError = new Error(message) as ApiBusinessError
      businessError.apiCode = body.code
      businessError.messageKey = body.messageKey
      return Promise.reject(businessError)
    }
    return response
  },
  (error: {
    response?: { status?: number; data?: { message?: string; messageKey?: string; code?: number } }
    config?: { silent?: boolean }
  }) => {
    const status = error.response?.status
    const payload = error.response?.data
    if (error.config?.silent) {
      // 静默模式：不弹全局提示，保留状态码与后端 messageKey 供调用方降级
      const silentError = new Error(payload?.message || 'request failed') as ApiBusinessError
      silentError.apiCode = payload?.code ?? status ?? 0
      silentError.messageKey = payload?.messageKey
      return Promise.reject(silentError)
    }
    if (status === 401) {
      ElMessage.error(translate('error.unauthorized'))
      localStorage.removeItem('dashou-user')
      // 保留当前目标页，重新登录后可回到原页面；已在登录页时不再追加 redirect
      const current = `${window.location.pathname}${window.location.search}`
      window.location.href = current.startsWith('/login') ? '/login' : `/login?redirect=${encodeURIComponent(current)}`
    } else if (status === 403) {
      ElMessage.error(translate('error.forbidden'))
    } else if (status && status >= 500) {
      ElMessage.error(payload?.messageKey || payload?.message ? localizeResult(payload) : translate('error.serverDesc'))  // eslint-disable-line
    } else if (payload?.message || payload?.messageKey) {
      ElMessage.error(localizeResult(payload))
    } else if (!error.response) {
      ElMessage.error(translate('error.networkDesc'))
    }
    return Promise.reject(error)
  }
)

export default request
