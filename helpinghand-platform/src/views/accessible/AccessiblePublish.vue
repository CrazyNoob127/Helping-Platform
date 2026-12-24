<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import VoiceRecordButton from '../../components/common/VoiceRecordButton.vue'
import { currentLocale, translate } from '../../i18n'
import {
  fetchAccessibleTaskStatus,
  mockAcceptAccessibleTask,
  publishAccessibleTask,
  type AccessiblePublishResult,
  type AccessibleStatus,
  type AccessibleUrgency
} from '../../api/accessible'
import { USE_MOCK, type ApiBusinessError } from '../../api/request'
import { transcribeAudio } from '../../api/asr'
import { recognizeText } from '../../api/lid'
import { formatRecognizedText, lidDisplayName, lidTagFor } from '../../utils/lidFormat'
import {
  canAlert,
  playTestAlert,
  startAlertLoop,
  stopAlert,
  unlockAudio
} from '../../utils/alertSound'
import type { RecorderErrorKey } from '../../utils/audioRecorder'

const { t } = useI18n()
const router = useRouter()

const SUB_STORAGE_KEY = 'dashou-accessible-subscription'
const DEFAULT_POLL_MS = 3000

/* ===================== 表单状态 ===================== */
const form = reactive({
  title: '',
  description: '',
  location: '',
  urgency: '普通' as AccessibleUrgency,
  langText: '',
  contact: ''
})

type FieldKey = 'title' | 'description' | 'location' | 'lang' | 'contact'
const errors = reactive<Record<FieldKey, string>>({
  title: '',
  description: '',
  location: '',
  lang: '',
  contact: ''
})
const summaryText = ref('')
const errorList = ref<Array<{ field: FieldKey; messageKey: string }>>([])
const submitting = ref(false)

const summaryRef = ref<HTMLElement | null>(null)
const titleInputRef = ref<HTMLInputElement | null>(null)
const descInputRef = ref<HTMLTextAreaElement | null>(null)
const locationInputRef = ref<HTMLInputElement | null>(null)
const langInputRef = ref<HTMLInputElement | null>(null)
const contactInputRef = ref<HTMLInputElement | null>(null)
const resultHeadingRef = ref<HTMLElement | null>(null)

/* ===================== 语音输入（FunASR，无 Whisper 兜底；失败可手输） ===================== */
const voiceBusy = ref(false)
const voiceStatus = ref('')
const recognizedText = ref('')

const RECORDER_ERROR_KEYS: Record<RecorderErrorKey, string> = {
  denied: 'accessible.voiceDenied',
  notFound: 'accessible.voiceDenied',
  busy: 'accessible.voiceError',
  unsupported: 'accessible.voiceUnsupported',
  empty: 'accessible.voiceEmpty',
  unknown: 'accessible.voiceError'
}

function fillLanguageFromLid(code: string, languageName: string) {
  if (form.langText.trim()) return
  const tag = lidTagFor(code, currentLocale.value, languageName)
  if (tag) form.langText = tag
}

async function handleRecorded(blob: Blob) {
  if (voiceBusy.value) return
  voiceBusy.value = true
  voiceStatus.value = t('accessible.voiceBusy')
  try {
    // 仅调用 FunASR 转写接口；失败时明确提示改用手动输入，不切换其他识别引擎
    const result = await transcribeAudio(blob)
    const text = (result.text || '').trim()
    if (!text) {
      voiceStatus.value = t('accessible.voiceEmpty')
      await nextTick()
      descInputRef.value?.focus()
      return
    }
    const merged = form.description.trim() ? `${form.description.trim()}\n${text}` : text
    form.description = merged.slice(0, 500)
    clearError('description')
    const langName = lidDisplayName(result.languageCode, result.languageName, currentLocale.value) || result.languageName || ''
    recognizedText.value = formatRecognizedText(text, langName || undefined)
    fillLanguageFromLid(result.languageCode, result.languageName || langName)
    voiceStatus.value = t('accessible.voiceSuccess')
  } catch {
    // 任何 ASR 错误都不回退 Whisper，直接引导手动输入
    voiceStatus.value = t('accessible.voiceFailed')
    await nextTick()
    descInputRef.value?.focus()
  } finally {
    voiceBusy.value = false
  }
}

async function handleRecorderError(key: RecorderErrorKey) {
  voiceStatus.value = t(RECORDER_ERROR_KEYS[key] ?? 'accessible.voiceError')
  await nextTick()
  descInputRef.value?.focus()
}

/* ===================== 沟通语言：可自填 + 本地 LID ===================== */
const lidBusy = ref(false)
const lidStatus = ref('')

async function handleLid() {
  if (lidBusy.value) return
  const text = form.description.trim()
  if (!text) {
    lidStatus.value = t('accessible.lidEmpty')
    descInputRef.value?.focus()
    return
  }
  lidBusy.value = true
  lidStatus.value = t('accessible.lidBusy')
  try {
    const lid = await recognizeText(text.slice(0, 1000))
    const langName = lidDisplayName(lid.languageCode, lid.languageName, currentLocale.value) || lid.languageName || ''
    recognizedText.value = formatRecognizedText(lid.text || text, langName || undefined)
    fillLanguageFromLid(lid.languageCode, lid.languageName || langName)
    lidStatus.value = t('accessible.lidSuccess')
  } catch {
    lidStatus.value = t('accessible.lidFailed')
  } finally {
    lidBusy.value = false
  }
}

/* ===================== 校验 ===================== */
function clearError(field: FieldKey) {
  if (errors[field]) errors[field] = ''
  if (summaryText.value) {
    summaryText.value = ''
    errorList.value = []
  }
}

function parseLangTags(): string[] {
  return form.langText
    .split(/[，,、;；]/)
    .map((item) => item.trim())
    .filter(Boolean)
}

function validate(): boolean {
  const found: Array<{ field: FieldKey; messageKey: string }> = []
  const title = form.title.trim()
  const titleLen = Array.from(title).length
  if (!title) found.push({ field: 'title', messageKey: 'accessible.titleErrorRequired' })
  else if (titleLen < 2 || titleLen > 40) found.push({ field: 'title', messageKey: 'accessible.titleErrorLength' })

  const desc = form.description.trim()
  const descLen = Array.from(desc).length
  if (!desc) found.push({ field: 'description', messageKey: 'accessible.descErrorRequired' })
  else if (descLen < 5 || descLen > 500) found.push({ field: 'description', messageKey: 'accessible.descErrorLength' })

  const location = form.location.trim()
  const locationLen = Array.from(location).length
  if (!location) found.push({ field: 'location', messageKey: 'accessible.locationErrorRequired' })
  else if (locationLen > 80) found.push({ field: 'location', messageKey: 'accessible.locationErrorLength' })

  const tags = parseLangTags()
  if (tags.length > 5) found.push({ field: 'lang', messageKey: 'accessible.langTooMany' })
  else if (tags.some((tag) => Array.from(tag).length > 16)) {
    found.push({ field: 'lang', messageKey: 'accessible.langTooLong' })
  }

  const contact = form.contact.trim()
  if (Array.from(contact).length > 60) found.push({ field: 'contact', messageKey: 'accessible.contactErrorLength' })

  errors.title = ''
  errors.description = ''
  errors.location = ''
  errors.lang = ''
  errors.contact = ''
  for (const item of found) errors[item.field] = item.messageKey

  errorList.value = found
  if (found.length) {
    summaryText.value = t('accessible.errorSummary', { count: found.length })
    return false
  }
  summaryText.value = ''
  return true
}

