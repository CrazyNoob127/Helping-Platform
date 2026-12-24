<script setup lang="ts">
import { computed, ref, useId, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { MagicStick, RefreshRight, Upload, WarningFilled } from '@element-plus/icons-vue'
import VoiceRecordButton from '../common/VoiceRecordButton.vue'
import RecognizedNote from './RecognizedNote.vue'
import { recognizeAudio, recognizeText, toAiError } from '../../api/lid'
import { transcribeAudio } from '../../api/asr'
import { RECORD_MAX_SECONDS, type RecorderErrorKey } from '../../utils/audioRecorder'
import { AUDIO_UPLOAD_ACCEPT, validateAudioFile } from '../../utils/audioUpload'
import { formatRecognizedText, lidDisplayName, lidTagFor } from '../../utils/lidFormat'
import { currentLocale } from '../../i18n'
import type { LidResult } from '../../types/ai'

/**
 * 悬赏页「语种识别」：
 * - 文本输入 → 规则 LID（/api/lid/recognize）；
 * - 录音 / 上传音频 → 并行调用本地 FunASR 转写 + 本地声学 LID（wav2vec2，/api/lid/recognize-audio）
 *   → `识别的文字（语种）`；
 * - 识别成功 emit('suggest', tag)：由父级把建议的沟通语言标签加入 LangTagInput（用户仍可编辑 / 删除）；
 * - 任一步失败只在本区域内提示：ASR 失败可改用文字；LID 失败保留转写文字并提示「语种识别不可用」，不自动填标签。
 */
const emit = defineEmits<{
  suggest: [payload: { tag: string; languageCode: string; languageName: string }]
}>()

const { t } = useI18n()
const uid = useId()
const titleId = `lid-title-${uid}`
const inputId = `lid-input-${uid}`
const hintId = `lid-hint-${uid}`
const errorId = `lid-error-${uid}`

const text = ref('')
const phase = ref<'idle' | 'transcribing' | 'recognizing'>('idle')
const recording = ref(false)
const result = ref<{ text: string; languageCode: string; languageName: string; unknown: boolean } | null>(null)
const errorKey = ref('')
const errorDetail = ref('')
const copied = ref(false)
const fileInput = ref<HTMLInputElement | null>(null)
const lastBlob = ref<Blob | null>(null)
const lastAudioName = ref('voice.wav')
const audioSource = ref<'none' | 'record' | 'upload'>('none')
let copyTimer: ReturnType<typeof setTimeout> | null = null

const busy = computed(() => phase.value !== 'idle' || recording.value)
const resultContent = computed(() =>
  result.value ? formatRecognizedText(result.value.text, result.value.languageName) : ''
)
const errorMessage = computed(() => {
  if (!errorKey.value && !errorDetail.value) return ''
  const key = errorKey.value
  const translated = key ? t(key) : ''
  if (translated && translated !== key) return translated
  return errorDetail.value || t('lid.failed')
})
const statusText = computed(() => {
  if (phase.value === 'transcribing') return t('lid.statusTranscribing')
  if (phase.value === 'recognizing') return t('lid.statusRecognizing')
  if (result.value) {
    if (result.value.unknown) return t('lid.statusFailed', { detail: t('lid.unknown') })
    return t('lid.statusDone', { text: resultContent.value })
  }
  if (errorMessage.value) return t('lid.statusFailed', { detail: errorMessage.value })
  return ''
})

function clearError() {
  errorKey.value = ''
  errorDetail.value = ''
}

function handleLid(lid: LidResult, sourceText: string) {
  const code = (lid.languageCode || '').trim()
  if (!code) {
    result.value = { text: sourceText, languageCode: '', languageName: t('lid.unknown'), unknown: true }
    return
  }
  const name = lidDisplayName(code, lid.languageName, currentLocale.value) || lid.languageName || code
  result.value = { text: sourceText, languageCode: code, languageName: name, unknown: false }
  const tag = lidTagFor(code, currentLocale.value, lid.languageName)
  if (tag) emit('suggest', { tag, languageCode: code, languageName: name })
}

async function recognize(): Promise<void> {
  const value = text.value.trim()
  if (!value) {
    clearError()
    result.value = null
    errorKey.value = 'ai.lid.emptyText'
    return
  }
  clearError()
  copied.value = false
  result.value = null
  // 改为按文本识别：清掉音频重试源，重试时不再重复上传旧音频
  audioSource.value = 'none'
  lastBlob.value = null
  phase.value = 'recognizing'
  try {
    const lid = await recognizeText(value)
    handleLid(lid, lid.text || value)
  } catch (error) {
    const err = toAiError(error, 'lid.failed')
    errorKey.value = err.messageKey || ''
    errorDetail.value = err.message
  } finally {
    phase.value = 'idle'
  }
}

/**
 * 录音 / 上传音频统一处理：
 * 1) 并行请求 FunASR 转写 + 声学 LID（互不阻塞）；
 * 2) 两者都成功 → 展示 `识别的文字（语种）` 并建议语言标签；
 * 3) LID 不可用 → 保留转写文字、提示语种识别不可用、不自动填标签（用户可手动填写或点「识别」走文本 LID）；
 * 4) ASR 失败 → 提示后可重试或改用文字。
 */
async function processAudio(blob: Blob, filename: string, source: 'record' | 'upload'): Promise<void> {
  clearError()
  copied.value = false
  result.value = null
  lastBlob.value = blob
  lastAudioName.value = filename
  audioSource.value = source
  phase.value = source === 'upload' ? 'recognizing' : 'transcribing'
  const [asrSettled, lidSettled] = await Promise.allSettled([
    transcribeAudio(blob, filename),
    recognizeAudio(blob, filename)
  ])
  try {
    if (asrSettled.status === 'rejected') {
      const err = toAiError(asrSettled.reason, 'lid.failed')
      errorKey.value = err.messageKey || ''
      errorDetail.value = err.message
      return
    }
    const recognized = (asrSettled.value.text || '').trim()
    if (!recognized) {
      errorKey.value = 'ai.asr.unusable'
      return
    }
    text.value = recognized
    if (lidSettled.status === 'fulfilled') {
      handleLid(lidSettled.value, recognized)
    } else {
      const err = toAiError(lidSettled.reason, 'ai.lid.unavailable')
      errorKey.value = err.messageKey || 'ai.lid.unavailable'
      errorDetail.value = err.message
      result.value = { text: recognized, languageCode: '', languageName: t('lid.unknown'), unknown: true }
    }
  } finally {
    phase.value = 'idle'
  }
}

function onRecorded(blob: Blob) {
  void processAudio(blob, 'voice.wav', 'record')
}

function triggerUpload() {
  if (busy.value) return
  fileInput.value?.click()
}

async function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0] || null
  input.value = ''
  if (!file) return
  clearError()
  copied.value = false
  result.value = null
  const check = await validateAudioFile(file)
  if (!check.ok) {
    audioSource.value = 'none'
    lastBlob.value = null
    errorKey.value = check.errorKey || 'ai.lid.badType'
    errorDetail.value = ''
    return
  }
  await processAudio(file, file.name || 'audio.wav', 'upload')
}

