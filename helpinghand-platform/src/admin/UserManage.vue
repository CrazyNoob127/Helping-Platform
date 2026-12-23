<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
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

const keyword = ref('')
const roleFilter = ref('全部')
const statusFilter = ref('全部')
const currentPage = ref(1)
const pageSize = 8

const users = ref<AdminUser[]>([])

const detailVisible = ref(false)
const currentUser = ref<AdminUser | null>(null)
const confirmVisible = ref(false)
const pendingUser = ref<AdminUser | null>(null)

const stats = computed<StatItem[]>(() => {
  const total = users.value.length
  const normal = users.value.filter((item) => item.status === '正常').length
  const pending = users.value.filter((item) => item.status === '待审核').length
  const rating = total
    ? (users.value.reduce((sum, item) => sum + Number(item.rating || 0), 0) / total).toFixed(1)
    : '0'
  return [
    { label: '用户总量', value: total, icon: User, color: '#2563EB', bg: '#EFF6FF', hint: '来自数据库 sys_user' },
    { label: '正常用户', value: normal, icon: CircleCheck, color: '#10B981', bg: '#ECFDF5', hint: total ? `占比 ${((normal / total) * 100).toFixed(1)}%` : '暂无数据' },
    { label: '待审核', value: pending, icon: Warning, color: '#F59E0B', bg: '#FFFBEB', hint: '需要人工核验资料' },
    { label: '平均评分', value: rating, suffix: ' 分', icon: Star, color: '#7C3AED', bg: '#F5F3FF', hint: '来自互助对象评价' }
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
    const matchRole = roleFilter.value === '全部' || item.role === roleFilter.value
    const matchStatus = statusFilter.value === '全部' || item.status === statusFilter.value
    return matchKeyword && matchRole && matchStatus
  })
})

const pagedUsers = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredUsers.value.slice(start, start + pageSize)
})

function resetFilters() {
  keyword.value = ''
  roleFilter.value = '全部'
  statusFilter.value = '全部'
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

async function confirmToggle() {
  if (!pendingUser.value) return
  const nextStatus = pendingUser.value.status === '冻结' ? '正常' : '冻结'
  try {
    await updateUserStatus(pendingUser.value.id, nextStatus)
    pendingUser.value.status = nextStatus
    ElMessage.success(`已将「${pendingUser.value.name}」状态改为${nextStatus}`)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '状态更新失败')
  }
  pendingUser.value = null
  confirmVisible.value = false
}

function exportUsers() {
  exportCsv(
    `用户列表_${Date.now()}.csv`,
    ['用户编号', '姓名', '账号社区', '角色', '状态', '评分', '完成互助', '发布悬赏', '技能标签', '加入日期'],
    filteredUsers.value.map((user) => [
      user.id,
      user.name,
      user.community,
      user.role,
      user.status,
      user.rating,
      user.helpedCount,
      user.publishedCount,
      (user.skills ?? []).join(' / '),
      user.joinDate
    ])
  )
  ElMessage.success(`已导出 ${filteredUsers.value.length} 条用户数据`)
}

// 发送提醒：真正写入该用户的系统消息会话（sys_message）
const notifying = ref(false)

async function sendReminder() {
  if (!currentUser.value || notifying.value) return
  notifying.value = true
  try {
    await notifyUser(
      currentUser.value.id,
      `管理员提醒：请完善社区与技能标签，资料完整的邻居会获得更精准的就近任务推荐。`
    )
    ElMessage.success(`已给「${currentUser.value.name}」发送站内提醒`)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '提醒发送失败')
  } finally {
    notifying.value = false
  }
}

