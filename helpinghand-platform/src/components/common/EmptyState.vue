<script setup lang="ts">
import { computed, type Component } from 'vue'
import { Box } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'

const props = withDefaults(defineProps<{
  title?: string
  description?: string
  icon?: Component
  size?: 'sm' | 'md'
}>(), {
  title: '',
  description: '',
  icon: Box,
  size: 'md'
})

const { t } = useI18n()
const displayTitle = computed(() => props.title || t('common.empty'))
</script>

<template>
  <div class="empty-state" :class="`is-${size}`" role="group" :aria-label="displayTitle">
    <span class="empty-icon" aria-hidden="true">
      <el-icon><component :is="icon" /></el-icon>
    </span>
    <strong>{{ displayTitle }}</strong>
    <p v-if="description">{{ description }}</p>
    <div v-if="$slots.default" class="empty-actions">
      <slot />
    </div>
  </div>
</template>

<style scoped lang="scss">
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 48px 24px;
  border: 1.5px dashed #c9a876;
  border-radius: 16px;
  background: #fbf4e6;
  text-align: center;
}
.empty-icon {
  width: 54px;
  height: 54px;
  display: grid;
  place-items: center;
  margin-bottom: 2px;
  border-radius: var(--radius-lg);
  color: var(--color-primary);
  background: var(--color-primary-soft);
  font-size: 24px;
}
strong { color: var(--color-text-secondary); font-size: var(--text-base); font-weight: var(--weight-semibold); }
p { margin: 0; max-width: 420px; color: var(--color-text-muted); font-size: var(--text-xs); line-height: 1.8; }
.empty-actions { display: flex; gap: 10px; margin-top: 10px; }
.is-sm { padding: 28px 18px; }
.is-sm .empty-icon { width: 42px; height: 42px; font-size: 19px; }
@media (max-width: 768px) {
  .empty-state { padding: 32px 14px; overflow-wrap: anywhere; }
  .empty-state.is-sm { padding: 24px 12px; }
  .empty-actions { flex-wrap: wrap; justify-content: center; gap: 8px; max-width: 100%; }
  .empty-actions .el-button {
    margin-left: 0 !important;
    min-height: 44px;
    white-space: normal;
  }
}
</style>