const RECORDER_KEYS: Record<RecorderErrorKey, string> = {
  denied: 'lid.micDenied',
  notFound: 'lid.micNotFound',
  busy: 'lid.micBusy',
  unsupported: 'lid.micUnsupported',
  empty: 'lid.micEmpty',
  unknown: 'lid.micUnknown'
}

function onRecorderError(key: RecorderErrorKey) {
  clearError()
  errorKey.value = RECORDER_KEYS[key] || 'lid.micUnknown'
}

function retry() {
  if (audioSource.value !== 'none' && lastBlob.value) {
    void processAudio(lastBlob.value, lastAudioName.value, audioSource.value)
    return
  }
  void recognize()
}

async function copyResult() {
  if (!resultContent.value) return
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(resultContent.value)
    } else {
      const area = document.createElement('textarea')
      area.value = resultContent.value
      area.setAttribute('readonly', '')
      area.style.position = 'fixed'
      area.style.opacity = '0'
      document.body.appendChild(area)
      area.select()
      document.execCommand('copy')
      document.body.removeChild(area)
    }
    copied.value = true
    if (copyTimer) clearTimeout(copyTimer)
    copyTimer = setTimeout(() => {
      copied.value = false
    }, 1800)
  } catch {
    errorKey.value = ''
    errorDetail.value = t('lid.copyFailed')
  }
}

function clearResult() {
  result.value = null
  clearError()
  copied.value = false
  text.value = ''
  lastBlob.value = null
  audioSource.value = 'none'
  lastAudioName.value = 'voice.wav'
}

watch(text, () => {
  if (errorKey.value && !result.value) clearError()
})
</script>