function errorText(key: string): string {
  if (!key) return ''
  return t(key)
}

/* ===================== 发布与订阅 ===================== */
interface PublishedState extends AccessiblePublishResult {
  accepted: boolean
  helperName: string
  acceptedAt: string
  urgency: string
  contact: string
}

const published = ref<PublishedState | null>(null)
const pollError = ref('')
const alertEnabled = ref(true)
const alertRinging = ref(false)
const notifierStatus = ref('')

// 常驻 aria-live 区域：先渲染空容器，后续只写入最终文案，避免逐帧播报
const livePolite = ref('')
const liveAssertive = ref('')

let acceptedAlerted = false
let pollTimer: number | null = null
let pollingActive = false
let pollInterval = DEFAULT_POLL_MS
let pollFailing = false

function persistSubscription(taskId: string, credential: string, title: string) {
  try {
    sessionStorage.setItem(SUB_STORAGE_KEY, JSON.stringify({ taskId, credential, title }))
  } catch {
    // sessionStorage 不可用时不影响本次页面内订阅
  }
}

function readSubscription(): { taskId: string; credential: string; title?: string } | null {
  try {
    const raw = sessionStorage.getItem(SUB_STORAGE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as { taskId?: string; credential?: string; title?: string }
    if (!parsed || !parsed.taskId || !parsed.credential) return null
    return { taskId: parsed.taskId, credential: parsed.credential, title: parsed.title }
  } catch {
    return null
  }
}

function clearSubscription() {
  try {
    sessionStorage.removeItem(SUB_STORAGE_KEY)
  } catch {
    // 忽略
  }
}

function statusKey(status: string): string {
  switch (status) {
    case '进行中':
      return 'accessible.statusInProgress'
    case '待处理':
      return 'accessible.statusPending'
    case '已完成':
      return 'accessible.statusDone'
    case '已取消':
      return 'accessible.statusCancelled'
    case '已关闭':
      return 'accessible.statusClosed'
    case '招募中':
    default:
      return 'accessible.statusRecruiting'
  }
}

function statusLabel(status: string): string {
  return statusKey(status) === 'accessible.statusRecruiting' && status !== '招募中'
    ? status
    : t(statusKey(status))
}

function statusClass(status: string): string {
  if (status === '招募中') return 'is-recruiting'
  if (status === '进行中' || status === '待处理') return 'is-progress'
  if (status === '已完成') return 'is-done'
  return 'is-closed'
}

function applyStatus(next: AccessibleStatus) {
  const prev = published.value
  if (!prev) return
  const prevStatus = prev.status
  published.value = {
    ...prev,
    status: next.status,
    accepted: next.accepted,
    helperName: next.helperName || prev.helperName,
    acceptedAt: next.acceptedAt || prev.acceptedAt,
    urgency: next.urgency || prev.urgency,
    contact: next.contact ?? prev.contact,
    pollIntervalMs: next.pollIntervalMs || prev.pollIntervalMs
  }

  if (next.accepted && !acceptedAlerted) {
    acceptedAlerted = true
    const helper = next.helperName || t('accessible.acceptedUnknownHelper')
    if (alertEnabled.value) {
      unlockAudio()
      startAlertLoop()
      alertRinging.value = true
    }
    // 关键节点用 assertive 播报一次“被接取”；后续状态变化用 polite
    liveAssertive.value = t('accessible.acceptedAnnounce', {
      name: helper,
      status: statusLabel(next.status)
    })
  } else if (next.status !== prevStatus) {
    livePolite.value = t('accessible.statusChangedAnnounce', { status: statusLabel(next.status) })
  }
}

function scheduleNext(delay = pollInterval) {
  if (!pollingActive) return
  pollTimer = window.setTimeout(() => void pollOnce(), Math.max(1000, delay))
}

function startPolling(delay = pollInterval) {
  stopPolling()
  pollingActive = true
  scheduleNext(delay)
}

function stopPolling() {
  pollingActive = false
  if (pollTimer !== null) {
    window.clearTimeout(pollTimer)
    pollTimer = null
  }
}

async function pollOnce() {
  pollTimer = null
  const current = published.value
  if (!current || !pollingActive) return
  try {
    const status = await fetchAccessibleTaskStatus(current.taskId, current.credential)
    if (!published.value || published.value.taskId !== current.taskId) return
    pollFailing = false
    pollError.value = ''
    pollInterval = status.pollIntervalMs || pollInterval
    applyStatus(status)
  } catch (error) {
    if (!published.value || published.value.taskId !== current.taskId) return
    const key = (error as ApiBusinessError | undefined)?.messageKey
    if (key === 'accessible.invalidCredential') {
      // 凭证失效时停止轮询并给出明确提示，界面保留已发布信息
      stopPolling()
      pollError.value = t('accessible.queryFailed')
      livePolite.value = t('accessible.queryFailed')
      return
    }
    if (!pollFailing) {
      pollFailing = true
      pollError.value = t('accessible.pollError')
    }
  } finally {
    if (pollingActive) scheduleNext(pollInterval)
  }
}

/* ===================== 提交发布 ===================== */
async function focusSummary() {
  await nextTick()
  summaryRef.value?.focus()
}

async function handleSubmit() {
  if (submitting.value) return
  liveAssertive.value = ''
  if (!validate()) {
    await focusSummary()
    return
  }
  submitting.value = true
  // 在用户提交手势内解锁 Web Audio，便于稍后被接取时自动播放提示音
  unlockAudio()
  try {
    const result = await publishAccessibleTask({
      title: form.title.trim(),
      description: form.description.trim(),
      location: form.location.trim(),
      urgency: form.urgency,
      langTags: parseLangTags(),
      contact: form.contact.trim() || undefined
    })
    acceptedAlerted = false
    pollFailing = false
    pollError.value = ''
    notifierStatus.value = ''
    pollInterval = result.pollIntervalMs || DEFAULT_POLL_MS
    published.value = {
      ...result,
      accepted: false,
      helperName: '',
      acceptedAt: '',
      urgency: form.urgency,
      contact: form.contact.trim()
    }
    persistSubscription(result.taskId, result.credential, result.title)
    liveAssertive.value = t('accessible.publishedAnnounce', { id: result.taskId })
    startPolling(pollInterval)
    await nextTick()
    resultHeadingRef.value?.focus()
  } catch (error) {
    const key = (error as ApiBusinessError | undefined)?.messageKey
    const raw = error instanceof Error ? error.message : ''
    const detail = raw && raw !== key ? raw : key ? translate(key) : translate('error.requestFailed')
    summaryText.value = `${t('accessible.errorSummaryPrefix')}${detail}`
    errorList.value = []
    await focusSummary()
  } finally {
    submitting.value = false
  }
}

/* ===================== 查询已有悬赏（匿名凭证） ===================== */
const query = reactive({ taskId: '', credential: '' })
const queryBusy = ref(false)
const queryError = ref('')

function adoptStatus(taskId: string, credential: string, status: AccessibleStatus, announce: boolean) {
  acceptedAlerted = status.accepted
  pollFailing = false
  pollError.value = ''
  pollInterval = status.pollIntervalMs || DEFAULT_POLL_MS
  published.value = {
    taskId: status.taskId || taskId,
    title: status.title,
    status: status.status,
    credential,
    pollIntervalMs: pollInterval,
    notice: '',
    accepted: status.accepted,
    helperName: status.helperName,
    acceptedAt: status.acceptedAt,
    urgency: status.urgency,
    contact: status.contact
  }
  persistSubscription(taskId, credential, status.title)
  if (announce && status.accepted) {
    livePolite.value = t('accessible.acceptedAnnounce', {
      name: status.helperName || t('accessible.acceptedUnknownHelper'),
      status: statusLabel(status.status)
    })
  }
  startPolling(pollInterval)
}

async function handleQuery() {
  if (queryBusy.value) return
  queryError.value = ''
  const taskId = query.taskId.trim()
  const credential = query.credential.trim()
  if (!taskId || !credential) {
    queryError.value = t('accessible.queryErrorEmpty')
    return
  }
  queryBusy.value = true
  try {
    const status = await fetchAccessibleTaskStatus(taskId, credential)
    adoptStatus(taskId, credential, status, true)
    await nextTick()
    resultHeadingRef.value?.focus()
  } catch {
    queryError.value = t('accessible.queryFailed')
  } finally {
    queryBusy.value = false
  }
}

/* ===================== 提醒开关 / 测试 / 停止 ===================== */
watch(alertEnabled, (enabled) => {
  if (!enabled) {
    stopAlert()
    alertRinging.value = false
    notifierStatus.value = t('accessible.alertOffAnnounce')
    livePolite.value = t('accessible.alertOffAnnounce')
  } else {
    unlockAudio()
    notifierStatus.value = t('accessible.alertOnAnnounce')
    livePolite.value = t('accessible.alertOnAnnounce')
  }
})

function handleTestAlert() {
  unlockAudio()
  const supported = canAlert()
  playTestAlert()
  const text = supported ? t('accessible.testAnnounce') : t('accessible.testUnavailable')
  notifierStatus.value = text
  liveAssertive.value = text
}

function handleStopAlert() {
  stopAlert()
  alertRinging.value = false
  notifierStatus.value = t('accessible.stopAnnounce')
  livePolite.value = t('accessible.stopAnnounce')
}

async function handleMockAccept() {
  const current = published.value
  if (!current || !USE_MOCK) return
  try {
    const status = await mockAcceptAccessibleTask(current.taskId, current.credential)
    applyStatus(status)
  } catch {
    pollError.value = t('accessible.queryFailed')
  }
}

/* ===================== 再发布一条 / 返回 ===================== */
async function handleNewPublish() {
  stopPolling()
  stopAlert()
  alertRinging.value = false
  alertEnabled.value = true
  acceptedAlerted = false
  published.value = null
  clearSubscription()
  form.title = ''
  form.description = ''
  form.location = ''
  form.urgency = '普通'
  form.langText = ''
  form.contact = ''
  errors.title = ''
  errors.description = ''
  errors.location = ''
  errors.lang = ''
  errors.contact = ''
  summaryText.value = ''
  errorList.value = []
  recognizedText.value = ''
  voiceStatus.value = ''
  lidStatus.value = ''
  notifierStatus.value = ''
  pollError.value = ''
  queryError.value = ''
  livePolite.value = ''
  liveAssertive.value = ''
  await nextTick()
  titleInputRef.value?.focus()
}

function handleBackToLogin() {
  stopPolling()
  stopAlert()
  void router.push('/login')
}

/* ===================== 生命周期：恢复本标签页的订阅 ===================== */
onMounted(async () => {
  const sub = readSubscription()
  if (!sub) return
  try {
    const status = await fetchAccessibleTaskStatus(sub.taskId, sub.credential)
    adoptStatus(sub.taskId, sub.credential, status, false)
  } catch {
    clearSubscription()
  }
})

onBeforeUnmount(() => {
  stopPolling()
  stopAlert()
})
</script>

<template>
  <div class="ap-page">
    <a class="skip-link" href="#accessible-main">
      {{ published ? t('accessible.publishedTitle') : t('accessible.skipToForm') }}
    </a>

    <main id="accessible-main" class="ap-main" tabindex="-1">
      <div class="ap-topbar">
        <span class="ap-brand">
          <span class="ap-brand-mark" aria-hidden="true">搭</span>
          <span>搭把手 · {{ t('accessible.entryBadge') }}</span>
        </span>
        <router-link to="/login" class="ap-back" :aria-label="`${t('accessible.backToLogin')}，${t('accessible.backToLoginHint')}`">
          <span aria-hidden="true">←</span>
          <span>{{ t('accessible.backToLogin') }}</span>
        </router-link>
      </div>

      <h1 class="ap-h1">{{ t('accessible.h1') }}</h1>
      <p class="ap-intro">{{ t('accessible.pageIntro') }}</p>

      <!-- 屏幕阅读器播报区：常驻空容器，只在开始 / 发布成功 / 被接取 / 状态变化时写入 -->
      <div class="sr-only" aria-live="polite" aria-atomic="true">{{ livePolite }}</div>
      <div class="sr-only" role="alert" aria-live="assertive" aria-atomic="true">{{ liveAssertive }}</div>

      <!-- ===================== 发布表单 ===================== -->
      <section v-if="!published" class="ap-section" aria-labelledby="ap-form-title">
        <h2 id="ap-form-title" class="ap-h2">{{ t('accessible.groupBasic') }}</h2>
        <p class="ap-section-hint">{{ t('accessible.groupBasicHint') }}</p>

        <div
          v-if="summaryText"
          ref="summaryRef"
          class="ap-summary"
          role="alert"
          tabindex="-1"
          aria-labelledby="ap-summary-title"
        >
          <strong id="ap-summary-title"><span aria-hidden="true">⚠ </span>{{ summaryText }}</strong>
          <ul v-if="errorList.length" class="ap-summary-list">
            <li v-for="item in errorList" :key="item.field">{{ t(item.messageKey) }}</li>
          </ul>
        </div>

        <form
          id="accessible-form"
          class="ap-card"
          novalidate
          :aria-busy="submitting ? 'true' : undefined"
          @submit.prevent="handleSubmit"
        >
          <!-- 标题 -->
          <div class="ap-field">
            <label for="ap-title" class="ap-label">
              {{ t('accessible.titleLabel') }}
              <span class="ap-req" aria-hidden="true">*</span>
              <span class="sr-only">（{{ t('accessible.titleRequired') }}）</span>
            </label>
            <input
              id="ap-title"
              ref="titleInputRef"
              v-model="form.title"
              type="text"
              class="ap-input"
              :class="{ 'is-invalid': !!errors.title }"
              maxlength="40"
              autocomplete="off"
              :placeholder="t('accessible.titlePlaceholder')"
              aria-required="true"
              :aria-invalid="errors.title ? 'true' : 'false'"
              aria-describedby="ap-title-hint ap-title-error"
              @input="clearError('title')"
            />
            <p id="ap-title-hint" class="ap-hint">{{ t('accessible.titleHint') }}</p>
            <p id="ap-title-error" class="ap-error" :class="{ 'sr-only': !errors.title }">
              <span v-if="errors.title" aria-hidden="true">⚠ </span>{{ errorText(errors.title) }}
            </p>
          </div>

          <!-- 描述 + 语音输入 -->
          <div class="ap-field">
            <label for="ap-desc" class="ap-label">
              {{ t('accessible.descLabel') }}
              <span class="ap-req" aria-hidden="true">*</span>
              <span class="sr-only">（{{ t('accessible.titleRequired') }}）</span>
            </label>
            <textarea
              id="ap-desc"
              ref="descInputRef"
              v-model="form.description"
              class="ap-input ap-textarea"
              :class="{ 'is-invalid': !!errors.description }"
              rows="6"
              maxlength="500"
              :placeholder="t('accessible.descPlaceholder')"
              aria-required="true"
              :aria-invalid="errors.description ? 'true' : 'false'"
              aria-describedby="ap-desc-hint ap-desc-error ap-voice-status ap-recognized"
              @input="clearError('description')"
            ></textarea>
            <p id="ap-desc-hint" class="ap-hint">{{ t('accessible.descHint') }}</p>
            <p id="ap-desc-error" class="ap-error" :class="{ 'sr-only': !errors.description }">
              <span v-if="errors.description" aria-hidden="true">⚠ </span>{{ errorText(errors.description) }}
            </p>

            <div class="ap-voice">
              <div class="ap-voice-btn">
                <VoiceRecordButton
                  :label="t('accessible.voiceLabel')"
                  :stop-label="t('accessible.voiceStopLabel')"
                  :cancel-label="t('accessible.voiceCancelLabel')"
                  :busy="voiceBusy"
                  :disabled="submitting"
                  @recorded="handleRecorded"
                  @error="handleRecorderError"
                />
              </div>
              <p class="ap-hint ap-voice-hint">{{ t('accessible.voiceHint') }}</p>
              <p id="ap-voice-status" class="ap-status-line" role="status" aria-live="polite">
                <span v-if="voiceBusy" class="ap-busy-dot" aria-hidden="true"></span>{{ voiceStatus }}
              </p>
              <p v-if="recognizedText" id="ap-recognized" class="ap-recognized" tabindex="-1">
                <span aria-hidden="true">🔤 </span>{{ t('accessible.lidResultPrefix') }}{{ recognizedText }}
              </p>
            </div>
          </div>

          <!-- 地点 -->
          <div class="ap-field">
            <label for="ap-location" class="ap-label">
              {{ t('accessible.locationLabel') }}
              <span class="ap-req" aria-hidden="true">*</span>
              <span class="sr-only">（{{ t('accessible.titleRequired') }}）</span>
            </label>
            <input
              id="ap-location"
              ref="locationInputRef"
              v-model="form.location"
              type="text"
              class="ap-input"
              :class="{ 'is-invalid': !!errors.location }"
              maxlength="80"
              autocomplete="off"
              :placeholder="t('accessible.locationPlaceholder')"
              aria-required="true"
              :aria-invalid="errors.location ? 'true' : 'false'"
              aria-describedby="ap-location-hint ap-location-error"
              @input="clearError('location')"
            />
            <p id="ap-location-hint" class="ap-hint">{{ t('accessible.locationHint') }}</p>
            <p id="ap-location-error" class="ap-error" :class="{ 'sr-only': !errors.location }">
              <span v-if="errors.location" aria-hidden="true">⚠ </span>{{ errorText(errors.location) }}
            </p>
          </div>

          <!-- 紧急程度：原生 radio + 文字“已选择”，不只靠颜色区分 -->
          <fieldset class="ap-fieldset" aria-describedby="ap-urgency-hint">
            <legend class="ap-legend">
              {{ t('accessible.urgencyLegend') }}
              <span class="ap-req" aria-hidden="true">*</span>
              <span class="sr-only">（{{ t('accessible.titleRequired') }}）</span>
            </legend>
            <div class="ap-choices">
              <label class="ap-choice" :class="{ 'is-checked': form.urgency === '普通' }">
                <input
                  v-model="form.urgency"
                  class="ap-radio"
                  type="radio"
                  name="ap-urgency"
                  value="普通"
                  required
                />
                <span class="ap-choice-body">
                  <strong>{{ t('accessible.urgencyNormal') }}</strong>
                  <small>{{ t('accessible.urgencyNormalHint') }}</small>
                </span>
                <span v-if="form.urgency === '普通'" class="ap-choice-flag">
                  <span aria-hidden="true">✓ </span>{{ t('accessible.selected') }}
                </span>
              </label>
              <label class="ap-choice ap-choice-urgent" :class="{ 'is-checked': form.urgency === '紧急' }">
                <input
                  v-model="form.urgency"
                  class="ap-radio"
                  type="radio"
                  name="ap-urgency"
                  value="紧急"
                />
                <span class="ap-choice-body">
                  <strong>⚡ {{ t('accessible.urgencyUrgent') }}</strong>
                  <small>{{ t('accessible.urgencyUrgentHint') }}</small>
                </span>
                <span v-if="form.urgency === '紧急'" class="ap-choice-flag">
                  <span aria-hidden="true">✓ </span>{{ t('accessible.selected') }}
                </span>
              </label>
            </div>
            <p id="ap-urgency-hint" class="ap-hint">{{ t('accessible.urgencyHint') }}</p>
          </fieldset>

          <!-- 沟通语言：可自填 + 本地 LID -->
          <div class="ap-field">
            <label for="ap-lang" class="ap-label">{{ t('accessible.langLabel') }}</label>
            <input
              id="ap-lang"
              ref="langInputRef"
              v-model="form.langText"
              type="text"
              class="ap-input"
              :class="{ 'is-invalid': !!errors.lang }"
              maxlength="80"
              autocomplete="off"
              :placeholder="t('accessible.langPlaceholder')"
              :aria-invalid="errors.lang ? 'true' : 'false'"
              aria-describedby="ap-lang-hint ap-lang-error ap-lid-status"
              @input="clearError('lang')"
            />
            <p id="ap-lang-hint" class="ap-hint">{{ t('accessible.langHint') }}</p>
            <p id="ap-lang-error" class="ap-error" :class="{ 'sr-only': !errors.lang }">
              <span v-if="errors.lang" aria-hidden="true">⚠ </span>{{ errorText(errors.lang) }}
            </p>
            <div class="ap-actions">
              <button
                type="button"
                class="ap-btn-secondary"
                :disabled="lidBusy || submitting"
                :aria-busy="lidBusy ? 'true' : 'false'"
                @click="handleLid"
              >
                <span v-if="lidBusy" class="ap-busy-dot" aria-hidden="true"></span>
                {{ lidBusy ? t('accessible.lidBusy') : t('accessible.lidButton') }}
              </button>
            </div>
            <p id="ap-lid-status" class="ap-status-line" role="status" aria-live="polite">{{ lidStatus }}</p>
          </div>

          <!-- 联系方式（选填） -->
          <div class="ap-field">
            <label for="ap-contact" class="ap-label">{{ t('accessible.contactLabel') }}</label>
            <input
              id="ap-contact"
              ref="contactInputRef"
              v-model="form.contact"
              type="text"
              class="ap-input"
              :class="{ 'is-invalid': !!errors.contact }"
              maxlength="60"
              autocomplete="tel"
              :placeholder="t('accessible.contactPlaceholder')"
              :aria-invalid="errors.contact ? 'true' : 'false'"
              aria-describedby="ap-contact-hint ap-contact-error"
              @input="clearError('contact')"
            />
            <p id="ap-contact-hint" class="ap-hint">{{ t('accessible.contactHint') }}</p>
            <p id="ap-contact-error" class="ap-error" :class="{ 'sr-only': !errors.contact }">
              <span v-if="errors.contact" aria-hidden="true">⚠ </span>{{ errorText(errors.contact) }}
            </p>
          </div>

          <button
            type="submit"
            class="ap-btn-primary ap-submit"
            :disabled="submitting"
            :aria-busy="submitting ? 'true' : 'false'"
          >
            <span v-if="submitting" class="ap-busy-dot ap-busy-dot--dark" aria-hidden="true"></span>
            {{ submitting ? t('accessible.submitting') : t('accessible.submit') }}
          </button>
        </form>

        <!-- 已有任务：用任务编号 + 匿名凭证查询并订阅 -->
        <details class="ap-details ap-query">
          <summary>{{ t('accessible.queryTitle') }}</summary>
          <div class="ap-details-body">
            <p class="ap-hint">{{ t('accessible.queryHint') }}</p>
            <div class="ap-field">
              <label for="ap-query-id" class="ap-label">{{ t('accessible.queryIdLabel') }}</label>
              <input
                id="ap-query-id"
                v-model="query.taskId"
                type="text"
                class="ap-input"
                autocomplete="off"
                :placeholder="t('accessible.queryIdPlaceholder')"
                aria-describedby="ap-query-error"
              />
            </div>
            <div class="ap-field">
              <label for="ap-query-cred" class="ap-label">{{ t('accessible.queryCredLabel') }}</label>
              <input
                id="ap-query-cred"
                v-model="query.credential"
                type="text"
                class="ap-input"
                autocomplete="off"
                :placeholder="t('accessible.queryCredPlaceholder')"
                aria-describedby="ap-query-error"
              />
            </div>
            <p id="ap-query-error" class="ap-error" :class="{ 'sr-only': !queryError }" role="alert">
              <span v-if="queryError" aria-hidden="true">⚠ </span>{{ queryError }}
            </p>
            <div class="ap-actions">
              <button
                type="button"
                class="ap-btn-secondary"
                :disabled="queryBusy"
                :aria-busy="queryBusy ? 'true' : 'false'"
                @click="handleQuery"
              >
                <span v-if="queryBusy" class="ap-busy-dot" aria-hidden="true"></span>
                {{ queryBusy ? t('accessible.queryBusy') : t('accessible.queryBtn') }}
              </button>
            </div>
          </div>
        </details>
      </section>

      <!-- ===================== 发布成功 + 订阅提醒 ===================== -->
      <section v-else class="ap-result ap-section" aria-labelledby="ap-result-title">
        <div class="ap-banner-ok">
          <h2 id="ap-result-title" ref="resultHeadingRef" class="ap-result-title" tabindex="-1">
            <span aria-hidden="true">✓ </span>{{ t('accessible.publishedTitle') }}
          </h2>
          <p class="ap-banner-text">
            {{ t('accessible.publishedAnnounce', { id: published.taskId }) }}
          </p>
        </div>

        <!-- 被接取后的高对比视觉提示：不依赖声音/震动/颜色，始终带文字 -->
        <div v-if="published.accepted" class="ap-banner-alert" aria-live="off">
          <strong class="ap-banner-alert-title">
            <span aria-hidden="true">🔔 </span>{{ t('accessible.acceptedTitle') }}
          </strong>
          <span class="ap-banner-alert-detail">
            {{ t('accessible.acceptedDetail', {
              name: published.helperName || t('accessible.acceptedUnknownHelper'),
              status: statusLabel(published.status)
            }) }}
          </span>
          <span v-if="alertRinging" class="ap-banner-alert-note">{{ t('accessible.alertRingingNote') }}</span>
        </div>

        <div class="ap-card">
          <dl class="ap-dl">
            <div class="ap-dl-row">
              <dt>{{ t('accessible.publishedIdLabel') }}</dt>
              <dd><code class="ap-code">{{ published.taskId }}</code></dd>
            </div>
            <div class="ap-dl-row">
              <dt>{{ t('accessible.statusLabel') }}</dt>
              <dd>
                <span class="ap-status" :class="statusClass(published.status)">
                  {{ statusLabel(published.status) }}
                </span>
              </dd>
            </div>
            <div v-if="published.accepted" class="ap-dl-row">
              <dt>{{ t('accessible.helperLabel') }}</dt>
              <dd>{{ published.helperName || t('accessible.acceptedUnknownHelper') }}</dd>
            </div>
            <div v-if="published.accepted && published.acceptedAt" class="ap-dl-row">
              <dt>{{ t('accessible.acceptedAtLabel') }}</dt>
              <dd>{{ published.acceptedAt }}</dd>
            </div>
            <div class="ap-dl-row">
              <dt>{{ t('accessible.contactSavedLabel') }}</dt>
              <dd>{{ published.contact || t('accessible.contactNone') }}</dd>
            </div>
            <div class="ap-dl-row">
              <dt>{{ t('accessible.credentialLabel') }}</dt>
              <dd>
                <code class="ap-code ap-code-cred">{{ published.credential }}</code>
                <p class="ap-hint">{{ t('accessible.credentialHint') }}</p>
              </dd>
            </div>
          </dl>

          <p class="ap-hint ap-poll-note">{{ t('accessible.pollingNote') }}</p>
          <p v-if="pollError" class="ap-error" role="status" aria-live="polite">
            <span aria-hidden="true">⚠ </span>{{ pollError }}
          </p>
        </div>

        <!-- 提醒设置：开关 / 测试提醒 / 停止提醒 -->
        <fieldset class="ap-card ap-notifier">
          <legend class="ap-legend">{{ t('accessible.notifierLegend') }}</legend>
          <label class="ap-switch-row" for="ap-alert-toggle">
            <input
              id="ap-alert-toggle"
              v-model="alertEnabled"
              class="ap-switch"
              type="checkbox"
              role="switch"
              aria-describedby="ap-alert-toggle-hint"
            />
            <span class="ap-switch-body">
              <strong>{{ t('accessible.notifierSwitchLabel') }}</strong>
              <small id="ap-alert-toggle-hint">{{ t('accessible.notifierSwitchHint') }}</small>
            </span>
          </label>
          <div class="ap-actions">
            <button type="button" class="ap-btn-secondary" @click="handleTestAlert">
              {{ t('accessible.testBtn') }}
            </button>
            <button type="button" class="ap-btn-danger" @click="handleStopAlert">
              {{ t('accessible.stopBtn') }}
            </button>
            <button v-if="USE_MOCK" type="button" class="ap-btn-secondary" @click="handleMockAccept">
              {{ t('accessible.mockDemoBtn') }}
            </button>
          </div>
          <p v-if="USE_MOCK" class="ap-hint">{{ t('accessible.mockDemoNote') }}</p>
          <p class="ap-status-line" role="status" aria-live="polite">{{ notifierStatus }}</p>
        </fieldset>

        <!-- iOS / 后台标签页限制说明 -->
        <details class="ap-details">
          <summary>{{ t('accessible.iosTitle') }}</summary>
          <div class="ap-details-body">
            <ul class="ap-notes-list">
              <li>{{ t('accessible.iosNote1') }}</li>
              <li>{{ t('accessible.iosNote2') }}</li>
              <li>{{ t('accessible.iosNote3') }}</li>
            </ul>
          </div>
        </details>

        <div class="ap-actions ap-result-actions">
          <button type="button" class="ap-btn-primary" @click="handleNewPublish">
            {{ t('accessible.newPublishBtn') }}
          </button>
          <button type="button" class="ap-btn-secondary" @click="handleBackToLogin">
            {{ t('accessible.backToLoginBtn') }}
          </button>
        </div>
      </section>
    </main>
  </div>
</template>

<style scoped>
/* ===================== 页面基底：高对比深色面板 ===================== */
.ap-page {
  min-height: 100vh;
  background: #14110f;
  color: #fff8ec;
  font-family: var(--font-ui, 'PingFang SC', 'Microsoft YaHei', sans-serif);
  font-size: 18px;
  line-height: 1.65;
  overflow-x: hidden;
}
.ap-main {
  width: 100%;
  max-width: 860px;
  margin: 0 auto;
  padding: 20px clamp(14px, 4vw, 32px) 72px;
  box-sizing: border-box;
}
.ap-main:focus-visible {
  outline: 4px solid #ffd76a;
  outline-offset: -4px;
}

/* 页面内统一的高对比焦点环：深色底用亮黄，亮色控件用深墨 + 亮黄外环 */
.ap-page :where(a, button, input, textarea, summary, [tabindex]):focus-visible {
  outline: 4px solid #ffd76a;
  outline-offset: 3px;
  box-shadow: 0 0 0 7px #14110f;
}
.ap-btn-primary:focus-visible,
.ap-btn-danger:focus-visible,
.ap-switch:focus-visible {
  outline: 4px solid #fff8ec;
  outline-offset: 3px;
  box-shadow: 0 0 0 7px #14110f;
}

.ap-topbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 0 16px;
  border-bottom: 3px solid #ffd76a;
}
.ap-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-size: 18px;
  font-weight: 900;
  color: #fff8ec;
}
.ap-brand-mark {
  display: inline-grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: #ffd76a;
  color: #14110f;
  font-size: 22px;
  font-weight: 900;
  border: 2px solid #fff8ec;
}
.ap-back {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 52px;
  padding: 10px 18px;
  border: 3px solid #ffd76a;
  border-radius: 12px;
  background: #14110f;
  color: #ffd76a;
  font-size: 18px;
  font-weight: 900;
  text-decoration: none;
  transition: background 0.15s ease, color 0.15s ease;
}
.ap-back:hover {
  background: #ffd76a;
  color: #14110f;
}

