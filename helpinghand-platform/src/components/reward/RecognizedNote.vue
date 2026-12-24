<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { DocumentCopy, Delete, RefreshRight, Check } from '@element-plus/icons-vue'

/**
 * 识别结果便签：以 `识别的文字（语种）` 展示，可复制 / 清空 / 重试。
 * 纯展示组件：状态由 LangRecognizer 持有；暖色票根 + 硬偏移阴影；无横向滚动。
 */
const props = withDefaults(defineProps<{
  /** 已组装好的 `文字（语种）` */
  text: string
  /** 语种未知 / 未识别 */
  unknown?: boolean
  copied?: boolean
  busy?: boolean
  canRetry?: boolean
}>(), {
  unknown: false,
  copied: false,
  busy: false,
  canRetry: false
})

const emit = defineEmits<{
  copy: []
  clear: []
  retry: []
}>()

const { t } = useI18n()
const safeText = computed(() => props.text || '')
</script>

<template>
  <section class="recognized-note" :class="{ unknown }" aria-labelledby="lid-result-title">
    <header class="note-head">
      <h4 id="lid-result-title">{{ t('lid.resultTitle') }}</h4>
      <div class="note-actions">
        <button
          type="button"
          class="note-btn"
          :disabled="busy || !safeText"
          :aria-label="copied ? t('lid.copied') : t('lid.copy')"
          @click="emit('copy')"
        >
          <el-icon aria-hidden="true"><Check v-if="copied" /><DocumentCopy v-else /></el-icon>
          {{ copied ? t('lid.copied') : t('lid.copy') }}
        </button>
        <button
          v-if="canRetry"
          type="button"
          class="note-btn"
          :disabled="busy"
          :aria-label="t('lid.retry')"
          @click="emit('retry')"
        >
          <el-icon aria-hidden="true"><RefreshRight /></el-icon>
          {{ t('lid.retry') }}
        </button>
        <button
          type="button"
          class="note-btn note-btn--danger"
          :disabled="busy"
          :aria-label="t('lid.clear')"
          @click="emit('clear')"
        >
          <el-icon aria-hidden="true"><Delete /></el-icon>
          {{ t('lid.clear') }}
        </button>
      </div>
    </header>

    <p class="note-text" :aria-label="t('lid.resultAria', { text: safeText })" tabindex="0">{{ safeText }}</p>
    <p v-if="unknown" class="note-hint">{{ t('lid.unknownHint') }}</p>
  </section>
</template>

<style scoped lang="scss">
.recognized-note {
  position: relative;
  margin-top: 10px;
  padding: 12px 14px 13px;
  border: 1.5px solid #6b4a18;
  border-radius: 12px 14px 12px 10px / 10px 12px 14px 12px;
  background:
    linear-gradient(180deg, rgba(255, 253, 247, 0.96), rgba(251, 241, 218, 0.96));
  box-shadow: var(--shadow-sticker-sm);
  min-width: 0;
}
/* 顶部胶带装饰 */
.recognized-note::before {
  content: "";
  position: absolute;
  top: -8px;
  left: 18px;
  width: 64px;
  height: 16px;
  background: repeating-linear-gradient(45deg, rgba(232, 168, 56, 0.55) 0 5px, rgba(232, 168, 56, 0.32) 5px 10px);
  border-left: 1px dashed rgba(122, 74, 32, 0.3);
  border-right: 1px dashed rgba(122, 74, 32, 0.3);
  transform: rotate(-3deg);
  pointer-events: none;
}
.recognized-note.unknown {
  border-style: dashed;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.18);
}
.note-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.note-head h4 {
  margin: 0;
  color: #8a3b22;
  font-family: var(--font-slogan);
  font-size: var(--text-sm);
  font-weight: 900;
  letter-spacing: 0.02em;
}
.note-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.note-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: 32px;
  padding: 4px 9px;
  border: 1.2px solid #6b4a18;
  border-radius: 8px;
  color: #4a2f16;
  background: #fffdf7;
  box-shadow: 1.5px 1.5px 0 rgba(42, 27, 18, 0.22);
  font-size: var(--text-xs);
  font-weight: 700;
  cursor: pointer;
  transition: background var(--transition-fast), transform var(--transition-fast);
}
.note-btn:hover:not(:disabled) {
  background: #f6e3ad;
}
.note-btn:active:not(:disabled) {
  transform: translate(1px, 1px);
  box-shadow: none;
}
.note-btn:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.note-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
.note-btn--danger {
  color: #8f3225;
  border-color: #a83c2c;
}
.note-btn--danger:hover:not(:disabled) {
  background: var(--color-danger-soft);
}
.note-text {
  margin: 10px 0 0;
  padding: 8px 10px;
  border-left: 4px solid var(--color-primary);
  border-radius: 4px 10px 10px 4px;
  color: #2a1b12;
  background: #fffdf7;
  font-family: var(--font-note);
  font-size: var(--text-md);
  font-weight: 700;
  line-height: 1.7;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  word-break: break-word;
}
.note-text:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.recognized-note.unknown .note-text {
  border-left-color: #a83c2c;
  background: var(--color-danger-soft);
}
.note-hint {
  margin: 8px 0 0;
  color: #7d603f;
  font-size: var(--text-xs);
  line-height: 1.6;
}
@media (max-width: 768px) {
  .recognized-note { padding: 12px 11px 13px; min-width: 0; }
  .note-head { gap: 6px; }
  .note-actions { gap: 8px; }
  .note-btn { min-height: 44px; padding: 6px 10px; }
  .note-text { font-size: var(--text-base); line-height: 1.75; }
}
@media (max-width: 480px) {
  .note-btn { min-height: 44px; }
}
@media (prefers-reduced-motion: reduce) {
  .note-btn { transition: none; }
}
</style>