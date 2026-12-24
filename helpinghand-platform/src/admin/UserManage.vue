<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
import {
  Search, Refresh, Download, User, Star, CircleCheck,
  Warning, View, Lock, Unlock
} from '@element-plus/icons-vue'
import PageHeader from '../components/common/PageHeader.vue'
import StatisticCard from '../components/common/StatisticCard.vue'
import StatusTag from '../components/common/StatusTag.vue'
import EmptyState from '../components/common/EmptyState.vue'
import ConfirmDialog from '../components/common/ConfirmDialog.vue'
import type { AdminUser } from '../mock/admin'
import { fetchUsers, notifyUser, updateUserStatus } from '../api/admin'
import type { StatItem } from '../types/common'
import { exportCsv } from '../utils/csv'
import { enumLabel } from '../i18n/enums'
import { localizePerson, localizeRegion, localizeSkill, localizeSkillText } from '../i18n/data'

const { t } = useI18n()

/** 后端/数据库里的筛选值保持中文，界面文案随语言变化 */
const ALL = '全部'
const keyword = ref('')
const roleFilter = ref(ALL)
const statusFilter = ref(ALL)
const currentPage = ref(1)
const pageSize = 8

const users = ref<AdminUser[]>([])

const detailVisible = ref(false)
const currentUser = ref<AdminUser | null>(null)
const confirmVisible = ref(false)
const pendingUser = ref<AdminUser | null>(null)
const notifying = ref(false)

const roleOptions = computed(() => [
  { value: ALL, label: t('adminUsers.filterRoleAll') },
  { value: '普通用户', label: t('adminUsers.filterRoleUser') },
  { value: '互助达人', label: t('adminUsers.filterRoleHelper') },
  { value: '管理员', label: t('adminUsers.filterRoleAdmin') }
])

const statusOptions = computed(() => [
  { value: ALL, label: t('adminUsers.filterStatusAll') },
  { value: '正常', label: t('adminUsers.filterStatusActive') },
  { value: '待审核', label: t('adminUsers.filterStatusPending') },
  { value: '冻结', label: t('adminUsers.filterStatusFrozen') }
])

const stats = computed<StatItem[]>(() => {
  const total = users.value.length
  const normal = users.value.filter((item) => item.status === '正常').length
  const pending = users.value.filter((item) => item.status === '待审核').length
  const rating = total
    ? (users.value.reduce((sum, item) => sum + Number(item.rating || 0), 0) / total).toFixed(1)
    : '0'
  return [
    { label: t('adminUsers.statTotal'), value: total, icon: User, color: '#2563EB', bg: '#EFF6FF', hint: t('adminUsers.statTotalHint') },
    { label: t('adminUsers.statNormal'), value: normal, icon: CircleCheck, color: '#10B981', bg: '#ECFDF5', hint: total ? t('adminUsers.statNormalRate', { p: ((normal / total) * 100).toFixed(1) }) : t('adminUsers.statNoData') },
    { label: t('adminUsers.statPending'), value: pending, icon: Warning, color: '#F59E0B', bg: '#FFFBEB', hint: t('adminUsers.statPendingHint') },
    { label: t('adminUsers.statRating'), value: rating, suffix: t('adminUsers.unitScore'), icon: Star, color: '#7C3AED', bg: '#F5F3FF', hint: t('adminUsers.statRatingHint') }
  ]
})

const filteredUsers = computed(() => {
  const key = keyword.value.trim().toLowerCase()
  return users.value.filter((item) => {
    const matchKeyword = !key
      || item.name.includes(key)
      || item.id.toLowerCase().includes(key)
      || item.phone.includes(key)
      || item.community.includes(key)
      || item.skills.some((skill) => skill.toLowerCase().includes(key))
    const matchRole = roleFilter.value === ALL || item.role === roleFilter.value
    const matchStatus = statusFilter.value === ALL || item.status === statusFilter.value
    return matchKeyword && matchRole && matchStatus
  })
})

const pagedUsers = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredUsers.value.slice(start, start + pageSize)
})

function resetFilters() {
  keyword.value = ''
  roleFilter.value = ALL
  statusFilter.value = ALL
  currentPage.value = 1
}

function openDetail(user: AdminUser) {
  currentUser.value = user
  detailVisible.value = true
}

function toggleStatus(user: AdminUser) {
  pendingUser.value = user
  confirmVisible.value = true
}

const confirmTitle = computed(() => (
  pendingUser.value?.status === '冻结' ? t('adminUsers.confirmRestoreTitle') : t('adminUsers.confirmFreezeTitle')
))
const confirmMessage = computed(() => {
  if (!pendingUser.value) return ''
  return t(
    pendingUser.value.status === '冻结' ? 'adminUsers.confirmRestoreMsg' : 'adminUsers.confirmFreezeMsg',
    { name: pendingUser.value.name }
  )
})

