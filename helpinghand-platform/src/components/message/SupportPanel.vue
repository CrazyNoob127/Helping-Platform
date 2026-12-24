<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Promotion, VideoPause, Delete, Close, RefreshRight, WarningFilled, Service, Upload
} from '@element-plus/icons-vue'
import VoiceRecordButton from '../common/VoiceRecordButton.vue'
import SupportBubble from './SupportBubble.vue'
import { useSupportStore } from '../../stores/support'
import { transcribeAudio } from '../../api/asr'
import { recognizeAudio, toAiError } from '../../api/lid'
import { RECORD_MAX_SECONDS, type RecorderErrorKey } from '../../utils/audioRecorder'
import { AUDIO_UPLOAD_ACCEPT, validateAudioFile } from '../../utils/audioUpload'
import { lidDisplayName } from '../../utils/lidFormat'
import { currentLocale, tList } from '@/i18n'

/**
 * 平台固定客服面板：
 * - 桌面端右下角悬浮（不遮挡主内容，可收起），≤768px 全屏；
 * - 文本 + 语音（录音 / 上传音频 → FunASR 转写 + 声学 LID 识别语种）→ 后端 Ollama Qwen3 流式回复，
 *   逐字显示、可停止生成；
 * - Esc 收起；录音 / 转写 / 识别 / 思考 / 生成状态通过 aria-live="polite" 播报。
 */
const { t } = useI18n()
const store = useSupportStore()

const panelRef = ref<HTMLElement | null>(null)
const bodyRef = ref<HTMLElement | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)
const draft = ref('')
const recording = ref(false)
const transcribing = ref(false)
/** 供读屏播报的一次性事件（完成 / 停止 / 失败） */
const announce = ref('')
const stickToBottom = ref(true)
const asrError = ref('')
/** 声学 LID 不可用但不阻塞发送时的提示（按默认语言继续） */
const lidNotice = ref('')

const MAX_TEXT = 500

/** 快捷提问跟随当前界面语言 */
const quickAsks = computed(() => tList<string>('support.quickAsks'))

const voiceBusy = computed(() => recording.value || transcribing.value)
const busyAll = computed(() => store.busy || voiceBusy.value)
const draftLength = computed(() => Array.from(draft.value).length)
const draftTooLong = computed(() => draftLength.value > MAX_TEXT)

const statusText = computed(() => {
  if (recording.value) return t('support.recording', { sec: '…', max: RECORD_MAX_SECONDS })
  if (transcribing.value) return t('support.transcribing')
  if (store.stage === 'recognizing') return t('support.recognizing')
  if (store.stage === 'thinking') return t('support.thinking')
  if (store.stage === 'generating') return t('support.generating')
  return ''
})

const liveText = computed(() => {
  if (recording.value) return t('support.stageRecording')
  if (transcribing.value) return t('support.stageTranscribing')
  if (store.stage === 'recognizing') return t('support.stageRecognizing')
  if (store.stage === 'thinking') return t('support.stageThinking')
  if (store.stage === 'generating') return t('support.stageGenerating')
  return announce.value
})

const errorHint = computed(() => {
  const err = store.error
  if (!err) return ''
  if (err.code === 503 || err.code === 502) return t('support.errorOfflineHint')
  if (err.code === 504) return t('support.errorTimeoutHint')
  return ''
})

const showRetry = computed(() => store.canRetry && Boolean(store.error) && (store.error?.code ?? 0) !== 400)
const showWelcome = computed(() => !store.messages.length && !store.loadingHistory && !store.busy)

const RECORDER_KEYS: Record<RecorderErrorKey, string> = {
  denied: 'support.micDenied',
  notFound: 'support.micNotFound',
  busy: 'support.micBusy',
  unsupported: 'support.micUnsupported',
  empty: 'support.micEmpty',
  unknown: 'support.micUnknown'
}

function scrollToBottom(force = false) {
  const el = bodyRef.value
  if (!el) return
  if (force || stickToBottom.value) el.scrollTop = el.scrollHeight
}

function onBodyScroll() {
  const el = bodyRef.value
  if (!el) return
  stickToBottom.value = el.scrollHeight - el.scrollTop - el.clientHeight < 48
}

function focusInput() {
  panelRef.value?.querySelector<HTMLTextAreaElement>('textarea')?.focus()
}

