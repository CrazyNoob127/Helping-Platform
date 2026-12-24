<script setup lang="ts">
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
</script>

<template>
  <!-- 语义化 router-link（渲染为 <a>）：键盘 Tab 可达、Enter 触发，视觉与读屏均优先于普通登录按钮 -->
  <router-link
    id="accessible-entry"
    to="/accessible/publish"
    class="accessible-entry"
    :aria-label="`${t('accessible.entryTitle')}，${t('accessible.entryAction')}`"
    aria-describedby="accessible-entry-hint"
  >
    <span class="ae-icon" aria-hidden="true">
      <svg viewBox="0 0 32 32" width="30" height="30" focusable="false" aria-hidden="true">
        <path d="M2 16c4-6 9-9 14-9s10 3 14 9c-4 6-9 9-14 9S6 22 2 16Z" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linejoin="round" />
        <circle cx="16" cy="16" r="4.2" fill="currentColor" />
        <path d="M5 27c3-3 7-4 11-4s8 1 11 4" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" />
      </svg>
    </span>
    <span class="ae-body">
      <span class="ae-badge">{{ t('accessible.entryBadge') }}</span>
      <strong class="ae-title">{{ t('accessible.entryTitle') }}</strong>
      <span id="accessible-entry-hint" class="ae-hint">{{ t('accessible.entryHint') }}</span>
    </span>
    <span class="ae-action">
      <span>{{ t('accessible.entryAction') }}</span>
      <span class="ae-arrow" aria-hidden="true">→</span>
    </span>
  </router-link>
</template>

<style scoped>
/* 高对比入口：深墨底 + 米白字 + 亮黄行动块，正文对比度 > 12:1 */
.accessible-entry {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  min-height: 72px;
  margin: 0 0 20px;
  padding: 14px 16px;
  border: 3px solid #1b1410;
  border-radius: 16px;
  background: #1b1410;
  color: #fff8ec;
  text-decoration: none;
  text-align: left;
  box-shadow: 4px 4px 0 #c0492a;
  transition: transform 0.16s ease, box-shadow 0.16s ease, background 0.16s ease;
}

.accessible-entry:hover {
  background: #2a1b12;
  transform: translateY(-2px);
  box-shadow: 6px 6px 0 #c0492a;
}

/* 清晰的键盘焦点：深墨内环 + 亮黄外环，在浅色入口板上也足够醒目 */
.accessible-entry:focus-visible {
  outline: 4px solid #1b1410;
  outline-offset: 3px;
  box-shadow: 0 0 0 8px #ffd76a, 4px 4px 0 #c0492a;
}

.accessible-entry:active {
  transform: translateY(2px);
  box-shadow: 2px 2px 0 #c0492a;
}

.ae-icon {
  flex: 0 0 44px;
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: #ffd76a;
  color: #1b1410;
  border: 2px solid #fff8ec;
}

.ae-body {
  flex: 1 1 auto;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.ae-badge {
  align-self: flex-start;
  padding: 1px 8px;
  border-radius: 999px;
  background: #ffd76a;
  color: #1b1410;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 1px;
}

.ae-title {
  font-family: var(--font-ui, inherit);
  font-size: 17px;
  font-weight: 900;
  line-height: 1.35;
  color: #fff8ec;
  overflow-wrap: anywhere;
}

.ae-hint {
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.45;
  color: #f4e4c9;
  overflow-wrap: anywhere;
}

.ae-action {
  flex: 0 0 auto;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 44px;
  padding: 8px 12px;
  border-radius: 12px;
  background: #ffd76a;
  color: #1b1410;
  font-size: 14px;
  font-weight: 900;
  line-height: 1.25;
  white-space: nowrap;
}

.ae-arrow {
  font-size: 18px;
  line-height: 1;
}

/* 窄屏：行动块换到下一行，避免 200% 缩放或 320px 宽度下横向溢出 */
@media (max-width: 480px) {
  .accessible-entry {
    flex-wrap: wrap;
    gap: 10px;
    padding: 12px;
  }
  .ae-action {
    flex: 1 1 100%;
    justify-content: center;
  }
}

@media (prefers-reduced-motion: reduce) {
  .accessible-entry {
    transition: none;
  }
  .accessible-entry:hover,
  .accessible-entry:active {
    transform: none;
  }
}

@media (forced-colors: active) {
  .accessible-entry {
    border: 3px solid ButtonText;
    background: ButtonFace;
    color: ButtonText;
    box-shadow: none;
    forced-color-adjust: none;
  }
  .accessible-entry:focus-visible {
    outline: 4px solid Highlight;
    box-shadow: none;
  }
  .ae-icon,
  .ae-badge,
  .ae-action {
    background: ButtonFace;
    color: ButtonText;
    border: 2px solid ButtonText;
  }
  .ae-title,
  .ae-hint {
    color: ButtonText;
  }
}
</style>