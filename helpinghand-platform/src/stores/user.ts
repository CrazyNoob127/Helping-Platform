import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { fetchSession, logout as logoutApi } from '../api/auth'
import { translate } from '../i18n'

const STORAGE_KEY = 'dashou-user'

interface StoredUser {
  account: string
  token?: string
  userId?: string
  nickname?: string
  role?: 'user' | 'admin'
  avatar?: string
}

function readStoredUser(): StoredUser | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as Partial<StoredUser>
    if (!parsed || typeof parsed.account !== 'string' || !parsed.account) return null
    return {
      account: parsed.account,
      token: parsed.token,
      userId: parsed.userId,
      nickname: parsed.nickname,
      role: parsed.role === 'admin' ? 'admin' : 'user',
      avatar: parsed.avatar
    }
  } catch {
    return null
  }
}

export const useUserStore = defineStore('user', () => {
  const stored = readStoredUser()
  const account = ref(stored?.account ?? '')
  const token = ref(stored?.token ?? '')
  const userId = ref(stored?.userId ?? '')
  const nickname = ref(stored?.nickname ?? '')
  const role = ref<'user' | 'admin'>(stored?.role ?? 'user')
  const avatar = ref(stored?.avatar ?? '')
  // 严格登录态：必须同时具备 account 与非空 token，二者缺一都按未登录处理
  const isLoggedIn = ref(Boolean(stored?.account && stored?.token))
  // 本页面生命周期内是否已向后端确认过 token 有效；页面刷新后会重新校验
  const sessionVerified = ref(false)
  let sessionCheckPromise: Promise<boolean> | null = null

  const displayName = computed(() => nickname.value || account.value || translate('common.demoUser'))
  const avatarText = computed(() => (avatar.value || displayName.value).slice(0, 1).toUpperCase())
  const isAdmin = computed(() => role.value === 'admin')

  function persist() {
    try {
      if (account.value) {
        localStorage.setItem(
          STORAGE_KEY,
          JSON.stringify({
            account: account.value,
            token: token.value,
            userId: userId.value,
            nickname: nickname.value,
            role: role.value,
            avatar: avatar.value
          })
        )
      } else {
        localStorage.removeItem(STORAGE_KEY)
      }
    } catch {
      // 隐私模式下 localStorage 可能不可用，登录态仅保存在内存中
    }
  }

  /** 登录成功后写入完整会话信息 */
  function setSession(data: {
    account: string
    token: string
    userId?: string
    nickname?: string
    role?: 'user' | 'admin'
    avatar?: string
  }) {
    account.value = data.account
    token.value = data.token
    userId.value = data.userId ?? ''
    nickname.value = data.nickname ?? ''
    role.value = data.role ?? 'user'
    avatar.value = data.avatar ?? ''
    isLoggedIn.value = Boolean(account.value && token.value)
    sessionVerified.value = isLoggedIn.value
    if (isLoggedIn.value) persist()
    else clearLocalSession()
  }

  /** 仅清理本地会话（不调用退出接口），用于 token 失效 / 401 等场景 */
  function clearLocalSession() {
    account.value = ''
    token.value = ''
    userId.value = ''
    nickname.value = ''
    role.value = 'user'
    avatar.value = ''
    isLoggedIn.value = false
    sessionVerified.value = false
    sessionCheckPromise = null
    persist()
  }

  /**
   * 路由守卫使用：确认当前登录态有效。
   * 本地只存有 account 没有 token、后端已注销或服务重启导致 token 失效、token 被篡改时都会返回 false 并清理本地会话。
   * 同一页面生命周期只成功校验一次；并发调用复用同一个 Promise。
   */
  async function ensureSessionValid(): Promise<boolean> {
    if (!account.value || !token.value) {
      clearLocalSession()
      return false
    }
    if (sessionVerified.value) return true
    if (sessionCheckPromise) return sessionCheckPromise
    sessionCheckPromise = (async () => {
      try {
        const result = await fetchSession()
        if (!result.valid) {
          clearLocalSession()
          return false
        }
        account.value = result.account || account.value
        userId.value = result.userId || userId.value
        nickname.value = result.nickname || nickname.value
        avatar.value = result.avatar || avatar.value
        role.value = result.role === 'admin' ? 'admin' : 'user'
        isLoggedIn.value = true
        sessionVerified.value = true
        persist()
        return true
      } catch {
        // 校验接口不可用（网络异常 / 超时）时同样按未登录处理，保证“无有效登录记录必须回到登录页”
        clearLocalSession()
        return false
      } finally {
        sessionCheckPromise = null
      }
    })()
    return sessionCheckPromise
  }

  /** 兼容旧调用：仅更新账号显示名（无 token 不会被视为已登录） */
  function login(username: string) {
    const name = username.trim() || 'demo'
    account.value = name
    nickname.value = name
    isLoggedIn.value = Boolean(account.value && token.value)
    persist()
  }

  /** 资料修改后同步显示名 */
  function updateProfile(patch: { nickname?: string; avatar?: string }) {
    if (patch.nickname) nickname.value = patch.nickname
    if (patch.avatar) avatar.value = patch.avatar
    persist()
  }

  async function logout() {
    const currentToken = token.value
    // 关键：先同步清理本地登录态，isLoggedIn 立即变为 false、localStorage 立即移除。
    // 否则后续 router.replace('/login') 触发路由守卫时仍被视为“已登录”，会被重定向回 /home，表现为退出后回不到登录页。
    clearLocalSession()
    if (!currentToken) return
    try {
      // 仅通知后端注销旧 token；失败（网络异常 / token 已失效）不影响本地退出
      await logoutApi(currentToken)
    } catch {
      // 忽略退出接口异常
    }
  }

  return {
    account,
    token,
    userId,
    nickname,
    role,
    avatar,
    isLoggedIn,
    displayName,
    avatarText,
    isAdmin,
    setSession,
    login,
    updateProfile,
    logout,
    clearLocalSession,
    ensureSessionValid
  }
})
