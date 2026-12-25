<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import {
  Fold, Expand, Search, Bell, User, SwitchButton,
  Setting, House, ChatDotRound
} from '@element-plus/icons-vue'
import { useUserStore } from '../../stores/user'
import { fetchDashboard, fetchUsers } from '../../api/admin'
import { fetchCurrentUser } from '../../api/user'
import LangSwitcher from '../common/LangSwitcher.vue'
import { enumLabel } from '../../i18n/enums'
import { localizePerson } from '../../i18n/data'

defineProps<{ collapsed: boolean }>()
const emit = defineEmits<{ toggle: [] }>()

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const { t } = useI18n()
const keyword = ref('')

// 路由 meta 只存 i18n key，标题随语言切换
const pageTitle = computed(() => (typeof route.meta.titleKey === 'string' ? t(route.meta.titleKey) : t('admin.nav.dashboard')))
const pageGroup = computed(() => (typeof route.meta.groupKey === 'string' ? t(route.meta.groupKey) : t('admin.group.operation')))

// 管理端通知：按数据库实时数据生成，避免出现与页面矛盾的演示数字
const adminNotices = ref<{ id: number; title: string; time: string }[]>([])

// 当前登录账号信息：登录后从后端读取，不再写死"平台管理员"
const adminName = ref('')
const adminRole = ref('')

const adminDisplayName = computed(() => adminName.value ? localizePerson(adminName.value) : t('admin.adminFallbackName'))
const adminDisplayRole = computed(() => (adminRole.value ? enumLabel(adminRole.value, 'role') : t('admin.adminRole')))
const avatarText = computed(() => {
  const name = adminName.value
  if (!name) return t('admin.adminFallbackName').slice(0, 1)
  return name.slice(0, 1).toUpperCase()
})

onMounted(async () => {
  try {
    const me = await fetchCurrentUser()
    adminName.value = me.name || ''
    adminRole.value = (me as unknown as { role?: string }).role || ''
  } catch {
    // 接口不可用时保留占位文案
  }
  const notices: { id: number; title: string; time: string }[] = []
  try {
    const [dashboard, users] = await Promise.all([fetchDashboard(), fetchUsers()])
    const summary = dashboard.summary
    if (summary) {
      notices.push({ id: 1, title: t('admin.noticeRecruiting', { n: summary.recruitingCount }), time: t('admin.noticeTimeNow') })
      notices.push({
        id: 3,
        title: t('admin.noticeCompletion', {
          rate: summary.completionRate,
          done: summary.completedCount,
          total: summary.taskCount
        }),
        time: t('admin.noticeTimeNow')
      })
    }
    const pending = users.filter((item) => item.status === '待审核').length
    if (pending > 0) {
      notices.push({ id: 2, title: t('admin.noticePendingUsers', { n: pending }), time: t('admin.noticeTimeNow') })
    }
  } catch {
    // 后端未启动时保持空列表
  }
  adminNotices.value = notices.slice(0, 3)
})

function handleSearch() {
  const key = keyword.value.trim()
  if (!key) {
    ElMessage.info(t('admin.searchHint'))
    return
  }
  ElMessage.success(t('admin.searchDemo', { key }))
}

async function logout() {
  // 必须等待本地会话清理完成后再跳转，避免守卫仍判定为已登录而把 /login 弹回首页
  await userStore.logout()
  if (router.currentRoute.value.path !== '/login') router.replace('/login')
}
</script>

<template>
  <header class="admin-header">
    <div class="header-left">
      <button
        class="toggle-button"
        type="button"
        :title="collapsed ? t('nav.expand') : t('nav.collapse')"
        :aria-label="collapsed ? t('nav.expand') : t('nav.collapse')"
        :aria-expanded="!collapsed"
        aria-controls="admin-sidebar-nav"
        @click="emit('toggle')"
      >
        <el-icon :size="17" aria-hidden="true"><component :is="collapsed ? Expand : Fold" /></el-icon>
      </button>
      <div class="page-crumb">
        <span>{{ pageGroup }}</span>
        <i aria-hidden="true">/</i>
        <h1 class="page-title">{{ pageTitle }}</h1>
      </div>
    </div>

    <div class="header-right">
      <LangSwitcher class="admin-lang" />

      <el-input
        v-model="keyword"
        class="global-search"
        :placeholder="t('admin.searchPlaceholder')"
        :aria-label="t('admin.searchAria')"
        :prefix-icon="Search"
        @keyup.enter="handleSearch"
      />

      <el-dropdown trigger="click">
        <el-badge :value="adminNotices.length" :max="9" :hidden="adminNotices.length === 0">
          <button
            class="icon-button"
            type="button"
            :aria-label="t('nav.noticeAria', { n: adminNotices.length })"
            aria-haspopup="menu"
          >
            <el-icon :size="18" aria-hidden="true"><Bell /></el-icon>
          </button>
        </el-badge>
        <template #dropdown>
          <div class="notice-panel" role="group" :aria-label="t('admin.noticeSystemPanel')">
            <div class="notice-head">
              <strong>{{ t('admin.noticeSystemTitle') }}</strong>
              <span>{{ t('nav.unreadCount', { n: adminNotices.length }) }}</span>
            </div>
            <div v-for="item in adminNotices" :key="item.id" class="notice-item">
              <span class="notice-dot" aria-hidden="true"></span>
              <div>
                <p>{{ item.title }}</p>
                <small>{{ item.time }}</small>
              </div>
            </div>
            <p v-if="!adminNotices.length" class="notice-empty">{{ t('admin.noticeEmpty') }}</p>
            <button class="notice-more" type="button" @click="router.push('/admin/tasks')">
              {{ t('admin.noticeToTasks') }} <el-icon aria-hidden="true"><ChatDotRound /></el-icon>
            </button>
          </div>
        </template>
      </el-dropdown>

      <el-dropdown trigger="click">
        <button
          type="button"
          class="admin-profile"
          aria-haspopup="menu"
          :aria-label="t('admin.accountMenuAria', { name: adminDisplayName })"
        >
          <el-avatar :size="32" class="admin-avatar" aria-hidden="true">{{ avatarText }}</el-avatar>
          <span class="admin-info" aria-hidden="true">
            <strong>{{ adminDisplayName }}</strong>
            <small>{{ adminDisplayRole }}</small>
          </span>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item @click="router.push('/profile')">
              <el-icon><User /></el-icon>{{ t('admin.profileMenu') }}
            </el-dropdown-item>
            <el-dropdown-item @click="router.push('/admin/settings')">
              <el-icon><Setting /></el-icon>{{ t('admin.nav.settings') }}
            </el-dropdown-item>
            <el-dropdown-item @click="router.push('/home')">
              <el-icon><House /></el-icon>{{ t('admin.backToSite') }}
            </el-dropdown-item>
            <el-dropdown-item divided @click="logout">
              <el-icon><SwitchButton /></el-icon>{{ t('admin.logout') }}
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </header>
</template>

