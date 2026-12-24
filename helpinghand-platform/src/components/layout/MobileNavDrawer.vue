<script setup lang="ts">
import { nextTick, onBeforeUnmount, ref, watch, type Component } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ArrowRight, Close, Plus, SwitchButton, User, View } from '@element-plus/icons-vue'
import AppLogo from '../common/AppLogo.vue'
import LangSwitcher from '../common/LangSwitcher.vue'

interface MobileNavItem {
  titleKey: string
  path: string
  icon: Component
}

const props = withDefaults(defineProps<{
  open: boolean
  items: MobileNavItem[]
  unread?: number
  isLoggedIn?: boolean
  userName?: string
  avatarText?: string
  roleLabel?: string
}>(), {
  unread: 0,
  isLoggedIn: false,
  userName: '',
  avatarText: '',
  roleLabel: ''
})

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'navigate'): void
  (e: 'logout'): void
}>()

const route = useRoute()
const { t } = useI18n()

const panelRef = ref<HTMLElement | null>(null)
const closeButtonRef = ref<HTMLButtonElement | null>(null)

const FOCUSABLE_SELECTOR = [
  'a[href]',
  'button:not([disabled])',
  'input:not([disabled])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  '[tabindex]:not([tabindex="-1"])'
].join(', ')

let lockedScrollY = 0
let bodyLocked = false
let keydownBound = false

const isActive = (path: string) => route.path === path

function lockBodyScroll() {
  if (bodyLocked) return
  lockedScrollY = window.scrollY || window.pageYOffset || 0
  const body = document.body
  body.style.position = 'fixed'
  body.style.top = `-${lockedScrollY}px`
  body.style.left = '0'
  body.style.right = '0'
  body.style.width = '100%'
  body.style.overflow = 'hidden'
  bodyLocked = true
}

function unlockBodyScroll() {
  if (!bodyLocked) return
  const body = document.body
  body.style.position = ''
  body.style.top = ''
  body.style.left = ''
  body.style.right = ''
  body.style.width = ''
  body.style.overflow = ''
  bodyLocked = false
  window.scrollTo(0, lockedScrollY)
}

function getFocusableElements(): HTMLElement[] {
  if (!panelRef.value) return []
  return Array.from(panelRef.value.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR)).filter(
    (el) => el.getClientRects().length > 0 && !el.hasAttribute('disabled')
  )
}

function handleDocumentKeydown(event: KeyboardEvent) {
  if (!props.open) return

  if (event.key === 'Escape') {
    event.preventDefault()
    event.stopPropagation()
    emit('close')
    return
  }

  if (event.key !== 'Tab' || !panelRef.value) return
  const focusable = getFocusableElements()
  if (!focusable.length) {
    event.preventDefault()
    panelRef.value.focus()
    return
  }

  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  const active = document.activeElement as HTMLElement | null

  if (event.shiftKey) {
    if (active === first || !panelRef.value.contains(active)) {
      event.preventDefault()
      last.focus()
    }
  } else if (active === last || !panelRef.value.contains(active)) {
    event.preventDefault()
    first.focus()
  }
}

function bindKeydown() {
  if (keydownBound) return
  document.addEventListener('keydown', handleDocumentKeydown, true)
  keydownBound = true
}

function unbindKeydown() {
  if (!keydownBound) return
  document.removeEventListener('keydown', handleDocumentKeydown, true)
  keydownBound = false
}

function release() {
  unbindKeydown()
  unlockBodyScroll()
}

async function activate() {
  lockBodyScroll()
  bindKeydown()
  await nextTick()
  closeButtonRef.value?.focus()
}

watch(
  () => props.open,
  (open) => {
    if (open) void activate()
    else release()
  },
  { immediate: true }
)

onBeforeUnmount(release)

function onOverlayClick() {
  emit('close')
}

function onNavigate() {
  emit('navigate')
}
</script>

