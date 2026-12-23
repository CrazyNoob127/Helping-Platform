<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import {
  Odometer, User, Tickets, Document, Connection,
  Star, Setting, Fold, Expand, HomeFilled
} from '@element-plus/icons-vue'
import AppLogo from '../common/AppLogo.vue'

defineProps<{ collapsed: boolean }>()
const emit = defineEmits<{ toggle: [] }>()

const route = useRoute()
const router = useRouter()

const menuGroups = [
  {
    title: '运营总览',
    items: [{ label: '数据驾驶舱', path: '/admin/dashboard', icon: Odometer }]
  },
  {
    title: '业务管理',
    items: [
      { label: '用户管理', path: '/admin/users', icon: User },
      { label: '悬赏管理', path: '/admin/tasks', icon: Tickets },
      { label: '订单管理', path: '/admin/orders', icon: Document },
      { label: '智能匹配管理', path: '/admin/matches', icon: Connection },
      { label: '评价管理', path: '/admin/reviews', icon: Star }
    ]
  },
  {
    title: '平台配置',
    items: [{ label: '系统设置', path: '/admin/settings', icon: Setting }]
  }
]

const isActive = (path: string) => route.path === path
</script>

<template>
  <aside class="admin-sidebar" :class="{ collapsed }">
    <div class="sidebar-brand">
      <AppLogo v-if="!collapsed" size="sm" :subtitle="false" to="/admin/dashboard" />
      <button v-else class="mini-logo" type="button" @click="router.push('/admin/dashboard')">
        <svg viewBox="0 0 24 24" fill="none">
          <path d="M12 21S3 15.5 3 9.5C3 5.5 8 3.5 12 8C16 3.5 21 5.5 21 9.5C21 15.5 12 21 12 21Z" fill="currentColor" />
          <path d="M7.5 12H10L11.5 9.5L14 14L15.5 12H17" stroke="#fff" stroke-width="1.6" stroke-linecap="round" />
        </svg>
      </button>
      <span v-if="!collapsed" class="brand-tag">ADMIN</span>
    </div>

    <nav class="sidebar-nav">
      <div v-for="group in menuGroups" :key="group.title" class="menu-group">
        <p v-if="!collapsed" class="group-title">{{ group.title }}</p>
        <button
          v-for="item in group.items"
          :key="item.path"
          type="button"
          class="menu-item"
          :class="{ active: isActive(item.path) }"
          :title="item.label"
          @click="router.push(item.path)"
        >
          <el-icon :size="17"><component :is="item.icon" /></el-icon>
          <span v-if="!collapsed">{{ item.label }}</span>
        </button>
      </div>
    </nav>

    <div class="sidebar-foot">
      <button class="foot-link" type="button" :title="collapsed ? '返回用户端' : ''" @click="router.push('/home')">
        <el-icon :size="16"><HomeFilled /></el-icon>
        <span v-if="!collapsed">返回用户端</span>
      </button>
      <button class="collapse-button" type="button" @click="emit('toggle')">
        <el-icon :size="16"><component :is="collapsed ? Expand : Fold" /></el-icon>
        <span v-if="!collapsed">收起侧边栏</span>
      </button>
    </div>
  </aside>
</template>

<style scoped lang="scss">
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
  height: 38px;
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
  height: 34px;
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
