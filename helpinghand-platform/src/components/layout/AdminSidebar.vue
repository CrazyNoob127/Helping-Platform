<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import {
  Odometer, User, Tickets, Document, Connection,
  Star, Setting, Fold, Expand, HomeFilled
} from '@element-plus/icons-vue'
import AppLogo from '../common/AppLogo.vue'

defineProps<{ collapsed: boolean }>()
const emit = defineEmits<{ toggle: [] }>()

const route = useRoute()
const router = useRouter()
const { t } = useI18n()

const menuGroups = [
  {
    labelKey: 'admin.nav.overview',
    items: [{ labelKey: 'admin.nav.dashboard', path: '/admin/dashboard', icon: Odometer }]
  },
  {
    labelKey: 'admin.nav.operation',
    items: [
      { labelKey: 'admin.nav.users', path: '/admin/users', icon: User },
      { labelKey: 'admin.nav.tasks', path: '/admin/tasks', icon: Tickets },
      { labelKey: 'admin.nav.orders', path: '/admin/orders', icon: Document },
      { labelKey: 'admin.nav.matches', path: '/admin/matches', icon: Connection },
      { labelKey: 'admin.nav.reviews', path: '/admin/reviews', icon: Star }
    ]
  },
  {
    labelKey: 'admin.nav.config',
    items: [{ labelKey: 'admin.nav.settings', path: '/admin/settings', icon: Setting }]
  }
]

const isActive = (path: string) => route.path === path
</script>

<template>
  <aside class="admin-sidebar" :class="{ collapsed }">
    <div class="sidebar-brand">
      <AppLogo v-if="!collapsed" size="sm" :subtitle="false" to="/admin/dashboard" />
      <button v-else class="mini-logo" type="button" :aria-label="t('admin.homeAria')" @click="router.push('/admin/dashboard')">
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true" focusable="false">
          <path d="M12 21S3 15.5 3 9.5C3 5.5 8 3.5 12 8C16 3.5 21 5.5 21 9.5C21 15.5 12 21 12 21Z" fill="currentColor" />
          <path d="M7.5 12H10L11.5 9.5L14 14L15.5 12H17" stroke="#fff" stroke-width="1.6" stroke-linecap="round" />
        </svg>
      </button>
      <span v-if="!collapsed" class="brand-tag" aria-hidden="true">{{ t('admin.brandTag') }}</span>
    </div>

    <nav id="admin-sidebar-nav" class="sidebar-nav" :aria-label="t('admin.mainNav')">
      <div
        v-for="group in menuGroups"
        :key="group.labelKey"
        class="menu-group"
        role="group"
        :aria-label="t(group.labelKey)"
      >
        <p v-if="!collapsed" class="group-title">{{ t(group.labelKey) }}</p>
        <button
          v-for="item in group.items"
          :key="item.path"
          type="button"
          class="menu-item"
          :class="{ active: isActive(item.path) }"
          :aria-current="isActive(item.path) ? 'page' : undefined"
          :title="t(item.labelKey)"
          @click="router.push(item.path)"
        >
          <el-icon :size="17" aria-hidden="true"><component :is="item.icon" /></el-icon>
          <span v-if="!collapsed">{{ t(item.labelKey) }}</span>
          <span v-else class="sr-only">{{ t(item.labelKey) }}</span>
        </button>
      </div>
    </nav>

    <div class="sidebar-foot">
      <button
        class="foot-link"
        type="button"
        :title="collapsed ? t('admin.backToSite') : ''"
        :aria-label="t('admin.backToSiteAria')"
        @click="router.push('/home')"
      >
        <el-icon :size="16" aria-hidden="true"><HomeFilled /></el-icon>
        <span v-if="!collapsed">{{ t('admin.backToSite') }}</span>
      </button>
      <button
        class="collapse-button"
        type="button"
        :aria-expanded="!collapsed"
        aria-controls="admin-sidebar-nav"
        :aria-label="t('admin.toggleAria')"
        @click="emit('toggle')"
      >
        <el-icon :size="16" aria-hidden="true"><component :is="collapsed ? Expand : Fold" /></el-icon>
        <span v-if="!collapsed">{{ t('nav.collapse') }}</span>
      </button>
    </div>
  </aside>
