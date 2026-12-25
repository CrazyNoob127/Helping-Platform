<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import {
  House, Search, Connection, List,
  ChatDotRound, Bell, User, SwitchButton, Plus, Setting
} from '@element-plus/icons-vue'
import AppLogo from '../common/AppLogo.vue'
import LangSwitcher from '../common/LangSwitcher.vue'
import MobileNavDrawer from './MobileNavDrawer.vue'
import { useUserStore } from '../../stores/user'
import { fetchConversations, fetchUnreadCount } from '../../api/message'
import { fetchCurrentUser } from '../../api/user'
import { enumLabel } from '../../i18n/enums'
import { localizePerson } from '../../i18n/data'
import { currentLocale, toggleLocale } from '../../i18n'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const { t } = useI18n()

// 导航项只存 i18n key，标题随语言切换
const navItems = [
  { titleKey: 'nav.home', path: '/home', icon: House },
  { titleKey: 'nav.hall', path: '/tasks', icon: Search },
  { titleKey: 'nav.matching', path: '/matching', icon: Connection },
  { titleKey: 'nav.messages', path: '/messages', icon: ChatDotRound },
  { titleKey: 'nav.myTasks', path: '/my-tasks', icon: List }
]

// 移动端抽屉额外提供「个人中心」入口；桌面端导航保持原样
const drawerNavItems = [
  ...navItems,
  { titleKey: 'nav.profile', path: '/profile', icon: User }
]

/* ===================== 移动端导航抽屉（≤768px 才挂载） ===================== */
const MOBILE_QUERY = '(max-width: 768px)'
const isMobile = ref(typeof window !== 'undefined' && window.matchMedia(MOBILE_QUERY).matches)
const menuOpen = ref(false)
const menuButtonRef = ref<HTMLButtonElement | null>(null)
let mobileMedia: MediaQueryList | null = null

function handleMobileMediaChange(event: MediaQueryListEvent) {
  isMobile.value = event.matches
  if (!event.matches) {
    // 从移动端 resize 到桌面端：直接关闭并清理，抽屉卸载时释放滚动锁与键盘监听
    menuOpen.value = false
  }
}

function openMenu() {
  if (!isMobile.value) return
  menuOpen.value = true
}

function closeMenu(restoreFocus = true) {
  if (!menuOpen.value) return
  menuOpen.value = false
  if (restoreFocus) nextTick(() => menuButtonRef.value?.focus())
}

function handleDrawerLogout() {
  closeMenu(false)
  logout()
}

watch(() => route.fullPath, () => {
  if (menuOpen.value) closeMenu()
})

// 通知角标与列表来自后端消息中心，不再写死
const unread = ref(0)
const notices = ref<{ id: string; title: string; time: string }[]>([])
// 头像旁的身份文案来自当前登录用户档案（后端枚举为中文，这里做映射）
const roleLabel = ref('')
const memberLabel = computed(() => (roleLabel.value ? enumLabel(roleLabel.value, 'role') : t('nav.memberLabel')))
const nextLocaleFull = computed(() => (currentLocale.value === 'zh-CN' ? t('lang.en') : t('lang.zh')))
const nextLocaleShort = computed(() => (currentLocale.value === 'zh-CN' ? t('lang.enShort') : t('lang.zhShort')))

onMounted(async () => {
  try {
    const me = await fetchCurrentUser()
    if (me?.role) roleLabel.value = me.role
  } catch {
    // 后端未启动时保留默认文案
  }
  try {
    const count = await fetchUnreadCount()
    unread.value = count.total
  } catch {
    // 后端未启动时保持 0
  }
  try {
    const conversations = await fetchConversations()
    notices.value = conversations
      .filter((item) => item.unread > 0)
      .slice(0, 3)
      .map((item) => ({
        id: item.id,
        // UGC（会话最后一条消息正文）保留原文
        title: item.type === 'system'
          ? t('nav.noticeSystem', { text: item.messages[item.messages.length - 1]?.text ?? item.taskTitle })
          : t('nav.noticeNew', { name: item.name }),
        time: item.updatedAt
      }))
  } catch {
    // 同上
  }
})

