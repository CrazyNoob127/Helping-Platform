<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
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
import { enumLabel } from '../i18n/enums'
import { localizePerson, localizeRegion } from '../i18n/data'
import { formatMoney } from '../utils/locale-format'

const { t } = useI18n()

/** 筛选值保持后端中文枚举，只翻译展示文案 */
const ALL = '全部'
const keyword = ref('')
const categoryFilter = ref(ALL)
const statusFilter = ref(ALL)
const urgencyFilter = ref(ALL)
const currentPage = ref(1)
const pageSize = 8

const tasks = ref<AdminTask[]>([])

const detailVisible = ref(false)
const currentTask = ref<AdminTask | null>(null)
const confirmVisible = ref(false)
const pendingTask = ref<AdminTask | null>(null)

const categoryValues = [ALL, '生活帮助', '代买代办', '技能服务', '学习辅导', '陪伴关怀', '其他帮助']
const statusValues = [ALL, '招募中', '进行中', '已完成', '已关闭']

const categoryOptions = computed(() => categoryValues.map((value) => ({
  value,
  label: value === ALL ? t('adminTasks.filterAllCategories') : enumLabel(value, 'category')
})))
const statusOptions = computed(() => statusValues.map((value) => ({
  value,
  label: value === ALL ? t('adminTasks.filterAllStatuses') : enumLabel(value, 'status')
})))
const urgencyOptions = computed(() => [
  { value: ALL, label: t('adminTasks.filterAllUrgencies') },
  { value: '紧急', label: enumLabel('紧急', 'urgency') },
  { value: '普通', label: enumLabel('普通', 'urgency') }
])

const stats = computed<StatItem[]>(() => [
  { label: t('adminTasks.statTotal'), value: tasks.value.length, icon: Tickets, color: '#2563EB', bg: '#EFF6FF', hint: t('adminTasks.statTotalHint') },
  { label: t('adminTasks.statRecruiting'), value: tasks.value.filter((item) => item.status === '招募中').length, icon: Clock, color: '#F59E0B', bg: '#FFFBEB', hint: t('adminTasks.statRecruitingHint') },
  { label: t('adminTasks.statDoing'), value: tasks.value.filter((item) => item.status === '进行中').length, icon: CircleCheck, color: '#0D9488', bg: '#F0FDFA', hint: t('adminTasks.statDoingHint') },
  { label: t('adminTasks.statUrgent'), value: tasks.value.filter((item) => item.urgency === '紧急').length, icon: Warning, color: '#EF4444', bg: '#FEF2F2', hint: t('adminTasks.statUrgentHint') }
])

const filteredTasks = computed(() => {
  const key = keyword.value.trim().toLowerCase()
  return tasks.value.filter((item) => {
    const matchKeyword = !key
      || item.title.toLowerCase().includes(key)
      || item.id.toLowerCase().includes(key)
      || item.publisher.includes(key)
      || item.community.includes(key)
      || localizeRegion(item.community).toLowerCase().includes(key.toLowerCase())
    const matchCategory = categoryFilter.value === ALL || item.category === categoryFilter.value
    const matchStatus = statusFilter.value === ALL || item.status === statusFilter.value
    const matchUrgency = urgencyFilter.value === ALL || item.urgency === urgencyFilter.value
    return matchKeyword && matchCategory && matchStatus && matchUrgency
  })
})

const pagedTasks = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredTasks.value.slice(start, start + pageSize)
})

function resetFilters() {
  keyword.value = ''
  categoryFilter.value = ALL
  statusFilter.value = ALL
  urgencyFilter.value = ALL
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
    ElMessage.success(t('adminTasks.toastClosed', { title: pendingTask.value.title }))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminTasks.toastCloseFail'))
  }
  pendingTask.value = null
  confirmVisible.value = false
}

onMounted(async () => {
  try {
    tasks.value = await fetchAdminTasks()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminTasks.toastLoadFail'))
  }
})