.ap-h1 {
  margin: 22px 0 10px;
  font-size: clamp(28px, 5vw, 40px);
  line-height: 1.25;
  font-weight: 900;
  color: #fff8ec;
  letter-spacing: 0.5px;
  overflow-wrap: anywhere;
}
.ap-intro {
  margin: 0 0 18px;
  max-width: 68ch;
  font-size: 18px;
  color: #f4e4c9;
}
.ap-section {
  margin-top: 8px;
}
.ap-h2 {
  margin: 18px 0 4px;
  font-size: 24px;
  line-height: 1.3;
  font-weight: 900;
  color: #ffd76a;
}
.ap-section-hint {
  margin: 0 0 14px;
  font-size: 16px;
  color: #e6d5bd;
}

.ap-card {
  margin: 0 0 20px;
  padding: clamp(16px, 4vw, 28px);
  background: #1f1a16;
  border: 2px solid #f4e4c9;
  border-radius: 18px;
  box-sizing: border-box;
}

/* ===================== 表单 ===================== */
.ap-field {
  margin-bottom: 28px;
}
.ap-label,
.ap-legend {
  display: block;
  margin-bottom: 8px;
  font-size: 19px;
  font-weight: 900;
  color: #fff8ec;
}
.ap-req {
  color: #ffd76a;
  font-weight: 900;
}
.ap-input {
  display: block;
  width: 100%;
  min-height: 54px;
  padding: 12px 14px;
  box-sizing: border-box;
  border: 3px solid #f4e4c9;
  border-radius: 12px;
  background: #fff8ec;
  color: #14110f;
  font-family: inherit;
  font-size: 18px;
  line-height: 1.5;
}
.ap-input::placeholder {
  color: #5a4735;
  opacity: 1;
}
.ap-input:focus-visible {
  border-color: #14110f;
}
.ap-textarea {
  min-height: 150px;
  resize: vertical;
}
.ap-input.is-invalid {
  border-color: #ff9b8a;
  border-style: dashed;
}
.ap-hint {
  margin: 8px 0 0;
  font-size: 16px;
  line-height: 1.55;
  color: #e6d5bd;
}
.ap-error {
  margin: 8px 0 0;
  font-size: 17px;
  font-weight: 800;
  line-height: 1.5;
  color: #ffb4a8;
}
.ap-status-line {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 26px;
  margin: 10px 0 0;
  font-size: 17px;
  font-weight: 700;
  color: #ffe7a8;
}
.ap-busy-dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #ffd76a;
  flex: 0 0 auto;
}
.ap-busy-dot--dark {
  background: #14110f;
}
.ap-recognized {
  margin: 12px 0 0;
  padding: 12px 14px;
  border-left: 7px solid #ffd76a;
  border-radius: 8px;
  background: #2c231b;
  color: #fff8ec;
  font-size: 18px;
  font-weight: 800;
  line-height: 1.55;
  overflow-wrap: anywhere;
}