const isActive = (path: string) => route.path === path

async function logout() {
  // 必须等待本地会话清理完成后再跳转，避免守卫仍判定为已登录而把 /login 弹回首页
  await userStore.logout()
  if (route.path !== '/login') router.replace('/login')
}

onMounted(() => {
  mobileMedia = window.matchMedia(MOBILE_QUERY)
  isMobile.value = mobileMedia.matches
  mobileMedia.addEventListener('change', handleMobileMediaChange)
})

onBeforeUnmount(() => {
  mobileMedia?.removeEventListener('change', handleMobileMediaChange)
  menuOpen.value = false
})
</script>

<template>
  <!-- 手机端紧凑 Header：仅 ≤768px 渲染，桌面端 DOM 与样式保持不变 -->
  <header v-if="isMobile" class="mobile-header">
    <div class="mobile-header-inner">
      <button
        ref="menuButtonRef"
        type="button"
        class="mobile-menu-btn"
        :aria-label="t('nav.openMenu')"
        :aria-expanded="menuOpen"
        aria-controls="mobile-nav-drawer"
        @click="openMenu"
      >
        <el-icon :size="22" aria-hidden="true">
          <svg class="mobile-menu-icon" viewBox="0 0 24 24" width="22" height="22" fill="none" focusable="false">
            <path d="M4 7h16M4 12h16M4 17h16" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" />
          </svg>
        </el-icon>
      </button>

      <AppLogo to="/home" size="sm" :subtitle="false" class="mobile-brand" />

      <div class="mobile-header-actions">
        <button
          type="button"
          class="mobile-lang-toggle"
          :aria-label="t('a11y.switchTo', { lang: nextLocaleFull })"
          :title="t('a11y.switchTo', { lang: nextLocaleFull })"
          :lang="currentLocale === 'zh-CN' ? 'en-US' : 'zh-CN'"
          @click="toggleLocale"
        >
          <span aria-hidden="true">{{ nextLocaleShort }}</span>
        </button>
        <router-link
          v-if="userStore.isLoggedIn"
          to="/profile"
          class="mobile-user-btn"
          :aria-label="t('nav.profileAria', { name: localizePerson(userStore.displayName) })"
        >
          <el-avatar :size="32" class="avatar-soft" aria-hidden="true">{{ userStore.avatarText }}</el-avatar>
        </router-link>
        <router-link v-else to="/login" class="mobile-login-link">
          {{ t('action.login') }}
        </router-link>
      </div>
    </div>
  </header>

  <header v-else class="user-navbar">
    <div class="navbar-inner">
      <AppLogo to="/home" size="md" class="navbar-brand" />

      <nav class="nav-links" :aria-label="t('nav.mainNav')">
        <router-link
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          class="nav-item"
          :class="{ active: isActive(item.path) }"
          :aria-current="isActive(item.path) ? 'page' : undefined"
        >
          <el-icon aria-hidden="true"><component :is="item.icon" /></el-icon>
          {{ t(item.titleKey) }}
        </router-link>
      </nav>

      <div class="nav-actions">
        <!-- 语言切换：与通知、头像同处右侧操作区 -->
        <LangSwitcher class="navbar-lang" />

        <el-button type="primary" class="publish-button btn-sticker btn-sticker--sm" @click="router.push('/publish')">
          <el-icon aria-hidden="true"><Plus /></el-icon> <span class="btn-text">{{ t('action.publish') }}</span>
        </el-button>

        <el-dropdown trigger="click" popper-class="notice-popover">
          <el-badge :value="unread" :max="9" :hidden="unread === 0" class="notice-badge">
            <el-button
              circle
              text
              class="icon-button"
              :aria-label="unread > 0 ? t('nav.noticeAria', { n: unread }) : t('nav.noticeAriaEmpty')"
              aria-haspopup="menu"
            >
              <el-icon :size="19" aria-hidden="true"><Bell /></el-icon>
            </el-button>
          </el-badge>
          <template #dropdown>
            <div class="notice-panel" role="group" :aria-label="t('nav.noticePanel')">
              <div class="notice-head">
                <strong>{{ t('nav.notification') }}</strong>
                <span>{{ t('nav.unreadCount', { n: unread }) }}</span>
              </div>
              <button
                v-for="item in notices"
                :key="item.id"
                type="button"
                class="notice-item"
                :aria-label="t('nav.noticeItemAria', { title: item.title, time: item.time })"
                @click="router.push('/messages')"
              >
                <span class="notice-dot" aria-hidden="true"></span>
                <span class="notice-body">
                  <span class="notice-title">{{ item.title }}</span>
                  <small>{{ item.time }}</small>
                </span>
              </button>
              <p v-if="!notices.length" class="notice-empty">{{ t('nav.noticeEmpty') }}</p>
              <button type="button" class="notice-more" @click="router.push('/messages')">
                {{ t('nav.toMessages') }} <span class="sr-only">{{ t('nav.toMessagesSr') }}</span>
                <el-icon aria-hidden="true"><ChatDotRound /></el-icon>
              </button>
            </div>
          </template>
        </el-dropdown>

        <el-dropdown trigger="click">
          <button
            type="button"
            class="user-profile"
            aria-haspopup="menu"
            :aria-label="t('nav.accountMenuAria', { name: localizePerson(userStore.displayName), role: memberLabel })"
          >
            <el-avatar :size="34" class="avatar-soft" aria-hidden="true">{{ userStore.avatarText }}</el-avatar>
            <span class="user-info" aria-hidden="true">
              <strong>{{ localizePerson(userStore.displayName) }}</strong>
              <small>{{ memberLabel }}</small>
            </span>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item @click="router.push('/profile')">
                <el-icon><User /></el-icon>{{ t('nav.profile') }}
              </el-dropdown-item>
              <el-dropdown-item @click="router.push('/my-tasks')">
                <el-icon><List /></el-icon>{{ t('nav.myTasks') }}
              </el-dropdown-item>
              <el-dropdown-item divided @click="router.push('/admin/dashboard')">
                <el-icon><Setting /></el-icon>{{ t('nav.adminDemo') }}
              </el-dropdown-item>
              <el-dropdown-item divided @click="logout">
                <el-icon><SwitchButton /></el-icon>{{ t('action.logout') }}
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>
  </header>

  <MobileNavDrawer
    v-if="isMobile"
    :open="menuOpen"
    :items="drawerNavItems"
    :unread="unread"
    :is-logged-in="userStore.isLoggedIn"
    :user-name="localizePerson(userStore.displayName)"
    :avatar-text="userStore.avatarText"
    :role-label="memberLabel"
    @close="closeMenu()"
    @navigate="closeMenu()"
    @logout="handleDrawerLogout"
  />
