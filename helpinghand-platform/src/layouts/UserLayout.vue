<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import UserNavbar from '../components/layout/UserNavbar.vue'

const { t } = useI18n()
</script>

<template>
  <div class="user-layout">
    <!-- 跳到主内容：键盘用户第一个 Tab 即可跳过导航直达正文 -->
    <a class="skip-link" href="#main-content">{{ t('a11y.skipToMain') }}</a>
    <UserNavbar />
    <main id="main-content" class="user-main" tabindex="-1">
      <router-view v-slot="{ Component }">
        <transition name="fade-slide" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
    <footer class="user-footer">
      <div class="footer-inner">
        <div class="footer-brand">
          <strong>{{ t('common.appName') }}</strong>
          <span>{{ t('common.footerSlogan') }}</span>
        </div>
        <nav class="footer-links" :aria-label="t('common.footerNav')">
          <router-link to="/tasks">{{ t('nav.hall') }}</router-link>
          <router-link to="/matching">{{ t('nav.matching') }}</router-link>
          <router-link to="/messages">{{ t('nav.messages') }}</router-link>
          <router-link to="/profile">{{ t('nav.profile') }}</router-link>
        </nav>
        <span class="footer-copy">{{ t('common.footerCopy') }}</span>
      </div>
    </footer>
  </div>
</template>

<style scoped lang="scss">
.user-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #f7eeda 0%, #f1e2c6 100%);
}
.user-main {
  flex: 1;
  width: 100%;
  max-width: var(--layout-max);
  margin: 0 auto;
  padding: 24px var(--layout-gutter) 40px;
}
/* 主内容被程序化聚焦（如 skip link 跳转）时不额外画焦点环 */
.user-main:focus {
  outline: none;
}
.user-main:focus-visible {
  outline: 3px solid var(--focus-ring);
  outline-offset: 4px;
}
.user-footer {
  border-top: 1.5px dashed #d8c39e;
  background: #fbf3e2;
}
.footer-inner {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  max-width: var(--layout-max);
  margin: 0 auto;
  padding: 20px var(--layout-gutter);
}
.footer-brand { display: flex; align-items: baseline; gap: 10px; }
.footer-brand strong { color: var(--color-text-primary); font-size: var(--text-md); font-weight: 800; }
.footer-brand span { color: var(--color-text-muted); font-size: var(--text-xs); }
.footer-links { display: flex; gap: 16px; }
.footer-links a { color: var(--color-text-secondary); font-size: var(--text-xs); }
.footer-links a:hover { color: var(--color-primary); }
.footer-copy { color: var(--color-text-placeholder); font-size: 11px; }

@media (max-width: 900px) {
  .user-main { padding: 16px var(--space-4) 28px; }
  .footer-inner { padding: 16px; }
  .footer-links { display: none; }
}
/* 移动端底部安全区（iPhone 刘海屏 / 手势条） */
@media (max-width: 768px) {
  .user-main { padding: 16px 14px 24px; }
  .footer-inner {
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
    padding: 16px 14px calc(16px + env(safe-area-inset-bottom));
  }
  .footer-brand { flex-wrap: wrap; }
}
</style>
