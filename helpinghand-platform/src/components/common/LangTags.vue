<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { splitForDisplay } from '../../utils/lang-tags'

/**
 * 沟通语言标签列表展示（用户填写的原文，不做自动翻译）。
 * - 默认最多展示 2 个，超出显示 +N；
 * - 未填写时统一显示「未指定 / Not specified」；
 * - 暖色票根 / 便签样式，超长省略并保留 title，避免撑破卡片。
 */
const props = withDefaults(defineProps<{
  tags?: string[] | null
  max?: number
  showEmpty?: boolean
  prefixSr?: string
  size?: 'sm' | 'xs'
}>(), {
  tags: () => [],
  max: 2,
  showEmpty: false,
  prefixSr: '',
  size: 'sm'
})

const { t } = useI18n()
const display = computed(() => splitForDisplay(props.tags ?? [], props.max))
const empty = computed(() => display.value.visible.length === 0)
</script>

<template>
  <span class="lang-tags" :class="size">
    <span v-if="prefixSr" class="sr-only">{{ prefixSr }}</span>
    <template v-if="!empty">
      <span v-for="tag in display.visible" :key="tag" class="lang-tag" :title="tag">{{ tag }}</span>
      <span v-if="display.rest > 0" class="lang-tag more">
        <span aria-hidden="true">+{{ display.rest }}</span>
        <span class="sr-only">{{ t('task.moreLangs', { n: display.rest }) }}</span>
      </span>
    </template>
    <span v-else-if="showEmpty" class="lang-tag empty">{{ t('langTag.notSpecified') }}</span>
  </span>
</template>

<style scoped lang="scss">
.lang-tags {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
  min-width: 0;
  max-width: 100%;
}
/* 票根 / 便签小标签：陶土红与芥末黄交替、深棕描边、硬偏移阴影 */
.lang-tag {
  display: inline-block;
  max-width: 9.5em;
  padding: 1px 7px;
  border: 1.2px solid #6b4a18;
  border-radius: 6px 8px 5px 7px / 7px 5px 8px 6px;
  color: #8a3b22;
  background: #fbe1cc;
  box-shadow: 1.5px 1.5px 0 rgba(42, 27, 18, 0.16);
  font-size: 11px;
  font-weight: 700;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.lang-tag:nth-child(even) {
  color: #6f4a12;
  background: #f6e3ad;
}
.lang-tag.more {
  border-style: dashed;
  color: #5b3d1c;
  background: #fffdf7;
  flex-shrink: 0;
}
.lang-tag.empty {
  border-style: dashed;
  border-color: #c9a876;
  color: var(--color-text-muted);
  background: transparent;
  box-shadow: none;
  font-weight: 600;
}
.xs .lang-tag {
  max-width: 7.5em;
  padding: 0 6px;
  font-size: 10px;
  line-height: 1.5;
}
@media (max-width: 640px) {
  .lang-tag { max-width: 7.5em; }
}
</style>