function onKeydown(event: KeyboardEvent) {
  if (!store.open) return
  if (event.key === 'Escape' && !event.isComposing) {
    event.preventDefault()
    store.closePanel()
  }
}

watch(
  () => store.messages.length,
  () => {
    nextTick(() => scrollToBottom())
  }
)

watch(
  () => {
    const last = store.messages[store.messages.length - 1]
    return last ? last.content.length : 0
  },
  () => {
    nextTick(() => scrollToBottom())
  }
)

watch(
  () => store.open,
  (open) => {
    if (!open) return
    stickToBottom.value = true
    nextTick(() => {
      scrollToBottom(true)
      focusInput()
    })
  }
)

// 生成结束 / 出错时更新读屏播报（只播报一次状态变化，不逐字播报 delta）
watch(
  () => store.busy,
  (now, before) => {
    if (now || !before) return
    if (store.error) announce.value = t('support.stageError', { detail: store.errorMessage })
    else if (store.messages[store.messages.length - 1]?.stopped) announce.value = t('support.stageStopped')
    else announce.value = t('support.stageDone')
  }
)

async function sendDraft() {
  if (busyAll.value || draftTooLong.value) return
  const text = draft.value.trim()
  if (!text) {
    store.setLocalError('support.emptyText')
    focusInput()
    return
  }
  asrError.value = ''
  lidNotice.value = ''
  announce.value = ''
  draft.value = ''
  stickToBottom.value = true
  await store.send(text)
  if (!store.error) nextTick(focusInput)
}

function quickAsk(question: string) {
  if (busyAll.value) return
  asrError.value = ''
  lidNotice.value = ''
  announce.value = ''
  stickToBottom.value = true
  void store.send(question)
}

function stopGeneration() {
  store.stop()
  announce.value = t('support.stageStopped')
}

function retry() {
  if (busyAll.value) return
  store.clearError()
  void store.retryLast()
}

function translateAiKey(key: string, fallbackKey: string): string {
  const translated = t(key)
  return translated && translated !== key ? translated : t(fallbackKey)
}

/**
 * 录音 / 上传音频统一处理：
 * 1) 并行调用 FunASR 转写 + 声学 LID（w2v_base_lid15_v2）；
 * 2) ASR 成功 + LID 成功 → 以「文字（语种）」格式发送（语种由前端带给后端组装）；
 * 3) LID 不可用 / 低置信 → 给出提示后仍发送转写文字，由后端按默认语言（文本 LID 或主要语言）继续；
 * 4) ASR 失败 → 提示可改用文本输入。
 */
async function processAudio(blob: Blob, filename = 'voice.wav'): Promise<void> {
  asrError.value = ''
  lidNotice.value = ''
  announce.value = ''
  transcribing.value = true
  let sendText = ''
  let sendMeta: { languageCode: string; languageName: string } | undefined
  let notice = ''
  try {
    const [asrRes, lidRes] = await Promise.allSettled([
      transcribeAudio(blob, filename),
      recognizeAudio(blob, filename)
    ])
    if (asrRes.status === 'rejected') {
      const err = toAiError(asrRes.reason, 'ai.asr.unavailable')
      const key = err.messageKey || 'ai.asr.unavailable'
      asrError.value = translateAiKey(key, 'support.micUnknown')
      return
    }
    const text = (asrRes.value.text || '').trim()
    if (!text) {
      asrError.value = t('ai.asr.unusable')
      return
    }
    sendText = text
    if (lidRes.status === 'fulfilled') {
      const lid = lidRes.value
      const code = (lid.languageCode || '').trim()
      if (code) {
        const name = lidDisplayName(code, lid.languageName, currentLocale.value) || lid.languageName || code
        sendMeta = { languageCode: code, languageName: name }
      }
      // code 为空（低置信/未识别）：不传语种，交给后端文本 LID 或按主要语言回复
    } else {
      notice = t('support.lidFallbackNote')
      lidNotice.value = notice
      announce.value = notice
    }
  } finally {
    transcribing.value = false
  }
  if (!sendText) return
  stickToBottom.value = true
  await store.send(sendText, sendMeta)
}

function onRecorded(blob: Blob) {
  void processAudio(blob, 'voice.wav')
}

function triggerUpload() {
  if (busyAll.value) return
  fileInput.value?.click()
}