<template>
  <Teleport to="body">
    <Transition name="mnav">
      <div
        v-if="open"
        class="mnav-overlay"
        role="presentation"
        @click.self="onOverlayClick"
      >
        <aside
          id="mobile-nav-drawer"
          ref="panelRef"
          class="mnav-panel"
          role="dialog"
          aria-modal="true"
          aria-labelledby="mnav-title"
          tabindex="-1"
        >
          <span class="mnav-tape" aria-hidden="true"></span>

          <header class="mnav-head">
            <h2 id="mnav-title" class="sr-only">{{ t('nav.mobileMenuTitle') }}</h2>
            <AppLogo to="/home" size="md" :subtitle="false" class="mnav-brand" @click="onNavigate" />
            <button
              ref="closeButtonRef"
              type="button"
              class="mnav-close"
              :aria-label="t('nav.closeMenu')"
              @click="emit('close')"
            >
              <el-icon :size="20" aria-hidden="true"><Close /></el-icon>
            </button>
          </header>

          <div class="mnav-scroll">
            <p class="mnav-menu-label" aria-hidden="true">
              <span>✂</span><span>{{ t('nav.menu') }}</span><span class="mnav-dash">— — —</span>
            </p>

            <router-link
              to="/publish"
              class="mnav-cta btn-sticker"
              :class="{ 'is-active': isActive('/publish') }"
              :aria-current="isActive('/publish') ? 'page' : undefined"
              @click="onNavigate"
            >
              <el-icon aria-hidden="true"><Plus /></el-icon>
              <span>{{ t('action.publish') }}</span>
              <span v-if="isActive('/publish')" class="mnav-cta-current">{{ t('nav.currentPage') }}</span>
              <el-icon class="mnav-cta-arrow" aria-hidden="true"><ArrowRight /></el-icon>
            </router-link>

            <nav class="mnav-list" :aria-label="t('nav.mainNav')">
              <router-link
                v-for="item in items"
                :key="item.path"
                :to="item.path"
                class="mnav-item"
                :class="{ 'is-active': isActive(item.path) }"
                :aria-current="isActive(item.path) ? 'page' : undefined"
                @click="onNavigate"
              >
                <span class="mnav-icon" aria-hidden="true">
                  <el-icon :size="18"><component :is="item.icon" /></el-icon>
                </span>
                <span class="mnav-text">{{ t(item.titleKey) }}</span>
                <span
                  v-if="item.path === '/messages' && unread > 0"
                  class="mnav-badge"
                  :aria-label="t('nav.unreadCount', { n: unread })"
                >{{ unread > 99 ? '99+' : unread }}</span>
                <span v-if="isActive(item.path)" class="mnav-current" aria-hidden="true">
                  {{ t('nav.currentPage') }}
                </span>
              </router-link>
            </nav>

            <section class="mnav-section" aria-labelledby="mnav-language-title">
              <p id="mnav-language-title" class="mnav-section-title">{{ t('lang.label') }}</p>
              <LangSwitcher class="mnav-lang" />
            </section>

            <router-link to="/accessible/publish" class="mnav-a11y" @click="onNavigate">
              <span class="mnav-a11y-icon" aria-hidden="true">
                <el-icon :size="20"><View /></el-icon>
              </span>
              <span class="mnav-a11y-copy">
                <strong>{{ t('nav.accessibleEntry') }}</strong>
                <small>{{ t('nav.accessibleEntryHint') }}</small>
              </span>
              <span class="mnav-a11y-arrow" aria-hidden="true">→</span>
            </router-link>

            <section class="mnav-section mnav-account" aria-labelledby="mnav-account-title">
              <p id="mnav-account-title" class="mnav-section-title">{{ t('nav.account') }}</p>

              <template v-if="isLoggedIn">
                <div class="mnav-user-card">
                  <el-avatar :size="42" class="mnav-avatar" aria-hidden="true">{{ avatarText }}</el-avatar>
                  <span class="mnav-user-copy">
                    <strong>{{ userName }}</strong>
                    <small>{{ roleLabel }}</small>
                  </span>
                  <router-link
                    to="/profile"
                    class="mnav-profile-link"
                    :aria-label="t('nav.profile')"
                    @click="onNavigate"
                  >
                    <el-icon aria-hidden="true"><User /></el-icon>
                  </router-link>
                </div>
                <button type="button" class="mnav-logout" @click="emit('logout')">
                  <el-icon aria-hidden="true"><SwitchButton /></el-icon>
                  <span>{{ t('action.logout') }}</span>
                </button>
              </template>

              <router-link v-else to="/login" class="mnav-login" @click="onNavigate">
                {{ t('action.login') }}
              </router-link>
            </section>
          </div>
        </aside>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped lang="scss">