async function confirmToggle() {
  if (!pendingUser.value) return
  const nextStatus = pendingUser.value.status === '冻结' ? '正常' : '冻结'
  try {
    await updateUserStatus(pendingUser.value.id, nextStatus)
    pendingUser.value.status = nextStatus
    ElMessage.success(t('adminUsers.toastStatusChanged', {
      name: pendingUser.value.name,
      status: enumLabel(nextStatus, 'userState')
    }))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminUsers.toastStatusFail'))
  }
  pendingUser.value = null
  confirmVisible.value = false
}

function exportUsers() {
  exportCsv(
    t('adminUsers.csvFileName', { ts: Date.now() }),
    tList<string>('adminUsers.csvHeaders'),
    filteredUsers.value.map((user) => [
      user.id,
      localizePerson(user.name),
      localizeRegion(user.community),
      enumLabel(user.role, 'role'),
      enumLabel(user.status, 'userState'),
      user.rating,
      user.helpedCount,
      user.publishedCount,
      localizeSkillText(user.skills),
      user.joinDate
    ])
  )
  ElMessage.success(t('adminUsers.toastExported', { n: filteredUsers.value.length }))
}

// 发送提醒：真正写入该用户的系统消息会话（sys_message）
async function sendReminder() {
  if (!currentUser.value || notifying.value) return
  notifying.value = true
  try {
    await notifyUser(currentUser.value.id, t('adminUsers.reminderText'))
    ElMessage.success(t('adminUsers.toastReminder', { name: currentUser.value.name }))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminUsers.toastReminderFail'))
  } finally {
    notifying.value = false
  }
}

