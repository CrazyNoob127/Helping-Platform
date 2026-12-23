<script setup lang="ts">
import UserNavbar from '../components/layout/UserNavbar.vue'
</script>

<template>
  <div class="user-layout">
    <UserNavbar />
    <main class="user-main">
      <router-view v-slot="{ Component }">
        <transition name="fade-slide" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
    <footer class="user-footer">
      <div class="footer-inner">
        <div class="footer-brand">
          <strong>搭把手</strong>
          <span>有急难，身边帮 · 让善意发生</span>
        </div>
        <div class="footer-links">
          <router-link to="/tasks">悬赏大厅</router-link>
          <router-link to="/matching">智能匹配</router-link>
          <router-link to="/messages">消息中心</router-link>
          <router-link to="/profile">个人中心</router-link>
        </div>
        <span class="footer-copy">© 2026 搭把手互帮互助平台 · 课程演示项目</span>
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
.footer-copy { color: var(--color-text-placeholder); font-size: 10px; }

@media (max-width: 900px) {
  .user-main { padding: 16px var(--space-4) 28px; }
  .footer-inner { padding: 16px; }
  .footer-links { display: none; }
}
</style>
