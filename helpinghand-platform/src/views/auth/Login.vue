<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
import {
  ArrowRight,
  Lock,
  User,
  UserFilled,
  Postcard,
  Iphone,
  Location,
  View,
  Hide,
  Close,
  WarningFilled
} from '@element-plus/icons-vue'
import { useUserStore } from '../../stores/user'
import { login as loginApi, register as registerApi } from '../../api/auth'
import { fetchOverview } from '../../api/overview'
import LangSwitcher from '../../components/common/LangSwitcher.vue'
import AccessibleEntryLink from '../../components/accessible/AccessibleEntryLink.vue'
import { currentLocale, translate } from '../../i18n'
import { sanitizeRedirect } from '../../utils/redirect'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const { t } = useI18n()

/** 中文拼贴用「搭」字做印章，英文用 HH 缩写，宽度基本一致，不会撑破贴纸 */
const logoMark = computed(() => (currentLocale.value === 'zh-CN' ? '搭' : 'HH'))

/* ===================== 海报数据：来自后端 /api/overview 实时统计 ===================== */
const live = reactive({
  recruiting: '—',
  responseMinutes: '—',
  userCount: '—',
  nearest: '—'
})

function formatDistance(km: number | null | undefined) {
  if (km === null || km === undefined || Number.isNaN(km)) return '—'
  return km < 1 ? `${Math.round(km * 1000)}m` : `${km}km`
}

onMounted(() => {
  fetchOverview()
    .then((data) => {
      if (data.summary) {
        live.recruiting = String(data.summary.recruitingCount)
        live.userCount = String(data.summary.userCount)
      }
      if (data.avgResponseMinutes) live.responseMinutes = String(data.avgResponseMinutes)
      live.nearest = formatDistance(data.nearestDistanceKm)
    })
    .catch(() => {
      // 后端未启动时保留占位符，不阻塞登录
    })
})

/* ===================== 拼贴装饰文案：随语言切换 ===================== */
interface TicketItem {
  icon: string
  title: string
  tag: string
  meta: string
}
interface PolaroidItem {
  initial: string
  name: string
  distance: string
  state: 'ok' | 'busy'
  stateText: string
}
interface FlowItem {
  chip: string
  title: string
  desc: string
}

const tickets = computed(() => tList<TicketItem>('auth.tickets'))
const polaroids = computed(() => tList<PolaroidItem>('auth.polaroids'))
const streets = computed(() => tList<string>('auth.streets'))
const nodeInitials = computed(() => tList<string>('auth.nodeInitials'))
const flowSteps = computed(() => tList<FlowItem>('auth.flow'))
const radarLabels = computed(() => tList<string>('auth.radarLabels'))
const ticketPapers = ['t1', 't2', 't3', 't4', 't5']
const ticketTags = ['tag-mustard', 'tag-brick', 'tag-olive', 'tag-kraft', 'tag-terra']
const photoClasses = ['photo-1', 'photo-2', 'photo-3']
const polaroidClasses = ['p1', 'p2', 'p3']

/* ===================== 登录 / 注册弹窗开关（居中悬浮卡片） ===================== */
const modalOpen = ref(false)
/** 弹窗模式：登录 或 注册 */
const modalMode = ref<'login' | 'register'>('login')
const modalCardRef = ref<HTMLElement | null>(null)
/** 错误提示区：出错后移入焦点，便于键盘/读屏用户立即复查 */
const errorBoxRef = ref<HTMLElement | null>(null)
/** 打开弹窗前的焦点元素（即「登录」入口按钮），关闭后归还焦点 */
let lastFocusedElement: HTMLElement | null = null

function openModal(mode: 'login' | 'register' = 'login') {
  lastFocusedElement = (document.activeElement as HTMLElement | null) ?? null
  modalMode.value = mode
  errorState.key = ''
  errorState.text = ''
  clearRegErrors()
  loading.value = false
  showPassword.value = false
  showRegisterPassword.value = false
  modalOpen.value = true
}

function closeModal() {
  modalOpen.value = false
}

/** 在登录 / 注册两种模式间切换，保持焦点在弹窗内 */
async function switchMode(mode: 'login' | 'register') {
  if (loading.value || modalMode.value === mode) return
  modalMode.value = mode
  errorState.key = ''
  errorState.text = ''
  clearRegErrors()
  await nextTick()
  focusFirstElement()
}

function handleModalSubmit() {
  if (modalMode.value === 'login') {
    void handleLogin()
  } else {
    void handleRegister()
  }
}

/* ===================== 登录表单：字段 / 校验 / 提交逻辑保持不变 ===================== */
const form = reactive({ username: 'demo', password: '123456' })
const showPassword = ref(false)
const loading = ref(false)
/** 错误提示：本地校验存 key（随语言切换重新翻译），后端返回存原文（UGC / 已本地化的提示） */
const errorState = reactive({ key: '', text: '' })
const formError = computed(() => (errorState.key ? t(errorState.key) : errorState.text))
const passwordType = computed(() => (showPassword.value ? 'text' : 'password'))

function fillDemo() {
  form.username = 'demo'
  form.password = '123456'
  errorState.key = ''
  errorState.text = ''
  ElMessage.success(t('auth.filledDemo'))
}

function clearError() {
  if (errorState.key || errorState.text) {
    errorState.key = ''
    errorState.text = ''
  }
}

async function handleLogin() {
  // 提交中禁止重复提交
  if (loading.value) return
  if (!form.username.trim() || !form.password.trim()) {
    errorState.key = 'auth.errorEmpty'
    errorState.text = ''
    await focusErrorBox()
    return
  }
  errorState.key = ''
  errorState.text = ''
  loading.value = true
  try {
    const result = await loginApi({
      account: form.username.trim(),
      password: form.password
    })
    userStore.setSession(result)
    ElMessage.success(t('auth.success', { name: result.nickname }))
    // 登录成功后按原有逻辑处理：优先回跳来源页（仅允许站内地址），其次管理员端，最后首页
    const redirect = sanitizeRedirect(route.query.redirect)
    const target = redirect || (result.role === 'admin' ? '/admin/dashboard' : '/home')
    modalOpen.value = false
    await router.replace(target)
  } catch (error) {
    errorState.key = ''
    errorState.text = error instanceof Error ? error.message : t('auth.failed')
    await focusErrorBox()
  } finally {
    loading.value = false
  }
}

/** 错误汇总可聚焦：出错后把焦点移到 role=alert 的错误框（可 Tab 回到输入框修正） */
async function focusErrorBox() {
  await nextTick()
  errorBoxRef.value?.focus()
}

/* ===================== 注册表单：字段 / 校验 / 提交（注册成功后自动登录） ===================== */
const registerForm = reactive({ name: '', account: '', password: '', confirm: '', phone: '', community: '' })
const showRegisterPassword = ref(false)
const registerPasswordType = computed(() => (showRegisterPassword.value ? 'text' : 'password'))
/** 字段级错误：存 i18n key，随语言切换重新翻译 */
const regErrors = reactive<Record<string, string>>({})
const REG_FIELD_ORDER = ['name', 'account', 'password', 'confirm', 'phone'] as const
const REG_FIELD_IDS: Record<string, string> = {
  name: 'register-name',
  account: 'register-account',
  password: 'register-password',
  confirm: 'register-confirm',
  phone: 'register-phone'
}

function clearRegErrors() {
  Object.keys(regErrors).forEach((key) => delete regErrors[key])
}

function clearRegError(field: string) {
  if (regErrors[field]) delete regErrors[field]
  clearError()
}

function validateRegister(): boolean {
  clearRegErrors()
  const name = registerForm.name.trim()
  const account = registerForm.account.trim()
  const phone = registerForm.phone.trim()
  if (!name) regErrors.name = 'auth.errorNameRequired'
  else if (name.length < 2 || name.length > 20) regErrors.name = 'auth.errorNameLength'
  if (!account) regErrors.account = 'auth.errorAccountRequired'
  else if (!/^[A-Za-z0-9_]{3,20}$/.test(account)) regErrors.account = 'auth.errorAccountFormat'
  if (!registerForm.password) regErrors.password = 'auth.errorPasswordRequired'
  else if (registerForm.password.length < 6 || registerForm.password.length > 20) regErrors.password = 'auth.errorPasswordLength'
  if (!registerForm.confirm) regErrors.confirm = 'auth.errorConfirmRequired'
  else if (registerForm.confirm !== registerForm.password) regErrors.confirm = 'auth.errorPasswordMismatch'
  if (phone && !/^1[3-9]\d{9}$/.test(phone)) regErrors.phone = 'auth.errorPhoneFormat'
  return Object.keys(regErrors).length === 0
}

async function focusFirstInvalidField() {
  await nextTick()
  const first = REG_FIELD_ORDER.find((field) => regErrors[field])
  if (first) document.getElementById(REG_FIELD_IDS[first])?.focus()
}

/** 从接口错误里取「当前语言」的提示：优先 messageKey 前端映射，其次后端已本地化的 message */
function resolveRegisterError(error: unknown, fallbackKey: string): string {
  const err = error as {
    messageKey?: string
    message?: string
    response?: { data?: { message?: string; messageKey?: string } }
  } | null
  const key = err?.messageKey || err?.response?.data?.messageKey
  if (key) {
    const text = translate(key)
    if (text && text !== key) return text
  }
  const backendMessage = err?.response?.data?.message
  if (backendMessage) return backendMessage
  if (err?.message && !/status code/i.test(err.message)) return err.message
  return t(fallbackKey)
}

function backendErrorKey(error: unknown): string {
  const err = error as { messageKey?: string; response?: { data?: { messageKey?: string } } } | null
  return err?.messageKey || err?.response?.data?.messageKey || ''
}

/** 后端业务错误码 → 注册表单字段级提示（字段名 + 前端 i18n key） */
const BACKEND_FIELD_ERRORS: Record<string, { field: string; key: string }> = {
  'user.accountExists': { field: 'account', key: 'auth.errorAccountExists' },
  'user.accountInvalid': { field: 'account', key: 'auth.errorAccountFormat' },
  'user.accountRequired': { field: 'account', key: 'auth.errorAccountRequired' },
  'user.passwordLength': { field: 'password', key: 'auth.errorPasswordLength' },
  'user.passwordRequired': { field: 'password', key: 'auth.errorPasswordRequired' },
  'user.nameLength': { field: 'name', key: 'auth.errorNameLength' },
  'user.phoneInvalid': { field: 'phone', key: 'auth.errorPhoneFormat' }
}

