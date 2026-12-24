<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { DocumentCopy, Check, WarningFilled } from '@element-plus/icons-vue'
import { parseRecognizedText } from '../../utils/lidFormat'
import type { SupportMessage } from '../../types/ai'

/**
 * 平台客服单条气泡：
 * - 用户消息：显示识别正文 + 语种票根标签（等价于 `文字（语种）`），语种未识别时显示「未识别」；
 * - 客服消息：按模型返回的语言原样展示（pre-wrap，不解析 HTML，无 XSS 风险）；
 * - 每条消息提供「复制」，流式生成中显示光标，被动停止显示提示。
 */
const props = defineProps<{ message: SupportMessage }>()

const { t } = useI18n()
const copied = ref(false)
let timer: ReturnType<typeof setTimeout> | null = null

const isUser = computed(() => props.message.role === 'user')
const parsed = computed(() => parseRecognizedText(props.message.content || ''))
const userBody = computed(() => props.message.text || parsed.value.text)
const userLang = computed(() => props.message.languageName || parsed.value.languageName || '')
const supportBody = computed(() => props.message.content || '')
const ariaText = computed(() => (isUser.value ? props.message.content : supportBody.value))

async function copy() {
  const value = ariaText.value
  if (!value) return
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(value)
    } else {
      const area = document.createElement('textarea')
      area.value = value
      area.setAttribute('readonly', '')
      area.style.position = 'fixed'
      area.style.opacity = '0'
      document.body.appendChild(area)
      area.select()
      document.execCommand('copy')
      document.body.removeChild(area)
    }
    copied.value = true
    if (timer) clearTimeout(timer)
    timer = setTimeout(() => {
      copied.value = false
    }, 1600)
  } catch {
    copied.value = false
  }
}
</script>

<template>
  <article
    class="support-bubble"
    :class="isUser ? 'is-user' : 'is-support'"
    :aria-label="isUser ? t('support.msgAriaUser', { text: ariaText }) : t('support.msgAriaSupport', { text: ariaText })"
  >
    <div class="sb-avatar" aria-hidden="true" :class="{ user: isUser }">
      {{ isUser ? t('support.you').slice(0, 1) : t('support.supportAvatar') }}
    </div>
    <div class="sb-main">
      <div class="sb-name" aria-hidden="true">{{ isUser ? t('support.you') : t('support.supportName') }}</div>
      <div class="sb-bubble">
        <template v-if="isUser">
          <span class="sb-text">{{ userBody }}</span>
          <span class="sb-lang" :class="{ unknown: !userLang }">（{{ userLang || t('support.langUnknown') }}）</span>
        </template>
        <template v-else>
          <span class="sb-text">{{ supportBody }}</span>
          <span v-if="message.streaming" class="sb-cursor" aria-hidden="true"></span>
        </template>
      </div>
      <div class="sb-meta">
        <span v-if="message.stopped && !isUser" class="sb-stopped">
          <el-icon aria-hidden="true"><WarningFilled /></el-icon>{{ t('support.stoppedNote') }}
        </span>
        <time v-else-if="message.createdAt">{{ message.createdAt }}</time>
        <button
          v-if="!message.streaming && ariaText"
          type="button"
          class="sb-copy"
          :aria-label="copied ? t('support.copied') : t('support.copyAria', { text: ariaText.slice(0, 40) })"
          @click="copy"
        >
          <el-icon aria-hidden="true"><Check v-if="copied" /><DocumentCopy v-else /></el-icon>
          {{ copied ? t('support.copied') : t('support.copy') }}
        </button>
      </div>
    </div>
  </article>
</template>

<style scoped lang="scss">
.support-bubble {
  display: flex;
  gap: 8px;
  max-width: 88%;
  min-width: 0;
}
.support-bubble.is-user {
  align-self: flex-end;
  flex-direction: row-reverse;
}
.support-bubble.is-support {
  align-self: flex-start;
}
.sb-avatar {
  flex-shrink: 0;
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border: 1.5px solid #2a1b12;
  border-radius: 50%;
  color: #fff8ec;
  background: var(--color-primary);
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.28);
  font-family: var(--font-slogan);
  font-size: 12px;
  font-weight: 900;
}
.sb-avatar.user {
  color: #4a2f16;
  background: #f6e3ad;
}
.sb-main {
  display: grid;
  gap: 3px;
  min-width: 0;
}
.is-user .sb-main {
  justify-items: end;
}
.sb-name {
  color: var(--color-text-muted);
  font-size: 10px;
  font-weight: 700;
}
.sb-bubble {
  padding: 9px 12px;
  border: 1.5px solid #6b4a18;
  border-radius: 12px 14px 12px 4px / 12px 12px 14px 4px;
  color: #2a1b12;
  background: #fffdf7;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.2);
  font-size: var(--text-sm);
  line-height: 1.7;
  min-width: 0;
  max-width: 100%;
}
.is-user .sb-bubble {
  border-radius: 14px 12px 4px 12px / 12px 12px 4px 14px;
  border-color: #8a3b22;
  background: linear-gradient(170deg, #fbe1cc, #f6d9c9);
}
.sb-text {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  word-break: break-word;
}
.sb-lang {
  display: inline-block;
  margin-left: 2px;
  padding: 1px 6px;
  border: 1.2px solid #6b4a18;
  border-radius: 6px 8px 5px 7px / 7px 5px 8px 6px;
  color: #6f4a12;
  background: #f6e3ad;
  box-shadow: 1.5px 1.5px 0 rgba(42, 27, 18, 0.16);
  font-size: 11px;
  font-weight: 800;
  line-height: 1.5;
  white-space: nowrap;
  vertical-align: baseline;
}
.sb-lang.unknown {
  border-style: dashed;
  color: #8f3225;
  background: var(--color-danger-soft);
  box-shadow: none;
}
.sb-cursor {
  display: inline-block;
  width: 7px;
  height: 1em;
  margin-left: 2px;
  vertical-align: text-bottom;
  background: var(--color-primary);
  animation: sb-blink 1s steps(2, start) infinite;
}
.sb-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-height: 22px;
}
.sb-meta time {
  color: var(--color-text-placeholder);
  font-family: var(--font-data);
  font-size: 10px;
}
.sb-stopped {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #8a6414;
  font-size: 10px;
  font-weight: 700;
}
.sb-copy {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  min-height: 26px;
  padding: 2px 7px;
  border: 1px dashed #a98b63;
  border-radius: 6px;
  color: #6b4f3a;
  background: #fffdf7;
  font-size: 10px;
  font-weight: 700;
  cursor: pointer;
  transition: background var(--transition-fast), color var(--transition-fast);
}
.sb-copy:hover {
  color: #8a3b22;
  border-color: #8a3b22;
  background: #fbf1da;
}
.sb-copy:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
@keyframes sb-blink {
  to { visibility: hidden; }
}
@media (max-width: 768px) {
  .support-bubble { max-width: 94%; }
  .sb-copy { min-height: 44px; padding: 4px 10px; font-size: 11px; }
  .sb-bubble { min-width: 0; }
  .sb-text { overflow-wrap: anywhere; word-break: break-word; }
}
@media (max-width: 480px) {
  .support-bubble { max-width: 96%; }
}
@media (prefers-reduced-motion: reduce) {
  .sb-cursor { animation: none; }
  .sb-copy { transition: none; }
}
</style>