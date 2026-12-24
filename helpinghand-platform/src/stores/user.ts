import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { logout as logoutApi } from '../api/auth'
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
  const isLoggedIn = ref(Boolean(stored?.account))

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
    isLoggedIn.value = true
    persist()
  }

  /** 兼容旧调用：仅更新账号显示名 */
  function login(username: string) {
    const name = username.trim() || 'demo'
    account.value = name
    nickname.value = name
    isLoggedIn.value = true
    persist()
  }

  /** 资料修改后同步显示名 */
  function updateProfile(patch: { nickname?: string; avatar?: string }) {
    if (patch.nickname) nickname.value = patch.nickname
    if (patch.avatar) avatar.value = patch.avatar
    persist()
  }

  async function logout() {
    if (token.value) {
      try {
        await logoutApi()
      } catch {
        // 演示环境忽略退出接口异常
      }
    }
    account.value = ''
    token.value = ''
    userId.value = ''
    nickname.value = ''
    role.value = 'user'
    avatar.value = ''
    isLoggedIn.value = false
    persist()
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
    logout
  }
})