async function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0] || null
  input.value = ''
  if (!file) return
  asrError.value = ''
  lidNotice.value = ''
  const check = await validateAudioFile(file)
  if (!check.ok) {
    asrError.value = translateAiKey(check.errorKey || 'ai.lid.badType', 'support.micUnknown')
    return
  }
  await processAudio(file, file.name || 'audio.wav')
}

function onRecorderError(key: RecorderErrorKey) {
  asrError.value = t(RECORDER_KEYS[key] || 'support.micUnknown')
}

function onRecordChange(value: boolean) {
  recording.value = value
}

async function askClear() {
  try {
    await ElMessageBox.confirm(t('support.clearConfirmDesc'), t('support.clearConfirmTitle'), {
      confirmButtonText: t('support.confirm'),
      cancelButtonText: t('support.cancel'),
      type: 'warning',
      customClass: 'collage-dialog'
    })
  } catch {
    return
  }
  await store.clear()
  if (!store.error) ElMessage.success(t('support.cleared'))
}

/** 跟随可视视口（软键盘弹出时 iOS/Android 的 visualViewport 会缩小），避免输入栏被键盘遮住 */
function syncViewportHeight() {
  const vv = window.visualViewport
  if (!vv) return
  document.documentElement.style.setProperty('--app-vv-height', `${Math.round(vv.height)}px`)
  document.documentElement.style.setProperty('--app-vv-top', `${Math.round(vv.offsetTop)}px`)
  if (store.open) nextTick(() => scrollToBottom())
}

onMounted(() => {
  window.addEventListener('keydown', onKeydown)
  syncViewportHeight()
  window.visualViewport?.addEventListener('resize', syncViewportHeight)
  window.visualViewport?.addEventListener('scroll', syncViewportHeight)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  window.visualViewport?.removeEventListener('resize', syncViewportHeight)
  window.visualViewport?.removeEventListener('scroll', syncViewportHeight)
  document.documentElement.style.removeProperty('--app-vv-height')
  document.documentElement.style.removeProperty('--app-vv-top')
})
</script>