function mapBackendFieldError(code: string): { field: string; key: string } | null {
  return BACKEND_FIELD_ERRORS[code] ?? null
}

async function handleRegister() {
  if (loading.value) return
  errorState.key = ''
  errorState.text = ''
  if (!validateRegister()) {
    await focusFirstInvalidField()
    return
  }
  const account = registerForm.account.trim()
  const password = registerForm.password
  loading.value = true
  try {
    await registerApi({
      account,
      password,
      name: registerForm.name.trim(),
      phone: registerForm.phone.trim() || undefined,
      community: registerForm.community.trim() || undefined
    })
  } catch (error) {
    // 后端校验错误映射到对应字段（中英双语由前端 key 决定，随界面语言切换）
    const mapped = mapBackendFieldError(backendErrorKey(error))
    if (mapped) {
      regErrors[mapped.field] = mapped.key
      await focusFirstInvalidField()
    } else {
      errorState.key = ''
      errorState.text = resolveRegisterError(error, 'auth.errorRegisterFailed')
      await focusErrorBox()
    }
    loading.value = false
    return
  }
  // 注册成功：用新账号自动登录，直接进入平台
  try {
    const result = await loginApi({ account, password })
    userStore.setSession(result)
    ElMessage.success(t('auth.registerSuccessWelcome', { name: result.nickname }))
    const redirect = sanitizeRedirect(route.query.redirect)
    modalOpen.value = false
    await router.replace(redirect || '/home')
  } catch {
    // 自动登录失败（极少见）：切回登录表单并预填账号，引导手动登录
    modalMode.value = 'login'
    form.username = account
    form.password = ''
    ElMessage.success(t('auth.registerSuccess'))
  } finally {
    loading.value = false
  }
}

/* ===================== 滚动锁定（含滚动条宽度补偿，避免布局抖动） ===================== */
let savedBodyOverflow = ''
let savedBodyPaddingRight = ''

function lockBodyScroll() {
  const body = document.body
  const scrollbarWidth = window.innerWidth - document.documentElement.clientWidth
  savedBodyOverflow = body.style.overflow
  savedBodyPaddingRight = body.style.paddingRight
  body.style.overflow = 'hidden'
  if (scrollbarWidth > 0) {
    body.style.paddingRight = `${scrollbarWidth}px`
  }
}

function unlockBodyScroll() {
  document.body.style.overflow = savedBodyOverflow
  document.body.style.paddingRight = savedBodyPaddingRight
}

/* ===================== 焦点陷阱：Tab 循环限定在弹窗卡片内 ===================== */
const FOCUSABLE_SELECTOR =
  'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'

function getFocusableElements(): HTMLElement[] {
  if (!modalCardRef.value) return []
  return Array.from(modalCardRef.value.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR)).filter(
    (el) => el.offsetParent !== null || el === document.activeElement
  )
}

function handleDocumentKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    event.preventDefault()
    closeModal()
    return
  }
  if (event.key !== 'Tab' || !modalCardRef.value) return

  const focusable = getFocusableElements()
  if (focusable.length === 0) return
  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  const active = document.activeElement as HTMLElement | null

  if (event.shiftKey) {
    if (active === first || !modalCardRef.value.contains(active)) {
      event.preventDefault()
      last.focus()
    }
  } else if (active === last || !modalCardRef.value.contains(active)) {
    event.preventDefault()
    first.focus()
  }
}

function focusFirstElement() {
  if (!modalCardRef.value) return
  // 优先聚焦账号输入框，其次卡片内第一个可交互元素
  const input = modalCardRef.value.querySelector<HTMLInputElement>('input')
  const fallback = modalCardRef.value.querySelector<HTMLElement>('button, [tabindex]')
  ;(input ?? fallback)?.focus()
}

/* 打开：记录焦点、锁滚动、监听键盘、移动焦点；关闭：还原 */
watch(modalOpen, async (open) => {
  if (open) {
    lockBodyScroll()
    document.addEventListener('keydown', handleDocumentKeydown, true)
    await nextTick()
    focusFirstElement()
  } else {
    document.removeEventListener('keydown', handleDocumentKeydown, true)
    unlockBodyScroll()
  }
})

/* 关闭动画结束后：清理临时状态并把焦点还给「登录」入口按钮 */
function handleAfterLeave() {
  errorState.key = ''
  errorState.text = ''
  loading.value = false
  showPassword.value = false
  showRegisterPassword.value = false
  modalMode.value = 'login'
  clearRegErrors()
  registerForm.name = ''
  registerForm.account = ''
  registerForm.password = ''
  registerForm.confirm = ''
  registerForm.phone = ''
  registerForm.community = ''

  const target = lastFocusedElement
  if (target && document.contains(target) && typeof target.focus === 'function') {
    target.focus()
  }
  lastFocusedElement = null
}

onBeforeUnmount(() => {
  document.removeEventListener('keydown', handleDocumentKeydown, true)
  unlockBodyScroll()
})
</script>