/* 语音按钮：复用 VoiceRecordButton，但覆盖为深色高对比配色 */
.ap-voice {
  margin-top: 16px;
  padding: 16px;
  border: 2px dashed #bda98c;
  border-radius: 14px;
  background: #14110f;
}
.ap-voice-btn :deep(.voice-rec) {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.ap-voice-btn :deep(.voice-btn) {
  min-height: 54px;
  padding: 10px 18px;
  border: 3px solid #fff8ec;
  border-radius: 12px;
  background: #ffd76a;
  color: #14110f;
  box-shadow: none;
  font-size: 18px;
  font-weight: 900;
  white-space: normal;
}
.ap-voice-btn :deep(.voice-btn:hover:not(:disabled)) {
  background: #ffe38f;
  box-shadow: none;
  transform: none;
}
.ap-voice-btn :deep(.voice-btn:active:not(:disabled)) {
  transform: none;
  box-shadow: none;
}
.ap-voice-btn :deep(.voice-btn:focus-visible) {
  outline: 4px solid #fff8ec;
  outline-offset: 3px;
}
.ap-voice-btn :deep(.voice-btn--stop) {
  background: #ff9b8a;
  color: #14110f;
}
.ap-voice-btn :deep(.voice-btn:disabled) {
  background: #4a3f34;
  color: #f4e4c9;
  border-color: #bda98c;
  opacity: 1;
}
.ap-voice-btn :deep(.voice-cancel) {
  width: 54px;
  height: 54px;
  border: 3px solid #fff8ec;
  background: #14110f;
  color: #fff8ec;
}
.ap-voice-btn :deep(.voice-cancel:focus-visible) {
  outline: 4px solid #ffd76a;
  outline-offset: 3px;
}
.ap-voice-btn :deep(.voice-timer) {
  color: #ffe7a8;
  font-size: 16px;
}
.ap-voice-btn :deep(.voice-dot) {
  background: #ff9b8a;
  animation: none;
}
.ap-voice-hint {
  margin-top: 10px;
}

/* 紧急程度单选 */
.ap-fieldset {
  margin: 0 0 28px;
  padding: 16px;
  border: 2px solid #f4e4c9;
  border-radius: 14px;
  min-width: 0;
}
.ap-fieldset .ap-legend {
  padding: 0 8px;
  margin-bottom: 10px;
}
.ap-choices {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}
.ap-choice {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 64px;
  padding: 12px 14px;
  border: 2px solid #bda98c;
  border-radius: 12px;
  background: #14110f;
  cursor: pointer;
  box-sizing: border-box;
}
.ap-choice.is-checked {
  border: 3px solid #ffd76a;
  background: #2c231b;
}
.ap-choice-urgent.is-checked {
  border-color: #ff9b8a;
}
.ap-radio {
  width: 28px;
  height: 28px;
  margin: 0;
  flex: 0 0 28px;
  accent-color: #ffd76a;
  cursor: pointer;
}
.ap-choice-body {
  flex: 1 1 auto;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.ap-choice-body strong {
  font-size: 19px;
  font-weight: 900;
  color: #fff8ec;
}
.ap-choice-body small {
  font-size: 15px;
  color: #e6d5bd;
}
.ap-choice-flag {
  flex: 0 0 auto;
  padding: 2px 8px;
  border: 2px solid #14110f;
  border-radius: 999px;
  background: #ffd76a;
  color: #14110f;
  font-size: 14px;
  font-weight: 900;
  white-space: nowrap;
}

/* 错误汇总 */
.ap-summary {
  margin: 0 0 18px;
  padding: 14px 16px;
  border: 3px solid #ff9b8a;
  border-radius: 12px;
  background: #3a1712;
  color: #fff8ec;
  font-size: 18px;
  line-height: 1.55;
}
.ap-summary strong {
  display: block;
  font-weight: 900;
}
.ap-summary-list {
  margin: 8px 0 0;
  padding-left: 22px;
  font-size: 17px;
  color: #ffd7cf;
}
.ap-summary:focus-visible {
  outline: 4px solid #ffd76a;
  outline-offset: 3px;
}

/* ===================== 按钮 ===================== */
.ap-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 14px;
}
.ap-btn-primary,
.ap-btn-secondary,
.ap-btn-danger {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 54px;
  padding: 12px 22px;
  border-radius: 13px;
  font-family: inherit;
  font-size: 18px;
  font-weight: 900;
  line-height: 1.3;
  cursor: pointer;
  text-align: center;
  white-space: normal;
  transition: background 0.15s ease, color 0.15s ease, transform 0.15s ease;
}
.ap-btn-primary {
  border: 3px solid #fff8ec;
  background: #ffd76a;
  color: #14110f;
  box-shadow: 4px 4px 0 #c0492a;
}
.ap-btn-primary:hover:not(:disabled) {
  background: #ffe38f;
}
.ap-btn-primary:active:not(:disabled) {
  transform: translateY(2px);
  box-shadow: 2px 2px 0 #c0492a;
}
.ap-btn-secondary {
  border: 3px solid #ffd76a;
  background: #14110f;
  color: #ffd76a;
}
.ap-btn-secondary:hover:not(:disabled) {
  background: #ffd76a;
  color: #14110f;
}
.ap-btn-danger {
  border: 3px solid #fff8ec;
  background: #ff9b8a;
  color: #14110f;
}
.ap-btn-danger:hover:not(:disabled) {
  background: #ffb4a8;
}
.ap-btn-primary:disabled,
.ap-btn-secondary:disabled,
.ap-btn-danger:disabled {
  border-color: #bda98c;
  border-style: dashed;
  background: #3a3026;
  color: #f4e4c9;
  box-shadow: none;
  cursor: not-allowed;
}
.ap-submit {
  width: 100%;
  min-height: 64px;
  margin-top: 6px;
  font-size: 20px;
}

/* ===================== 折叠区：查询已有 / iOS 说明 ===================== */
.ap-details {
  margin-top: 18px;
  border: 2px solid #bda98c;
  border-radius: 14px;
  background: #1f1a16;
}
.ap-details > summary {
  display: flex;
  align-items: center;
  min-height: 56px;
  padding: 12px 16px;
  font-size: 18px;
  font-weight: 900;
  color: #ffd76a;
  cursor: pointer;
  border-radius: 12px;
}
.ap-details > summary:hover {
  background: #2c231b;
}
.ap-details-body {
  padding: 4px 16px 18px;
  border-top: 2px solid #3a3026;
}
.ap-details-body .ap-actions {
  margin-top: 2px;
}
.ap-notes-list {
  margin: 12px 0 0;
  padding-left: 22px;
  font-size: 17px;
  line-height: 1.7;
  color: #f4e4c9;
}
.ap-notes-list li {
  margin-bottom: 8px;
}

/* ===================== 发布结果 ===================== */
.ap-result {
  margin-top: 6px;
}
.ap-banner-ok {
  margin: 0 0 18px;
  padding: 18px 20px;
  border: 3px solid #b7e4a8;
  border-radius: 16px;
  background: #16301c;
  color: #fff8ec;
}
.ap-result-title {
  margin: 0;
  font-size: clamp(24px, 4vw, 32px);
  font-weight: 900;
  line-height: 1.3;
  color: #d9f7cd;
}
.ap-result-title:focus-visible {
  outline: 4px solid #ffd76a;
  outline-offset: 4px;
}
.ap-banner-text {
  margin: 8px 0 0;
  font-size: 18px;
  color: #fff8ec;
}
.ap-banner-alert {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 0 0 18px;
  padding: 18px 20px;
  border: 4px solid #fff8ec;
  border-radius: 16px;
  background: #ffd76a;
  color: #14110f;
}
.ap-banner-alert-title {
  font-size: clamp(22px, 4vw, 28px);
  font-weight: 900;
  line-height: 1.3;
}
.ap-banner-alert-detail {
  font-size: 19px;
  font-weight: 800;
  line-height: 1.5;
}
.ap-banner-alert-note {
  font-size: 16px;
  font-weight: 700;
}

.ap-dl {
  margin: 0;
}
.ap-dl-row {
  display: grid;
  grid-template-columns: minmax(120px, 200px) minmax(0, 1fr);
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px solid #4a3c2e;
}
.ap-dl-row:last-child {
  border-bottom: none;
}
.ap-dl-row dt {
  font-size: 17px;
  font-weight: 800;
  color: #e6d5bd;
}
.ap-dl-row dd {
  margin: 0;
  min-width: 0;
  font-size: 19px;
  font-weight: 800;
  color: #fff8ec;
  overflow-wrap: anywhere;
}
.ap-code {
  display: inline-block;
  max-width: 100%;
  padding: 6px 10px;
  border: 2px solid #ffd76a;
  border-radius: 8px;
  background: #fff8ec;
  color: #14110f;
  font-family: 'SFMono-Regular', Consolas, 'Liberation Mono', monospace;
  font-size: 18px;
  font-weight: 700;
  overflow-wrap: anywhere;
  word-break: break-all;
  user-select: all;
}
.ap-code-cred {
  display: block;
}
.ap-dl-row dd .ap-hint {
  font-weight: 600;
}
.ap-poll-note {
  margin-top: 16px;
}

.ap-status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 12px;
  border: 2px solid currentColor;
  border-radius: 999px;
  font-size: 17px;
  font-weight: 900;
  line-height: 1.35;
}
.ap-status::before {
  content: '●';
  font-size: 12px;
}
.ap-status.is-recruiting {
  background: #3a2f1f;
  color: #ffe7a8;
}
.ap-status.is-progress {
  background: #ffd76a;
  color: #14110f;
}
.ap-status.is-done {
  background: #b7e4a8;
  color: #14110f;
}
.ap-status.is-closed {
  background: #3a3026;
  color: #e6d5bd;
}