<template>
  <Teleport to="body">
    <Transition name="support-panel">
      <aside
        v-if="store.open"
        id="support-panel-root"
        ref="panelRef"
        class="support-panel"
        role="dialog"
        aria-modal="false"
        :aria-label="t('support.panelAria')"
      >
        <header class="sp-head">
          <div class="sp-id">
            <span class="sp-avatar" aria-hidden="true"><el-icon><Service /></el-icon></span>
            <div class="sp-title">
              <strong>{{ t('support.panelTitle') }}</strong>
              <span>{{ t('support.panelBadge') }}</span>
            </div>
          </div>
          <div class="sp-actions">
            <button
              type="button"
              class="sp-icon-btn"
              :disabled="store.busy || !store.messages.length"
              :aria-label="t('support.clearAria')"
              :title="t('support.clear')"
              @click="askClear"
            >
              <el-icon aria-hidden="true"><Delete /></el-icon>
            </button>
            <button
              type="button"
              class="sp-icon-btn sp-icon-btn--close"
              :aria-label="t('support.closeAria')"
              :title="t('support.closeAria')"
              @click="store.closePanel()"
            >
              <el-icon aria-hidden="true"><Close /></el-icon>
            </button>
          </div>
        </header>

        <p v-if="store.languageFallback" class="sp-banner sp-banner--info" role="status">
          {{ t('support.langFallbackNote') }}
        </p>
        <p v-if="lidNotice" class="sp-banner sp-banner--info" role="status">
          {{ lidNotice }}
        </p>

        <div
          ref="bodyRef"
          class="sp-body"
          role="log"
          tabindex="0"
          :aria-label="t('support.logAria')"
          @scroll="onBodyScroll"
        >
          <p v-if="store.loadingHistory && !store.messages.length" class="sp-placeholder">
            {{ t('support.historyLoading') }}
          </p>

          <div v-else-if="store.error && !store.messages.length && !store.busy" class="sp-load-error" role="alert">
            <el-icon aria-hidden="true"><WarningFilled /></el-icon>
            <span>{{ store.errorMessage }}</span>
            <button type="button" class="sp-link-btn" @click="store.retryLoad()">{{ t('support.historyRetry') }}</button>
          </div>

          <section v-if="showWelcome" class="sp-welcome" aria-labelledby="support-welcome-title">
            <h3 id="support-welcome-title">{{ t('support.welcomeTitle') }}</h3>
            <p>{{ t('support.welcomeDesc') }}</p>
            <div class="sp-quick" role="group" :aria-label="t('support.quickAsksAria')">
              <button
                v-for="q in quickAsks"
                :key="q"
                type="button"
                class="sp-quick-btn"
                @click="quickAsk(q)"
              >
                {{ q }}
              </button>
            </div>
          </section>

          <SupportBubble v-for="msg in store.messages" :key="msg.id" :message="msg" />

          <p v-if="store.busy && store.stage === 'thinking' && store.messages[store.messages.length - 1]?.role === 'user'" class="sp-typing" role="status">
            <span class="sp-dots" aria-hidden="true"><i></i><i></i><i></i></span>
            {{ t('support.thinking') }}
          </p>
        </div>

        <!-- 读屏播报：录音 / 转写 / 识别 / 思考 / 生成 / 完成 / 失败 -->
        <p class="sr-only" aria-live="polite">{{ liveText }}</p>

        <div v-if="store.error || asrError" class="sp-error" role="alert">
          <el-icon aria-hidden="true"><WarningFilled /></el-icon>
          <div class="sp-error-text">
            <strong v-if="store.error">{{ t('support.errorTitle') }}</strong>
            <span>{{ asrError || store.errorMessage }}</span>
            <span v-if="!asrError && errorHint" class="sp-error-hint">{{ asrError || errorHint }}</span>
            <span v-if="asrError" class="sp-error-hint">{{ t('support.asrFallbackNote') }}</span>
          </div>
          <button
            v-if="store.error && showRetry"
            type="button"
            class="sp-retry"
            :aria-label="t('support.retryAria')"
            @click="retry"
          >
            <el-icon aria-hidden="true"><RefreshRight /></el-icon>{{ t('support.retry') }}
          </button>
        </div>

        <footer class="sp-foot">
          <p v-if="statusText" class="sp-status" role="status">{{ statusText }}</p>
          <input
            ref="fileInput"
            hidden
            class="sp-file"
            type="file"
            :accept="AUDIO_UPLOAD_ACCEPT"
            tabindex="-1"
            @change="onFileChange"
          />
          <div class="sp-input-row">
            <el-input
              v-model="draft"
              type="textarea"
              :rows="2"
              resize="none"
              :maxlength="MAX_TEXT + 50"
              :placeholder="t('support.inputPlaceholder')"
              :aria-label="t('support.inputAria')"
              :aria-invalid="draftTooLong || undefined"
              :disabled="store.generating"
              @keydown.enter.exact.prevent="sendDraft"
            />
            <div class="sp-tools">
              <VoiceRecordButton
                compact
                :disabled="store.generating || transcribing"
                :busy="transcribing"
                :max-seconds="RECORD_MAX_SECONDS"
                :label="t('support.record')"
                :stop-label="t('support.recordStop')"
                :cancel-label="t('support.recordCancel')"
                @recorded="onRecorded"
                @error="onRecorderError"
                @change="onRecordChange"
              />
              <button
                type="button"
                class="sp-upload"
                :disabled="busyAll"
                :aria-label="t('support.uploadAudioAria')"
                :title="t('support.uploadAudio')"
                @click="triggerUpload"
              >
                <el-icon aria-hidden="true"><Upload /></el-icon>
                <span>{{ t('support.uploadAudio') }}</span>
              </button>
              <button
                v-if="store.generating"
                type="button"
                class="sp-stop"
                :aria-label="t('support.stopAria')"
                @click="stopGeneration"
              >
                <el-icon aria-hidden="true"><VideoPause /></el-icon>
                {{ t('support.stop') }}
              </button>
              <button
                v-else
                type="button"
                class="sp-send"
                :disabled="busyAll || draftTooLong"
                :aria-label="t('support.sendAria')"
                @click="sendDraft"
              >
                <el-icon aria-hidden="true"><Promotion /></el-icon>
                {{ t('support.send') }}
              </button>
            </div>
          </div>
          <div class="sp-foot-meta">
            <span v-if="draftTooLong" class="sp-limit" role="alert">{{ t('support.inputTooLong', { max: MAX_TEXT }) }}</span>
            <span v-else class="sp-foot-hint">{{ t('support.panelFootHint') }}</span>
          </div>
        </footer>
      </aside>
    </Transition>
  </Teleport>