<style scoped lang="scss">
/* 英文顶栏：搜索框与账号名更长，1366px 下收窄搜索框，避免挤压通知与头像 */
html[lang='en-US'] .global-search {
  width: 210px;
}

@media (max-width: 1440px) {
  .global-search {
    width: 200px;
  }
  .admin-lang {
    transform: scale(0.92);
    transform-origin: right center;
  }
}

.admin-header {
  position: sticky;
  top: 0;
  z-index: 80;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  height: var(--header-height);
  padding: 0 24px;
  border-bottom: 1px solid var(--color-border-light);
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(10px);
}
.header-left { display: flex; align-items: center; gap: 12px; min-width: 0; }
.toggle-button,
.icon-button {
  width: var(--tap-min);
  height: var(--tap-min);
  display: grid;
  place-items: center;
  padding: 0;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
  background: #fff;
  cursor: pointer;
  transition: color var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast);
}
.toggle-button:hover,
.icon-button:hover { color: var(--color-primary); border-color: var(--color-primary-soft-2); background: var(--color-primary-soft); }
.page-crumb { display: flex; align-items: center; gap: 7px; color: var(--color-text-muted); font-size: var(--text-sm); white-space: nowrap; }
.page-crumb i { color: var(--color-text-muted); font-style: normal; }
/* 页面标题作为全页唯一 h1，视觉保持不变（原 .page-crumb strong 样式） */
.page-title { margin: 0; color: var(--color-text-primary); font-size: var(--text-sm); font-weight: var(--weight-semibold); }

.header-right { display: flex; align-items: center; gap: 14px; }
.global-search { width: 248px; }
.global-search :deep(.el-input__wrapper) { background: var(--color-bg-subtle); box-shadow: 0 0 0 1px var(--color-border-light) inset; }
.admin-profile {
  display: flex;
  align-items: center;
  gap: 9px;
  min-height: var(--tap-min);
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  cursor: pointer;
}
.admin-avatar { color: #fff; background: var(--color-primary); font-weight: var(--weight-semibold); }
.admin-info { display: grid; gap: 1px; }
.admin-info strong { color: var(--color-text-primary); font-size: var(--text-sm); }
.admin-info small { color: var(--color-text-muted); font-size: 10px; }

.notice-panel { width: 288px; padding: 4px 0 8px; }
.notice-head {
  display: flex;
  justify-content: space-between;
  padding: 10px 16px 8px;
  border-bottom: 1px solid var(--color-border-soft);
}
.notice-head strong { font-size: var(--text-sm); color: var(--color-text-primary); }
.notice-head span { color: var(--color-primary); font-size: 10px; }
.notice-item { display: flex; gap: 9px; padding: 11px 16px; }
.notice-dot { width: 6px; height: 6px; margin-top: 6px; border-radius: 50%; background: var(--color-primary); flex-shrink: 0; }
.notice-item p { margin: 0 0 4px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.6; }
.notice-item small { color: var(--color-text-placeholder); font-size: 10px; }
.notice-more {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  width: calc(100% - 24px);
  min-height: var(--tap-min);
  margin: 4px 12px 0;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  color: var(--color-primary-dark);
  background: var(--color-bg-subtle);
  font-size: var(--text-xs);
  font-weight: 700;
  cursor: pointer;
}

@media (max-width: 1180px) {
  .global-search { width: 180px; }
  .admin-info { display: none; }
}
@media (max-width: 900px) {
  .admin-header { padding: 0 14px; }
  .global-search { display: none; }
  .page-crumb span,
  .page-crumb i { display: none; }
}
</style>