<template>
  <section class="lang-recognizer" :aria-labelledby="titleId" :aria-busy="busy">
    <header class="lr-head">
      <div>
        <h4 :id="titleId">{{ t('lid.title') }}</h4>
        <p>{{ t('lid.subtitle') }}</p>
      </div>
      <span class="lr-stamp" aria-hidden="true">LID</span>
    </header>

    <label class="lr-label" :for="inputId">{{ t('lid.inputLabel') }}</label>
    <el-input
      :id="inputId"
      v-model="text"
      type="textarea"
      :rows="2"
      resize="none"
      maxlength="1000"
      :placeholder="t('lid.inputPlaceholder')"
      :aria-label="t('lid.inputLabel')"
      :aria-describedby="hintId"
      @keydown.ctrl.enter.prevent="recognize()"
      @keydown.meta.enter.prevent="recognize()"
    />

    <div class="lr-toolbar">
      <VoiceRecordButton
        :disabled="phase !== 'idle'"
        :busy="phase === 'transcribing' || phase === 'recognizing'"
        :max-seconds="RECORD_MAX_SECONDS"
        :label="t('lid.record')"
        :stop-label="t('lid.recording')"
        :cancel-label="t('lid.cancelRecord')"
        compact
        @recorded="onRecorded"
        @error="onRecorderError"
        @change="recording = $event"
      />
      <input
        ref="fileInput"
        hidden
        class="lr-file"
        type="file"
        :accept="AUDIO_UPLOAD_ACCEPT"
        tabindex="-1"
        @change="onFileChange"
      />
      <button
        type="button"
        class="lr-upload"
        :disabled="busy"
        :aria-label="t('lid.uploadAria', { max: RECORD_MAX_SECONDS })"
        @click="triggerUpload"
      >
        <el-icon aria-hidden="true"><Upload /></el-icon>
        {{ t('lid.upload') }}
      </button>
      <button
        type="button"
        class="lr-run"
        :disabled="busy"
        :aria-busy="phase === 'recognizing'"
        :aria-label="t('lid.recognize')"
        @click="recognize"
      >
        <el-icon aria-hidden="true"><MagicStick /></el-icon>
        {{ phase === 'recognizing' ? t('lid.recognizing') : t('lid.recognize') }}
      </button>
    </div>
    <p :id="hintId" class="lr-hint">{{ t('lid.audioHint', { max: RECORD_MAX_SECONDS }) }}</p>

    <!-- 状态播报：转写 / 识别 / 完成 / 失败 -->
    <p class="lr-status" role="status" aria-live="polite" :class="{ active: statusText }">{{ statusText }}</p>

    <p v-if="errorMessage" :id="errorId" class="lr-error" role="alert">
      <el-icon aria-hidden="true"><WarningFilled /></el-icon>
      <span>{{ errorMessage }}</span>
      <button type="button" class="lr-retry" :disabled="busy" :aria-label="t('lid.retry')" @click="retry">
        <el-icon aria-hidden="true"><RefreshRight /></el-icon>{{ t('lid.retry') }}
      </button>
    </p>

    <RecognizedNote
      v-if="result"
      :text="resultContent"
      :unknown="result.unknown"
      :copied="copied"
      :busy="busy"
      :can-retry="result.unknown"
      @copy="copyResult"
      @clear="clearResult"
      @retry="retry"
    />
  </section>
</template>

