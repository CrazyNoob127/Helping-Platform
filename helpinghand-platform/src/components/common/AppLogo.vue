<script setup lang="ts">
import { RouterLink } from 'vue-router'
import { useI18n } from 'vue-i18n'

withDefaults(defineProps<{
  size?: 'sm' | 'md' | 'lg'
  subtitle?: boolean
  light?: boolean
  to?: string
}>(), {
  size: 'md',
  subtitle: true,
  light: false,
  to: ''
})

const { t } = useI18n()
</script>

<template>
  <component
    :is="to ? RouterLink : 'div'"
    :to="to || undefined"
    class="app-logo"
    :class="[`is-${size}`, { 'is-light': light }]"
  >
    <span class="logo-mark">
      <svg viewBox="0 0 24 24" fill="none" aria-hidden="true" focusable="false">
        <path
          d="M12 21S3 15.5 3 9.5C3 5.5 8 3.5 12 8C16 3.5 21 5.5 21 9.5C21 15.5 12 21 12 21Z"
          fill="currentColor"
        />
        <path
          d="M7.5 12H10L11.5 9.5L14 14L15.5 12H17"
          stroke="var(--color-primary)"
          stroke-width="1.6"
          stroke-linecap="round"
          stroke-linejoin="round"
          class="logo-pulse"
        />
      </svg>
    </span>
    <span class="logo-text">
      <strong>{{ t('common.appName') }}</strong>
      <small v-if="subtitle">{{ t('common.platformSubtitle') }}</small>
    </span>
  </component>
</template>

<style scoped lang="scss">
.app-logo {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: var(--color-text-primary);
}
.logo-mark {
  display: grid;
  place-items: center;
  color: #fff;
  background: var(--color-primary);
  border-radius: 11px;
  border: 1.5px solid #2a1b12;
  box-shadow: 3px 3px 0 rgba(42, 27, 18, 0.85);
  svg { width: 68%; height: 68%; }
}
.logo-text { display: flex; align-items: baseline; gap: 8px; }
.logo-text strong { font-weight: 800; letter-spacing: 0.4px; }
.logo-text small {
  padding-left: 8px;
  border-left: 1px solid var(--color-border);
  color: var(--color-text-muted);
  font-weight: 400;
  letter-spacing: 0.5px;
}

.is-sm .logo-mark { width: 30px; height: 30px; border-radius: 9px; }
.is-sm .logo-text strong { font-size: 16px; }
.is-sm .logo-text small { font-size: 10px; }
.is-md .logo-mark { width: 36px; height: 36px; }
.is-md .logo-text strong { font-size: 18px; }
.is-md .logo-text small { font-size: 11px; }
.is-lg .logo-mark { width: 44px; height: 44px; border-radius: 13px; }
.is-lg .logo-text strong { font-size: 22px; }
.is-lg .logo-text small { font-size: 12px; }

.is-light { color: #fff; }
.is-light .logo-mark { background: #fff; color: var(--color-primary); }
.is-light .logo-text small { border-color: rgba(255, 255, 255, 0.28); color: rgba(255, 255, 255, 0.72); }

@media (max-width: 900px) {
  .logo-text small { display: none; }
}
</style>