</template>

<style scoped lang="scss">
.support-panel {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 2000;
  width: 404px;
  max-width: calc(100vw - 32px);
  height: min(640px, calc(100vh - 96px));
  display: flex;
  flex-direction: column;
  border: 1.5px solid #2a1b12;
  border-radius: 16px 18px 16px 14px / 14px 16px 18px 16px;
  background:
    repeating-linear-gradient(0deg, rgba(224, 201, 164, 0.14) 0 1px, transparent 1px 24px),
    linear-gradient(170deg, #fffdf7, #fbf3e2);
  box-shadow: 6px 6px 0 #2a1b12, var(--shadow-paper);
  overflow: hidden;
}

/* 顶部：牛皮纸 + 陶土红标识 */
.sp-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 11px 12px 11px 14px;
  border-bottom: 1.5px dashed #c9a876;
  background: linear-gradient(180deg, #fbe1cc, #fdf0dc);
}
.sp-id {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}
.sp-avatar {
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border: 1.5px solid #2a1b12;
  border-radius: 50%;
  color: #fff8ec;
  background: var(--color-primary);
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.3);
  font-size: 17px;
}
.sp-title {
  display: grid;
  gap: 1px;
  min-width: 0;
}
.sp-title strong {
  color: #2a1b12;
  font-family: var(--font-slogan);
  font-size: var(--text-md);
  font-weight: 900;
  line-height: 1.25;
}
.sp-title span {
  color: #7d603f;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.02em;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.sp-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}
.sp-icon-btn {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border: 1.5px solid #2a1b12;
  border-radius: 10px;
  color: #4a2f16;
  background: #fffdf7;
  box-shadow: 2px 2px 0 #2a1b12;
  cursor: pointer;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
}
.sp-icon-btn:hover:not(:disabled) {
  background: #f6e3ad;
  transform: translate(-1px, -1px);
  box-shadow: 3px 3px 0 #2a1b12;
}
.sp-icon-btn:active:not(:disabled) {
  transform: translate(1px, 1px);
  box-shadow: 1px 1px 0 #2a1b12;
}
.sp-icon-btn:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.sp-icon-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
  box-shadow: none;
}
.sp-icon-btn--close {
  color: #fff8ec;
  background: var(--color-primary);
}
.sp-icon-btn--close:hover:not(:disabled) {
  background: var(--color-primary-light);
}

.sp-banner {
  margin: 0;
  padding: 7px 14px;
  font-size: var(--text-xs);
  font-weight: 700;
  line-height: 1.5;
}
.sp-banner--info {
  color: #6f4a12;
  background: #fbf1da;
  border-bottom: 1px dashed #c9a876;
}

/* 消息区 */
.sp-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 14px 12px;
  background: var(--color-bg-subtle);
  scrollbar-width: thin;
}
.sp-body:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: -3px;
}
.sp-placeholder {
  margin: auto;
  color: var(--color-text-muted);
  font-size: var(--text-xs);
}
.sp-load-error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin: auto;
  padding: 10px 12px;
  border: 1.5px solid #a83c2c;
  border-radius: 10px;
  color: #8f3225;
  background: var(--color-danger-soft);
  font-size: var(--text-xs);
  font-weight: 700;
}
.sp-link-btn {
  min-height: 32px;
  padding: 3px 10px;
  border: 1.2px solid #a83c2c;
  border-radius: 8px;
  color: #8f3225;
  background: #fffdf7;
  font-weight: 800;
  cursor: pointer;
}
.sp-link-btn:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}

/* 欢迎卡：便签纸 + 胶带 */
.sp-welcome {
  position: relative;
  margin: 10px 2px 0;
  padding: 14px 14px 13px;
  border: 1.5px dashed #c9a876;
  border-radius: 12px;
  background: #fffdf7;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.12);
}
.sp-welcome::before {
  content: "";
  position: absolute;
  top: -7px;
  left: 20px;
  width: 58px;
  height: 14px;
  background: repeating-linear-gradient(45deg, rgba(232, 168, 56, 0.55) 0 5px, rgba(232, 168, 56, 0.3) 5px 10px);
  transform: rotate(-3deg);
}
.sp-welcome h3 {
  margin: 0 0 6px;
  color: #8a3b22;
  font-family: var(--font-slogan);
  font-size: var(--text-base);
  font-weight: 900;
}
.sp-welcome p {
  margin: 0 0 10px;
  color: var(--color-text-secondary);
  font-size: var(--text-xs);
  line-height: 1.7;
}
.sp-quick {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.sp-quick-btn {
  min-height: 36px;
  padding: 5px 11px;
  border: 1.2px solid #6b4a18;
  border-radius: 9px 11px 9px 10px / 10px 9px 11px 9px;
  color: #4a2f16;
  background: #fbf1da;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.18);
  font-size: var(--text-xs);
  font-weight: 700;
  text-align: left;
  cursor: pointer;
  transition: background var(--transition-fast), transform var(--transition-fast);
}
.sp-quick-btn:hover {
  background: #f6e3ad;
  transform: translate(-1px, -1px);
}
.sp-quick-btn:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}