/* 提醒设置 */
.ap-notifier {
  margin-bottom: 18px;
}
.ap-notifier .ap-legend {
  padding: 0 8px;
  margin-bottom: 8px;
}
.ap-switch-row {
  display: flex;
  align-items: center;
  gap: 14px;
  min-height: 56px;
  padding: 8px 0;
  cursor: pointer;
}
.ap-switch {
  flex: 0 0 32px;
  width: 32px;
  height: 32px;
  margin: 0;
  accent-color: #ffd76a;
  cursor: pointer;
}
.ap-switch-body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.ap-switch-body strong {
  font-size: 19px;
  font-weight: 900;
  color: #fff8ec;
}
.ap-switch-body small {
  font-size: 15.5px;
  color: #e6d5bd;
}
.ap-result-actions {
  margin-top: 22px;
}
.ap-result-actions .ap-btn-primary,
.ap-result-actions .ap-btn-secondary {
  flex: 1 1 220px;
}

/* ===================== 响应式：窄屏 / 200% 缩放自动重排 ===================== */
@media (max-width: 600px) {
  .ap-main {
    padding-left: 12px;
    padding-right: 12px;
    padding-bottom: calc(72px + env(safe-area-inset-bottom));
  }
  .ap-choices {
    grid-template-columns: 1fr;
  }
  .ap-dl-row {
    grid-template-columns: 1fr;
    gap: 4px;
  }
  .ap-topbar {
    align-items: stretch;
  }
  .ap-back {
    justify-content: center;
    width: 100%;
  }
  .ap-action-btn,
  .ap-actions > button {
    flex: 1 1 100%;
    min-height: 54px;
  }
  .ap-voice-btn :deep(.voice-rec),
  .ap-voice-btn :deep(.voice-btn) {
    width: 100%;
  }
  .ap-voice-btn :deep(.voice-btn) { min-height: 54px; }
  .ap-details > summary {
    font-size: 17px;
  }
  .ap-h1 { font-size: clamp(24px, 7vw, 34px); }
  .ap-card { padding: 14px 12px; }
  .ap-query .ap-actions > button { width: 100%; }
}

