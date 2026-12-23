<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  House, Search, Connection, List,
  ChatDotRound, Bell, User, SwitchButton, Plus, Setting
} from '@element-plus/icons-vue'
import AppLogo from '../common/AppLogo.vue'
import { useUserStore } from '../../stores/user'
import { fetchConversations, fetchUnreadCount } from '../../api/message'
import { fetchCurrentUser } from '../../api/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const navItems = [
  { title: '首页', path: '/home', icon: House },
  { title: '悬赏大厅', path: '/tasks', icon: Search },
  { title: '智能匹配', path: '/matching', icon: Connection },
  { title: '我的消息', path: '/messages', icon: ChatDotRound },
  { title: '我的任务', path: '/my-tasks', icon: List }
]

// 通知角标与列表来自后端消息中心，不再写死
const unread = ref(0)
const notices = ref<{ id: string; title: string; time: string }[]>([])
// 头像旁的身份文案来自当前登录用户档案，不再写死「普通用户」
const memberLabel = ref('互助邻居')

onMounted(async () => {
  try {
    const me = await fetchCurrentUser()
    if (me?.role) memberLabel.value = me.role
  } catch {
    // 后端未启动时保留默认文案
  }
  try {
    const count = await fetchUnreadCount()
    unread.value = count.total
  } catch {
    // 后端未启动时保持 0
  }
  try {
    const conversations = await fetchConversations()
    notices.value = conversations
      .filter((item) => item.unread > 0)
      .slice(0, 3)
      .map((item) => ({
        id: item.id,
        title: item.type === 'system'
          ? `平台公告：${item.messages[item.messages.length - 1]?.text ?? item.taskTitle}`
          : `${item.name} 发来新消息`,
        time: item.updatedAt
      }))
  } catch {
    // 同上
  }
})

const isActive = (path: string) => route.path === path

function logout() {
  userStore.logout()
  router.replace('/login')
}
</script>

<template>
  <header class="user-navbar">
    <div class="navbar-inner">
      <AppLogo to="/home" size="md" class="navbar-brand" />

      <nav class="nav-links">
        <router-link
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          class="nav-item"
          :class="{ active: isActive(item.path) }"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          {{ item.title }}
        </router-link>
      </nav>

      <div class="nav-actions">
        <el-button type="primary" class="publish-button btn-sticker btn-sticker--sm" @click="router.push('/publish')">
          <el-icon><Plus /></el-icon> <span class="btn-text">发布悬赏</span>
        </el-button>

        <el-dropdown trigger="click" popper-class="notice-popover">
          <el-badge :value="unread" :max="9" :hidden="unread === 0" class="notice-badge">
            <el-button circle text class="icon-button">
              <el-icon :size="19"><Bell /></el-icon>
            </el-button>
          </el-badge>
          <template #dropdown>
            <div class="notice-panel">
              <div class="notice-head">
                <strong>消息通知</strong>
                <span>{{ unread }} 条未读</span>
              </div>
              <div v-for="item in notices" :key="item.id" class="notice-item" @click="router.push('/messages')">
                <span class="notice-dot"></span>
                <div>
                  <p>{{ item.title }}</p>
                  <small>{{ item.time }}</small>
                </div>
              </div>
              <p v-if="!notices.length" class="notice-empty">暂无未读消息，邻里都很守时哦～</p>
              <button class="notice-more" @click="router.push('/messages')">
                进入消息中心 <el-icon><ChatDotRound /></el-icon>
              </button>
            </div>
          </template>
        </el-dropdown>

        <el-dropdown trigger="click">
          <div class="user-profile">
            <el-avatar :size="34" class="avatar-soft">{{ userStore.avatarText }}</el-avatar>
            <div class="user-info">
              <strong>{{ userStore.displayName }}</strong>
              <small>{{ memberLabel }}</small>
            </div>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item @click="router.push('/profile')">
                <el-icon><User /></el-icon>个人中心
              </el-dropdown-item>
              <el-dropdown-item @click="router.push('/my-tasks')">
                <el-icon><List /></el-icon>我的任务
              </el-dropdown-item>
              <el-dropdown-item divided @click="router.push('/admin/dashboard')">
                <el-icon><Setting /></el-icon>管理端（演示）
              </el-dropdown-item>
              <el-dropdown-item divided @click="logout">
                <el-icon><SwitchButton /></el-icon>退出登录
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>
  </header>
