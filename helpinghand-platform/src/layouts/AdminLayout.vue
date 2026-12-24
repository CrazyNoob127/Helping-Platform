<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import AdminSidebar from '../components/layout/AdminSidebar.vue'
import AdminHeader from '../components/layout/AdminHeader.vue'

const { t } = useI18n()
const STORAGE_KEY = 'dashou-admin-sidebar'
const collapsed = ref(false)

onMounted(() => {
  collapsed.value = localStorage.getItem(STORAGE_KEY) === '1'
})

function toggleSidebar() {
  collapsed.value = !collapsed.value
  try {
    localStorage.setItem(STORAGE_KEY, collapsed.value ? '1' : '0')
  } catch {
    // localStorage 不可用时仅保留当前会话状态
  }
}
</script>

<template>
  <div class="admin-layout" :class="{ 'is-collapsed': collapsed }">
    <a class="skip-link" href="#admin-main-content">{{ t('a11y.skipToMain') }}</a>
    <AdminSidebar :collapsed="collapsed" @toggle="toggleSidebar" />
    <div class="admin-main">
      <AdminHeader :collapsed="collapsed" @toggle="toggleSidebar" />
      <main id="admin-main-content" class="admin-content" tabindex="-1">
        <router-view v-slot="{ Component }">
          <transition name="fade-slide" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>

<style scoped lang="scss">
.admin-layout { min-height: 100vh; background: var(--color-bg-page); }
.admin-main {
  min-height: 100vh;
  margin-left: var(--sidebar-width);
  display: flex;
  flex-direction: column;
  transition: margin-left var(--transition-base);
}
.is-collapsed .admin-main { margin-left: var(--sidebar-collapsed-width); }
.admin-content {
  flex: 1;
  width: 100%;
  max-width: 1680px;
  padding: 22px 24px 36px;
  margin: 0 auto;
}

@media (max-width: 1280px) {
  .admin-main { margin-left: var(--sidebar-collapsed-width); }
  .is-collapsed .admin-main { margin-left: var(--sidebar-collapsed-width); }
}
@media (max-width: 900px) {
  .admin-main,
  .is-collapsed .admin-main { margin-left: var(--sidebar-collapsed-width); }
  .admin-content { padding: 16px 12px 28px; }
}
</style>
