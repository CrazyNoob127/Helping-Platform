<script setup lang="ts">
import { computed, type Component } from 'vue'
import { TrendCharts } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'

const props = withDefaults(defineProps<{
  label: string
  value: string | number
  icon?: Component
  color?: string
  bg?: string
  suffix?: string
  change?: string
  changeLabel?: string
  hint?: string
}>(), {
  icon: TrendCharts,
  color: 'var(--color-primary)',
  bg: 'var(--color-primary-soft)',
  suffix: '',
  change: '',
  changeLabel: '',
  hint: ''
})

const { t } = useI18n()
const isDown = computed(() => props.change.trim().startsWith('-'))
const compareLabel = computed(() => props.changeLabel || t('common.vsLastPeriod'))
</script>

<template>
  <article class="statistic-card">
    <div class="stat-head">
      <span class="stat-label">{{ label }}</span>
      <span class="stat-icon" :style="{ color, background: bg }" aria-hidden="true">
        <el-icon :size="18"><component :is="icon" /></el-icon>
      </span>
    </div>
    <div class="stat-value">
      {{ value }}<small v-if="suffix">{{ suffix }}</small>
    </div>
    <div class="stat-foot">
      <template v-if="change">
        <span class="stat-change" :class="{ down: isDown }">{{ change }}</span>
        <span class="stat-compare">{{ compareLabel }}</span>
      </template>
      <span v-else-if="hint" class="stat-compare">{{ hint }}</span>
    </div>
  </article>
</template>

<style scoped lang="scss">
.statistic-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 18px 20px;
  border: 1.5px solid #e3d2b4;
  border-radius: 14px;
  background: linear-gradient(170deg, #fffdf7 0%, #fbf3e2 100%);
  box-shadow: var(--shadow-sm);
  transition: border-color var(--transition-base), box-shadow var(--transition-base), transform var(--transition-base);
}
.statistic-card:hover {
  border-color: var(--color-primary);
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}
.stat-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.stat-label { color: var(--color-text-secondary); font-size: var(--text-sm); }
.stat-icon {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: var(--radius-md);
}
.stat-value {
  color: var(--color-text-primary);
  font-family: var(--font-number);
  font-size: var(--text-2xl);
  font-weight: 800;
  letter-spacing: 0.3px;
  line-height: 1.15;
}
.stat-value small {
  margin-left: 4px;
  color: var(--color-text-muted);
  font-size: var(--text-sm);
  font-weight: 500;
}
.stat-foot { display: flex; align-items: center; gap: 7px; min-height: 16px; }
.stat-change { color: var(--color-success); font-size: var(--text-xs); font-weight: var(--weight-semibold); }
.stat-change.down { color: var(--color-danger); }
.stat-compare { color: var(--color-text-muted); font-size: var(--text-xs); }
</style>