// 导出当前筛选结果为真实 CSV 文件
function exportTasks() {
  exportCsv(
    t('adminTasks.csvFileName', { ts: Date.now() }),
    tList<string>('adminTasks.csvHeaders'),
    filteredTasks.value.map((task) => [
      task.id,
      task.title,
      localizePerson(task.publisher),
      enumLabel(task.category, 'category'),      localizeRegion(task.community),
      formatMoney(task.reward),
      enumLabel(task.status, 'status'),
      enumLabel(task.urgency, 'urgency'),
      task.createdAt
    ])
  )
  ElMessage.success(t('adminTasks.toastExported', { n: filteredTasks.value.length }))
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('adminTasks.title')"
      :description="t('adminTasks.desc')"
      :breadcrumb="[{ label: t('adminDashboard.breadcrumbAdmin'), to: '/admin/dashboard' }, { label: t('adminTasks.title') }]"
    >
      <template #actions>
        <el-button @click="resetFilters"><el-icon><Refresh /></el-icon> {{ t('adminTasks.reset') }}</el-button>
        <el-button type="primary" @click="exportTasks">
          <el-icon><Download /></el-icon> {{ t('adminTasks.exportList') }}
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
      <el-input v-model="keyword" class="search-input" clearable :placeholder="t('adminTasks.searchPlaceholder')" :aria-label="t('adminTasks.searchPlaceholder')" :prefix-icon="Search" />
      <el-select v-model="categoryFilter" class="select" :aria-label="t('adminTasks.filterAllCategories')">
        <el-option v-for="item in categoryOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="statusFilter" class="select" :aria-label="t('adminTasks.filterAllStatuses')">
        <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="urgencyFilter" class="select narrow" :aria-label="t('adminTasks.filterAllUrgencies')">
        <el-option v-for="item in urgencyOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">{{ t('adminTasks.filterResult', { n: filteredTasks.length }) }}</span>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>{{ t('adminTasks.listTitle') }}<span>{{ t('adminTasks.listDesc') }}</span></h3>
      </div>

      <el-table v-if="pagedTasks.length" :data="pagedTasks" style="width: 100%">
        <el-table-column prop="id" :label="t('adminTasks.colId')" width="112" />
        <el-table-column :label="t('adminTasks.colTitle')" min-width="190">
          <template #default="{ row }">
            <div class="task-cell">
              <span class="task-title">{{ row.title }}</span>
              <el-tag v-if="row.urgency === '紧急'" size="small" type="danger" effect="light">{{ enumLabel(row.urgency, 'urgency') }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('adminTasks.colPublisher')" min-width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ localizePerson(row.publisher) }}</template>
        </el-table-column>
        <el-table-column prop="category" :label="t('adminTasks.colCategory')" width="112">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ enumLabel(row.category, 'category') }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('adminTasks.colCommunity')" min-width="128" show-overflow-tooltip>
          <template #default="{ row }">{{ localizeRegion(row.community) }}</template>
        </el-table-column>
        <el-table-column prop="reward" :label="t('adminTasks.colReward')" width="96">
          <template #default="{ row }">
            <span class="amount">{{ formatMoney(row.reward) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" :label="t('adminTasks.colTime')" width="96" />
        <el-table-column :label="t('adminTasks.colStatus')" width="104">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column :label="t('adminTasks.colActions')" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">
              <el-icon><View /></el-icon>{{ t('adminTasks.actionDetail') }}
            </el-button>
            <el-button
              link
              size="small"
              type="danger"
              :disabled="row.status === '已完成' || row.status === '已关闭'"
              @click="askClose(row)"
            >
              <el-icon><Close /></el-icon>{{ t('adminTasks.actionClose') }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-else
        :title="t('adminTasks.emptyTitle')"
        :description="t('adminTasks.emptyDesc')"
        :icon="Tickets"
      >
        <el-button type="primary" plain @click="resetFilters">{{ t('adminTasks.resetFilter') }}</el-button>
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

    <el-dialog v-model="detailVisible" :title="t('adminTasks.detailTitle')" width="560px">
      <div v-if="currentTask" class="detail-body">
        <h3 class="detail-title">{{ currentTask.title }}</h3>
        <div class="detail-tags">
          <StatusTag :status="currentTask.status" />
          <el-tag size="small" effect="plain">{{ enumLabel(currentTask.category, 'category') }}</el-tag>
          <StatusTag :status="currentTask.urgency" />
        </div>
        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item :label="t('adminTasks.labelId')">{{ currentTask.id }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminTasks.labelPublisher')">{{ localizePerson(currentTask.publisher) }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminTasks.labelCommunity')">{{ localizeRegion(currentTask.community) }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminTasks.labelReward')">{{ formatMoney(currentTask.reward) }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminTasks.labelTime')">{{ currentTask.createdAt }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminTasks.labelStatus')">{{ enumLabel(currentTask.status, 'status') }}</el-descriptions-item>
        </el-descriptions>
        <p class="detail-note">
          {{ t('adminTasks.detailNote') }}
        </p>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">{{ t('adminTasks.close') }}</el-button>
        <el-button
          type="primary"
          plain
          :disabled="!currentTask || currentTask.status === '已完成' || currentTask.status === '已关闭'"
          @click="closeCurrent"
        >{{ t('adminTasks.closeBounty') }}</el-button>
      </template>
    </el-dialog>

    <ConfirmDialog
      v-model="confirmVisible"
      :title="t('adminTasks.confirmTitle')"
      :message="pendingTask ? t('adminTasks.confirmMsg', { title: pendingTask.title }) : ''"
      type="danger"
      :confirm-text="t('adminTasks.confirmClose')"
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

