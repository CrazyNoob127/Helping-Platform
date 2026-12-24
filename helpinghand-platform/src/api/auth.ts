/* 认证接口：对接 Spring Boot /api/auth */
import request, { USE_MOCK, type ApiResult } from './request'
import { translate } from '@/i18n'

export interface LoginPayload {
  account: string
  password: string
}

export interface LoginResult {
  token: string
  userId: string
  account: string
  nickname: string
  avatar?: string
  role: 'user' | 'admin'
}

/** 后端原始返回：name/role 字段与前端命名略有差异 */
interface BackendLoginResult {
  token: string
  userId: string
  account: string
  nickname: string
  avatar?: string
  role: 'user' | 'admin' | '普通用户' | '互助达人' | '管理员'
}

const MOCK_LOGIN: LoginResult = {
  token: 'mock-token-dashou',
  userId: 'U2026001',
  account: 'demo',
  nickname: '陈晓明',
  avatar: '陈',
  role: 'user'
}

export async function login(payload: LoginPayload): Promise<LoginResult> {
  if (USE_MOCK) {
    await new Promise((resolve) => window.setTimeout(resolve, 300))
    if (!payload.account || !payload.password) {
      throw new Error(translate('auth.errorEmpty'))
    }
    return { ...MOCK_LOGIN, account: payload.account }
  }
  const { data } = await request.post<ApiResult<BackendLoginResult>>('/auth/login', payload)
  const raw = data.data
  return {
    token: raw.token,
    userId: raw.userId,
    account: raw.account,
    nickname: raw.nickname,
    avatar: raw.avatar,
    role: raw.role === 'admin' || raw.role === '管理员' ? 'admin' : 'user'
  }
}

export async function logout(): Promise<void> {
  if (USE_MOCK) return
  await request.post('/auth/logout')
}
