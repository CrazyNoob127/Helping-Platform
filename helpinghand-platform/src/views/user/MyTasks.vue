<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Plus, Search, Money, Location, Clock, ChatDotRound,
  CircleCheck, Files, Tickets, Loading
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import StatisticCard from '../../components/common/StatisticCard.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import ConfirmDialog from '../../components/common/ConfirmDialog.vue'
import { useTaskStore } from '../../stores/task'
import type { HelpTask } from '../../mock/tasks'

type TabKey = 'all' | 'published' | 'accepted' | 'pending' | 'doing' | 'done'
type Role = 'published' | 'accepted'

interface MyTaskRow {
  task: HelpTask
  role: Role
}

const route = useRoute()
const router = useRouter()
const taskStore = useTaskStore()

const activeTab = ref<TabKey>('all')
const detailVisible = ref(false)
const currentTask = ref<HelpTask | null>(null)
const dialogVisible = ref(false)
const dialogType = ref<'danger' | 'warning'>('warning')
const dialogTitle = ref('')
const dialogMessage = ref('')
const pendingAction = ref<null | { type: 'finish' | 'quit'; task: HelpTask }>(null)

const rows = computed<MyTaskRow[]>(() => [
  ...taskStore.published.map((task) => ({ task, role: 'published' as Role })),
  ...taskStore.myAccepted.map((task) => ({ task, role: 'accepted' as Role }))
])

const tabs: { key: TabKey; label: string }[] = [
  { key: 'all', label: '全部任务' },
  { key: 'published', label: '我发布的' },
  { key: 'accepted', label: '我承接的' },
  { key: 'pending', label: '待接单' },
  { key: 'doing', label: '进行中' },
  { key: 'done', label: '已完成' }
]

function countOf(key: TabKey) {
  if (key === 'all') return rows.value.length
  if (key === 'published') return rows.value.filter((row) => row.role === 'published').length
  if (key === 'accepted') return rows.value.filter((row) => row.role === 'accepted').length
  if (key === 'pending') return rows.value.filter((row) => row.task.status === '招募中').length
  if (key === 'doing') return rows.value.filter((row) => row.task.status === '进行中').length
  return rows.value.filter((row) => row.task.status === '已完成').length
}

const filteredRows = computed(() => {
  if (activeTab.value === 'all') return rows.value
  if (activeTab.value === 'published') return rows.value.filter((row) => row.role === 'published')
  if (activeTab.value === 'accepted') return rows.value.filter((row) => row.role === 'accepted')
  if (activeTab.value === 'pending') return rows.value.filter((row) => row.task.status === '招募中')
  if (activeTab.value === 'doing') return rows.value.filter((row) => row.task.status === '进行中')
  return rows.value.filter((row) => row.task.status === '已完成')
})

const stats = computed(() => [
  { label: '我的任务总数', value: rows.value.length, icon: Tickets, color: '#B8432A', bg: '#FBE9E2', hint: '包含发布与承接' },
  { label: '进行中', value: rows.value.filter((row) => row.task.status === '进行中').length, icon: Loading, color: '#8a6414', bg: '#FBF1DA', hint: '需要及时同步进度' },
  { label: '已完成', value: rows.value.filter((row) => row.task.status === '已完成').length, icon: CircleCheck, color: '#55633A', bg: '#EEF1E2', hint: '等待发布者评价' },
  {
    label: '累计悬赏金额',
    value: rows.value.reduce((sum, row) => sum + row.task.reward, 0),
    suffix: ' 元',
    icon: Money,
    color: '#8a5a34',
    bg: '#F3EADB',
    hint: '演示金额，不涉及真实支付'
  }
])

function openDetail(task: HelpTask) {
  currentTask.value = task
  detailVisible.value = true
}

function askFinish(task: HelpTask) {
  pendingAction.value = { type: 'finish', task }
  dialogType.value = 'warning'
  dialogTitle.value = '确认完成任务'
  dialogMessage.value = `确认「${task.title}」已完成并通知发布者验收吗？完成后会进入待评价状态。`
  dialogVisible.value = true
}

function askQuit(task: HelpTask) {
  pendingAction.value = { type: 'quit', task }
  dialogType.value = 'danger'
  dialogTitle.value = '放弃任务'
  dialogMessage.value = '放弃后任务会重新回到悬赏大厅，确定要放弃吗？'
  dialogVisible.value = true
}