.sp-typing {
  align-self: flex-start;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  padding: 7px 11px;
  border: 1.5px dashed #c9a876;
  border-radius: 10px;
  color: #7d603f;
  background: #fffdf7;
  font-size: var(--text-xs);
  font-weight: 700;
}
.sp-dots {
  display: inline-flex;
  gap: 3px;
}
.sp-dots i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #8a3b22;
  animation: sp-bounce 1s ease-in-out infinite;
}
.sp-dots i:nth-child(2) { animation-delay: 0.15s; }
.sp-dots i:nth-child(3) { animation-delay: 0.3s; }

/* 错误条 */
.sp-error {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin: 0 10px 8px;
  padding: 9px 11px;
  border: 1.5px solid #a83c2c;
  border-left-width: 4px;
  border-radius: 10px;
  color: #8f3225;
  background: var(--color-danger-soft);
  font-size: var(--text-xs);
  line-height: 1.6;
}
.sp-error > .el-icon {
  margin-top: 2px;
  flex-shrink: 0;
}
.sp-error-text {
  display: grid;
  gap: 2px;
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
.sp-error-text strong {
  font-weight: 900;
}
.sp-error-hint {
  color: #6b4f3a;
  font-weight: 600;
}
.sp-retry {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: 36px;
  padding: 5px 10px;
  border: 1.5px solid #a83c2c;
  border-radius: 8px;
  color: #8f3225;
  background: #fffdf7;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.22);
  font-size: var(--text-xs);
  font-weight: 800;
  cursor: pointer;
}
.sp-retry:hover {
  background: #f6e3ad;
}
.sp-retry:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}

/* 底部输入区 */
.sp-foot {
  padding: 9px 12px 8px;
  border-top: 1.5px dashed #c9a876;
  background: linear-gradient(180deg, #fffdf7, #fbf3e2);
}
.sp-status {
  margin: 0 0 6px;
  color: #8a3b22;
  font-size: var(--text-xs);
  font-weight: 700;
}
.sp-input-row {
  display: grid;
  gap: 8px;
}
.sp-input-row :deep(.el-textarea__inner) {
  background: #fdf6e7;
  border-radius: 10px;
  box-shadow: 0 0 0 1.5px #e0c9a4 inset;
  font-size: var(--text-sm);
  min-height: 56px !important;
  max-height: 88px;
  padding: 8px 10px;
}
.sp-input-row :deep(.el-textarea__inner:focus) {
  box-shadow: 0 0 0 1.5px #8a3b22 inset, 0 0 0 3px rgba(138, 59, 34, 0.16);
}
.sp-input-row :deep(.el-textarea.is-disabled .el-textarea__inner) {
  background: #f6eedd;
  color: #7d603f;
}
.sp-file {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
  overflow: hidden;
}
.sp-upload {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  min-height: 44px;
  padding: 6px 10px;
  border: 1.5px solid #2a1b12;
  border-radius: 10px;
  color: #4a2f16;
  background: #fffdf7;
  box-shadow: var(--shadow-sticker-sm);
  font-size: var(--text-xs);
  font-weight: 800;
  cursor: pointer;
  white-space: nowrap;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
}
.sp-upload:hover:not(:disabled) {
  background: #fbe1cc;
  transform: translate(-1px, -1px);
  box-shadow: 4px 4px 0 #2a1b12;
}
.sp-upload:active:not(:disabled) {
  transform: translate(2px, 2px);
  box-shadow: 1px 1px 0 #2a1b12;
}
.sp-upload:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.sp-upload:disabled {
  opacity: 0.5;
  cursor: not-allowed;
  box-shadow: none;
}
.sp-tools {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
}
.sp-tools > :first-child {
  margin-right: auto;
  min-width: 0;
  flex: 0 1 auto;
}
.sp-send,
.sp-stop {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  min-height: 44px;
  padding: 8px 16px;
  border: 1.5px solid #2a1b12;
  border-radius: 10px;
  box-shadow: var(--shadow-sticker-sm);
  font-size: var(--text-sm);
  font-weight: 800;
  cursor: pointer;
  white-space: nowrap;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
}
.sp-send {
  color: #fff8ec;
  background: var(--color-primary);
}
.sp-send:hover:not(:disabled) {
  background: var(--color-primary-light);
  transform: translate(-1px, -1px);
  box-shadow: 4px 4px 0 #2a1b12;
}
.sp-send:disabled {
  opacity: 0.5;
  cursor: not-allowed;
  box-shadow: none;
}
.sp-stop {
  color: #2a1b12;
  background: #f6e3ad;
}
.sp-stop:hover {
  background: #f0b44a;
}
.sp-send:focus-visible,
.sp-stop:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.sp-foot-meta {
  display: flex;
  justify-content: flex-end;
  margin-top: 5px;
  min-height: 16px;
  font-size: 10px;
  line-height: 1.5;
}
.sp-foot-hint {
  color: var(--color-text-placeholder);
}
.sp-limit {
  color: #8f3225;
  font-weight: 800;
}

/* 桌面端进出场：轻微上移 + 缩放；尊重 reduced-motion */
.support-panel-enter-active,
.support-panel-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}
.support-panel-enter-from,
.support-panel-leave-to {
  opacity: 0;
  transform: translateY(14px) scale(0.98);
}