</template>

<style scoped lang="scss">
.user-navbar {
  position: sticky;
  top: 0;
  z-index: 100;
  height: var(--user-header-height);
  border-bottom: 1.5px solid #e3d2b4;
  background: rgba(255, 251, 240, 0.95);
  backdrop-filter: blur(12px);
  box-shadow: 0 4px 18px rgba(74, 45, 22, 0.08);
}
.navbar-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  max-width: var(--layout-max);
  height: 100%;
  margin: auto;
  padding: 0 var(--layout-gutter);
}
.navbar-brand { flex-shrink: 0; }
.nav-links { display: flex; align-items: center; gap: 4px; }
.nav-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 13px;
  border: 1.5px solid transparent;
  border-radius: 9px;
  color: var(--color-text-secondary);
  font-size: var(--text-base);
  font-weight: 600;
  white-space: nowrap;
  transition: color var(--transition-fast), background var(--transition-fast), border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.nav-item:hover { color: var(--color-primary-dark); background: var(--color-primary-soft); }
.nav-item.active {
  color: var(--color-primary-dark);
  background: var(--color-primary-soft);
  border-color: var(--color-primary);
  font-weight: 800;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.14);
  transform: rotate(-1deg);
}
.nav-actions { display: flex; align-items: center; gap: 14px; }
.publish-button { letter-spacing: 1px; }
.icon-button { color: var(--color-text-secondary); }
.icon-button:hover { color: var(--color-primary); background: var(--color-primary-soft); }
.notice-badge { display: inline-flex; }
.user-profile {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 4px 12px 4px 6px;
  border: 1.5px solid #e3d2b4;
  border-radius: 999px;
  background: #fbf4e6;
  cursor: pointer;
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.user-profile:hover { border-color: var(--color-primary); box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.12); }
.user-info { display: grid; gap: 2px; }
.user-info strong { color: var(--color-text-primary); font-size: var(--text-sm); font-weight: var(--weight-semibold); }
.user-info small { color: var(--color-text-muted); font-size: 10px; }

.notice-panel { width: 300px; padding: 6px 0 8px; }
.notice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px 8px;
  border-bottom: 1px solid var(--color-border-soft);
}
.notice-head strong { color: var(--color-text-primary); font-size: var(--text-sm); }
.notice-head span { color: var(--color-primary); font-size: 10px; }
.notice-item {
  display: flex;
  gap: 9px;
  padding: 11px 16px;
  cursor: pointer;
  transition: background var(--transition-fast);
}
.notice-item:hover { background: var(--color-bg-subtle); }
.notice-dot {
  width: 6px;
  height: 6px;
  margin-top: 6px;
  border-radius: 50%;
  background: var(--color-primary);
  flex-shrink: 0;
}
.notice-item p { margin: 0 0 4px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.6; }
.notice-item small { color: var(--color-text-placeholder); font-size: 10px; }
.notice-empty { margin: 10px 14px; color: var(--color-text-placeholder); font-size: var(--text-xs); }
.notice-more {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  width: calc(100% - 24px);
  height: 32px;
  margin: 6px 12px 0;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-sm);
  color: var(--color-primary);
  background: var(--color-bg-subtle);
  font-size: var(--text-xs);
  cursor: pointer;
}

@media (max-width: 1180px) {
  .navbar-inner { gap: 12px; }
  .nav-item { padding: 8px 9px; }
  .publish-button .btn-text { display: none; }
  .publish-button { padding: 8px 11px; }
}
@media (max-width: 900px) {
  .user-navbar { height: auto; }
  .navbar-inner { flex-wrap: wrap; padding: 12px var(--space-4); gap: 10px; }
  .nav-links { order: 3; width: 100%; overflow-x: auto; padding-bottom: 4px; }
  .nav-item { flex-shrink: 0; }
  .user-info { display: none; }
  .nav-actions { margin-left: auto; }
}
</style>
