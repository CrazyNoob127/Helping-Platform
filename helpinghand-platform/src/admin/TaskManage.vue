<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Search, Refresh, Tickets, CircleCheck, Clock, Warning,
  View, Close, Download
} from '@element-plus/icons-vue'
import PageHeader from '../components/common/PageHeader.vue'
import StatisticCard from '../components/common/StatisticCard.vue'
import StatusTag from '../components/common/StatusTag.vue'
import EmptyState from '../components/common/EmptyState.vue'
import ConfirmDialog from '../components/common/ConfirmDialog.vue'
import type { AdminTask } from '../mock/admin'
import { fetchAdminTasks, updateTaskStatus } from '../api/admin'
import type { StatItem } from '../types/common'
import { exportCsv } from '../utils/csv'

const keyword = ref('')
const categoryFilter = ref('全部')
const statusFilter = ref('全部')
const urgencyFilter = ref('全部')
const currentPage = ref(1)
const pageSize = 8

const tasks = ref<AdminTask[]>([])

const detailVisible = ref(false)
const currentTask = ref<AdminTask | null>(null)
const confirmVisible = ref(false)
const pendingTask = ref<AdminTask | null>(null)

const categories = ['全部', '生活帮助', '代买代办', '技能服务', '学习辅导', '陪伴关怀', '其他帮助']
const statuses = ['全部', '招募中', '进行中', '已完成', '已关闭']

const stats = computed<StatItem[]>(() => [
  { label: '悬赏任务总量', value: tasks.value.length, icon: Tickets, color: '#2563EB', bg: '#EFF6FF', hint: '来自数据库 reward_task' },
  { label: '招募中', value: tasks.value.filter((item) => item.status === '招募中').length, icon: Clock, color: '#F59E0B', bg: '#FFFBEB', hint: '等待帮助者接单' },
  { label: '进行中', value: tasks.value.filter((item) => item.status === '进行中').length, icon: CircleCheck, color: '#0D9488', bg: '#F0FDFA', hint: '已匹配帮助者' },
  { label: '紧急任务', value: tasks.value.filter((item) => item.urgency === '紧急').length, icon: Warning, color: '#EF4444', bg: '#FEF2F2', hint: '需优先调度' }
])

const filteredTasks = computed(() => {
  const key = keyword.value.trim().toLowerCase()
  return tasks.value.filter((item) => {
    const matchKeyword = !key
      || item.title.toLowerCase().includes(key)
      || item.id.toLowerCase().includes(key)
      || item.publisher.includes(key)
      || item.community.includes(key)
    const matchCategory = categoryFilter.value === '全部' || item.category === categoryFilter.value
    const matchStatus = statusFilter.value === '全部' || item.status === statusFilter.value
    const matchUrgency = urgencyFilter.value === '全部' || item.urgency === urgencyFilter.value
    return matchKeyword && matchCategory && matchStatus && matchUrgency
  })
})

const pagedTasks = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredTasks.value.slice(start, start + pageSize)
})

function resetFilters() {
  keyword.value = ''
  categoryFilter.value = '全部'
  statusFilter.value = '全部'
  urgencyFilter.value = '全部'
  currentPage.value = 1
}

function openDetail(task: AdminTask) {
  currentTask.value = task
  detailVisible.value = true
}

function askClose(task: AdminTask) {
  pendingTask.value = task
  confirmVisible.value = true
}

function closeCurrent() {
  detailVisible.value = false
  if (currentTask.value) askClose(currentTask.value)
}

async function confirmClose() {
  if (!pendingTask.value) return
  try {
    await updateTaskStatus(pendingTask.value.id, '已关闭')
    pendingTask.value.status = '已关闭'
    ElMessage.success(`悬赏「${pendingTask.value.title}」已关闭`)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '关闭失败，请稍后重试')
  }
  pendingTask.value = null
  confirmVisible.value = false
}

onMounted(async () => {
  try {
    tasks.value = await fetchAdminTasks()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '任务列表加载失败')
  }
})

