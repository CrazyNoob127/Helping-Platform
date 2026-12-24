<script setup lang="ts">
import { computed, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { Close } from '@element-plus/icons-vue'
import {
  MAX_LANG_TAGS,
  MAX_LANG_TAG_LENGTH,
  langTagKey,
  splitLangTagsInput,
  validateLangTag
} from '../../utils/lang-tags'

/**
 * 沟通语言标签输入组件（用户自由填写）。
 * - 回车 / 逗号添加；支持删除、去重（忽略大小写）、trim 与压空格、常见语言快捷建议；
 * - 最多 5 个标签，单个不超过 16 个字符；非法字符与超限给出当前语言的中文 / 英文提示；
 * - 标签内容保留用户原文，不做自动翻译；暖色票根 / 便签样式，不使用冷色胶囊。
 */
const props = withDefaults(defineProps<{
  modelValue: string[]
  suggestions?: string[]
  max?: number
  maxLength?: number
  placeholder?: string
  ariaLabel?: string
  inputId?: string
  disabled?: boolean
}>(), {
  suggestions: () => [],
  max: MAX_LANG_TAGS,
  maxLength: MAX_LANG_TAG_LENGTH,
  placeholder: '',
  ariaLabel: '',
  inputId: '',
  disabled: false
})

const emit = defineEmits<{
  'update:modelValue': [value: string[]]
  change: []
}>()

const { t } = useI18n()
const uid = useId()
const draft = ref('')
const hintId = `lang-tag-hint-${uid}`
const feedback = ref<{ key: string; params: Record<string, unknown>; error: boolean } | null>(null)

const tags = computed(() => props.modelValue ?? [])
const feedbackText = computed(() => (feedback.value ? t(feedback.value.key, feedback.value.params) : ''))

function setFeedback(key: string, params: Record<string, unknown> = {}, error = false) {
  feedback.value = { key, params, error }
}

function hasTag(tag: string): boolean {
  const key = langTagKey(tag)
  return tags.value.some((item) => langTagKey(item) === key)
}

function emitChange(next: string[]) {
  emit('update:modelValue', next)
  emit('change')
}

/** 添加一个或多个标签（支持一次粘贴「中文, 英语」） */
function commit(raw: string) {
  const parts = splitLangTagsInput(raw)
  if (!parts.length) return
  const next = [...tags.value]
  for (let i = 0; i < parts.length; i += 1) {
    const part = parts[i]
    const issue = validateLangTag(part, next, props.max, props.maxLength)
    if (issue) {
      if (next.length !== tags.value.length) emitChange(next)
      // 保留未添加的原文，方便用户修改
      draft.value = parts.slice(i).join(', ')
      if (issue === 'tooLong') setFeedback('langTag.tooLong', { len: props.maxLength }, true)
      else if (issue === 'illegal') setFeedback('langTag.illegal', {}, true)
      else if (issue === 'duplicate') setFeedback('langTag.duplicate', {}, true)
      else if (issue === 'limit') setFeedback('langTag.limit', { max: props.max }, true)
      return
    }
    next.push(part)
  }
  emitChange(next)
  draft.value = ''
  setFeedback('langTag.added', { tag: next[next.length - 1] })
}

function remove(tag: string) {
  emitChange(tags.value.filter((item) => item !== tag))
  setFeedback('langTag.removed', { tag })
}

function onKeydown(event: KeyboardEvent) {
  // 中文输入法组词中的回车不触发添加
  if (event.isComposing) return
  if (event.key === 'Enter' || event.key === ',' || event.key === '，') {
    event.preventDefault()
    commit(draft.value)
    return
  }
  if (event.key === 'Backspace' && !draft.value && tags.value.length) {
    event.preventDefault()
    remove(tags.value[tags.value.length - 1])
  }
}

function onInput() {
  // 用户重新输入时清掉上一次的错误提示，避免残留
  if (feedback.value?.error) feedback.value = null
}

function pick(tag: string) {
  if (hasTag(tag)) return
  commit(tag)
}
</script>

<template>
  <div class="lang-tag-input" :class="{ 'has-error': feedback?.error }">
    <div v-if="tags.length" class="lt-tags" role="list" :aria-label="t('langTag.groupAria')">
      <span v-for="tag in tags" :key="tag" class="lt-tag" role="listitem">
        <span class="lt-tag-text" :title="tag">{{ tag }}</span>
        <button
          type="button"
          class="lt-remove"
          :disabled="disabled"
          :aria-label="t('langTag.removeAria', { tag })"
          @click="remove(tag)"
        >
          <el-icon aria-hidden="true"><Close /></el-icon>
        </button>
      </span>
    </div>

    <el-input
      v-model="draft"
      class="lt-input"
      size="large"
      :id="inputId || undefined"
      :disabled="disabled"
      :placeholder="placeholder || t('langTag.placeholder')"
      :aria-label="ariaLabel || t('langTag.inputAria')"
      :aria-describedby="hintId"
      @keydown="onKeydown"
      @input="onInput"
    />

    <div v-if="suggestions.length" class="lt-suggest">
      <span class="lt-suggest-label">{{ t('langTag.suggestionsLabel') }}</span>
      <button
        v-for="item in suggestions"
        :key="item"
        type="button"
        class="lt-suggest-chip"
        :class="{ used: hasTag(item) }"
        :disabled="disabled || hasTag(item)"
        :aria-pressed="hasTag(item)"
        :aria-label="hasTag(item) ? item : t('langTag.addAria', { tag: item })"
        @click="pick(item)"
      >
        + {{ item }}
      </button>
    </div>

    <p :id="hintId" class="lt-hint">{{ t('langTag.hint', { max, len: maxLength }) }}</p>
    <p class="lt-feedback" :class="{ error: feedback?.error }" role="status" aria-live="polite">{{ feedbackText }}</p>
  </div>
</template>

<style scoped lang="scss">
.lang-tag-input { display: flex; flex-direction: column; gap: 8px; width: 100%; min-width: 0; }

.lt-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}
/* 小票根 / 便签标签：陶土红 + 芥末黄交替，深棕描边与硬偏移阴影，不用冷蓝胶囊 */
.lt-tag {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  max-width: 100%;
  min-width: 0;
  padding: 3px 4px 3px 10px;
  border: 1.5px solid #5a3a17;
  border-radius: 8px 10px 7px 9px / 9px 7px 10px 8px;
  color: #8a3b22;
  background: #fbe1cc;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.18);
  font-size: var(--text-xs);
  font-weight: 700;
  line-height: 1.5;
  transform: rotate(-0.6deg);
}
.lt-tag:nth-child(even) {
  color: #6f4a12;
  background: #f6e3ad;
  border-color: #6b4a18;
  transform: rotate(0.7deg);
}
.lt-tag-text {
  min-width: 0;
  max-width: 11em;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.lt-remove {
  display: inline-grid;
  place-items: center;
  width: 20px;
  height: 20px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  color: #5b3d1c;
  background: rgba(42, 27, 18, 0.08);
  font-size: 11px;
  cursor: pointer;
  flex-shrink: 0;
  transition: background var(--transition-fast), color var(--transition-fast);
}
.lt-remove:hover { color: #fff8ec; background: var(--color-primary-dark); }
.lt-remove:focus-visible { outline: 2px solid var(--focus-ring); outline-offset: 1px; }
.lt-remove:disabled { cursor: not-allowed; opacity: 0.55; }

.lt-input { width: 100%; }

.lt-suggest {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
  min-width: 0;
}
.lt-suggest-label {
  color: var(--color-text-muted);
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.lt-suggest-chip {
  padding: 4px 10px;
  min-height: 30px;
  border: 1.5px dashed #b08a55;
  border-radius: 8px;
  color: #6b4f3a;
  background: #fffdf7;
  font-size: 11px;
  font-weight: 700;
  line-height: 1.4;
  cursor: pointer;
  transition: color var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast);
}
.lt-suggest-chip:hover:not(:disabled) {
  border-style: solid;
  border-color: var(--color-primary);
  color: var(--color-primary-dark);
  background: var(--color-primary-soft);
}
.lt-suggest-chip:focus-visible { outline: 2px solid var(--focus-ring); outline-offset: 2px; }
.lt-suggest-chip.used {
  border-style: solid;
  border-color: #5a3a17;
  color: #5a2a12;
  background: #e8a838;
  opacity: 0.9;
  cursor: default;
}
.lt-suggest-chip:disabled { cursor: default; }

.lt-hint { margin: 0; color: var(--color-text-muted); font-size: 11px; line-height: 1.6; }
.lt-feedback {
  margin: -4px 0 0;
  min-height: 1.1em;
  color: var(--color-text-muted);
  font-size: 11px;
  line-height: 1.5;
}
.lt-feedback.error { color: var(--color-danger); font-weight: 700; }

@media (max-width: 768px) {
  .lt-tag { transform: none; padding: 3px 3px 3px 10px; }
  .lt-tag:nth-child(even) { transform: none; }
  .lt-tag { max-width: 100%; }
  .lt-remove {
    position: relative;
    width: 32px;
    height: 32px;
    font-size: 13px;
  }
  /* 视觉 32px，触控热区扩到 44px */
  .lt-remove::after {
    content: '';
    position: absolute;
    inset: -6px;
  }
  .lt-suggest-chip { min-height: 44px; padding: 8px 12px; }
}

@media (max-width: 640px) {
  .lt-tag { transform: none; }
  .lt-tag-text { max-width: 8.5em; }
}

@media (prefers-reduced-motion: reduce) {
  .lt-tag,
  .lt-suggest-chip,
  .lt-remove { transition: none; }
  .lt-tag { transform: none; }
}
</style>