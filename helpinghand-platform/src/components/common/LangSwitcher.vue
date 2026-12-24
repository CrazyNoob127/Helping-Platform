<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { SUPPORTED_LOCALES, currentLocale, setLocale, type AppLocale } from '@/i18n'

const { t } = useI18n()

const items = computed(() =>
  SUPPORTED_LOCALES.map((locale) => ({
    locale,
    short: locale === 'zh-CN' ? t('lang.zhShort') : t('lang.enShort'),
    full: locale === 'zh-CN' ? t('lang.zh') : t('lang.en')
  }))
)

const currentLabel = computed(() => (currentLocale.value === 'zh-CN' ? t('lang.zh') : t('lang.en')))

function select(locale: AppLocale) {
  if (locale === currentLocale.value) return
  setLocale(locale)
}
</script>

<template>
  <div class="lang-switcher" role="group" :aria-label="t('a11y.langSwitcher')">
    <span class="lang-switcher__hint" aria-hidden="true">{{ t('lang.label') }}</span>
    <div class="lang-switcher__group">
      <button
        v-for="item in items"
        :key="item.locale"
        type="button"
        class="lang-switcher__btn"
        :class="{ 'is-active': item.locale === currentLocale }"
        :aria-pressed="item.locale === currentLocale"
        :aria-label="t('a11y.switchTo', { lang: item.full })"
        :title="t('a11y.switchTo', { lang: item.full })"
        :lang="item.locale"
        @click="select(item.locale)"
      >
        {{ item.short }}
      </button>
    </div>
    <span class="sr-only" aria-live="polite">{{ t('a11y.currentLang', { lang: currentLabel }) }}</span>
  </div>
</template>

<style scoped>
.lang-switcher {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex: 0 0 auto;
}

.lang-switcher__hint {
  font-family: var(--font-ui);
  font-size: var(--text-xs);
  color: var(--color-text-muted);
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.lang-switcher__group {
  display: inline-flex;
  padding: 2px;
  background: var(--color-bg-subtle);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-pill);
}

.lang-switcher__btn {
  min-width: 34px;
  min-height: 28px;
  padding: 0 8px;
  border: none;
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-text-secondary);
  font-family: var(--font-ui);
  font-size: var(--text-xs);
  font-weight: var(--weight-semibold);
  line-height: 1;
  cursor: pointer;
  transition:
    background var(--transition-fast),
    color var(--transition-fast),
    box-shadow var(--transition-fast);
}

.lang-switcher__btn:hover {
  color: var(--color-primary);
  background: var(--color-primary-soft);
}

.lang-switcher__btn:focus-visible {
  outline: 2px solid var(--focus-ring);
  outline-offset: 2px;
}

.lang-switcher__btn.is-active {
  background: var(--color-primary);
  color: #fff8ec;
  box-shadow: var(--shadow-xs);
}

.lang-switcher__btn.is-active:hover {
  background: var(--color-primary-dark);
  color: #fff8ec;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

@media (max-width: 1366px) {
  .lang-switcher__hint {
    display: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .lang-switcher__btn {
    transition: none;
  }
}
</style>
