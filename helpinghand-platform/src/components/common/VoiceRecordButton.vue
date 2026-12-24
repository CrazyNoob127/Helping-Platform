<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { Microphone, VideoPause, Close } from '@element-plus/icons-vue'
import {
  RECORD_MAX_SECONDS,
  RecorderError,
  startRecording,
  type RecorderErrorKey,
  type VoiceRecorderHandle
} from '../../utils/audioRecorder'

/**
 * 录音按钮（WAV 16k 单声道）：点击开始 → 再次点击结束并输出 WAV Blob；录音中可取消；到时自动停止。
 * 无障碍：aria-pressed / aria-label 动态、计时器 role="timer"、状态变化 aria-live="polite"、focus 可见。
 */
const props = withDefaults(defineProps<{
  disabled?: boolean
  /** 外部正在处理录音（转写等）：显示文案但不重复触发 */
  busy?: boolean
  label?: string
  stopLabel?: string
  cancelLabel?: string
  maxSeconds?: number
  compact?: boolean
}>(), {
  disabled: false,
  busy: false,
  label: '',
  stopLabel: '',
  cancelLabel: '',
  maxSeconds: RECORD_MAX_SECONDS,
  compact: false
})

const emit = defineEmits<{
  recorded: [blob: Blob]
  error: [key: RecorderErrorKey]
  change: [recording: boolean]
}>()

const { t } = useI18n()
const recording = ref(false)
const elapsed = ref(0)
let handle: VoiceRecorderHandle | null = null
let starting = false

const labelText = computed(() => props.label || t('lid.record'))
const stopText = computed(() => props.stopLabel || t('lid.recording'))
const cancelText = computed(() => props.cancelLabel || t('lid.cancelRecord'))
const ariaLabel = computed(() => (recording.value ? stopText.value : labelText.value))
const secondsText = computed(() => String(Math.min(props.maxSeconds, Math.floor(elapsed.value))).padStart(2, '0'))
const disabledNow = computed(() => props.disabled || props.busy)

function cleanup() {
  recording.value = false
  elapsed.value = 0
  handle = null
  starting = false
  emit('change', false)
}

function emitRecorded(blob: Blob) {
  cleanup()
  emit('recorded', blob)
}

async function toggle() {
  if (disabledNow.value || starting) return
  if (recording.value) {
    const current = handle
    handle = null
    try {
      const blob = await current?.stop()
      if (blob && blob.size > 44) emitRecorded(blob)
      else {
        cleanup()
        emit('error', 'empty')
      }
    } catch (error) {
      cleanup()
      emit('error', error instanceof RecorderError ? error.key : 'unknown')
    }
    return
  }
  starting = true
  try {
    const created = await startRecording({
      maxSeconds: props.maxSeconds,
      onTick: (sec) => {
        elapsed.value = sec
      },
      onAutoStop: (blob) => emitRecorded(blob),
      onError: (error) => {
        cleanup()
        emit('error', error.key)
      }
    })
    handle = created
    starting = false
    recording.value = true
    elapsed.value = 0
    emit('change', true)
  } catch (error) {
    starting = false
    recording.value = false
    emit('error', error instanceof RecorderError ? error.key : 'unknown')
  }
}

function cancel() {
  if (!recording.value) return
  handle?.cancel()
  cleanup()
}

onBeforeUnmount(() => {
  handle?.cancel()
})

defineExpose({ cancel })
</script>

<template>
  <div class="voice-rec" :class="{ compact, recording }">
    <button
      type="button"
      class="voice-btn"
      :class="recording ? 'voice-btn--stop' : 'voice-btn--paper'"
      :disabled="disabledNow"
      :aria-label="ariaLabel"
      :aria-pressed="recording"
      :aria-busy="busy || undefined"
      @click="toggle"
    >
      <el-icon aria-hidden="true"><VideoPause v-if="recording" /><Microphone v-else /></el-icon>
      <span class="voice-btn-text">{{ recording ? stopText : labelText }}</span>
    </button>
    <button
      v-if="recording"
      type="button"
      class="voice-cancel"
      :aria-label="cancelText"
      @click="cancel"
    >
      <el-icon aria-hidden="true"><Close /></el-icon>
      <span class="sr-only">{{ cancelText }}</span>
    </button>
    <span v-if="recording" class="voice-timer" role="timer" aria-live="off">
      <span class="voice-dot" aria-hidden="true"></span>
      {{ t('lid.recordingHint', { sec: secondsText, max: maxSeconds }) }}
    </span>
    <span class="sr-only" aria-live="polite">{{ recording ? t('lid.statusRecording') : '' }}</span>
  </div>
</template>

<style scoped lang="scss">
.voice-rec {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
  max-width: 100%;
}
.voice-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 44px;
  padding: 8px 14px;
  border: 1.5px solid #2a1b12;
  border-radius: 10px;
  color: #2a1b12;
  background: #fffdf7;
  box-shadow: var(--shadow-sticker-sm);
  font-size: var(--text-sm);
  font-weight: 800;
  cursor: pointer;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
  white-space: nowrap;
}
.voice-btn:hover:not(:disabled) {
  transform: translate(-1px, -1px);
  box-shadow: 4px 4px 0 #2a1b12;
  background: #fbf1da;
}
.voice-btn:active:not(:disabled) {
  transform: translate(2px, 2px);
  box-shadow: 1px 1px 0 #2a1b12;
}
.voice-btn:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.voice-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
  box-shadow: none;
}
.voice-btn--stop {
  color: #fff8ec;
  background: var(--color-primary);
}
.voice-btn--stop:hover:not(:disabled) {
  background: var(--color-primary-light);
}
.voice-cancel {
  display: inline-grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border: 1.5px dashed #8a6a45;
  border-radius: 50%;
  color: #6b4f3a;
  background: #fdf6e7;
  cursor: pointer;
}
.voice-cancel:hover {
  color: var(--color-danger);
  border-color: var(--color-danger);
  background: var(--color-danger-soft);
}
.voice-cancel:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.voice-timer {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #8a3b22;
  font-family: var(--font-data);
  font-size: var(--text-xs);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.voice-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--color-danger);
  animation: voice-pulse 1.1s ease-in-out infinite;
}
.compact .voice-btn {
  padding: 6px 10px;
  font-size: var(--text-xs);
}
@keyframes voice-pulse {
  0%, 100% { opacity: 1; transform: scale(1); }
  50% { opacity: 0.35; transform: scale(0.8); }
}
@media (prefers-reduced-motion: reduce) {
  .voice-btn { transition: none; }
  .voice-dot { animation: none; }
}
</style>