<template>
  <main class="login-page" :aria-label="t('auth.pageTitle')">
    <!-- 跳过拼贴装饰，键盘 / 屏幕阅读器可直达视障人士发布悬赏入口 -->
    <a class="skip-link" href="#accessible-entry">{{ t('accessible.skipToEntry') }}</a>
    <!-- 页面唯一 h1：视觉上由拼贴海报标题呈现，语义上提供可读的页面主标题 -->
    <h1 class="sr-only">{{ t('auth.h1') }}</h1>

    <!-- 手机端紧凑顶部栏：只保留品牌与语言切换；桌面端不渲染 -->
    <header class="login-mobile-header">
      <div class="lmh-brand">
        <span class="lmh-logo" aria-hidden="true">{{ logoMark }}</span>
        <strong class="lmh-name">{{ t('common.appName') }}</strong>
      </div>
      <LangSwitcher class="lmh-lang" />
    </header>
    <!-- ============ 暖调基底：奶油纸 / 牛皮纸渐变 + 暖网格 + 噪点 + 咖啡渍 + 暗角 ============ -->
    <div class="bg-warm" aria-hidden="true"></div>
    <div class="bg-grid-warm" aria-hidden="true"></div>
    <div class="bg-noise-warm" aria-hidden="true"></div>
    <div class="bg-coffee" aria-hidden="true">
      <span class="stain s1"></span>
      <span class="stain s2"></span>
      <span class="stain s3"></span>
    </div>
    <div class="bg-vignette-warm" aria-hidden="true"></div>

    <!-- ============ 拼贴装饰层（桌面端展示，纯装饰不响应交互） ============ -->
    <div class="collage" aria-hidden="true">
      <!-- 叙事虚线：任务工单 → 地图匹配 → 邻居拍立得 -->
      <svg class="narr-paths" viewBox="0 0 100 100" preserveAspectRatio="none">
        <path class="np np-1" d="M15 90 C 28 72, 38 44, 76 24" />
        <path class="np np-2" d="M84 34 C 96 52, 95 68, 88 82" />
        <path class="np np-3" d="M22 94 C 46 100, 68 97, 86 91" />
      </svg>
      <span class="narr-arrow na1">➜</span>
      <span class="narr-arrow na2">➜</span>
      <span class="dist-label dl1">80m</span>
      <span class="dist-label dl2">120m</span>
      <span class="dist-label dl3">260m</span>
      <span class="narr-pin npin1"></span>
      <span class="narr-pin npin2"></span>
      <span class="narr-pin npin3"></span>

      <!-- 左上：撕边剪报主标题（两行海报式 + 胶带 / 回形针 / 邮戳 / 网点） -->
      <section class="paper-title">
        <span class="tape tape-title"></span>
        <span class="paperclip paperclip-title"></span>
        <span class="slogan-pin"></span>
        <div class="paper-brand">
          <span class="paper-logo">{{ logoMark }}</span>
          <span class="paper-brand-text">{{ t('auth.brandLine') }}</span>
          <span class="paper-en">{{ t('auth.brandEn') }}</span>
        </div>
        <div class="slogan" aria-hidden="true">
          <span class="slogan-line slogan-1">{{ t('auth.slogan1') }}</span>
          <span class="slogan-line slogan-2"><em>{{ t('auth.slogan2') }}</em></span>
        </div>
        <div class="slogan-sub">
          <span class="sub-tag">{{ t('auth.subTag1') }}</span>
          <span class="sub-tag sub-tag-2">{{ t('auth.subTag2') }}</span>
        </div>
        <div class="postmark"><span>{{ t('auth.postmark1') }}<br />{{ t('auth.postmark2') }}</span></div>
        <div class="halftone"><span>{{ t('auth.halftone1') }}<br />{{ t('auth.halftone2') }}</span></div>
      </section>

      <!-- 左下：5 张错位叠放的任务工单纸片 -->
      <div class="tickets">
        <article
          v-for="(ticket, index) in tickets"
          :key="`ticket-${index}`"
          class="ticket"
          :class="ticketPapers[index]"
        >
          <span class="tape tape-ticket"></span>
          <div class="ticket-head">
            <strong><span class="ticket-ico">{{ ticket.icon }}</span>{{ ticket.title }}</strong>
            <span class="ticket-tag" :class="ticketTags[index]">{{ ticket.tag }}</span>
          </div>
          <p class="ticket-meta"><i class="loc-dot"></i>{{ ticket.meta }}</p>
        </article>
      </div>

      <!-- 右上：倾斜撕边街道地图碎片（街道名 / 多节点 / 雷达圈 / 匹配虚线） -->
      <section class="map-fragment">
        <span class="tape tape-map"></span>
        <div class="map-paper">
          <div class="map-grid"></div>
          <div class="map-block b1"></div>
          <div class="map-block b2"></div>
          <div class="map-block b3"></div>
          <div class="map-block b4"></div>
          <div class="map-road road-h"></div>
          <div class="map-road road-v"></div>
          <span class="street-name sn1">{{ streets[0] }}</span>
          <span class="street-name sn2">{{ streets[1] }}</span>
          <span class="street-name sn3">{{ streets[2] }}</span>
          <svg class="map-links" viewBox="0 0 400 300" preserveAspectRatio="none">
            <path d="M200 150 L118 86" />
            <path d="M200 150 L292 96" />
            <path d="M200 150 L128 224" />
            <path d="M200 150 L286 214" />
            <path d="M200 150 L170 70" />
            <path d="M200 150 L320 160" />
          </svg>
          <div class="radar-ring ring-100"></div>
          <div class="radar-ring ring-300"></div>
          <div class="radar-ring ring-1km"></div>
          <span class="radar-label l100">{{ radarLabels[0] }}</span>
          <span class="radar-label l300">{{ radarLabels[1] }}</span>
          <span class="radar-label l1km">{{ radarLabels[2] }}</span>
          <div class="map-pin"><span></span></div>
          <div class="map-node n1">{{ nodeInitials[0] }}</div>
          <div class="map-node n2">{{ nodeInitials[1] }}</div>
          <div class="map-node n3">{{ nodeInitials[2] }}</div>
          <div class="map-node n4">{{ nodeInitials[3] }}</div>
          <div class="map-node n5">{{ nodeInitials[4] }}</div>
          <div class="map-node n6">{{ nodeInitials[5] }}</div>
          <span class="map-match-tag">{{ t('auth.matchTag') }}</span>
        </div>
      </section>

      <!-- 右下：3 张拍立得邻居卡片 -->
      <div
        v-for="(item, index) in polaroids"
        :key="`polaroid-${index}`"
        class="polaroid"
        :class="polaroidClasses[index]"
      >
        <div class="polaroid-photo" :class="photoClasses[index]">{{ item.initial }}</div>
        <div class="polaroid-caption">
          <strong>{{ item.name }}</strong>
          <span class="polaroid-meta">
            {{ item.distance }} · <b :class="item.state">{{ item.stateText }}</b>
          </span>
        </div>
      </div>

      <!-- 边缘填充：便利贴 / 印章 / 条形码票根 / 胶带 / 坐标十字 / 手绘箭头 -->
      <div class="sticky-note note-a">
        <span class="tape tape-note"></span>
        {{ t('auth.noteUrgent') }}<br /><strong>{{ t('auth.noteResponse', { n: live.responseMinutes }) }}</strong>
      </div>
      <div class="sticky-note note-b">
        <span class="tape tape-note"></span>
        {{ t('auth.noteOnboard') }}<br /><strong>{{ t('auth.noteNeighbors', { n: live.userCount }) }}</strong>
      </div>
      <div class="stamp-round">{{ t('auth.stamp1') }}<br />{{ t('auth.stamp2') }}</div>
      <div class="top-tag"><span>📮</span>{{ t('auth.topTag') }}</div>
      <div class="bottom-tag">📍 {{ t('auth.bottomTag', { dist: live.nearest }) }}</div>
      <div class="board-note">
        <span>✎</span> {{ t('auth.boardNote1') }}<br />{{ t('auth.boardNote2', { n: live.responseMinutes }) }}
      </div>
      <div class="barcode-stub">
        <span class="barcode-title">{{ t('auth.barcodeTitle') }}</span>
        <div class="barcode-bars">
          <i v-for="n in 22" :key="n" :style="{ width: (n % 4 === 0 ? 3 : 1.5) + 'px' }"></i>
        </div>
        <span class="barcode-no">{{ t('auth.barcodeNo') }}</span>
      </div>
      <span class="coord-cross c1">+</span>
      <span class="coord-cross c2">+</span>
      <span class="coord-cross c3">+</span>
      <span class="tape-strip ts1"></span>
      <span class="tape-strip ts2"></span>
      <svg class="hand-arrow ha1" viewBox="0 0 120 60">
        <path d="M6 40 C 40 10, 78 12, 108 26" />
        <path d="M108 26 L96 18 M108 26 L98 36" />
      </svg>
      <svg class="hand-arrow ha2" viewBox="0 0 120 60">
        <path d="M112 18 C 80 48, 42 48, 12 34" />
        <path d="M12 34 L24 42 M12 34 L22 24" />
      </svg>
    </div>

    <!-- ============ 中央拼贴入口板：标签 + 票根 CTA + 流程条 + 数据卡 ============ -->
    <div class="entry-center">
      <div class="entry-board">
        <span class="tape tape-board"></span>
        <div class="entry-tape-label">
          <span class="label-dot" aria-hidden="true"></span>
          {{ t('auth.entryLabel') }}
        </div>

        <!-- 视障人士专用入口：免登录发布悬赏。放在登录按钮之前，屏幕阅读器与 Tab 顺序优先到达 -->
        <AccessibleEntryLink />

        <div class="cta-row">
          <el-button
            class="entry-login-button"
            type="primary"
            size="large"
            :aria-label="t('auth.cta')"
            aria-haspopup="dialog"
            aria-controls="login-modal-dialog"
            :aria-expanded="modalOpen"
            @click="openModal('login')"
          >
            <el-icon class="cta-icon" aria-hidden="true"><User /></el-icon>
            <span class="cta-text" aria-hidden="true">{{ t('auth.cta') }}</span>
            <span class="cta-arrow" aria-hidden="true">→</span>
          </el-button>
          <span class="cta-note">{{ t('auth.ctaNote') }}</span>
          <button
            type="button"
            class="register-entry-link"
            :aria-label="t('auth.registerLinkAria')"
            aria-haspopup="dialog"
            aria-controls="login-modal-dialog"
            @click="openModal('register')"
          >
            <span>{{ t('auth.registerLinkPrefix') }}</span><strong>{{ t('auth.registerLink') }}</strong>
          </button>
        </div>

        <!-- 拼贴流程条：发布任务 → 定位地点 → 匹配最近邻居 -->
        <div class="flow-strip">
          <div class="flow-step">
            <span class="flow-chip chip-1" aria-hidden="true">{{ flowSteps[0]?.chip }}</span>
            <div><b>{{ flowSteps[0]?.title }}</b><small>{{ flowSteps[0]?.desc }}</small></div>
          </div>
          <span class="flow-arrow" aria-hidden="true">→</span>
          <div class="flow-step">
            <span class="flow-chip chip-2" aria-hidden="true">{{ flowSteps[1]?.chip }}</span>
            <div><b>{{ flowSteps[1]?.title }}</b><small>{{ flowSteps[1]?.desc }}</small></div>
          </div>
          <span class="flow-arrow" aria-hidden="true">→</span>
          <div class="flow-step">
            <span class="flow-chip chip-3" aria-hidden="true">{{ flowSteps[2]?.chip }}</span>
            <div><b>{{ flowSteps[2]?.title }}</b><small>{{ t('auth.flow.2.desc', { dist: live.nearest }) }}</small></div>
          </div>
        </div>

        <!-- 票根 / 便签式数据卡 -->
        <div class="data-row">
          <div class="data-card dc1">
            <span class="data-num">{{ live.recruiting }}</span>
            <span class="data-label">{{ t('auth.dataRecruiting') }}</span>
          </div>
          <div class="data-card dc2">
            <span class="data-num">{{ live.responseMinutes }}<span class="data-unit">{{ t('auth.unitMinute') }}</span></span>
            <span class="data-label">{{ t('auth.dataAvgResponse') }}</span>
          </div>
          <div class="data-card dc3">
            <span class="data-num">{{ live.userCount }}</span>
            <span class="data-label">{{ t('auth.dataUserCount') }}</span>
          </div>
        </div>
      </div>

      <!-- 窄屏专用品牌标题（桌面端由左侧撕纸标题承担；语义主标题已由页面顶部 h1 承担） -->
      <div class="entry-mobile-title">
        <span class="entry-mobile-logo" aria-hidden="true">{{ logoMark }}</span>
        <p class="entry-mobile-slogan">{{ t('auth.mobileSlogan1') }}<em>{{ t('auth.mobileSlogan2') }}</em></p>
        <p>{{ t('auth.mobileDesc') }}</p>
      </div>
    </div>

    <!-- 语言切换：视觉上固定在右上角，DOM 顺序排在入口之后，不抢占“视障人士专用入口”的首位焦点 -->
    <LangSwitcher class="login-lang-switcher" />

    <!-- ============ 居中悬浮登录卡片弹窗（Teleport 到 body） ============ -->
    <Teleport to="body">
      <Transition name="login-modal-fade" @after-leave="handleAfterLeave">
        <div
          v-if="modalOpen"
          class="login-modal-overlay"
          role="presentation"
          @click="closeModal"
        >
          <Transition name="login-modal-pop">
            <div
              v-if="modalOpen"
              id="login-modal-dialog"
              ref="modalCardRef"
              class="login-modal-card"
              role="dialog"
              aria-modal="true"
              aria-labelledby="login-modal-title"
              aria-describedby="login-modal-desc"
              tabindex="-1"
              @click.stop
            >
              <header class="modal-header">
                <div class="modal-heading">
                  <span class="modal-brand-mark" aria-hidden="true">
                    <el-icon><component :is="modalMode === 'login' ? Lock : UserFilled" /></el-icon>
                  </span>
                  <div class="modal-heading-text">
                    <h2 id="login-modal-title">{{ modalMode === 'login' ? t('auth.modalTitle') : t('auth.registerTitle') }}</h2>
                    <p id="login-modal-desc">{{ modalMode === 'login' ? t('auth.modalDesc') : t('auth.registerDesc') }}</p>
                  </div>
                </div>
                <button
                  type="button"
                  class="modal-close"
                  :aria-label="t('auth.modalClose')"
                  @click="closeModal"
                >
                  <el-icon :size="18" aria-hidden="true"><Close /></el-icon>
                </button>
              </header>

              <div class="modal-body">
                <!-- 登录 / 注册 切换：纸片分段控件，aria-pressed 标明当前模式 -->
                <div class="mode-switch" role="group" :aria-label="t('auth.modeSwitchAria')">
                  <button
                    type="button"
                    class="mode-btn"
                    :class="{ active: modalMode === 'login' }"
                    :aria-pressed="modalMode === 'login'"
                    @click="switchMode('login')"
                  >{{ t('auth.tabLogin') }}</button>
                  <button
                    type="button"
                    class="mode-btn"
                    :class="{ active: modalMode === 'register' }"
                    :aria-pressed="modalMode === 'register'"
                    @click="switchMode('register')"
                  >{{ t('auth.tabRegister') }}</button>
                </div>

                <el-form
                  class="login-form"
                  :class="{ 'register-form': modalMode === 'register' }"
                  :aria-label="modalMode === 'login' ? t('auth.formLabel') : t('auth.registerFormLabel')"
                  novalidate
                  @submit.prevent="handleModalSubmit"
                >
                  <template v-if="modalMode === 'login'">
                  <el-form-item>
                    <label class="field-label" for="login-modal-username">{{ t('auth.account') }}</label>
                    <el-input
                      id="login-modal-username"
                      v-model="form.username"
                      name="username"
                      size="large"
                      :placeholder="t('auth.accountPlaceholder')"
                      :prefix-icon="User"
                      autocomplete="username"
                      required
                      aria-required="true"
                      :aria-invalid="formError ? 'true' : 'false'"
                      :aria-describedby="formError ? 'login-modal-error' : undefined"
                      @input="clearError"
                    />
                  </el-form-item>
                  <el-form-item>
                    <label class="field-label" for="login-modal-password">{{ t('auth.password') }}</label>
                    <el-input
                      id="login-modal-password"
                      v-model="form.password"
                      name="password"
                      size="large"
                      :placeholder="t('auth.passwordPlaceholder')"
                      :type="passwordType"
                      :prefix-icon="Lock"
                      autocomplete="current-password"
                      required
                      aria-required="true"
                      :aria-invalid="formError ? 'true' : 'false'"
                      :aria-describedby="formError ? 'login-modal-error' : undefined"
                      @input="clearError"
                    >
                      <template #suffix>
                        <button
                          class="password-toggle"
                          type="button"
                          :aria-label="t('auth.showPassword')"
                          :aria-pressed="showPassword"
                          aria-controls="login-modal-password"
                          @click="showPassword = !showPassword"
                        >
                          <el-icon aria-hidden="true"><View v-if="!showPassword" /><Hide v-else /></el-icon>
                        </button>
                      </template>
                    </el-input>
                  </el-form-item>
                  </template>

                  <!-- 注册表单：昵称、账号、密码、确认密码为必填；手机号与社区选填 -->
                  <template v-else>
                    <el-form-item>
                      <label class="field-label" for="register-name">{{ t('auth.registerName') }}</label>
                      <el-input
                        id="register-name"
                        v-model="registerForm.name"
                        name="name"
                        size="large"
                        maxlength="20"
                        :placeholder="t('auth.registerNamePlaceholder')"
                        :prefix-icon="User"
                        autocomplete="name"
                        required
                        aria-required="true"
                        :aria-invalid="regErrors.name ? 'true' : 'false'"
                        :aria-describedby="regErrors.name ? 'register-name-error' : undefined"
                        @input="clearRegError('name')"
                      />
                      <p v-if="regErrors.name" id="register-name-error" class="field-error" role="alert">{{ t(regErrors.name) }}</p>
                    </el-form-item>
                    <el-form-item>
                      <label class="field-label" for="register-account">{{ t('auth.registerAccount') }}</label>
                      <el-input
                        id="register-account"
                        v-model="registerForm.account"
                        name="account"
                        size="large"
                        maxlength="20"
                        :placeholder="t('auth.registerAccountPlaceholder')"
                        :prefix-icon="Postcard"
                        autocomplete="username"
                        required
                        aria-required="true"
                        :aria-invalid="regErrors.account ? 'true' : 'false'"
                        :aria-describedby="regErrors.account ? 'register-account-error' : undefined"
                        @input="clearRegError('account')"
                      />
                      <p v-if="regErrors.account" id="register-account-error" class="field-error" role="alert">{{ t(regErrors.account) }}</p>
                    </el-form-item>
                    <el-form-item>
                      <label class="field-label" for="register-password">{{ t('auth.registerPassword') }}</label>
                      <el-input
                        id="register-password"
                        v-model="registerForm.password"
                        name="new-password"
                        size="large"
                        maxlength="20"
                        :placeholder="t('auth.registerPasswordPlaceholder')"
                        :type="registerPasswordType"
                        :prefix-icon="Lock"
                        autocomplete="new-password"
                        required
                        aria-required="true"
                        :aria-invalid="regErrors.password ? 'true' : 'false'"
                        :aria-describedby="regErrors.password ? 'register-password-error' : undefined"
                        @input="clearRegError('password')"
                      >
                        <template #suffix>
                          <button
                            class="password-toggle"
                            type="button"
                            :aria-label="t('auth.showPassword')"
                            :aria-pressed="showRegisterPassword"
                            aria-controls="register-password register-confirm"
                            @click="showRegisterPassword = !showRegisterPassword"
                          >
                            <el-icon aria-hidden="true"><View v-if="!showRegisterPassword" /><Hide v-else /></el-icon>
                          </button>
                        </template>
                      </el-input>
                      <p v-if="regErrors.password" id="register-password-error" class="field-error" role="alert">{{ t(regErrors.password) }}</p>
                    </el-form-item>
                    <el-form-item>
                      <label class="field-label" for="register-confirm">{{ t('auth.registerConfirm') }}</label>
                      <el-input
                        id="register-confirm"
                        v-model="registerForm.confirm"
                        name="confirm-password"
                        size="large"
                        maxlength="20"
                        :placeholder="t('auth.registerConfirmPlaceholder')"
                        :type="registerPasswordType"
                        :prefix-icon="Lock"
                        autocomplete="new-password"
                        required
                        aria-required="true"
                        :aria-invalid="regErrors.confirm ? 'true' : 'false'"
                        :aria-describedby="regErrors.confirm ? 'register-confirm-error' : undefined"
                        @input="clearRegError('confirm')"
                      />
                      <p v-if="regErrors.confirm" id="register-confirm-error" class="field-error" role="alert">{{ t(regErrors.confirm) }}</p>
                    </el-form-item>
                    <el-form-item>
                      <label class="field-label" for="register-phone">{{ t('auth.registerPhone') }}</label>
                      <el-input
                        id="register-phone"
                        v-model="registerForm.phone"
                        name="phone"
                        size="large"
                        maxlength="11"
                        inputmode="tel"
                        :placeholder="t('auth.registerPhonePlaceholder')"
                        :prefix-icon="Iphone"
                        autocomplete="tel"
                        :aria-invalid="regErrors.phone ? 'true' : 'false'"
                        :aria-describedby="regErrors.phone ? 'register-phone-error' : undefined"
                        @input="clearRegError('phone')"
                      />
                      <p v-if="regErrors.phone" id="register-phone-error" class="field-error" role="alert">{{ t(regErrors.phone) }}</p>
                    </el-form-item>
                    <el-form-item>
                      <label class="field-label" for="register-community">{{ t('auth.registerCommunity') }}</label>
                      <el-input
                        id="register-community"
                        v-model="registerForm.community"
                        name="community"
                        size="large"
                        maxlength="20"
                        :placeholder="t('auth.registerCommunityPlaceholder')"
                        :prefix-icon="Location"
                        autocomplete="off"
                      />
                    </el-form-item>
                  </template>

                  <!-- 内联错误提示区域：role=alert 立即播报，tabindex 便于键盘聚焦复查 -->
                  <div
                    v-if="formError"
                    id="login-modal-error"
                    ref="errorBoxRef"
                    class="form-error"
                    role="alert"
                    tabindex="-1"
                  >
                    <el-icon aria-hidden="true"><WarningFilled /></el-icon>
                    <span>{{ formError }}</span>
                  </div>

                  <el-button
                    class="login-button"
                    type="primary"
                    size="large"
                    native-type="submit"
                    :loading="loading"
                    :disabled="loading"
                    :aria-busy="loading"
                  >
                    {{ modalMode === 'login'
                      ? (loading ? t('auth.submitting') : t('auth.submit'))
                      : (loading ? t('auth.registerSubmitting') : t('auth.registerSubmit')) }}
                    <span v-if="loading" class="sr-only">{{ modalMode === 'login' ? t('auth.submittingA11y') : t('auth.registerSubmittingA11y') }}</span>
                    <el-icon v-if="!loading" class="button-arrow" aria-hidden="true"><ArrowRight /></el-icon>
                  </el-button>
                </el-form>

                <div v-if="modalMode === 'login'" class="demo-box">
                  <div class="demo-box-head">
                    <span><i aria-hidden="true"></i> {{ t('auth.demoTitle') }}</span>
                    <button type="button" :aria-label="t('auth.fillOneClickA11y')" @click="fillDemo">
                      {{ t('auth.fillOneClick') }}
                    </button>
                  </div>
                  <div class="demo-credentials">
                    <div><small>{{ t('auth.demoAccount') }}</small><strong>demo</strong></div>
                    <div><small>{{ t('auth.demoPassword') }}</small><strong>123456</strong></div>
                  </div>
                  <div class="demo-credentials">
                    <div><small>{{ t('auth.demoAdminAccount') }}</small><strong>admin</strong></div>
                    <div><small>{{ t('auth.demoPassword') }}</small><strong>admin123</strong></div>
                  </div>
                  <p>{{ t('auth.demoNote') }}</p>
                </div>
                <p v-else class="register-note">{{ t('auth.registerNote') }}</p>

                <div class="form-bottom">
                  <span>{{ t('auth.footerDemo') }}</span>
                  <span class="bottom-dot" aria-hidden="true">●</span>
                  <span>{{ t('auth.footerNoKyc') }}</span>
                </div>
              </div>
            </div>
          </Transition>
        </div>
      </Transition>
    </Teleport>
  </main>