@keyframes sp-bounce {
  0%, 80%, 100% { transform: translateY(0); opacity: 0.5; }
  40% { transform: translateY(-4px); opacity: 1; }
}

/* 移动端：全屏抽屉，不产生横向滚动 */
@media (max-width: 768px) {
  .support-panel {
    right: auto;
    left: 0;
    top: var(--app-vv-top, 0px);
    bottom: auto;
    width: 100vw;
    max-width: 100vw;
    height: var(--app-vv-height, 100dvh);
    max-height: 100dvh;
    border: 0;
    border-radius: 0;
    box-shadow: none;
    overflow-x: hidden;
  }
  .sp-head {
    padding-top: calc(10px + env(safe-area-inset-top));
    padding-left: 10px;
    padding-right: 10px;
  }
  .sp-title span { max-width: 52vw; }
  .sp-body {
    padding: 12px 10px;
    overscroll-behavior: contain;
    -webkit-overflow-scrolling: touch;
  }
  .sp-welcome { margin: 8px 0 0; padding: 12px; }
  .sp-quick-btn { min-height: 44px; }
  .sp-link-btn, .sp-retry { min-height: 44px; }
  .sp-icon-btn {
    width: 44px;
    height: 44px;
  }
  .sp-foot {
    padding: 8px 10px max(10px, env(safe-area-inset-bottom));
  }
  .sp-input-row :deep(.el-textarea__inner) {
    min-height: 48px !important;
    max-height: 110px;
    padding: 9px 10px;
  }
  .sp-tools { gap: 7px; }
  .sp-tools > :first-child { margin-right: auto; }
  .sp-upload,
  .sp-send,
  .sp-stop { min-height: 46px; }
  .sp-upload { min-width: 44px; justify-content: center; }
  .sp-send,
  .sp-stop { margin-left: auto; }
  .sp-send { padding: 8px 14px; }
  .sp-foot-meta { margin-top: 6px; }
  .sp-error { margin: 0 2px 8px; }
}
@media (max-width: 360px) {
  .sp-avatar { width: 32px; height: 32px; }
  .sp-title strong { font-size: var(--text-base); }
  .sp-upload span { display: none; }
  .sp-upload { padding: 8px 10px; }
}

@media (prefers-reduced-motion: reduce) {
  .support-panel-enter-active,
  .support-panel-leave-active {
    transition: none;
  }
  .sp-dots i {
    animation: none;
  }
  .sp-icon-btn,
  .sp-send,
  .sp-stop,
  .sp-upload,
  .sp-quick-btn {
    transition: none;
  }
}
</style>