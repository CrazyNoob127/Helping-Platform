<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'

interface Facet {
  label: string
  value: number
}

const props = withDefaults(defineProps<{
  score: number
  facets?: Facet[]
  label?: string
  inline?: boolean
}>(), {
  facets: () => [],
  label: '',
  inline: false
})

const { t } = useI18n()
const displayLabel = computed(() => props.label || t('common.matchScore'))
const ariaLabel = computed(() => t('common.matchScoreAria', { label: displayLabel.value, score: props.score }))

const tone = computed(() => {
  if (props.score >= 88) return 'high'
  if (props.score >= 72) return 'mid'
  return 'low'
})
</script>

<template>
  <div class="match-score" :class="[tone, { inline }]" role="group" :aria-label="ariaLabel">
    <div class="score-main">
      <span class="score-label">{{ displayLabel }}</span>
      <span class="score-value">{{ score }}<small>%</small></span>
    </div>
    <div class="score-track" aria-hidden="true">
      <span class="score-fill" :style="{ width: `${score}%` }"></span>
    </div>
    <ul v-if="facets.length" class="score-facets">
      <li v-for="facet in facets" :key="facet.label">
        <span>{{ facet.label }}</span>
        <em>{{ facet.value }}</em>
        <i aria-hidden="true"><b :style="{ width: `${facet.value}%` }"></b></i>
      </li>
    </ul>
  </div>
</template>

<style scoped lang="scss">
.match-score { display: flex; flex-direction: column; gap: 8px; }
.score-main { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; }
.score-label { color: var(--color-text-muted); font-size: var(--text-xs); }
.score-value {
  color: var(--color-primary);
  font-family: var(--font-number);
  font-size: var(--text-xl);
  font-weight: 800;
  line-height: 1;
}
.score-value small { margin-left: 2px; font-size: var(--text-xs); font-weight: var(--weight-semibold); }
.score-track {
  height: 6px;
  overflow: hidden;
  border-radius: var(--radius-pill);
  background: var(--color-bg-hover);
}
.score-fill {
  display: block;
  height: 100%;
  border-radius: var(--radius-pill);
  background: linear-gradient(90deg, var(--color-primary-light), var(--color-primary));
  transition: width var(--transition-slow);
}
.high .score-value { color: var(--color-success); }
.high .score-fill { background: linear-gradient(90deg, #9aa877, var(--color-success-fill)); }
.low .score-value { color: #8a6414; }
.low .score-fill { background: linear-gradient(90deg, #f0c15a, var(--color-warning)); }

.score-facets {
  display: grid;
  gap: 6px;
  margin: 2px 0 0;
  padding: 0;
  list-style: none;
}
.score-facets li {
  display: grid;
  grid-template-columns: 56px 30px 1fr;
  align-items: center;
  gap: 8px;
  color: var(--color-text-muted);
  font-size: 11px;
}
.score-facets em {
  color: var(--color-text-secondary);
  font-family: var(--font-number);
  font-style: normal;
  font-weight: var(--weight-semibold);
  text-align: right;
}
.score-facets i {
  display: block;
  height: 4px;
  overflow: hidden;
  border-radius: var(--radius-pill);
  background: var(--color-bg-hover);
}
.score-facets b {
  display: block;
  height: 100%;
  border-radius: var(--radius-pill);
  background: var(--color-primary-light);
}
.inline { flex: 1; }
</style>
