<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Fold, Expand, Search, Bell, User, SwitchButton,
  Setting, House, ChatDotRound
} from '@element-plus/icons-vue'
import { useUserStore } from '../../stores/user'
import { fetchDashboard, fetchUsers } from '../../api/admin'
import { fetchCurrentUser } from '../../api/user'

defineProps<{ collapsed: boolean }>()
const emit = defineEmits<{ toggle: [] }>()

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const keyword = ref('')

const pageTitle = computed(() => (typeof route.meta.title === 'string' ? route.meta.title : '数据驾驶舱'))
const pageGroup = computed(() => (typeof route.meta.group === 'string' ? route.meta.group : '运营管理'))

// 管理端通知：按数据库实时数据生成，避免出现与页面矛盾的演示数字
const adminNotices = ref<{ id: number; title: string; time: string }[]>([])

// 当前登录账号信息：登录后从后端读取，不再写死"平台管理员"
const adminName = ref('')
const adminRole = ref('')

onMounted(async () => {
  try {
    const me = await fetchCurrentUser()
    adminName.value = me.name || ''
    adminRole.value = (me as unknown as { role?: string }).role || '管理员'
  } catch {
    // 接口不可用时保留占位文案
  }
  const notices: { id: number; title: string; time: string }[] = []
  try {
    const [dashboard, users] = await Promise.all([fetchDashboard(), fetchUsers()])
    const summary = dashboard.summary
    if (summary) {
      notices.push({ id: 1, title: `有 ${summary.recruitingCount} 个悬赏任务等待接单`, time: '实时' })
      notices.push({ id: 3, title: `当前任务完成率 ${summary.completionRate}%（已完成 ${summary.completedCount}/${summary.taskCount}）`, time: '实时' })
    }
    const pending = users.filter((item) => item.status === '待审核').length
    if (pending > 0) {
      notices.push({ id: 2, title: `${pending} 位用户处于待审核状态`, time: '实时' })
    }
  } catch {
    // 后端未启动时保持空列表
  }
  adminNotices.value = notices.slice(0, 3)
})

function handleSearch() {
  const key = keyword.value.trim()
  if (!key) {
    ElMessage.info('请输入任务编号、用户名或手机号')
    return
  }
  ElMessage.success(`已按「${key}」检索（演示环境展示模拟结果）`)
}

function logout() {
  userStore.logout()
  router.replace('/login')
}
</script>

<template>
  <header class="admin-header">
    <div class="header-left">
      <button class="toggle-button" type="button" :title="collapsed ? '展开侧边栏' : '收起侧边栏'" @click="emit('toggle')">
        <el-icon :size="17"><component :is="collapsed ? Expand : Fold" /></el-icon>
      </button>
      <div class="page-crumb">
        <span>{{ pageGroup }}</span>
        <i>/</i>
        <strong>{{ pageTitle }}</strong>
      </div>
    </div>

    <div class="header-right">
      <el-input
        v-model="keyword"
        class="global-search"
        placeholder="搜索用户、任务编号、订单"
        :prefix-icon="Search"
        @keyup.enter="handleSearch"
      />

      <el-dropdown trigger="click">
        <el-badge :value="adminNotices.length" :max="9" :hidden="adminNotices.length === 0">
          <button class="icon-button" type="button">
            <el-icon :size="18"><Bell /></el-icon>
          </button>
        </el-badge>
        <template #dropdown>
          <div class="notice-panel">
            <div class="notice-head"><strong>系统通知</strong><span>{{ adminNotices.length }} 条未读</span></div>
            <div v-for="item in adminNotices" :key="item.id" class="notice-item">
              <span class="notice-dot"></span>
              <div>
                <p>{{ item.title }}</p>
                <small>{{ item.time }}</small>
              </div>
            </div>
            <button class="notice-more" type="button" @click="router.push('/admin/tasks')">
              去悬赏管理 <el-icon><ChatDotRound /></el-icon>
            </button>
          </div>
        </template>
      </el-dropdown>

      <el-dropdown trigger="click">
        <div class="admin-profile">
          <el-avatar :size="32" class="admin-avatar">{{ adminName.slice(0, 1) || '管' }}</el-avatar>
          <div class="admin-info">
            <strong>{{ adminName || '平台管理员' }}</strong>
            <small>{{ adminRole || '管理员' }}</small>
          </div>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item @click="router.push('/profile')">
              <el-icon><User /></el-icon>个人资料
            </el-dropdown-item>
            <el-dropdown-item @click="router.push('/admin/settings')">
              <el-icon><Setting /></el-icon>系统设置
            </el-dropdown-item>
            <el-dropdown-item @click="router.push('/home')">
              <el-icon><House /></el-icon>返回用户端
            </el-dropdown-item>
            <el-dropdown-item divided @click="logout">
              <el-icon><SwitchButton /></el-icon>退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </header>
</template>

<style scoped lang="scss">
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
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  padding: 0;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
  background: #fff;
  cursor: pointer;
  transition: color var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast);
}
.toggle-button:hover,
.icon-button:hover { color: var(--color-primary); border-color: var(--color-primary-soft-2); background: var(--color-primary-soft); }
.page-crumb { display: flex; align-items: center; gap: 7px; color: var(--color-text-muted); font-size: var(--text-sm); white-space: nowrap; }
.page-crumb i { color: #cbd5e1; font-style: normal; }
.page-crumb strong { color: var(--color-text-primary); font-weight: var(--weight-semibold); }

.header-right { display: flex; align-items: center; gap: 14px; }
.global-search { width: 248px; }
.global-search :deep(.el-input__wrapper) { background: var(--color-bg-subtle); box-shadow: 0 0 0 1px var(--color-border-light) inset; }
.admin-profile { display: flex; align-items: center; gap: 9px; cursor: pointer; }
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
  height: 30px;
  margin: 4px 12px 0;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-sm);
  color: var(--color-primary);
  background: var(--color-bg-subtle);
  font-size: var(--text-xs);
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