</template>

<style scoped lang="scss">
/* 英文导航更长：1366px 下压缩间距与字号，保证不换行、不溢出 */
html[lang='en-US'] .nav-item {
  padding: 0 8px;
  font-size: var(--text-sm);
  letter-spacing: 0;
}

html[lang='en-US'] .nav-links {
  gap: 2px;
}

@media (max-width: 1440px) {
  .navbar-lang {
    transform: scale(0.92);
    transform-origin: right center;
  }
}

.user-navbar {
  position: sticky;
  top: 0;
  z-index: 100;
  height: var(--user-header-height);
  border-bottom: 1.5px solid #e3d2b4;
  background: rgba(255, 251, 240, 0.95);
  backdrop-filter: blur(12px);
  box-shadow: 0 4px 18px rgba(74, 45, 22, 0.08);
}
.navbar-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  max-width: var(--layout-max);
  height: 100%;
  margin: auto;
  padding: 0 var(--layout-gutter);
}
.navbar-brand { flex-shrink: 0; }
.nav-links { display: flex; align-items: center; gap: 4px; }
.nav-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 13px;
  border: 1.5px solid transparent;
  border-radius: 9px;
  color: var(--color-text-secondary);
  font-size: var(--text-base);
  font-weight: 600;
  white-space: nowrap;
  transition: color var(--transition-fast), background var(--transition-fast), border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.nav-item:hover { color: var(--color-primary-dark); background: var(--color-primary-soft); }