onMounted(async () => {
  try {
    users.value = await fetchUsers()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '用户列表加载失败')
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="用户管理"
      description="查看平台注册用户、技能标签与信用评分，处理账号状态与资料审核。"
      :breadcrumb="[{ label: '管理端', to: '/admin/dashboard' }, { label: '用户管理' }]"
    >
      <template #actions>
        <el-button @click="resetFilters">
          <el-icon><Refresh /></el-icon> 重置
        </el-button>
        <el-button type="primary" @click="exportUsers">
          <el-icon><Download /></el-icon> 导出用户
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
      <el-input v-model="keyword" class="search-input" clearable placeholder="搜索姓名、编号、手机号或技能" :prefix-icon="Search" />
      <el-select v-model="roleFilter" class="select">
        <el-option label="全部身份" value="全部" />
        <el-option label="普通用户" value="普通用户" />
        <el-option label="互助达人" value="互助达人" />
        <el-option label="管理员" value="管理员" />
      </el-select>
      <el-select v-model="statusFilter" class="select">
        <el-option label="全部状态" value="全部" />
        <el-option label="正常" value="正常" />
        <el-option label="待审核" value="待审核" />
        <el-option label="冻结" value="冻结" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">共 {{ filteredUsers.length }} 位用户</span>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>用户列表<span>数据来自后端 /api/admin/users</span></h3>
      </div>

      <el-table v-if="pagedUsers.length" :data="pagedUsers" style="width: 100%">
        <el-table-column label="用户" min-width="200">
          <template #default="{ row }">
            <div class="user-cell">
              <el-avatar :size="34" class="avatar-soft">{{ row.avatar }}</el-avatar>
              <div>
                <strong>{{ row.name }}</strong>
                <span>{{ row.id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130" />
        <el-table-column prop="community" label="所在社区" width="120" />
        <el-table-column label="身份" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.role === '互助达人' ? 'primary' : (row.role === '管理员' ? 'warning' : 'info')" effect="plain">
              {{ row.role }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="技能标签" min-width="180">
          <template #default="{ row }">
            <div class="skill-tags">
              <el-tag v-for="skill in row.skills" :key="skill" size="small" effect="plain" type="info">{{ skill }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="96">
          <template #default="{ row }">
            <span class="rating"><el-icon><Star /></el-icon>{{ row.rating }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="helpedCount" label="帮助次数" width="96" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column prop="joinDate" label="加入时间" width="116" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">
              <el-icon><View /></el-icon>详情
            </el-button>
            <el-button
              link
              size="small"
              :type="row.status === '冻结' ? 'success' : 'danger'"
              :disabled="row.role === '管理员'"
              @click="toggleStatus(row)"
            >
              <el-icon><component :is="row.status === '冻结' ? Unlock : Lock" /></el-icon>
              {{ row.status === '冻结' ? '恢复' : '冻结' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-else
        title="没有匹配的用户"
        description="尝试更换关键词或筛选条件，也可以重置筛选后重新查看。"
        :icon="User"
      >
        <el-button type="primary" plain @click="resetFilters">重置筛选</el-button>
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

    <el-dialog v-model="detailVisible" title="用户详情" width="560px">
      <div v-if="currentUser" class="detail-body">
        <div class="detail-head">
          <el-avatar :size="52" class="avatar-soft">{{ currentUser.avatar }}</el-avatar>
          <div>
            <h3>{{ currentUser.name }}<StatusTag :status="currentUser.status" /></h3>
            <p>{{ currentUser.id }} · {{ currentUser.role }}</p>
          </div>
        </div>

        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item label="手机号">{{ currentUser.phone }}</el-descriptions-item>
          <el-descriptions-item label="所在社区">{{ currentUser.community }}</el-descriptions-item>
          <el-descriptions-item label="用户评分">{{ currentUser.rating }} 分</el-descriptions-item>
          <el-descriptions-item label="帮助次数">{{ currentUser.helpedCount }} 次</el-descriptions-item>
          <el-descriptions-item label="发布悬赏">{{ currentUser.publishedCount }} 条</el-descriptions-item>
          <el-descriptions-item label="加入时间">{{ currentUser.joinDate }}</el-descriptions-item>
        </el-descriptions>

        <div class="detail-block">
          <h4>技能标签</h4>
          <div class="skill-tags">
            <el-tag v-for="skill in currentUser.skills" :key="skill" size="small" effect="plain">{{ skill }}</el-tag>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button type="primary" plain :loading="notifying" @click="sendReminder">发送提醒</el-button>
      </template>
    </el-dialog>

    <ConfirmDialog
      v-model="confirmVisible"
      :title="pendingUser?.status === '冻结' ? '恢复用户账号' : '冻结用户账号'"
      :message="pendingUser ? `${pendingUser.status === '冻结' ? '恢复后将允许' : '冻结后禁止'}「${pendingUser.name}」继续发布与承接任务。` : ''"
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