.mnav-overlay {
  position: fixed;
  inset: 0;
  z-index: 2200;
  display: flex;
  justify-content: flex-start;
  background: rgba(42, 27, 18, 0.52);
  backdrop-filter: blur(2px);
  touch-action: none;
}

.mnav-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  width: min(82vw, 320px);
  max-width: 100%;
  height: 100vh;
  height: 100dvh;
  max-height: 100dvh;
  overflow: hidden;
  background:
    repeating-linear-gradient(0deg, rgba(122, 84, 48, 0.045) 0 2px, transparent 2px 6px),
    radial-gradient(circle at 88% 12%, rgba(232, 168, 56, 0.14), transparent 34%),
    linear-gradient(172deg, #fffaf0 0%, #f7ead3 58%, #efdcbe 100%);
  border-right: 2px solid #2a1b12;
  box-shadow: 10px 0 34px rgba(42, 27, 18, 0.34);
  color: #2a1b12;
  touch-action: pan-y;
  outline: none;
}

.mnav-tape {
  position: absolute;
  top: -7px;
  left: 46px;
  z-index: 2;
  width: 82px;
  height: 20px;
  background: repeating-linear-gradient(45deg, rgba(232, 168, 56, 0.78) 0 5px, rgba(232, 168, 56, 0.38) 5px 10px);
  border-left: 1px dashed rgba(122, 74, 32, 0.32);
  border-right: 1px dashed rgba(122, 74, 32, 0.32);
  box-shadow: 0 3px 7px rgba(74, 45, 22, 0.16);
  transform: rotate(-3deg);
  pointer-events: none;
}

.mnav-head {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex: 0 0 auto;
  padding: calc(16px + env(safe-area-inset-top)) 14px 13px 18px;
  border-bottom: 1.5px dashed #d8c39e;
  background: rgba(255, 248, 236, 0.9);
}

.mnav-brand {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-decoration: none;
}
.mnav-brand :deep(.logo-text) {
  min-width: 0;
  overflow: hidden;
}
.mnav-brand :deep(.logo-text strong) {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #2a1b12;
  font-size: 19px;
  font-weight: 900;
  letter-spacing: 0.5px;
}

.mnav-close {
  flex: 0 0 44px;
  width: 44px;
  height: 44px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 2px solid #2a1b12;
  border-radius: 12px 14px 11px 15px / 14px 11px 15px 12px;
  background: #fbf3e2;
  color: #2a1b12;
  box-shadow: 3px 3px 0 rgba(42, 27, 18, 0.7);
  cursor: pointer;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
}
.mnav-close:hover {
  background: #fbe9e2;
  transform: rotate(-2deg);
}
.mnav-close:active {
  transform: translate(2px, 2px);
  box-shadow: 1px 1px 0 rgba(42, 27, 18, 0.7);
}
.mnav-close:focus-visible {
  outline: 3px solid #2a1b12;
  outline-offset: 3px;
}

.mnav-scroll {
  position: relative;
  z-index: 1;
  flex: 1 1 auto;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  -webkit-overflow-scrolling: touch;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 14px 15px calc(24px + env(safe-area-inset-bottom));
  scrollbar-width: thin;
}

.mnav-menu-label {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0 2px;
  color: #7d603f;
  font-family: var(--font-data);
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 1.5px;
  text-transform: uppercase;
}
.mnav-menu-label > span:first-child {
  color: #b8432a;
  font-size: 14px;
  line-height: 1;
}
.mnav-dash {
  margin-left: auto;
  color: #c9a876;
  letter-spacing: 0;
}