// 导出当前筛选结果为真实 CSV 文件
function exportTasks() {
  exportCsv(
    `悬赏列表_${Date.now()}.csv`,
    ['任务编号', '标题', '发布人', '分类', '社区', '悬赏金额', '状态', '紧急程度', '发布时间'],
    filteredTasks.value.map((task) => [
      task.id,
      task.title,
      task.publisher,
      task.category,
      task.community,
      task.reward,
      task.status,
      task.urgency,
      task.createdAt
    ])
  )
  ElMessage.success(`已导出 ${filteredTasks.value.length} 条悬赏数据`)
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="悬赏管理"
      description="管理平台全部悬赏任务，跟踪任务状态、紧急程度与悬赏金额。"
      :breadcrumb="[{ label: '管理端', to: '/admin/dashboard' }, { label: '悬赏管理' }]"
    >
      <template #actions>
        <el-button @click="resetFilters"><el-icon><Refresh /></el-icon> 重置</el-button>
        <el-button type="primary" @click="exportTasks">
          <el-icon><Download /></el-icon> 导出列表
        </el-button>
      </template>
    </PageHeader>

    <section class="stat-grid stats-4">
      <StatisticCard
        v-for="item in stats"
        :key="item.label"
        :label="item.label"
        :value="item.value"
        :icon="item.icon"
        :color="item.color"
        :bg="item.bg"
        :change="item.change"
        :hint="item.hint"
      />
    </section>

    <section class="filter-bar">
      <el-input v-model="keyword" class="search-input" clearable placeholder="搜索任务标题、编号、发布人或社区" :prefix-icon="Search" />
      <el-select v-model="categoryFilter" class="select">
        <el-option v-for="item in categories" :key="item" :label="item === '全部' ? '全部分类' : item" :value="item" />
      </el-select>
      <el-select v-model="statusFilter" class="select">
        <el-option v-for="item in statuses" :key="item" :label="item === '全部' ? '全部状态' : item" :value="item" />
      </el-select>
      <el-select v-model="urgencyFilter" class="select narrow">
        <el-option label="全部紧急程度" value="全部" />
        <el-option label="紧急" value="紧急" />
        <el-option label="普通" value="普通" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">共 {{ filteredTasks.length }} 条悬赏</span>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>悬赏列表<span>编号与用户端实时联动，字段预留后端接口</span></h3>
      </div>

      <el-table v-if="pagedTasks.length" :data="pagedTasks" style="width: 100%">
        <el-table-column prop="id" label="任务编号" width="128" />
        <el-table-column label="任务标题" min-width="260">
          <template #default="{ row }">
            <div class="task-cell">
              <span class="task-title">{{ row.title }}</span>
              <el-tag v-if="row.urgency === '紧急'" size="small" type="danger" effect="light">紧急</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="publisher" label="发布用户" width="106" />
        <el-table-column prop="category" label="分类" width="106">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.category }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="community" label="所在区域" width="112" />
        <el-table-column prop="reward" label="悬赏金额" width="104">
          <template #default="{ row }">
            <span class="amount">¥{{ row.reward }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="发布时间" width="116" />
        <el-table-column label="状态" width="104">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">
              <el-icon><View /></el-icon>详情
            </el-button>
            <el-button
              link
              size="small"
              type="danger"
              :disabled="row.status === '已完成' || row.status === '已关闭'"
              @click="askClose(row)"
            >
              <el-icon><Close /></el-icon>关闭
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-else
        title="没有匹配的悬赏"
        description="换个关键词试试，或重置筛选条件查看全部悬赏任务。"
        :icon="Tickets"
      >
        <el-button type="primary" plain @click="resetFilters">重置筛选</el-button>
      </EmptyState>

      <el-pagination
        v-if="filteredTasks.length > pageSize"
        v-model:current-page="currentPage"
        :page-size="pageSize"
        :total="filteredTasks.length"
        layout="total, prev, pager, next"
        background
      />
    </section>

    <el-dialog v-model="detailVisible" title="悬赏详情" width="560px">
      <div v-if="currentTask" class="detail-body">
        <h3 class="detail-title">{{ currentTask.title }}</h3>
        <div class="detail-tags">
          <StatusTag :status="currentTask.status" />
          <el-tag size="small" effect="plain">{{ currentTask.category }}</el-tag>
          <StatusTag :status="currentTask.urgency" />
        </div>
        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item label="任务编号">{{ currentTask.id }}</el-descriptions-item>
          <el-descriptions-item label="发布用户">{{ currentTask.publisher }}</el-descriptions-item>
          <el-descriptions-item label="所在区域">{{ currentTask.community }}</el-descriptions-item>
          <el-descriptions-item label="悬赏金额">¥{{ currentTask.reward }}</el-descriptions-item>
          <el-descriptions-item label="发布时间">{{ currentTask.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="当前状态">{{ currentTask.status }}</el-descriptions-item>
        </el-descriptions>
        <p class="detail-note">
          该任务由用户端「发布悬赏」流程产生，管理端仅做状态跟踪与异常处理，不参与金额结算。
        </p>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button
          type="primary"
          plain
          :disabled="!currentTask || currentTask.status === '已完成' || currentTask.status === '已关闭'"
          @click="closeCurrent"
        >关闭该悬赏</el-button>
      </template>
    </el-dialog>

    <ConfirmDialog
      v-model="confirmVisible"
      title="关闭悬赏任务"
      :message="pendingTask ? `关闭后「${pendingTask.title}」将不再出现在悬赏大厅，帮助者无法继续接单。` : ''"
      type="danger"
      confirm-text="确认关闭"
      @confirm="confirmClose"
    />
  </div>
</template>

<style scoped lang="scss">
.stats-4 { grid-template-columns: repeat(4, 1fr); }
.search-input { width: 310px; }
.select { width: 138px; }
.select.narrow { width: 128px; }
.filter-result { color: var(--color-text-muted); font-size: var(--text-xs); }

.task-cell { display: flex; align-items: center; gap: 6px; }
.task-title { color: var(--color-text-primary); font-size: var(--text-base); }
.amount { color: var(--color-warning); font-family: var(--font-number); font-weight: 700; }

.detail-title { margin: 0 0 10px; color: var(--color-text-primary); font-size: var(--text-md); }
.detail-tags { display: flex; align-items: center; gap: 8px; margin-bottom: 14px; }
.detail-note {
  margin: 14px 0 0;
  padding: 12px 14px;
  border-radius: var(--radius-md);
  background: var(--color-bg-subtle);
  color: var(--color-text-muted);
  font-size: var(--text-xs);
  line-height: 1.8;
}

@media (max-width: 1180px) {
  .stats-4 { grid-template-columns: repeat(2, 1fr); }
  .search-input { width: 100%; }
  .select { flex: 1; }
}
@media (max-width: 900px) {
  .stats-4 { grid-template-columns: 1fr; }
}
</style>