</template>

<style scoped lang="scss">
.login-mobile-header {
  display: none;
}
.login-lang-switcher {
  position: fixed;
  top: 18px;
  right: 22px;
  z-index: 20;
  padding: 4px 6px 4px 10px;
  background: rgba(255, 253, 247, 0.9);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-pill);
  box-shadow: var(--shadow-xs);
}

@media (max-width: 1366px) {
  .login-lang-switcher {
    top: 12px;
    right: 12px;
  }
}

/* 分区字体：海报宋 / 便签手写 / 数据等宽 / 印章打字机 / 正文无衬线（本地字体优先，网络字体渐进增强） */
@import url('https://fonts.googleapis.com/css2?family=Noto+Serif+SC:wght@700;900&family=Barlow+Condensed:wght@600;700&family=Roboto+Mono:wght@500;700&display=swap');

/* ================= 暖调基底 ================= */
.login-page {
  position: relative;
  min-height: 100vh;
  overflow-x: hidden;
  overflow-y: auto;
  color: #3b2416;
  font-family: var(--font-ui);
  --font-slogan: "Noto Serif SC", "Source Han Serif SC", "Songti SC", "STSong", "SimSun", serif;
  --font-note: "LXGW WenKai", "Kaiti SC", "STKaiti", "KaiTi", "Noto Sans SC", sans-serif;
  --font-data: "DIN Alternate", "Barlow Condensed", "Roboto Mono", "JetBrains Mono", "Consolas", monospace;
  --font-stamp: "Courier New", "Roboto Mono", monospace;
  --font-ui: "Noto Sans SC", "PingFang SC", "Microsoft YaHei", sans-serif;
  background: linear-gradient(155deg, #f7eeda 0%, #efdfc4 46%, #e2c9a2 100%);
}
.bg-warm {
  position: absolute; inset: 0; z-index: 0; pointer-events: none;
  background:
    radial-gradient(1100px 620px at 12% 8%, rgba(255, 248, 236, .85), transparent 60%),
    radial-gradient(900px 560px at 92% 92%, rgba(196, 150, 96, .35), transparent 62%);
}
.bg-grid-warm {
  position: absolute; inset: 0; z-index: 0; pointer-events: none;
  background-image:
    linear-gradient(rgba(122, 84, 48, 0.075) 1px, transparent 1px),
    linear-gradient(90deg, rgba(122, 84, 48, 0.075) 1px, transparent 1px);
  background-size: 34px 34px;
  mask-image: radial-gradient(ellipse at 50% 45%, #000 35%, transparent 90%);
}
.bg-noise-warm {
  position: absolute; inset: 0; z-index: 1; pointer-events: none; opacity: .10; mix-blend-mode: multiply;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.9' numOctaves='2' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E");
}
.bg-coffee { position: absolute; inset: 0; z-index: 1; pointer-events: none; }
.stain { position: absolute; border-radius: 50%; background: radial-gradient(circle, rgba(122, 74, 32, .16) 0%, rgba(122, 74, 32, .07) 42%, transparent 68%); }
.s1 { width: 150px; height: 150px; left: 37%; top: 16%; }
.s2 { width: 110px; height: 110px; right: 34%; bottom: 14%; }
.s3 { width: 84px; height: 84px; left: 12%; bottom: 30%; }
.bg-vignette-warm {
  position: absolute; inset: 0; z-index: 1; pointer-events: none;
  background: radial-gradient(ellipse at 50% 46%, transparent 52%, rgba(84, 52, 24, .26) 100%);
}

/* ================= 拼贴层 ================= */
.collage { position: absolute; inset: 0; z-index: 2; pointer-events: none; }

/* 和纸胶带（暖） */
.tape {
  position: absolute; display: block;
  background: repeating-linear-gradient(45deg, rgba(232, 168, 56, .5) 0 6px, rgba(232, 168, 56, .32) 6px 12px);
  border-left: 1px dashed rgba(122, 74, 32, .28);
  border-right: 1px dashed rgba(122, 74, 32, .28);
  box-shadow: 0 3px 8px rgba(74, 45, 22, .16);
}
.tape-title { top: -14px; left: 46%; width: 112px; height: 28px; transform: translateX(-50%) rotate(-4deg); }
.tape-ticket { top: -11px; left: 22px; width: 74px; height: 22px; transform: rotate(-6deg); background: repeating-linear-gradient(45deg, rgba(255, 248, 236, .6) 0 6px, rgba(232, 168, 56, .34) 6px 12px); }
.tape-map { top: -13px; left: 42%; width: 112px; height: 26px; transform: rotate(-3deg); background: repeating-linear-gradient(45deg, rgba(111, 125, 78, .42) 0 6px, rgba(111, 125, 78, .24) 6px 12px); }
.tape-note { top: -11px; left: 50%; width: 70px; height: 22px; transform: translateX(-50%) rotate(3deg); }
.tape-board { top: -13px; left: 50%; width: 120px; height: 26px; transform: translateX(-50%) rotate(-2deg); background: repeating-linear-gradient(45deg, rgba(212, 88, 50, .4) 0 6px, rgba(224, 122, 63, .28) 6px 12px); }

/* 叙事虚线 */
.narr-paths { position: absolute; inset: 0; width: 100%; height: 100%; }
.np { fill: none; stroke-width: 2.4; stroke-dasharray: 7 9; vector-effect: non-scaling-stroke; }
.np-1 { stroke: rgba(184, 74, 57, .55); }
.np-2 { stroke: rgba(111, 125, 78, .55); }
.np-3 { stroke: rgba(212, 88, 50, .4); }
.narr-arrow { position: absolute; color: #b84a39; font-size: 22px; font-weight: 900; opacity: .7; }
.na1 { left: 40%; top: 47%; transform: rotate(-32deg); }
.na2 { right: 12%; top: 52%; transform: rotate(78deg); color: #6f7d4e; }
.dist-label {
  position: absolute; padding: 2px 9px; border-radius: 999px;
  background: #fbf3e4; border: 1.5px solid #8a5a34; color: #6b4423;
  font-size: 11px; font-weight: 800; box-shadow: 2px 2px 0 rgba(42, 27, 18, .18);
}
.dl1 { left: 30%; top: 66%; transform: rotate(-6deg); }
.dl2 { left: 64%; top: 33%; transform: rotate(4deg); }
.dl3 { right: 27%; top: 63%; transform: rotate(-5deg); }
.narr-pin { position: absolute; width: 15px; height: 15px; border-radius: 50% 50% 50% 0; background: #d45832; transform: rotate(-45deg); box-shadow: 0 4px 8px rgba(74, 45, 22, .35); }
.npin1 { left: 14%; top: 88%; }
.npin2 { right: 15%; top: 24%; }
.npin3 { right: 12%; top: 80%; background: #6f7d4e; }

/* ---------- 左上主标题纸张 ---------- */
.paper-title {
  position: absolute; left: 3.6%; top: 5.5%;
  width: clamp(318px, 25vw, 384px);
  padding: 30px 26px 24px;
  color: #2a1b12;
  background:
    repeating-linear-gradient(0deg, rgba(122, 84, 48, 0.05) 0 2px, transparent 2px 5px),
    linear-gradient(170deg, #fdf6e7 0%, #f3e4c8 100%);
  clip-path: polygon(0% 4%, 5% 1%, 14% 3%, 24% 0%, 35% 2%, 47% 0%, 58% 3%, 70% 0%, 82% 2%, 93% 0%, 100% 4%, 98% 14%, 100% 26%, 98% 40%, 100% 54%, 98% 68%, 100% 82%, 98% 94%, 100% 97%, 92% 100%, 80% 98%, 68% 100%, 56% 98%, 44% 100%, 32% 98%, 20% 100%, 9% 98%, 0% 96%, 2% 84%, 0% 70%, 2% 56%, 0% 42%, 2% 28%, 0% 14%);
  filter: drop-shadow(0 16px 24px rgba(74, 45, 22, .28));
  transform: rotate(-3deg);
}
.paperclip-title { position: absolute; right: 26px; top: -14px; width: 15px; height: 34px; border: 2.5px solid #8a6a45; border-radius: 8px; transform: rotate(16deg); }
.paperclip-title::after { content: ""; position: absolute; left: 3px; top: 5px; width: 5px; height: 20px; border: 2px solid #8a6a45; border-bottom: 0; border-radius: 5px 5px 0 0; }
.paper-brand { display: flex; align-items: center; gap: 9px; font-size: 12px; font-weight: 800; letter-spacing: 1.2px; color: #7a5a38; }
.paper-logo { width: 26px; height: 26px; display: grid; place-items: center; border-radius: 8px; color: #fff8ec; background: #d45832; font-size: 14px; font-weight: 900; box-shadow: 0 4px 10px rgba(212, 88, 50, .35); }
.paper-brand-text { white-space: nowrap; }
.paper-en { margin-left: auto; font-family: var(--font-stamp); font-size: 8.5px; font-weight: 700; letter-spacing: 1.6px; color: #b08a5e; white-space: nowrap; }
.slogan-pin { position: absolute; left: -9px; top: 44%; width: 15px; height: 15px; border-radius: 50% 50% 50% 0; background: #d45832; transform: rotate(-45deg); box-shadow: 0 4px 8px rgba(74, 45, 22, .35); }
.slogan { margin: 16px 0 13px; display: flex; flex-direction: column; gap: 4px; font-family: var(--font-slogan); font-weight: 900; line-height: 1.06; letter-spacing: 2px; }
.slogan-line { display: block; }
.slogan-1 { align-self: flex-start; font-size: clamp(33px, 2.9vw, 43px); color: #2a1b12; }
.slogan-2 { align-self: flex-start; margin-left: 20px; font-size: clamp(42px, 3.7vw, 55px); }
.slogan-2 em { font-style: normal; display: inline-block; color: #b8432a; background: #f2c14e; padding: 2px 12px 5px; border-radius: 6px; box-shadow: 3px 3px 0 rgba(42, 27, 18, .85); transform: rotate(-1.5deg); }
.slogan-sub { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 14px; padding-right: 84px; }
.sub-tag { font-family: var(--font-ui); font-size: 11px; font-weight: 800; letter-spacing: 1px; color: #5b3d1c; background: rgba(255, 248, 236, .75); border: 1.5px solid rgba(138, 90, 52, .45); padding: 4px 10px; border-radius: 6px; }
.sub-tag-2 { font-family: var(--font-note); font-weight: 700; color: #8a5a34; border-style: dashed; background: transparent; transform: rotate(-1deg); }
.postmark {
  position: absolute; right: 14px; bottom: 14px; width: 74px; height: 74px;
  display: grid; place-items: center; text-align: center;
  border: 2.5px solid rgba(184, 74, 57, .72); border-radius: 50%;
  color: rgba(184, 74, 57, .85); font-family: var(--font-slogan); font-size: 12px; font-weight: 900; letter-spacing: 2px; line-height: 1.35;
  transform: rotate(12deg); opacity: .92; background: rgba(253, 246, 231, .45);
}
.postmark::before { content: ""; position: absolute; inset: 5px; border: 1.5px dashed rgba(184, 74, 57, .55); border-radius: 50%; }
.halftone {
  position: absolute; right: 14px; top: 60px; width: 52px; height: 52px; border-radius: 6px;
  display: grid; place-items: center; text-align: center;
  background-image: radial-gradient(rgba(122, 74, 32, .32) 1.4px, transparent 1.6px);
  background-size: 7px 7px; color: #6b4423; font-family: var(--font-slogan); font-size: 9px; font-weight: 900; line-height: 1.3;
  transform: rotate(8deg); opacity: .75;
}
.top-tag { position: absolute; left: 45%; top: 9%; display: inline-flex; align-items: center; gap: 7px; padding: 8px 14px; background: #fbf3e4; border: 1.5px solid #8a5a34; border-radius: 8px; font-family: var(--font-ui); font-size: 12px; font-weight: 900; color: #3b2416; box-shadow: 3px 3px 0 rgba(42, 27, 18, .16); transform: rotate(3deg); }
.bottom-tag { position: absolute; left: 55%; bottom: 6%; padding: 8px 14px; background: #e8a838; color: #3b2416; border: 2px solid #2a1b12; border-radius: 8px; font-family: var(--font-ui); font-size: 12px; font-weight: 900; box-shadow: 3px 3px 0 #2a1b12; transform: rotate(-3deg); }
.board-note { position: absolute; right: 19%; top: 45%; width: 132px; padding: 10px 12px; background: #fbf3e4; border: 1.5px dashed #8a5a34; border-radius: 8px; font-family: var(--font-note); font-size: 12px; font-weight: 700; line-height: 1.55; color: #6b4423; box-shadow: 3px 3px 0 rgba(42, 27, 18, .14); transform: rotate(5deg); }

/* ---------- 左下任务工单 ---------- */
.tickets { position: absolute; left: 3.6%; bottom: 2.5%; width: 272px; height: 328px; }
.ticket {
  position: absolute; width: 240px; padding: 13px 15px 12px;
  background: linear-gradient(180deg, #fdf6e7 0%, #f1e0c2 100%);
  border: 1.5px solid rgba(122, 84, 48, .28); border-radius: 4px;
  box-shadow: 0 12px 22px rgba(74, 45, 22, .24);
}
.t1 { top: 0; left: 0; transform: rotate(-7deg); }
.t2 { top: 66px; left: 26px; transform: rotate(4deg); }
.t3 { top: 132px; left: 4px; transform: rotate(-2deg); }
.t4 { top: 198px; left: 24px; transform: rotate(5deg); }
.t5 { top: 264px; left: 2px; transform: rotate(-4deg); }
.ticket-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.ticket-head strong { font-family: var(--font-note); font-size: 15px; color: #2a1b12; font-weight: 700; letter-spacing: .4px; display: flex; align-items: center; gap: 6px; }
.ticket-ico { font-size: 15px; }
.ticket-tag { flex-shrink: 0; padding: 2px 8px; border-radius: 999px; font-size: 10px; font-weight: 800; color: #fff8ec; }
.tag-mustard { background: #e8a838; color: #3b2416; }
.tag-brick { background: #b84a39; }
.tag-olive { background: #6f7d4e; }
.tag-kraft { background: #a9825a; }
.tag-terra { background: #d45832; }
.ticket-meta { display: flex; align-items: center; gap: 6px; margin: 8px 0 0; font-family: var(--font-note); font-size: 11px; color: #7a5a38; font-weight: 700; }
.loc-dot { width: 7px; height: 7px; border-radius: 50%; background: #d45832; box-shadow: 0 0 0 3px rgba(212, 88, 50, .18); flex-shrink: 0; }

/* ---------- 右上地图碎片 ---------- */
.map-fragment {
  position: absolute; right: 3%; top: 4.5%;
  width: clamp(330px, 28vw, 418px);
  transform: rotate(4deg);
  filter: drop-shadow(0 22px 32px rgba(74, 45, 22, .3));
}
.map-paper { position: relative; aspect-ratio: 4 / 3.1; overflow: hidden; background: #f3e7d2; border: 9px solid #fbf3e4; border-radius: 6px; }
.map-grid { position: absolute; inset: 0; background-image: linear-gradient(rgba(122, 84, 48, .1) 1px, transparent 1px), linear-gradient(90deg, rgba(122, 84, 48, .1) 1px, transparent 1px); background-size: 26px 26px; }
.map-block { position: absolute; border-radius: 7px; opacity: .9; }
.b1 { left: 8%; top: 12%; width: 26%; height: 24%; background: #d8dcc0; }
.b2 { right: 10%; top: 10%; width: 22%; height: 20%; background: #ecc9b4; }
.b3 { left: 14%; bottom: 12%; width: 24%; height: 22%; background: #f0dfae; }
.b4 { right: 12%; bottom: 14%; width: 20%; height: 18%; background: #e3d0b0; }
.map-road { position: absolute; background: rgba(255, 250, 240, .95); border-radius: 4px; box-shadow: 0 0 0 1px rgba(138, 106, 69, .22); }
.road-h { left: -6%; right: -6%; top: 46%; height: 12px; transform: rotate(-7deg); }
.road-v { top: -6%; bottom: -6%; left: 52%; width: 12px; transform: rotate(9deg); }
.street-name { position: absolute; font-family: var(--font-ui); font-size: 10px; font-weight: 800; color: #8a6a45; background: rgba(255, 248, 236, .85); padding: 1px 6px; border-radius: 4px; }
.sn1 { left: 12%; top: 30%; transform: rotate(-7deg); }
.sn2 { right: 12%; top: 52%; transform: rotate(9deg); }
.sn3 { left: 30%; bottom: 10%; }
.map-links { position: absolute; inset: 0; width: 100%; height: 100%; }
.map-links path { stroke: #d45832; stroke-width: 2; stroke-dasharray: 6 6; fill: none; opacity: .75; }
.radar-ring { position: absolute; left: 50%; top: 50%; border-radius: 50%; border: 1.5px dashed rgba(184, 74, 57, .55); transform: translate(-50%, -50%); }
.ring-100 { width: 84px; height: 84px; }
.ring-300 { width: 168px; height: 168px; border-color: rgba(212, 88, 50, .5); }
.ring-1km { width: 252px; height: 252px; border-color: rgba(111, 125, 78, .4); }
.radar-label { position: absolute; font-family: var(--font-data); font-size: 10px; font-weight: 700; letter-spacing: .5px; color: #8a3b24; background: rgba(255, 248, 236, .92); padding: 1px 6px; border-radius: 999px; }
.l100 { left: calc(50% + 30px); top: calc(50% - 46px); }
.l300 { left: calc(50% + 72px); top: calc(50% - 88px); }
.l1km { left: calc(50% + 112px); top: calc(50% - 132px); }
.map-pin { position: absolute; left: 50%; top: 50%; width: 30px; height: 30px; background: #d45832; border-radius: 50% 50% 50% 0; transform: translate(-50%, -100%) rotate(-45deg); box-shadow: 0 7px 15px rgba(184, 74, 57, .5); }
.map-pin span { position: absolute; left: 50%; top: 50%; width: 11px; height: 11px; border-radius: 50%; background: #fff8ec; transform: translate(-50%, -50%); }
.map-node { position: absolute; width: 28px; height: 28px; display: grid; place-items: center; border-radius: 50%; background: #fbf3e4; color: #8a3b24; font-size: 11px; font-weight: 900; border: 2px solid #d45832; box-shadow: 0 4px 10px rgba(184, 74, 57, .3); }
.n1 { left: 24%; top: 22%; } .n2 { right: 20%; top: 26%; } .n3 { left: 28%; bottom: 18%; }
.n4 { right: 24%; bottom: 20%; } .n5 { left: 44%; top: 12%; } .n6 { right: 38%; top: 44%; }
.map-match-tag { position: absolute; right: 10px; bottom: 10px; font-family: var(--font-ui); font-size: 11px; font-weight: 800; color: #fff8ec; background: #6f7d4e; padding: 3px 9px; border-radius: 999px; box-shadow: 2px 2px 0 rgba(42, 27, 18, .2); }

/* ---------- 右下拍立得 ---------- */
.polaroid { position: absolute; width: 122px; padding: 8px 8px 10px; background: #fffaf0; border-radius: 4px; box-shadow: 0 14px 26px rgba(74, 45, 22, .28); border: 1px solid rgba(122, 84, 48, .2); }
.p1 { right: 17%; top: 57%; transform: rotate(-8deg); }
.p2 { right: 4.5%; top: 60%; transform: rotate(7deg); }
.p3 { right: 13%; top: 77%; transform: rotate(-4deg); }
.polaroid-photo { height: 78px; border-radius: 2px; display: grid; place-items: center; color: #fff8ec; font-size: 28px; font-weight: 900; }
.photo-1 { background: linear-gradient(145deg, #e8a838, #d45832); }
.photo-2 { background: linear-gradient(145deg, #c8a679, #8a5a34); }
.photo-3 { background: linear-gradient(145deg, #8a9a63, #4e5a35); }
.polaroid-caption { padding: 8px 2px 0; display: grid; gap: 3px; }
.polaroid-caption strong { font-family: var(--font-note); font-size: 13px; color: #2a1b12; font-weight: 700; }
.polaroid-meta { font-family: var(--font-data); font-size: 10px; font-weight: 700; letter-spacing: .3px; color: #7a5a38; }
.polaroid-meta .ok { color: #55633a; }
.polaroid-meta .busy { color: #b84a39; }

/* ---------- 边缘填充装饰 ---------- */
.sticky-note { position: absolute; width: 132px; padding: 15px 14px 13px; font-size: 12px; line-height: 1.7; font-weight: 800; color: #5b3d1c; box-shadow: 0 12px 22px rgba(74, 45, 22, .26); }
.note-a { left: 33%; top: 68%; background: linear-gradient(170deg, #ffe9a8, #f2c94c); transform: rotate(-6deg); }
.note-b { right: 33%; top: 13%; background: linear-gradient(170deg, #dde3c2, #b9c294); color: #3f4a26; transform: rotate(6deg); }
.stamp-round {
  position: absolute; left: 37%; top: 24%; width: 92px; height: 92px; display: grid; place-items: center; text-align: center;
  border: 2.5px solid rgba(184, 74, 57, .6); border-radius: 50%; color: rgba(184, 74, 57, .78);
  font-family: var(--font-slogan); font-size: 12px; font-weight: 900; line-height: 1.4; letter-spacing: 1px; transform: rotate(-12deg); opacity: .8;
}
.stamp-round::before { content: ""; position: absolute; inset: 5px; border: 1.5px dashed rgba(184, 74, 57, .5); border-radius: 50%; }
.barcode-stub {
  position: absolute; left: 38%; bottom: 9%; width: 132px; padding: 10px 12px 8px;
  background: #fbf3e4; border: 1.5px solid #8a5a34; border-radius: 4px; transform: rotate(5deg);
  box-shadow: 3px 3px 0 rgba(42, 27, 18, .18); display: grid; gap: 5px;
}
.barcode-title { font-family: var(--font-stamp); font-size: 9px; font-weight: 700; color: #6b4423; letter-spacing: 1px; }
.barcode-bars { display: flex; align-items: flex-end; gap: 2px; height: 24px; }
.barcode-bars i { display: block; height: 100%; background: #2a1b12; }
.barcode-no { font-family: var(--font-stamp); font-size: 8px; color: #8a6a45; letter-spacing: 1px; text-align: center; }
.coord-cross { position: absolute; color: rgba(122, 74, 32, .5); font-size: 24px; font-weight: 300; line-height: 1; }
.c1 { left: 27%; top: 14%; } .c2 { right: 29%; top: 80%; } .c3 { left: 45%; bottom: 12%; }
.tape-strip { position: absolute; width: 84px; height: 22px; background: repeating-linear-gradient(45deg, rgba(200, 166, 121, .5) 0 6px, rgba(200, 166, 121, .3) 6px 12px); box-shadow: 0 3px 7px rgba(74, 45, 22, .14); }
.ts1 { left: 30%; top: 40%; transform: rotate(-12deg); }
.ts2 { right: 30%; bottom: 20%; transform: rotate(9deg); }
.hand-arrow { position: absolute; width: 110px; height: 54px; fill: none; stroke: #b84a39; stroke-width: 2.4; stroke-linecap: round; opacity: .55; }
.ha1 { left: 24%; top: 52%; transform: rotate(-8deg); }
.ha2 { right: 26%; top: 46%; transform: rotate(6deg); }

/* ================= 中央入口板 ================= */
.entry-center {
  position: relative; z-index: 6;
  width: min(520px, 94vw);
  margin: 0 auto; min-height: 100vh;
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  padding: 48px 0;
}
.entry-board {
  position: relative; width: 100%;
  padding: 30px 28px 26px;
  background: rgba(253, 246, 231, .82);
  border: 2px dashed rgba(122, 84, 48, .35);
  border-radius: 20px;
  box-shadow: 0 20px 44px rgba(74, 45, 22, .22), 5px 5px 0 rgba(42, 27, 18, .12);
  backdrop-filter: blur(3px);
}
.entry-tape-label {
  display: inline-flex; align-items: center; gap: 8px;
  align-self: center; margin: 0 auto 22px; padding: 7px 18px;
  background: #fbf3e4; border: 1.5px solid #8a5a34; border-radius: 6px;
  font-family: var(--font-slogan); font-size: 14px; font-weight: 900; letter-spacing: 2px; color: #3b2416;
  box-shadow: 3px 3px 0 rgba(42, 27, 18, .16); transform: rotate(-1deg);
}
.label-dot { width: 8px; height: 8px; border-radius: 50%; background: #d45832; box-shadow: 0 0 0 3px rgba(212, 88, 50, .2); }

/* 票根贴纸 CTA */
.cta-row { display: flex; flex-direction: column; align-items: center; gap: 12px; margin-bottom: 24px; }
.entry-login-button.el-button {
  position: relative; display: inline-flex; align-items: center; justify-content: center; gap: 10px;
  height: 62px; padding: 0 38px;
  border: 2.5px solid #2a1b12;
  border-radius: 16px 22px 14px 24px / 22px 14px 24px 16px;
  background: #c0492a; color: #fff8ec;
  font-family: var(--font-ui); font-size: 19px; font-weight: 900; letter-spacing: 5px;
  box-shadow: 5px 5px 0 #2a1b12;
  transform: rotate(-1.5deg);
  transition: transform .18s cubic-bezier(.22, 1, .36, 1), box-shadow .18s cubic-bezier(.22, 1, .36, 1), background .18s;
}
.entry-login-button.el-button:hover,
.entry-login-button.el-button:focus-visible,
.entry-login-button.el-button:focus {
  background: #a8441f; color: #fff8ec;
  transform: rotate(0deg) translateY(-2px);
  box-shadow: 7px 7px 0 #2a1b12;
}
.entry-login-button.el-button:active { transform: rotate(0deg) translateY(2px); box-shadow: 2px 2px 0 #2a1b12; }
.entry-login-button.el-button:focus-visible { outline: 3px solid #e8a838; outline-offset: 4px; }
.cta-icon { font-size: 20px; }
.cta-text { line-height: 1; }
.cta-arrow { font-size: 22px; font-weight: 900; margin-left: 2px; transition: transform .18s; }
.entry-login-button:hover .cta-arrow { transform: translateX(4px); }
.cta-note { font-family: "Segoe Print", "Comic Sans MS", "Bradley Hand", cursive; font-size: 14px; color: #7a4a28; font-weight: 700; transform: rotate(2deg); }
.register-entry-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: 44px;
  padding: 0 12px;
  border: 1.5px dashed #b99165;
  border-radius: 10px;
  background: rgba(255, 248, 236, .72);
  color: #6b4423;
  font-family: var(--font-ui);
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: color .15s, background .15s, border-color .15s, transform .15s;
}
.register-entry-link strong { color: #b8432a; font-weight: 900; text-decoration: underline; text-underline-offset: 3px; }
.register-entry-link:hover { background: #fdf0dc; border-color: #8a5a34; transform: rotate(-1deg); }
.register-entry-link:hover strong { color: #8f331c; }
.register-entry-link:focus-visible { outline: 3px solid #2a1b12; outline-offset: 2px; }

/* 流程条 */
.flow-strip {
  display: flex; align-items: center; justify-content: space-between; gap: 6px;
  padding: 14px 14px; margin-bottom: 16px;
  background: #fbf3e4; border: 1.5px solid rgba(138, 90, 52, .4); border-radius: 12px;
}
.flow-step { display: flex; align-items: center; gap: 9px; min-width: 0; }
.flow-chip { flex: 0 0 34px; width: 34px; height: 34px; display: grid; place-items: center; border-radius: 10px; color: #fff8ec; font-size: 15px; font-weight: 900; border: 2px solid #2a1b12; box-shadow: 2px 2px 0 rgba(42, 27, 18, .85); }
.chip-1 { background: #e8a838; color: #3b2416; }
.chip-2 { background: #d45832; }
.chip-3 { background: #6f7d4e; }
.flow-step b { display: block; font-size: 12.5px; color: #2a1b12; font-weight: 900; white-space: nowrap; }
.flow-step small { display: block; font-size: 10px; color: #7a5a36; font-weight: 700; white-space: nowrap; }

/* 登录页右上角语言切换：触控目标补足到 44×44，不影响原有胶囊外观 */
.login-lang-switcher :deep(.lang-switcher__btn) {
  min-width: 44px;
  min-height: 44px;
}
.flow-arrow { color: #d45832; font-size: 18px; font-weight: 900; flex-shrink: 0; }

/* 数据卡 */
.data-row { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; }
.data-card {
  display: flex; flex-direction: column; align-items: center; gap: 3px;
  padding: 12px 8px 10px; background: #fdf6e7; border: 2px solid #2a1b12; border-radius: 10px;
  box-shadow: 3px 3px 0 rgba(42, 27, 18, .85);
}
.dc1 { transform: rotate(-1.6deg); } .dc2 { transform: rotate(.8deg); } .dc3 { transform: rotate(-.6deg); }
.data-num { font-family: var(--font-data); font-size: 26px; font-weight: 800; color: #d45832; line-height: 1; letter-spacing: .5px; }
.data-unit { font-size: 12px; color: #6b4423; margin-left: 2px; }
.data-label { font-family: var(--font-ui); font-size: 10.5px; color: #6b5138; font-weight: 800; text-align: center; }

/* 窄屏品牌标题 */
.entry-mobile-title { display: none; text-align: center; margin-bottom: 22px; }
.entry-mobile-logo { width: 52px; height: 52px; display: inline-grid; place-items: center; border-radius: 15px; background: #d45832; color: #fff8ec; font-size: 26px; font-weight: 900; border: 2.5px solid #2a1b12; box-shadow: 4px 4px 0 #2a1b12; }
.entry-mobile-title h1,
.entry-mobile-title .entry-mobile-slogan { display: block; margin: 14px 0 8px; font-size: 34px; font-weight: 900; color: #2a1b12; letter-spacing: 2px; }
.entry-mobile-title h1 em,
.entry-mobile-title .entry-mobile-slogan em { font-style: normal; color: #b8432a; }
.entry-mobile-title p { margin: 0; font-size: 12.5px; color: #6b5138; font-weight: 700; }

/* ================= 居中悬浮登录弹窗（暖纸风） ================= */
.login-modal-overlay {
  position: fixed; inset: 0; z-index: 3000;
  display: flex; align-items: center; justify-content: center; padding: 16px;
  background: rgba(58, 36, 22, 0.55);
  backdrop-filter: blur(6px);
}
.login-modal-card {
  position: relative; z-index: 3001;
  display: flex; flex-direction: column;
  width: min(420px, calc(100vw - 32px)); max-height: calc(100dvh - 32px);
  background: #fff8ec;
  border: 2px solid #2a1b12;
  border-radius: 22px;
  box-shadow: 0 26px 64px rgba(42, 27, 18, .45), 6px 6px 0 rgba(42, 27, 18, .22);
  overflow: hidden;
  /* 弹窗容器只承接程序化焦点，视觉焦点由内部控件承担；仍保留可见焦点作为兜底 */
}
.login-modal-card:focus-visible { outline: 3px solid #2a1b12; outline-offset: 3px; }
.modal-header { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding: 22px 22px 16px; border-bottom: 1.5px dashed #e0c9a4; }
.modal-heading { display: flex; align-items: center; gap: 12px; min-width: 0; }
.modal-brand-mark { flex: 0 0 40px; width: 40px; height: 40px; display: grid; place-items: center; border-radius: 12px; color: #fff8ec; font-size: 20px; background: linear-gradient(145deg, #c0492a, #a8441f); border: 2px solid #2a1b12; box-shadow: 3px 3px 0 #2a1b12; }
.modal-heading-text h2 { margin: 0; font-family: var(--font-slogan); color: #2a1b12; font-size: 20px; font-weight: 900; letter-spacing: 1px; line-height: 1.3; }
.modal-heading-text p { margin: 3px 0 0; color: #75583a; font-size: 12px; font-weight: 600; }
.modal-close {
  flex: 0 0 var(--tap-min);
  width: var(--tap-min);
  height: var(--tap-min);
  display: grid; place-items: center;
  border: 1.5px solid #d8c39e; border-radius: 10px;
  color: #6b4f3a; background: #fdf6e7;
  cursor: pointer;
  transition: color .15s, background .15s, transform .15s;
}
.modal-close:hover { color: #fff8ec; background: #b8432a; border-color: #2a1b12; }
.modal-close:focus-visible { outline: 3px solid #2a1b12; outline-offset: 1px; }
.modal-body { flex: 1; overflow-y: auto; padding: 20px 24px 24px; }

.login-form { margin-top: 4px; }
.login-form :deep(.el-form-item) { display: block; margin-bottom: 20px; }
.login-form.register-form :deep(.el-form-item) { margin-bottom: 15px; }

/* 登录 / 注册 分段切换：纸片票根风格 */
.mode-switch {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  margin: 0 0 18px;
  padding: 6px;
  background: #fbf1de;
  border: 1.5px dashed #dcc39a;
  border-radius: 12px;
}
.mode-btn {
  min-height: 40px;
  border: 1.5px solid transparent;
  border-radius: 9px;
  background: transparent;
  color: #75583a;
  font-family: var(--font-ui);
  font-size: 13px;
  font-weight: 800;
  letter-spacing: 1px;
  cursor: pointer;
  transition: color .15s, background .15s, border-color .15s, transform .15s, box-shadow .15s;
}
.mode-btn:hover { color: #b8432a; }
.mode-btn.active {
  color: #fff8ec;
  background: #d45832;
  border-color: #2a1b12;
  box-shadow: 2.5px 2.5px 0 #2a1b12;
  transform: rotate(-.6deg);
}
.mode-btn:focus-visible { outline: 3px solid #2a1b12; outline-offset: 2px; }
.field-error {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin: 7px 0 0;
  color: #a83c2c;
  font-size: 12px;
  font-weight: 700;
  line-height: 1.5;
}
.register-note {
  margin: 18px 0 0;
  padding: 11px 13px;
  border: 1.5px dashed #e0c9a4;
  border-radius: 11px;
  background: #fbf1de;
  color: #75583a;
  font-size: 11px;
  font-weight: 600;
  line-height: 1.6;
}
.field-label { display: block; margin-bottom: 10px; color: #3b2416; font-size: 12px; font-weight: 800; }
.login-form :deep(.el-input__wrapper) { min-height: 48px; padding: 0 15px; border-radius: 11px; background: #fdf6e7; box-shadow: 0 0 0 1.5px #d8c39e inset; }
.login-form :deep(.el-input__wrapper.is-focus) { box-shadow: 0 0 0 1.5px #c0492a inset, 0 0 0 3px rgba(192, 73, 42, .18); }
.login-form :deep(.el-input__prefix) { color: #75583a; font-size: 16px; }
.login-form :deep(.el-input__inner) { color: #2a1b12; font-size: 13px; }
.login-form :deep(.el-input__inner::placeholder) { color: #75583a; opacity: 1; }
.password-toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: var(--tap-min);
  min-height: var(--tap-min);
  margin-right: -10px;
  padding: 0;
  border: 0;
  border-radius: 8px;
  color: #75583a;
  background: transparent;
  cursor: pointer;
}
.password-toggle:hover { color: #b8432a; }
.password-toggle:focus-visible { outline: 3px solid #2a1b12; outline-offset: 1px; }
.form-error {
  display: flex; align-items: flex-start; gap: 7px;
  margin: -6px 0 14px; padding: 10px 12px;
  border: 1.5px solid #d9a294; border-radius: 10px;
  color: #a83c2c; background: #fbe9e2;
  font-size: 12px; line-height: 1.6; font-weight: 700;
}
.form-error:focus-visible { outline: 3px solid #2a1b12; outline-offset: 2px; }
.form-error .el-icon { flex-shrink: 0; margin-top: 2px; font-size: 15px; }
.login-button.el-button {
  width: 100%; min-height: 48px; height: 48px; margin-top: 6px;
  border: 2px solid #2a1b12; border-radius: 12px;
  background: var(--color-primary); color: #fff8ec;
  font-family: var(--font-ui); font-size: 14px; font-weight: 900; letter-spacing: 1px;
  box-shadow: 3px 3px 0 #2a1b12;
  transition: transform .15s, box-shadow .15s, background .15s;
}
.login-button.el-button:hover { background: #a8441f; color: #fff8ec; transform: translateY(-1px); box-shadow: 4px 4px 0 #2a1b12; }
.login-button.el-button:active { transform: translateY(2px); box-shadow: 1px 1px 0 #2a1b12; }
.login-button.el-button:focus-visible { outline: 3px solid #2a1b12; outline-offset: 3px; }
.login-button.el-button.is-disabled,
.login-button.el-button.is-disabled:hover {
  background: #8a6a45;
  color: #fff8ec;
  cursor: progress;
}
.button-arrow { margin-left: 10px; transition: transform .2s ease; }
.login-button:hover .button-arrow { transform: translateX(4px); }
.demo-box { margin-top: 22px; padding: 16px 17px 13px; border: 1.5px solid #e8d3ac; border-radius: 13px; background: #fbf1de; }
.demo-box-head { display: flex; justify-content: space-between; align-items: center; }
.demo-box-head > span { display: flex; align-items: center; gap: 7px; color: #5b3d1c; font-size: 11px; font-weight: 900; }
.demo-box-head i { width: 6px; height: 6px; border-radius: 50%; background: #5f6c40; }
.demo-box-head button {
  min-height: 36px;
  padding: 0 4px;
  border: 0;
  color: #b8432a;
  background: transparent;
  font-size: 11px;
  font-weight: 800;
  text-decoration: underline;
  cursor: pointer;
}
.demo-box-head button:hover { color: #96351c; }
.demo-credentials { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-top: 14px; }
.demo-credentials div { display: flex; align-items: center; justify-content: space-between; padding: 9px 11px; border: 1px solid #e0cba8; border-radius: 8px; background: #fff8ec; }
.demo-credentials small { color: #75583a; font-size: 10px; font-weight: 700; }
.demo-credentials strong { font-family: var(--font-data); color: #3b2416; font-size: 13px; font-weight: 700; letter-spacing: .5px; }
.demo-box > p { margin: 11px 0 0; color: #75583a; font-size: 10px; }
.form-bottom { display: flex; flex-wrap: wrap; justify-content: center; gap: 9px; margin-top: 22px; color: #75583a; font-size: 10px; font-weight: 600; }
.bottom-dot { color: #8a6a45; font-size: 7px; }

/* 弹窗进出场：遮罩淡入 + 卡片由右向左弹出 */
.login-modal-fade-enter-active, .login-modal-fade-leave-active { transition: opacity .3s cubic-bezier(.22, 1, .36, 1); }
.login-modal-fade-enter-from, .login-modal-fade-leave-to { opacity: 0; }
.login-modal-pop-enter-active, .login-modal-pop-leave-active { transition: transform .3s cubic-bezier(.22, 1, .36, 1), opacity .3s cubic-bezier(.22, 1, .36, 1); }
.login-modal-pop-enter-from, .login-modal-pop-leave-to { transform: translateX(80px) scale(.96); opacity: 0; }

/* ================= 响应式 ================= */
@media (max-width: 768px) {
  .login-lang-switcher {
    display: none;
  }
  .login-mobile-header {
    position: fixed;
    top: 0;
    left: 0;
    right: 0;
    z-index: 30;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: calc(8px + env(safe-area-inset-top)) 12px 8px;
    border-bottom: 1.5px solid #e3d2b4;
    background: rgba(255, 251, 240, 0.96);
    box-shadow: 0 4px 18px rgba(74, 45, 22, 0.1);
    backdrop-filter: blur(12px);
    box-sizing: border-box;
  }
  .lmh-brand {
    display: inline-flex;
    align-items: center;
    gap: 9px;
    min-width: 0;
  }
  .lmh-logo {
    flex: 0 0 32px;
    width: 32px;
    height: 32px;
    display: grid;
    place-items: center;
    border: 1.5px solid #2a1b12;
    border-radius: 10px;
    background: #c0492a;
    color: #fff8ec;
    font-family: var(--font-ui);
    font-size: 15px;
    font-weight: 900;
    box-shadow: 2px 2px 0 #2a1b12;
  }
  .lmh-name {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    color: #2a1b12;
    font-size: 17px;
    font-weight: 900;
    letter-spacing: 0.4px;
  }
  .lmh-lang {
    flex: 0 0 auto;
  }
  .lmh-lang :deep(.lang-switcher__hint) {
    display: none;
  }
  .lmh-lang :deep(.lang-switcher__btn) {
    min-width: 44px;
    min-height: 44px;
    font-size: 12px;
  }
  .entry-center {
    width: min(520px, 92vw);
    min-height: 100vh;
    min-height: 100dvh;
    padding: calc(74px + env(safe-area-inset-top)) 0 calc(32px + env(safe-area-inset-bottom));
    box-sizing: border-box;
  }
}

@media (max-width: 1200px) {
  .collage { display: none; }
  .entry-mobile-title { display: block; }
  .entry-board { background: rgba(253, 246, 231, .9); }
}
@media (max-width: 560px) {
  .entry-center { padding: calc(74px + env(safe-area-inset-top)) 0 calc(28px + env(safe-area-inset-bottom)); }
  .entry-board { padding: 24px 18px 20px; }
  .entry-login-button.el-button { width: 100%; height: 58px; font-size: 17px; }
  .flow-strip { flex-direction: column; align-items: stretch; gap: 8px; }
  .flow-arrow { transform: rotate(90deg); text-align: center; }
  .data-row { gap: 8px; }
  .data-num { font-size: 20px; }
  .login-modal-overlay { padding: 16px; }
  .login-modal-card { width: calc(100vw - 32px); border-radius: 18px; max-height: calc(100dvh - 32px); }
  .modal-header { padding: 18px 18px 14px; }
  .modal-body { padding: 18px 18px 22px; }
  .demo-credentials { gap: 7px; }
  .demo-credentials div { padding: 9px 8px; }
  .form-bottom { line-height: 1.7; }
}

@media (max-width: 420px) {
  .demo-credentials { grid-template-columns: 1fr; }
}

/* 移动端补充：弹窗内滚动、登录卡片不溢出、触控与长文本安全 */
@media (max-width: 768px) {
  .entry-board { max-width: 100%; overflow-wrap: anywhere; }
  .entry-login-button.el-button { min-height: 56px; white-space: normal; height: auto; }
  .login-modal-overlay { padding: 12px; }
  .login-modal-card {
    width: min(420px, calc(100vw - 24px));
    max-width: calc(100vw - 24px);
    max-height: calc(100dvh - 24px);
  }
  .modal-body {
    overscroll-behavior: contain;
    -webkit-overflow-scrolling: touch;
  }
  .login-modal-card .el-button { min-height: 44px; }
  .mode-btn { min-height: 44px; }
  .demo-box-head button { min-height: 44px; }
  .entry-actions .el-button { margin-left: 0; }
}

/* 尊重减少动态效果偏好 */
@media (prefers-reduced-motion: reduce) {
  .login-modal-fade-enter-active, .login-modal-fade-leave-active,
  .login-modal-pop-enter-active, .login-modal-pop-leave-active { transition-duration: 0.01ms; }
  .mode-btn, .register-entry-link { transition: none; }
}
</style>