.mnav-cta {
  width: 100%;
  min-height: 52px;
  padding: 11px 14px;
  justify-content: center;
  gap: 8px;
  border-radius: 12px 17px 11px 19px / 17px 11px 19px 12px;
  color: #fff8ec;
  font-size: 15px;
  font-weight: 900;
  letter-spacing: 1px;
  text-decoration: none;
  box-sizing: border-box;
}
.mnav-cta:hover {
  color: #fff8ec;
}
.mnav-cta.is-active {
  box-shadow: 2px 2px 0 #2a1b12;
  transform: rotate(0deg) translateY(1px);
}
.mnav-cta-current {
  margin-left: 2px;
  padding: 1px 6px;
  border: 1.5px solid #fff8ec;
  border-radius: 5px;
  background: rgba(42, 27, 18, 0.22);
  font-family: var(--font-stamp);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.5px;
  transform: rotate(-3deg);
  white-space: nowrap;
}
.mnav-cta-arrow {
  font-size: 15px;
}

.mnav-list {
  display: grid;
  gap: 7px;
}

.mnav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 11px;
  min-height: 48px;
  padding: 8px 11px;
  border: 1.5px solid transparent;
  border-radius: 12px;
  color: #4a3423;
  font-size: 15px;
  font-weight: 800;
  line-height: 1.35;
  text-decoration: none;
  box-sizing: border-box;
  transition: background var(--transition-fast), border-color var(--transition-fast), transform var(--transition-fast), box-shadow var(--transition-fast);
}
.mnav-item:hover {
  background: #f7e8cf;
  border-color: #d8bd93;
  border-style: dashed;
}
.mnav-item:focus-visible {
  outline: 3px solid #2a1b12;
  outline-offset: 2px;
}
.mnav-item.is-active {
  background: linear-gradient(170deg, #fff8ec 0%, #fbe4d5 100%);
  border-color: #c0492a;
  border-style: dashed;
  color: #7c2f1a;
  box-shadow: 3px 3px 0 rgba(42, 27, 18, 0.18);
  transform: rotate(-0.5deg);
}
.mnav-item.is-active::before {
  content: '';
  position: absolute;
  top: -5px;
  left: 34px;
  width: 32px;
  height: 8px;
  background: repeating-linear-gradient(45deg, rgba(232, 168, 56, 0.85) 0 3px, rgba(232, 168, 56, 0.4) 3px 6px);
  transform: rotate(-3deg);
  pointer-events: none;
}

.mnav-icon {
  flex: 0 0 36px;
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border: 1.5px solid #d9c29d;
  border-radius: 11px;
  background: #fbf1de;
  color: #6b4f3a;
  transition: background var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}
.mnav-item.is-active .mnav-icon {
  background: #c0492a;
  border-color: #2a1b12;
  color: #fff8ec;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.55);
}

.mnav-text {
  flex: 1 1 auto;
  min-width: 0;
  overflow-wrap: anywhere;
}

.mnav-badge {
  flex: 0 0 auto;
  min-width: 20px;
  padding: 1px 6px;
  border: 1.5px solid #2a1b12;
  border-radius: 999px;
  background: #e8a838;
  color: #2a1b12;
  font-family: var(--font-data);
  font-size: 11px;
  font-weight: 800;
  line-height: 1.5;
  text-align: center;
}

.mnav-current {
  flex: 0 0 auto;
  padding: 2px 6px;
  border: 1.5px solid #b8432a;
  border-radius: 5px;
  background: #fffdf7;
  color: #a53b24;
  font-family: var(--font-stamp);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.5px;
  line-height: 1.35;
  white-space: nowrap;
  transform: rotate(-3deg);
}

.mnav-section {
  padding: 12px;
  border: 1.5px dashed #d8c39e;
  border-radius: 13px;
  background: rgba(253, 246, 231, 0.82);
}
.mnav-section-title {
  margin: 0 0 9px;
  color: #7d603f;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 1px;
}
.mnav-lang {
  display: flex;
  width: 100%;
}
.mnav-lang :deep(.lang-switcher__hint) {
  display: none;
}
.mnav-lang :deep(.lang-switcher__group) {
  display: flex;
  width: 100%;
  padding: 3px;
  border-style: solid;
  border-color: #d8bd93;
  border-radius: 12px;
  background: #fffdf7;
  box-sizing: border-box;
}
.mnav-lang :deep(.lang-switcher__btn) {
  flex: 1 1 0;
  min-width: 0;
  min-height: 44px;
  border-radius: 9px;
  font-size: 14px;
  font-weight: 800;
}
.mnav-lang :deep(.lang-switcher__btn.is-active) {
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.32);
}