async function confirmAction() {
  const action = pendingAction.value
  if (!action) return
  try {
    if (action.type === 'finish') {
      await taskStore.completeTask(action.task.id)
      ElMessage.success('已提交完成，等待发布者确认验收')
    } else {
      await taskStore.dropTask(action.task.id)
      ElMessage.info('已放弃该任务')
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败，请稍后重试')
  }
  dialogVisible.value = false
  pendingAction.value = null
}

watch(
  () => route.query.tab,
  (tab) => {
    if (typeof tab === 'string' && tabs.some((item) => item.key === tab)) {
      activeTab.value = tab as TabKey
    }
  },
  { immediate: true }
)

onMounted(async () => {
  try {
    await taskStore.loadTasks()
    await taskStore.loadMyTasks()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '任务加载失败')
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="我的任务"
      description="统一管理你发布的悬赏与承接的互助任务，及时更新状态可以获得更好的信用评分。"
      :breadcrumb="[{ label: '首页', to: '/home' }, { label: '我的任务' }]"
    >
      <template #actions>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="router.push('/tasks')">
          <el-icon><Search /></el-icon> 去悬赏大厅
        </el-button>
        <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="router.push('/publish')">
          <el-icon><Plus /></el-icon> 发布悬赏
        </el-button>
      </template>
    </PageHeader>

    <section class="stats-grid">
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

    <section class="table-card">
      <div class="tabs-row">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          class="tab-chip"
          :class="{ active: activeTab === tab.key }"
          @click="activeTab = tab.key"
        >
          {{ tab.label }}
          <small>{{ countOf(tab.key) }}</small>
        </button>
      </div>

      <div v-if="filteredRows.length" class="table-wrap">
        <el-table :data="filteredRows" row-key="task.id" style="width: 100%">
          <el-table-column label="任务信息" min-width="260">
            <template #default="{ row }">
              <div class="task-cell" @click="openDetail(row.task)">
                <strong>{{ row.task.title }}</strong>
                <span>{{ row.task.id }} · {{ row.task.category }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="104">
            <template #default="{ row }">
              <el-tag size="small" effect="plain" :type="row.role === 'published' ? 'primary' : 'success'">
                {{ row.role === 'published' ? '我发布的' : '我承接的' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="区域 / 距离" width="180">
            <template #default="{ row }">
              <div class="inline-meta">
                <span><el-icon><Location /></el-icon>{{ row.task.location }}</span>
                <small>{{ row.task.distance }}</small>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="时间要求" width="140">
            <template #default="{ row }">
              <span class="inline-meta"><el-icon><Clock /></el-icon>{{ row.task.deadline }}</span>
            </template>
          </el-table-column>
          <el-table-column label="悬赏" width="96">
            <template #default="{ row }">
              <span class="amount">¥{{ row.task.reward }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="104">
            <template #default="{ row }">
              <StatusTag :status="row.task.status" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="196" fixed="right">
            <template #default="{ row }">
              <div class="row-actions">
                <el-button link type="primary" size="small" @click="openDetail(row.task)">详情</el-button>
                <template v-if="row.role === 'accepted' && row.task.status !== '已完成'">
                  <el-button link type="success" size="small" @click="askFinish(row.task)">完成</el-button>
                  <el-button link type="danger" size="small" @click="askQuit(row.task)">放弃</el-button>
                </template>
                <el-button v-else link size="small" @click="router.push('/messages')">
                  <el-icon><ChatDotRound /></el-icon> 沟通
                </el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <EmptyState
        v-else
        :title="activeTab === 'published' ? '还没有发布过悬赏' : '这里还没有任务'"
        description="发布一条悬赏，或者去悬赏大厅接一个力所能及的任务，开始你的互助记录。"
        :icon="Files"
      >
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="router.push('/tasks')">浏览悬赏大厅</el-button>
        <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="router.push('/publish')">发布悬赏</el-button>
      </EmptyState>
    </section>

    <el-dialog v-model="detailVisible" title="任务详情" width="560px" class="collage-dialog">
      <div v-if="currentTask" class="detail-body">
        <div class="detail-head">
          <el-tag effect="light">{{ currentTask.category }}</el-tag>
          <StatusTag :status="currentTask.urgency" :dot="false" />
          <StatusTag :status="currentTask.status" />
          <span class="detail-id">{{ currentTask.id }}</span>
        </div>
        <h3>{{ currentTask.title }}</h3>
        <p class="detail-desc">{{ currentTask.description }}</p>
        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item label="悬赏金额">¥{{ currentTask.reward }}</el-descriptions-item>
          <el-descriptions-item label="时间要求">{{ currentTask.deadline }}</el-descriptions-item>
          <el-descriptions-item label="任务区域">{{ currentTask.location }}</el-descriptions-item>
          <el-descriptions-item label="模拟距离">{{ currentTask.distance }}</el-descriptions-item>
          <el-descriptions-item label="发布者">{{ currentTask.publisher }}</el-descriptions-item>
          <el-descriptions-item label="发布时间">{{ currentTask.createdAt }}</el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <div class="detail-footer">
          <el-button @click="detailVisible = false">关闭</el-button>
          <el-button type="primary" plain @click="router.push('/messages')">
            <el-icon><ChatDotRound /></el-icon> 联系对方
          </el-button>
        </div>
      </template>
    </el-dialog>

    <ConfirmDialog
      v-model="dialogVisible"
      :title="dialogTitle"
      :message="dialogMessage"
      :type="dialogType"
      :confirm-text="dialogType === 'danger' ? '确定放弃' : '确认完成'"
      @confirm="confirmAction"
    />
  </div>
</template>

<style scoped lang="scss">
.stats-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 15px; }

.tabs-row { display: flex; flex-wrap: wrap; gap: 8px; padding: 16px 0 14px; border-bottom: 1px solid var(--color-border-soft); }
.tab-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 13px;
  border: 1.5px solid #e3d2b4;
  border-radius: 999px;
  color: var(--color-text-secondary);
  background: #fffdf7;
  font-size: var(--text-sm);
  font-weight: 600;
  cursor: pointer;
  transition: color var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast), transform var(--transition-fast);
}
.tab-chip small {
  padding: 0 5px;
  border-radius: var(--radius-pill);
  color: var(--color-text-muted);
  background: var(--color-bg-hover);
  font-size: 9px;
  font-family: var(--font-data);
}
.tab-chip:hover { color: var(--color-primary-dark); border-color: var(--color-primary); background: var(--color-primary-soft); }
.tab-chip.active {
  color: var(--color-primary-dark);
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  font-weight: 800;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.12);
  transform: rotate(-1deg);
}
.tab-chip.active small { color: var(--color-primary-dark); background: #f6d9c9; }

.table-wrap { padding-top: 6px; }
.task-cell { display: grid; gap: 4px; cursor: pointer; }
.task-cell strong { color: var(--color-text-primary); font-size: var(--text-base); font-weight: var(--weight-medium); }
.task-cell:hover strong { color: var(--color-primary); }
.task-cell span { color: var(--color-text-placeholder); font-size: 10px; }
.inline-meta { display: grid; gap: 2px; color: var(--color-text-secondary); font-size: var(--text-xs); }
.inline-meta span { display: inline-flex; align-items: center; gap: 4px; }
.inline-meta small { color: var(--color-text-placeholder); font-size: 10px; }
.amount { color: var(--color-primary-dark); font-family: var(--font-data); font-size: var(--text-base); font-weight: 800; }
.row-actions { display: flex; align-items: center; gap: 2px; }

.detail-head { display: flex; align-items: center; gap: 7px; }
.detail-id { margin-left: auto; color: var(--color-text-placeholder); font-size: 10px; }
.detail-body h3 { margin: 13px 0 8px; color: var(--color-text-primary); font-family: var(--font-slogan); font-size: var(--text-lg); font-weight: 900; }
.detail-desc { margin: 0 0 14px; color: var(--color-text-secondary); font-size: var(--text-sm); line-height: 1.85; }
.detail-footer { display: flex; justify-content: flex-end; gap: 10px; }

@media (max-width: 1180px) {
  .stats-grid { grid-template-columns: repeat(2, 1fr); }
}
@media (max-width: 900px) {
  .stats-grid { grid-template-columns: 1fr; }
  .table-card { padding: 4px 12px 16px; }
}
</style>