.nav-item.active {
  color: var(--color-primary-dark);
  background: var(--color-primary-soft);
  border-color: var(--color-primary);
  font-weight: 800;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.14);
  transform: rotate(-1deg);
}
.nav-actions { display: flex; align-items: center; gap: 14px; }
.publish-button { letter-spacing: 1px; }
.icon-button { color: var(--color-text-secondary); }
.icon-button:hover { color: var(--color-primary); background: var(--color-primary-soft); }
.notice-badge { display: inline-flex; }
.user-profile {
  display: flex;
  align-items: center;
  gap: 9px;
  min-height: var(--tap-min);
  padding: 4px 12px 4px 6px;
  border: 1.5px solid #e3d2b4;
  border-radius: 999px;
  background: #fbf4e6;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.user-profile:hover { border-color: var(--color-primary); box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.12); }
.user-info { display: grid; gap: 2px; }
.user-info strong { color: var(--color-text-primary); font-size: var(--text-sm); font-weight: var(--weight-semibold); }
.user-info small { color: var(--color-text-muted); font-size: 10px; }

/* ---------------- 移动端紧凑 Header（仅 isMobile 时渲染） ---------------- */
.mobile-header {
  position: sticky;
  top: 0;
  z-index: 110;
  padding-top: env(safe-area-inset-top);
  border-bottom: 1.5px solid #e3d2b4;
  background: rgba(255, 251, 240, 0.96);
  backdrop-filter: blur(12px);
  box-shadow: 0 4px 18px rgba(74, 45, 22, 0.1);
}
.mobile-header-inner {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 56px;
  padding: 6px 12px;
  box-sizing: border-box;
}
.mobile-menu-btn {
  flex: 0 0 44px;
  width: 44px;
  height: 44px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 2px solid #2a1b12;
  border-radius: 12px 14px 11px 15px / 14px 11px 15px 12px;
  background: #fffdf7;
  color: #2a1b12;
  box-shadow: 3px 3px 0 #2a1b12;
  cursor: pointer;
  touch-action: manipulation;
  -webkit-tap-highlight-color: transparent;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
}
.mobile-menu-btn:hover {
  background: #fbe9e2;
}
.mobile-menu-icon {
  display: block;
}
.mobile-menu-btn:active {
  transform: translate(2px, 2px);
  box-shadow: 1px 1px 0 #2a1b12;
}
.mobile-menu-btn:focus-visible {
  outline: 3px solid #2a1b12;
  outline-offset: 3px;
}
.mobile-brand {
  flex: 1 1 0;
  min-width: 0;
  min-height: 44px;
  display: flex;
  align-items: center;
  overflow: hidden;
  text-decoration: none;
}
.mobile-brand :deep(.logo-mark) {
  flex: 0 0 auto;
}
.mobile-brand :deep(.logo-text) {
  min-width: 0;
  overflow: hidden;
}
.mobile-brand :deep(.logo-text strong) {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #2a1b12;
  font-size: 17px;
  font-weight: 900;
  letter-spacing: 0.4px;
}
.mobile-header-actions {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  gap: 6px;
}
.mobile-lang-toggle {
  flex: 0 0 44px;
  width: 44px;
  height: 44px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 1.5px dashed #b99165;
  border-radius: 999px;
  background: #fbf4e6;
  color: #6b4f3a;
  font-family: var(--font-ui);
  font-size: 12px;
  font-weight: 800;
  line-height: 1;
  cursor: pointer;
  -webkit-tap-highlight-color: transparent;
  transition: background var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}
.mobile-lang-toggle:hover {
  background: #fbe9e2;
  border-color: #c0492a;
  color: #a53b24;
}
.mobile-lang-toggle:focus-visible {
  outline: 3px solid #2a1b12;
  outline-offset: 2px;
}
.mobile-user-btn {
  flex: 0 0 44px;
  width: 44px;
  height: 44px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1.5px solid #e0c9a4;
  border-radius: 999px;
  background: #fbf4e6;
  text-decoration: none;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.mobile-user-btn:hover {
  border-color: var(--color-primary);
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.14);
}
.mobile-user-btn:focus-visible {
  outline: 3px solid #2a1b12;
  outline-offset: 2px;
}
.mobile-login-link {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 44px;
  padding: 0 12px;
  border: 2px solid #2a1b12;
  border-radius: 10px;
  background: #c0492a;
  color: #fff8ec;
  box-shadow: 2px 2px 0 #2a1b12;
  font-size: 13px;
  font-weight: 800;
  text-decoration: none;
  white-space: nowrap;
}
.mobile-login-link:focus-visible {
  outline: 3px solid #2a1b12;
  outline-offset: 3px;
}

@media (max-width: 360px) {
  .mobile-header-inner {
    gap: 6px;
    padding: 6px 8px;
  }
  .mobile-header-actions {
    gap: 4px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .mobile-menu-btn,
  .mobile-lang-toggle,
  .mobile-user-btn {
    transition: none;
  }
}

.notice-panel { width: 300px; padding: 6px 0 8px; }
.notice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px 8px;
  border-bottom: 1px solid var(--color-border-soft);
}
.notice-head strong { color: var(--color-text-primary); font-size: var(--text-sm); }
.notice-head span { color: var(--color-primary); font-size: 10px; }
.notice-item {
  display: flex;
  gap: 9px;
  width: 100%;
  padding: 11px 16px;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: background var(--transition-fast);
}
.notice-item:hover { background: var(--color-bg-subtle); }
.notice-body { display: grid; gap: 4px; }
.notice-title { display: block; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.6; }
.notice-dot {
  width: 8px;
  height: 8px;
  margin-top: 6px;
  border-radius: 50%;
  background: var(--color-primary);
  flex-shrink: 0;
}
.notice-item small { color: var(--color-text-placeholder); font-size: 11px; }
.notice-empty { margin: 10px 14px; color: var(--color-text-placeholder); font-size: var(--text-xs); }
.notice-more {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  width: calc(100% - 24px);
  min-height: var(--tap-min);
  margin: 6px 12px 0;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-sm);
  color: var(--color-primary-dark);
  background: var(--color-bg-subtle);
  font-size: var(--text-xs);
  font-weight: 700;
  cursor: pointer;
}

@media (max-width: 1180px) {
  .navbar-inner { gap: 12px; }
  .nav-item { padding: 8px 9px; }
  .publish-button .btn-text { display: none; }
  .publish-button { padding: 8px 11px; }
  /* 英文品牌名与导航项更长：窄屏下隐藏副标题、收紧间距，避免 1024px 处导航栏横向溢出 */
  html[lang='en-US'] .navbar-brand :deep(.logo-text small) { display: none; }
  html[lang='en-US'] .nav-item { padding: 8px 6px; }
  html[lang='en-US'] .nav-actions { gap: 9px; }
}
@media (max-width: 900px) {
  .user-navbar { height: auto; }
  .navbar-inner { flex-wrap: wrap; padding: 12px var(--space-4); gap: 10px; }
  .nav-links { order: 3; width: 100%; overflow-x: auto; padding-bottom: 4px; }
  .nav-item { flex-shrink: 0; }
  .user-info { display: none; }
  .nav-actions { margin-left: auto; }
}
</style>