.mnav-a11y {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 58px;
  padding: 10px 12px;
  border: 2.5px solid #1b1410;
  border-radius: 13px;
  background: #1b1410;
  color: #fff8ec;
  text-decoration: none;
  box-shadow: 3px 3px 0 #c0492a;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
}
.mnav-a11y:hover {
  background: #2a1b12;
  transform: translateY(-1px);
  box-shadow: 4px 4px 0 #c0492a;
}
.mnav-a11y:focus-visible {
  outline: 4px solid #ffd76a;
  outline-offset: 3px;
}
.mnav-a11y-icon {
  flex: 0 0 38px;
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border: 2px solid #fff8ec;
  border-radius: 10px;
  background: #ffd76a;
  color: #1b1410;
}
.mnav-a11y-copy {
  flex: 1 1 auto;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.mnav-a11y-copy strong {
  color: #fff8ec;
  font-size: 14px;
  font-weight: 900;
  line-height: 1.35;
}
.mnav-a11y-copy small {
  color: #f4e4c9;
  font-size: 11px;
  font-weight: 600;
  line-height: 1.45;
}
.mnav-a11y-arrow {
  flex: 0 0 auto;
  color: #ffd76a;
  font-size: 18px;
  font-weight: 900;
}

.mnav-user-card {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}
.mnav-avatar {
  flex: 0 0 42px;
  border: 1.5px solid #2a1b12;
  background: #f6d9c9;
  color: #7c2f1a;
  font-size: 16px;
  font-weight: 800;
}
.mnav-user-copy {
  flex: 1 1 auto;
  min-width: 0;
  display: grid;
  gap: 2px;
}
.mnav-user-copy strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #2a1b12;
  font-size: 14px;
  font-weight: 800;
}
.mnav-user-copy small {
  color: #7d603f;
  font-size: 11px;
  font-weight: 600;
}
.mnav-profile-link {
  flex: 0 0 44px;
  width: 44px;
  height: 44px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1.5px solid #d8bd93;
  border-radius: 11px;
  background: #fffdf7;
  color: #6b4f3a;
}
.mnav-profile-link:hover {
  border-color: #c0492a;
  color: #c0492a;
  background: #fbe9e2;
}
.mnav-logout,
.mnav-login {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  width: 100%;
  min-height: 44px;
  margin-top: 10px;
  padding: 8px 12px;
  border: 1.5px dashed #b8432a;
  border-radius: 10px;
  background: #fff8ec;
  color: #a53b24;
  font-family: inherit;
  font-size: 13px;
  font-weight: 800;
  text-decoration: none;
  cursor: pointer;
  box-sizing: border-box;
}
.mnav-logout:hover,
.mnav-login:hover {
  background: #fbe9e2;
}
.mnav-login {
  margin-top: 0;
  border-style: solid;
  border-color: #2a1b12;
  background: #c0492a;
  color: #fff8ec;
  box-shadow: 3px 3px 0 #2a1b12;
}
.mnav-login:hover {
  background: #a8441f;
  color: #fff8ec;
}

/* 进出场：遮罩淡入 + 面板从左滑入，320ms 自然缓动 */
.mnav-enter-active,
.mnav-leave-active {
  transition: opacity 0.3s ease;
}
.mnav-enter-from,
.mnav-leave-to {
  opacity: 0;
}
.mnav-enter-active .mnav-panel,
.mnav-leave-active .mnav-panel {
  transition: transform 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}
.mnav-enter-from .mnav-panel,
.mnav-leave-to .mnav-panel {
  transform: translateX(-105%);
}

@media (max-height: 600px) {
  .mnav-scroll {
    gap: 10px;
  }
  .mnav-item {
    min-height: 44px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .mnav-enter-active,
  .mnav-leave-active,
  .mnav-enter-active .mnav-panel,
  .mnav-leave-active .mnav-panel {
    transition: none;
  }
  .mnav-enter-from,
  .mnav-leave-to {
    opacity: 1;
  }
  .mnav-enter-from .mnav-panel,
  .mnav-leave-to .mnav-panel {
    transform: none;
  }
  .mnav-close,
  .mnav-item,
  .mnav-a11y {
    transition: none;
  }
  .mnav-close:hover,
  .mnav-a11y:hover {
    transform: none;
  }
}
</style>