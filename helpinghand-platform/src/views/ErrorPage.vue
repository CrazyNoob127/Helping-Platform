<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { translate } from '@/i18n'
import LangSwitcher from '@/components/common/LangSwitcher.vue'

const props = withDefaults(defineProps<{ code?: number | string }>(), { code: 404 })
const { t } = useI18n()
const router = useRouter()

const kind = computed(() => {
  if (props.code === 403) return 'forbidden'
  if (props.code === 500) return 'server'
  if (props.code === 'network') return 'network'
  return 'notFound'
})

const title = computed(() => t(`error.${kind.value}Title`))
const desc = computed(() => t(`error.${kind.value}Desc`))
const stamp = computed(() => (kind.value === 'notFound' ? '404' : kind.value === 'forbidden' ? '403' : kind.value === 'server' ? '500' : 'OFFLINE'))

function goHome() {
  router.push('/home')
}
function goLogin() {
  router.push('/login')
}
</script>

<template>
  <main class="error-page" role="main">
    <div class="error-page__lang"><LangSwitcher /></div>
    <div class="error-page__paper">
      <div class="error-page__tape" aria-hidden="true"></div>
      <div class="error-page__stamp" aria-hidden="true">{{ stamp }}</div>
      <h1 class="error-page__title">{{ title }}</h1>
      <p class="error-page__desc">{{ desc }}</p>
      <div class="error-page__actions">
        <button type="button" class="error-page__btn error-page__btn--primary" @click="goHome">
          {{ t('error.backHome') }}
        </button>
        <button type="button" class="error-page__btn" @click="goLogin">
          {{ t('error.backLogin') }}
        </button>
      </div>
      <p class="error-page__hint" aria-live="polite">{{ translate('common.slogan') }}</p>
    </div>
  </main>
</template>

<style scoped>
.error-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: var(--space-6);
  background:
    radial-gradient(circle at 20% 20%, rgba(192, 73, 42, 0.08), transparent 45%),
    var(--color-bg-page);
}

.error-page__lang {
  position: fixed;
  top: var(--space-5);
  right: var(--space-6);
  z-index: 5;
  padding: 2px 6px;
  background: var(--color-bg-card);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-pill);
}

.error-page__paper {
  position: relative;
  max-width: 520px;
  width: 100%;
  padding: var(--space-8) var(--space-7);
  background: var(--color-bg-card);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-paper);
  text-align: center;
}

.error-page__tape {
  position: absolute;
  top: -12px;
  left: 50%;
  transform: translateX(-50%) rotate(-2deg);
  width: 140px;
  height: 26px;
  background: rgba(232, 168, 56, 0.55);
  border-radius: 3px;
}

.error-page__stamp {
  display: inline-block;
  padding: 6px 14px;
  border: 2px solid var(--color-danger);
  border-radius: var(--radius-sm);
  color: var(--color-danger);
  font-family: var(--font-stamp);
  font-size: var(--text-md);
  letter-spacing: 0.14em;
  transform: rotate(-3deg);
}

.error-page__title {
  margin: var(--space-5) 0 var(--space-3);
  font-family: var(--font-slogan);
  font-size: var(--text-2xl);
  color: var(--color-text-primary);
}

.error-page__desc {
  color: var(--color-text-secondary);
  font-size: var(--text-md);
  line-height: 1.7;
  margin: 0 auto var(--space-6);
  max-width: 400px;
}

.error-page__actions {
  display: flex;
  justify-content: center;
  gap: var(--space-3);
  flex-wrap: wrap;
}

.error-page__btn {
  min-height: var(--tap-min);
  padding: 0 var(--space-5);
  border-radius: var(--radius-md);
  border: 1px solid var(--color-border);
  background: var(--color-bg-subtle);
  color: var(--color-text-primary);
  font-size: var(--text-base);
  font-weight: var(--weight-semibold);
  cursor: pointer;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast);
}

.error-page__btn--primary {
  background: var(--color-primary);
  border-color: var(--color-primary-dark);
  color: #fff8ec;
  box-shadow: var(--shadow-sticker-sm);
}

.error-page__btn:hover {
  transform: translateY(-1px);
}

.error-page__btn:focus-visible {
  outline: 2px solid var(--focus-ring);
  outline-offset: 2px;
}

.error-page__hint {
  margin-top: var(--space-6);
  font-family: var(--font-note);
  color: var(--color-text-muted);
  font-size: var(--text-sm);
}

@media (max-width: 768px) {
  .error-page {
    padding: calc(16px + env(safe-area-inset-top)) 12px calc(16px + env(safe-area-inset-bottom));
  }
  .error-page__lang {
    top: calc(10px + env(safe-area-inset-top));
    right: 10px;
  }
  .error-page__paper {
    padding: 32px 16px 24px;
    overflow-wrap: anywhere;
  }
  .error-page__title {
    font-size: clamp(22px, 6.4vw, 28px);
    line-height: 1.35;
  }
  .error-page__desc { font-size: var(--text-base); }
  .error-page__actions { gap: 8px; }
  .error-page__btn {
    flex: 1 1 120px;
    min-height: 48px;
    padding: 8px 12px;
    white-space: normal;
  }
  .error-page__hint { margin-top: 20px; }
}

@media (prefers-reduced-motion: reduce) {
  .error-page__btn {
    transition: none;
  }
}
</style>