onMounted(async () => {
  try {
    users.value = await fetchUsers()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminUsers.toastLoadFail'))
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('adminUsers.title')"
      :description="t('adminUsers.desc')"
      :breadcrumb="[{ label: t('adminDashboard.breadcrumbAdmin'), to: '/admin/dashboard' }, { label: t('adminUsers.title') }]"
    >
      <template #actions>
        <el-button @click="resetFilters">
          <el-icon><Refresh /></el-icon> {{ t('adminUsers.reset') }}
        </el-button>
        <el-button type="primary" @click="exportUsers">
          <el-icon><Download /></el-icon> {{ t('adminUsers.exportUsers') }}
        </el-button>
      </template>
    </PageHeader>

    <section class="stat-grid stats-4">
      <StatisticCard
        v-for="item in stats"
        :key="item.label"
        :label="item.label"
        :value="item.value"
        :suffix="item.suffix"
        :icon="item.icon"
        :color="item.color"
        :bg="item.bg"
        :hint="item.hint"
      />
    </section>

    <section class="filter-bar">
      <el-input v-model="keyword" class="search-input" clearable :placeholder="t('adminUsers.searchPlaceholder')" :aria-label="t('adminUsers.searchPlaceholder')" :prefix-icon="Search" />
      <el-select v-model="roleFilter" class="select" :aria-label="t('adminUsers.filterRoleAll')">
        <el-option v-for="item in roleOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="statusFilter" class="select" :aria-label="t('adminUsers.filterStatusAll')">
        <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">{{ t('adminUsers.filterResult', { n: filteredUsers.length }) }}</span>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>{{ t('adminUsers.listTitle') }}<span>{{ t('adminUsers.listDesc') }}</span></h3>
      </div>

      <el-table v-if="pagedUsers.length" :data="pagedUsers" style="width: 100%">
        <el-table-column :label="t('adminUsers.colUser')" min-width="146">
          <template #default="{ row }">
            <div class="user-cell">
              <el-avatar :size="34" class="avatar-soft">{{ row.avatar }}</el-avatar>
              <div>
                <strong>{{ localizePerson(row.name) }}</strong>
                <span>{{ row.id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="phone" :label="t('adminUsers.colPhone')" width="92" />
        <el-table-column :label="t('adminUsers.colCommunity')" min-width="138" show-overflow-tooltip>
          <template #default="{ row }">{{ localizeRegion(row.community) }}</template>
        </el-table-column>
        <el-table-column :label="t('adminUsers.colRole')" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="row.role === '互助达人' ? 'primary' : (row.role === '管理员' ? 'warning' : 'info')" effect="plain">
              {{ enumLabel(row.role, 'role') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('adminUsers.colSkills')" min-width="128">
          <template #default="{ row }">
            <div class="skill-tags">
              <el-tag v-for="skill in row.skills" :key="skill" size="small" effect="plain" type="info">{{ localizeSkill(skill) }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('adminUsers.colRating')" width="64">
          <template #default="{ row }">
            <span class="rating"><el-icon><Star /></el-icon>{{ row.rating }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="helpedCount" :label="t('adminUsers.colHelped')" width="72" />
        <el-table-column :label="t('adminUsers.colStatus')" width="100">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column :label="t('adminUsers.colJoin')" min-width="104" show-overflow-tooltip>
          <template #default="{ row }">{{ row.joinDate }}</template>
        </el-table-column>
        <el-table-column :label="t('adminUsers.colActions')" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">
              <el-icon><View /></el-icon>{{ t('adminUsers.actionDetail') }}
            </el-button>
            <el-button
              link
              size="small"
              :type="row.status === '冻结' ? 'success' : 'danger'"
              :disabled="row.role === '管理员'"
              @click="toggleStatus(row)"
            >
              <el-icon><component :is="row.status === '冻结' ? Unlock : Lock" /></el-icon>
              {{ row.status === '冻结' ? t('adminUsers.actionRestore') : t('adminUsers.actionFreeze') }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-else
        :title="t('adminUsers.emptyTitle')"
        :description="t('adminUsers.emptyDesc')"
        :icon="User"
      >
        <el-button type="primary" plain @click="resetFilters">{{ t('adminUsers.resetFilter') }}</el-button>
      </EmptyState>

      <el-pagination
        v-if="filteredUsers.length > pageSize"
        v-model:current-page="currentPage"
        :page-size="pageSize"
        :total="filteredUsers.length"
        layout="total, prev, pager, next"
        background
      />
    </section>

    <el-dialog v-model="detailVisible" :title="t('adminUsers.detailTitle')" width="560px">
      <div v-if="currentUser" class="detail-body">
        <div class="detail-head">
          <el-avatar :size="52" class="avatar-soft">{{ currentUser.avatar }}</el-avatar>
          <div>
            <h3>{{ localizePerson(currentUser.name) }}<StatusTag :status="currentUser.status" /></h3>
            <p>{{ currentUser.id }} · {{ enumLabel(currentUser.role, 'role') }}</p>
          </div>
        </div>

        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item :label="t('adminUsers.labelPhone')">{{ currentUser.phone }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminUsers.labelCommunity')">{{ localizeRegion(currentUser.community) }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminUsers.labelRating')">{{ currentUser.rating }}{{ t('adminUsers.unitScore') }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminUsers.labelHelped')">{{ currentUser.helpedCount }}{{ t('adminUsers.unitTimes') }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminUsers.labelPublished')">{{ currentUser.publishedCount }}{{ t('adminUsers.unitItems') }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminUsers.labelJoin')">{{ currentUser.joinDate }}</el-descriptions-item>
        </el-descriptions>

        <div class="detail-block">
          <h4>{{ t('adminUsers.skillsTitle') }}</h4>
          <div class="skill-tags">
            <el-tag v-for="skill in currentUser.skills" :key="skill" size="small" effect="plain">{{ localizeSkill(skill) }}</el-tag>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">{{ t('adminUsers.close') }}</el-button>
        <el-button type="primary" plain :loading="notifying" @click="sendReminder">{{ t('adminUsers.sendReminder') }}</el-button>
      </template>
    </el-dialog>

    <ConfirmDialog
      v-model="confirmVisible"
      :title="confirmTitle"
      :message="confirmMessage"
      :type="pendingUser?.status === '冻结' ? 'info' : 'danger'"
      @confirm="confirmToggle"
    />
  </div>
</template>

<style scoped lang="scss">
.stats-4 { grid-template-columns: repeat(4, 1fr); }
.search-input { width: 300px; }
.select { width: 140px; }
.filter-result { color: var(--color-text-muted); font-size: var(--text-xs); }

.user-cell { display: flex; align-items: center; gap: 10px; }
.user-cell strong { display: block; color: var(--color-text-primary); font-size: var(--text-base); font-weight: var(--weight-medium); }
.user-cell span { color: var(--color-text-placeholder); font-size: 10px; }
.skill-tags { display: flex; flex-wrap: wrap; gap: 5px; }
.rating { display: inline-flex; align-items: center; gap: 3px; color: var(--color-warning); font-family: var(--font-number); font-weight: 700; }

.detail-head { display: flex; align-items: center; gap: 14px; margin-bottom: 16px; }
.detail-head h3 { display: flex; align-items: center; gap: 8px; margin: 0 0 5px; color: var(--color-text-primary); font-size: var(--text-md); }
.detail-head p { margin: 0; color: var(--color-text-muted); font-size: var(--text-xs); }
.detail-block { margin-top: 16px; }
.detail-block h4 { margin: 0 0 8px; color: var(--color-text-secondary); font-size: var(--text-xs); font-weight: var(--weight-semibold); }

@media (max-width: 1180px) {
  .stats-4 { grid-template-columns: repeat(2, 1fr); }
  .search-input { width: 100%; }
  .select { flex: 1; }
}
@media (max-width: 900px) {
  .stats-4 { grid-template-columns: 1fr; }
}
</style>