@media (prefers-reduced-motion: reduce) {
  .ap-page *,
  .ap-page *::before,
  .ap-page *::after {
    transition: none !important;
    animation: none !important;
    scroll-behavior: auto !important;
  }
}

/* ===================== forced-colors / 高对比模式 ===================== */
@media (forced-colors: active) {
  .ap-page {
    background: Canvas;
    color: CanvasText;
  }
  .ap-card,
  .ap-fieldset,
  .ap-details,
  .ap-banner-ok,
  .ap-banner-alert,
  .ap-summary,
  .ap-recognized,
  .ap-voice,
  .ap-back,
  .ap-choice,
  .ap-choice.is-checked,
  .ap-input,
  .ap-code,
  .ap-btn-primary,
  .ap-btn-secondary,
  .ap-btn-danger,
  .ap-status {
    background: Canvas;
    color: CanvasText;
    border: 3px solid ButtonText;
    forced-color-adjust: none;
    box-shadow: none;
  }
  .ap-back,
  .ap-btn-secondary,
  .ap-details > summary {
    color: LinkText;
  }
  .ap-btn-primary,
  .ap-btn-danger {
    background: ButtonFace;
    color: ButtonText;
  }
  .ap-h1,
  .ap-h2,
  .ap-label,
  .ap-legend,
  .ap-banner-alert-title,
  .ap-result-title,
  .ap-choice-body strong,
  .ap-switch-body strong,
  .ap-dl-row dd {
    color: CanvasText;
  }
  .ap-hint,
  .ap-intro,
  .ap-choice-body small,
  .ap-switch-body small,
  .ap-dl-row dt {
    color: CanvasText;
  }
  .ap-error,
  .ap-req {
    color: Mark;
  }
  .ap-page :where(a, button, input, textarea, summary, [tabindex]):focus-visible,
  .ap-btn-primary:focus-visible,
  .ap-btn-danger:focus-visible,
  .ap-switch:focus-visible {
    outline: 4px solid Highlight;
    outline-offset: 3px;
    box-shadow: none;
  }
  .ap-page :deep(.voice-btn),
  .ap-page :deep(.voice-cancel) {
    background: ButtonFace;
    color: ButtonText;
    border: 3px solid ButtonText;
  }
}
</style>