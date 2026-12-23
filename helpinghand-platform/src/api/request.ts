/* Axios 实例与拦截器：第一阶段仅完成基础设施，页面仍使用本地 mock 数据。
   联调时把各 api 模块中的 mock 分支删除即可切换真实接口。 */
import axios, { type AxiosResponse, type InternalAxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'

/** 是否处于 mock 模式：.env 中 VITE_USE_MOCK=true 时开启 */
export const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '/api',
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' }
})

/** 统一响应结构，与后续 Spring Boot 返回体保持一致 */
export interface ApiResult<T> {
  code: number
  message: string
  data: T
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
    return config
  },
  (error: unknown) => Promise.reject(error)
)

request.interceptors.response.use(
  (response: AxiosResponse<ApiResult<unknown>>) => {
    const body = response.data
    // 后端约定 code=200 表示成功，兼容早期 mock 的 code=0
    if (body && typeof body === 'object' && 'code' in body && body.code !== 0 && body.code !== 200) {
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message))
    }
    return response
  },
  (error: { response?: { status?: number } }) => {
    const status = error.response?.status
    if (status === 401) {
      localStorage.removeItem('dashou-user')
      window.location.href = '/login'
    } else if (status && status >= 500) {
      ElMessage.error('服务暂时不可用，请稍后重试')
    }
    return Promise.reject(error)
  }
)

export default request
