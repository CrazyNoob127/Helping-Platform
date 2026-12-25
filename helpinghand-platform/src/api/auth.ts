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

export interface RegisterPayload {
  account: string
  password: string
  name: string
  phone?: string
  community?: string
}

export interface RegisterResult {
  userId: string
  account: string
  nickname: string
  avatar?: string
}

/** 后端 GetById 返回的用户对象（注册接口返回 SysUser） */
interface BackendRegisterResult {
  id: string
  account: string
  name: string
  avatar?: string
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

/** 注册新用户：接口路径与后端保持一致（/api/auth/register），不改变现有业务 */
export async function register(payload: RegisterPayload): Promise<RegisterResult> {
  if (USE_MOCK) {
    await new Promise((resolve) => window.setTimeout(resolve, 300))
    return {
      userId: `U-MOCK-${Date.now()}`,
      account: payload.account,
      nickname: payload.name || payload.account,
      avatar: (payload.name || payload.account).slice(0, 1)
    }
  }
  // silent：由登录页自行展示字段级 / 错误框提示，避免与全局 Toast 重复
  const { data } = await request.post<ApiResult<BackendRegisterResult>>('/auth/register', payload, { silent: true })
  const raw = data.data
  return {
    userId: raw.id,
    account: raw.account,
    nickname: raw.name,
    avatar: raw.avatar
  }
}

/**
 * 退出登录（通知后端注销 token）。
 * 本地会话已在调用前清理，因此这里显式携带退出前的 token；silent 避免退出接口异常时再弹错误 Toast 或触发 401 硬跳转。
 */
export async function logout(token?: string): Promise<void> {
  if (USE_MOCK) return
  await request.post('/auth/logout', undefined, {
    silent: true,
    ...(token ? { headers: { Authorization: `Bearer ${token}` } } : {})
  })
}

export interface SessionResult {
  valid: boolean
  userId: string
  account: string
  nickname: string
  avatar: string
  role: 'user' | 'admin'
}

/**
 * 校验本地 token 是否仍被后端认可。
 * 后端 TokenStore 为内存存储：退出登录或服务重启后 token 会失效，此时 valid=false。
 */
export async function fetchSession(): Promise<SessionResult> {
  if (USE_MOCK) {
    let stored: { account?: string; token?: string; userId?: string; nickname?: string; avatar?: string; role?: string } | null = null
    try {
      const raw = localStorage.getItem('dashou-user')
      stored = raw ? JSON.parse(raw) : null
    } catch {
      stored = null
    }
    const valid = Boolean(stored && stored.account && stored.token)
    return {
      valid,
      userId: stored?.userId ?? '',
      account: stored?.account ?? '',
      nickname: stored?.nickname ?? '',
      avatar: stored?.avatar ?? '',
      role: stored?.role === 'admin' ? 'admin' : 'user'
    }
  }
  const { data } = await request.get<ApiResult<SessionResult>>('/auth/session', { silent: true, timeout: 6000 })
  return data.data ?? { valid: false, userId: '', account: '', nickname: '', avatar: '', role: 'user' }
}