<style scoped lang="scss">
.lang-recognizer {
  position: relative;
  margin-bottom: 14px;
  padding: 14px 16px 15px;
  border: 1.5px dashed #c9a876;
  border-radius: 12px;
  background:
    repeating-linear-gradient(0deg, rgba(224, 201, 164, 0.16) 0 1px, transparent 1px 22px),
    linear-gradient(170deg, #fffdf7, #fbf3e2);
  min-width: 0;
}
.lr-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 8px;
}
.lr-head h4 {
  margin: 0;
  color: var(--color-text-primary);
  font-family: var(--font-slogan);
  font-size: var(--text-base);
  font-weight: 900;
}
.lr-head p {
  margin: 3px 0 0;
  color: var(--color-text-muted);
  font-size: var(--text-xs);
  line-height: 1.5;
}
/* 票根式小印章标签 */
.lr-stamp {
  flex-shrink: 0;
  padding: 3px 9px;
  border: 1.5px solid #8a3b22;
  border-radius: 6px 9px 6px 8px / 8px 6px 9px 6px;
  color: #8a3b22;
  background: #fbe1cc;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.2);
  font-family: var(--font-stamp);
  font-size: 10px;
  font-weight: 800;
  letter-spacing: 0.12em;
  transform: rotate(-2deg);
}
.lr-label {
  display: block;
  margin-bottom: 5px;
  color: var(--color-text-secondary);
  font-size: var(--text-xs);
  font-weight: 700;
}
.lang-recognizer :deep(.el-textarea__inner) {
  background: #fdf6e7;
  border-radius: 10px;
  box-shadow: 0 0 0 1.5px #e0c9a4 inset;
  font-size: var(--text-sm);
}
.lang-recognizer :deep(.el-textarea__inner:focus) {
  box-shadow: 0 0 0 1.5px #8a3b22 inset, 0 0 0 3px rgba(138, 59, 34, 0.16);
}
.lr-file {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
  overflow: hidden;
}
.lr-upload {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 44px;
  padding: 8px 14px;
  border: 1.5px solid #2a1b12;
  border-radius: 10px;
  color: #4a2f16;
  background: #fffdf7;
  box-shadow: var(--shadow-sticker-sm);
  font-size: var(--text-sm);
  font-weight: 800;
  cursor: pointer;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
}
.lr-upload:hover:not(:disabled) {
  background: #fbe1cc;
  transform: translate(-1px, -1px);
  box-shadow: 4px 4px 0 #2a1b12;
}
.lr-upload:active:not(:disabled) {
  transform: translate(2px, 2px);
  box-shadow: 1px 1px 0 #2a1b12;
}
.lr-upload:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.lr-upload:disabled {
  opacity: 0.6;
  cursor: not-allowed;
  box-shadow: none;
}
.lr-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
}
.lr-run {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 44px;
  padding: 8px 16px;
  border: 1.5px solid #2a1b12;
  border-radius: 10px;
  color: #fff8ec;
  background: var(--color-primary);
  box-shadow: var(--shadow-sticker-sm);
  font-size: var(--text-sm);
  font-weight: 800;
  cursor: pointer;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
}
.lr-run:hover:not(:disabled) {
  background: var(--color-primary-light);
  transform: translate(-1px, -1px);
  box-shadow: 4px 4px 0 #2a1b12;
}
.lr-run:active:not(:disabled) {
  transform: translate(2px, 2px);
  box-shadow: 1px 1px 0 #2a1b12;
}
.lr-run:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.lr-run:disabled {
  opacity: 0.6;
  cursor: not-allowed;
  box-shadow: none;
}
.lr-hint {
  margin: 8px 0 0;
  color: var(--color-text-muted);
  font-size: var(--text-xs);
  line-height: 1.6;
}
.lr-status {
  margin: 0;
  color: #6b4f3a;
  font-size: var(--text-xs);
  line-height: 1.6;
}
.lr-status:empty {
  display: none;
}
.lr-status.active {
  margin-top: 6px;
  font-weight: 700;
}
.lr-error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin: 9px 0 0;
  padding: 8px 10px;
  border: 1.5px solid #a83c2c;
  border-left-width: 4px;
  border-radius: 8px;
  color: #8f3225;
  background: var(--color-danger-soft);
  font-size: var(--text-xs);
  font-weight: 700;
  line-height: 1.6;
}
.lr-error > span {
  flex: 1 1 160px;
  min-width: 0;
  overflow-wrap: anywhere;
}
.lr-retry {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: 32px;
  padding: 4px 10px;
  border: 1.2px solid #a83c2c;
  border-radius: 8px;
  color: #8f3225;
  background: #fffdf7;
  box-shadow: 1.5px 1.5px 0 rgba(42, 27, 18, 0.2);
  font-size: var(--text-xs);
  font-weight: 800;
  cursor: pointer;
}
.lr-retry:hover:not(:disabled) {
  background: #f6e3ad;
}
.lr-retry:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.lr-retry:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
@media (max-width: 768px) {
  .lang-recognizer { min-width: 0; }
  .lr-toolbar { gap: 8px; }
  .lr-retry { min-height: 44px; }
  .lr-error > span { flex-basis: 100%; }
}
@media (max-width: 480px) {
  .lang-recognizer {
    padding: 12px;
  }
  .lr-toolbar {
    flex-direction: column;
    align-items: stretch;
  }
  .lr-toolbar > * { flex: 1 1 100%; }
  .lr-toolbar :deep(.voice-rec),
  .lr-toolbar :deep(.voice-btn) { width: 100%; }
  .lr-upload, .lr-run { width: 100%; }
}
@media (prefers-reduced-motion: reduce) {
  .lr-run,
  .lr-upload { transition: none; }
  .lr-stamp { transform: none; }
}
</style>