</template>

<style scoped lang="scss">
/* 英文菜单名更长：略缩小字号，保证「智能匹配管理」等条目不换行 */
html[lang='en-US'] .menu-item {
  font-size: var(--text-sm);
  padding-inline: 10px;
}

html[lang='en-US'] .group-title {
  letter-spacing: 0.04em;
}

.admin-sidebar {
  position: fixed;
  top: 0;
  left: 0;
  bottom: 0;
  z-index: 90;
  width: var(--sidebar-width);
  display: flex;
  flex-direction: column;
  border-right: 1px solid var(--color-border-light);
  background: #fff;
  transition: width var(--transition-base);
}
.admin-sidebar.collapsed { width: var(--sidebar-collapsed-width); }
.sidebar-brand {
  display: flex;
  align-items: center;
  gap: 8px;
  height: var(--header-height);
  padding: 0 18px;
  border-bottom: 1px solid var(--color-border-soft);
}
.collapsed .sidebar-brand { justify-content: center; padding: 0; }
.brand-tag {
  padding: 2px 6px;
  border-radius: 4px;
  color: var(--color-primary);
  background: var(--color-primary-soft);
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.5px;
}
.mini-logo {
  width: 32px;
  height: 32px;
  display: grid;
  place-items: center;
  padding: 0;
  border: 0;
  border-radius: 9px;
  color: #fff;
  background: var(--color-primary);
  cursor: pointer;
}
.mini-logo svg { width: 20px; height: 20px; }

.sidebar-nav {
  flex: 1;
  overflow-y: auto;
  padding: 14px 12px;
}
.menu-group + .menu-group { margin-top: 16px; }
.group-title {
  margin: 0 0 7px;
  padding-left: 10px;
  color: var(--color-text-placeholder);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 1px;
}
.menu-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  min-height: var(--tap-min);
  margin-bottom: 2px;
  padding: 0 11px;
  border: 0;
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
  background: transparent;
  font-size: var(--text-base);
  text-align: left;
  cursor: pointer;
  transition: color var(--transition-fast), background var(--transition-fast);
}
.menu-item:hover { color: var(--color-primary); background: var(--color-primary-soft); }
.menu-item.active {
  color: var(--color-primary-dark);
  background: var(--color-primary-soft);
  font-weight: var(--weight-semibold);
}
.collapsed .menu-item { justify-content: center; padding: 0; }

.sidebar-foot {
  display: grid;
  gap: 4px;
  padding: 12px;
  border-top: 1px solid var(--color-border-soft);
}
.foot-link,
.collapse-button {
  display: flex;
  align-items: center;
  gap: 9px;
  min-height: var(--tap-min);
  padding: 0 11px;
  border: 0;
  border-radius: var(--radius-sm);
  color: var(--color-text-muted);
  background: transparent;
  font-size: var(--text-sm);
  cursor: pointer;
  transition: color var(--transition-fast), background var(--transition-fast);
}
.foot-link:hover,
.collapse-button:hover { color: var(--color-primary); background: var(--color-bg-subtle); }
.collapsed .foot-link,
.collapsed .collapse-button { justify-content: center; padding: 0; }

@media (max-width: 1280px) {
  .admin-sidebar { width: var(--sidebar-collapsed-width); }
  .admin-sidebar :deep(.logo-text),
  .group-title,
  .menu-item span,
  .brand-tag,
  .foot-link span,
  .collapse-button span { display: none; }
  .menu-item,
  .foot-link,
  .collapse-button,
  .sidebar-brand { justify-content: center; padding: 0; }
}
</style>
