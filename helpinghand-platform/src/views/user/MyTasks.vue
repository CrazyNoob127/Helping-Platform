<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import {
  Plus, Search, Money, Location, Clock, ChatDotRound,
  CircleCheck, Files, Tickets, Loading
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import StatisticCard from '../../components/common/StatisticCard.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import ConfirmDialog from '../../components/common/ConfirmDialog.vue'
import LangTags from '../../components/common/LangTags.vue'
import { useTaskStore } from '../../stores/task'
import type { HelpTask } from '../../mock/tasks'
import { enumLabel } from '../../i18n/enums'
import { localizeDeadline, localizeLocation, localizePerson } from '../../i18n/data'
import { formatMoney } from '../../utils/locale-format'

type TabKey = 'all' | 'published' | 'accepted' | 'pending' | 'doing' | 'done'
type Role = 'published' | 'accepted'

interface MyTaskRow {
  task: HelpTask
  role: Role
}

const route = useRoute()
const router = useRouter()
const taskStore = useTaskStore()
const { t } = useI18n()

const activeTab = ref<TabKey>('all')
const detailVisible = ref(false)
const currentTask = ref<HelpTask | null>(null)
const dialogVisible = ref(false)
const dialogType = ref<'danger' | 'warning'>('warning')
/** 弹窗标题/正文存 key + 参数，切换语言后自动重译 */
const dialogState = reactive<{ titleKey: string; messageKey: string; params: Record<string, unknown> }>({
  titleKey: '',
  messageKey: '',
  params: {}
})
const dialogTitle = computed(() => t(dialogState.titleKey))
const dialogMessage = computed(() => t(dialogState.messageKey, dialogState.params))
const pendingAction = ref<null | { type: 'finish' | 'quit'; task: HelpTask }>(null)

const rows = computed<MyTaskRow[]>(() => [
  ...taskStore.published.map((task) => ({ task, role: 'published' as Role })),
  ...taskStore.myAccepted.map((task) => ({ task, role: 'accepted' as Role }))
])

const tabs = computed<{ key: TabKey; label: string }[]>(() => [
  { key: 'all', label: t('myTasks.tabAll') },
  { key: 'published', label: t('myTasks.tabPublished') },
  { key: 'accepted', label: t('myTasks.tabAccepted') },
  { key: 'pending', label: t('myTasks.tabPending') },
  { key: 'doing', label: t('myTasks.tabDoing') },
  { key: 'done', label: t('myTasks.tabDone') }
])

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
  { label: t('myTasks.statTotal'), value: rows.value.length, icon: Tickets, color: '#B8432A', bg: '#FBE9E2', hint: t('myTasks.statTotalHint') },
  { label: t('myTasks.statDoing'), value: rows.value.filter((row) => row.task.status === '进行中').length, icon: Loading, color: '#8a6414', bg: '#FBF1DA', hint: t('myTasks.statDoingHint') },
  { label: t('myTasks.statDone'), value: rows.value.filter((row) => row.task.status === '已完成').length, icon: CircleCheck, color: '#55633A', bg: '#EEF1E2', hint: t('myTasks.statDoneHint') },
  {
    label: t('myTasks.statAmount'),
    value: formatMoney(rows.value.reduce((sum, row) => sum + row.task.reward, 0)),
    icon: Money,
    color: '#8a5a34',
    bg: '#F3EADB',
    hint: t('myTasks.statAmountHint')
  }
])

function openDetail(task: HelpTask) {
  currentTask.value = task
  detailVisible.value = true
}

function askFinish(task: HelpTask) {
  pendingAction.value = { type: 'finish', task }
  dialogType.value = 'warning'
  dialogState.titleKey = 'myTasks.dialogFinishTitle'
  dialogState.messageKey = 'myTasks.dialogFinishMsg'
  dialogState.params = { title: task.title }
  dialogVisible.value = true
}

function askQuit(task: HelpTask) {
  pendingAction.value = { type: 'quit', task }
  dialogType.value = 'danger'
  dialogState.titleKey = 'myTasks.dialogQuitTitle'
  dialogState.messageKey = 'myTasks.dialogQuitMsg'
  dialogState.params = {}
  dialogVisible.value = true
}

async function confirmAction() {
  const action = pendingAction.value
  if (!action) return
  try {
    if (action.type === 'finish') {
      await taskStore.completeTask(action.task.id)
      ElMessage.success(t('myTasks.toastFinish'))
    } else {
      await taskStore.dropTask(action.task.id)
      ElMessage.info(t('myTasks.toastQuit'))
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('myTasks.toastFail'))
  }
  dialogVisible.value = false
  pendingAction.value = null
}

watch(
  () => route.query.tab,
  (tab) => {
    if (typeof tab === 'string' && tabs.value.some((item) => item.key === tab)) {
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
    ElMessage.error(error instanceof Error ? error.message : t('myTasks.toastLoadFail'))
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('myTasks.title')"
      :description="t('myTasks.desc')"
      :breadcrumb="[{ label: t('nav.home'), to: '/home' }, { label: t('myTasks.title') }]"
    >
      <template #actions>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" :aria-label="t('myTasks.toHallAria')" @click="router.push('/tasks')">
          <el-icon aria-hidden="true"><Search /></el-icon> {{ t('myTasks.toHall') }}
        </el-button>
        <el-button type="primary" class="btn-sticker btn-sticker--sm" :aria-label="t('action.publish')" @click="router.push('/publish')">
          <el-icon aria-hidden="true"><Plus /></el-icon> {{ t('action.publish') }}
        </el-button>
      </template>
    </PageHeader>

    <section class="stats-grid" :aria-label="t('myTasks.statsAria')">
      <StatisticCard
        v-for="item in stats"
        :key="item.label"
        :label="item.label"
        :value="item.value"
        :icon="item.icon"
        :color="item.color"
        :bg="item.bg"
        :hint="item.hint"
      />
    </section>

    <section class="table-card" aria-labelledby="my-tasks-title">
      <h2 id="my-tasks-title" class="sr-only">{{ t('myTasks.listTitle') }}</h2>
      <div class="tabs-row" role="group" :aria-label="t('myTasks.tabsAria')">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          class="tab-chip"
          :class="{ active: activeTab === tab.key }"
          :aria-pressed="activeTab === tab.key"
          @click="activeTab = tab.key"
        >
          {{ tab.label }}
          <small aria-hidden="true">{{ countOf(tab.key) }}</small>
          <span class="sr-only">{{ t('myTasks.tabCountSr', { n: countOf(tab.key) }) }}</span>
        </button>
      </div>

      <div v-if="filteredRows.length" class="table-wrap">
        <el-table :data="filteredRows" row-key="task.id" style="width: 100%">
          <el-table-column :label="t('myTasks.colTask')" min-width="260">
            <template #default="{ row }">
              <button type="button" class="task-cell" :aria-label="t('myTasks.taskCellAria', { title: row.task.title, id: row.task.id })" @click="openDetail(row.task)">
                <strong>{{ row.task.title }}</strong>
                <span>{{ row.task.id }} · {{ enumLabel(row.task.category, 'category') }}</span>
              </button>
            </template>
          </el-table-column>
          <el-table-column :label="t('myTasks.colType')" width="118">
            <template #default="{ row }">
              <el-tag size="small" effect="plain" :type="row.role === 'published' ? 'primary' : 'success'">
                {{ row.role === 'published' ? t('myTasks.rolePublished') : t('myTasks.roleAccepted') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="t('myTasks.colRegion')" width="180">
            <template #default="{ row }">
              <div class="inline-meta">
                <span><el-icon aria-hidden="true"><Location /></el-icon><span class="sr-only">{{ t('myTasks.regionSr') }}</span>{{ localizeLocation(row.task.location) }}</span>
                <small>{{ row.task.distance }}</small>
              </div>
            </template>
          </el-table-column>
          <el-table-column :label="t('myTasks.colTime')" width="150">
            <template #default="{ row }">
              <span class="inline-meta"><el-icon aria-hidden="true"><Clock /></el-icon>{{ localizeDeadline(row.task.deadline) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('myTasks.colReward')" width="110">
            <template #default="{ row }">
              <span class="amount">{{ formatMoney(row.task.reward) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('myTasks.colStatus')" width="110">
            <template #default="{ row }">
              <StatusTag :status="row.task.status" />
            </template>
          </el-table-column>
          <el-table-column :label="t('myTasks.colActions')" width="216" fixed="right">
            <template #default="{ row }">
              <div class="row-actions">
                <el-button link type="primary" size="small" :aria-label="t('myTasks.detailAria', { title: row.task.title })" @click="openDetail(row.task)">{{ t('myTasks.actionDetail') }}</el-button>
                <template v-if="row.role === 'accepted' && row.task.status !== '已完成'">
                  <el-button link type="success" size="small" :aria-label="t('myTasks.finishAria', { title: row.task.title })" @click="askFinish(row.task)">{{ t('myTasks.actionFinish') }}</el-button>
                  <el-button link type="danger" size="small" :aria-label="t('myTasks.quitAria', { title: row.task.title })" @click="askQuit(row.task)">{{ t('myTasks.actionQuit') }}</el-button>
                </template>
                <el-button v-else link size="small" :aria-label="t('myTasks.contactAria', { title: row.task.title })" @click="router.push('/messages')">
                  <el-icon aria-hidden="true"><ChatDotRound /></el-icon> {{ t('myTasks.actionContact') }}
                </el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 移动端卡片列表：替代宽表格（桌面端隐藏，不影响原有表格布局） -->
      <div v-if="filteredRows.length" class="mobile-task-list">
        <article v-for="row in filteredRows" :key="row.task.id" class="mobile-task-card">
          <div class="mtc-top">
            <el-tag size="small" effect="plain" :type="row.role === 'published' ? 'primary' : 'success'">
              {{ row.role === 'published' ? t('myTasks.rolePublished') : t('myTasks.roleAccepted') }}
            </el-tag>
            <StatusTag :status="row.task.status" />
          </div>
          <button
            type="button"
            class="task-cell"
            :aria-label="t('myTasks.taskCellAria', { title: row.task.title, id: row.task.id })"
            @click="openDetail(row.task)"
          >
            <strong>{{ row.task.title }}</strong>
            <span>{{ row.task.id }} · {{ enumLabel(row.task.category, 'category') }}</span>
          </button>
          <div class="mtc-meta">
            <span><el-icon aria-hidden="true"><Location /></el-icon><span class="sr-only">{{ t('myTasks.regionSr') }}</span>{{ localizeLocation(row.task.location) }} · {{ row.task.distance }}</span>
            <span><el-icon aria-hidden="true"><Clock /></el-icon>{{ localizeDeadline(row.task.deadline) }}</span>
          </div>
          <LangTags :tags="row.task.langTags" :max="3" show-empty size="xs" :prefix-sr="t('task.languagePrefix')" />
          <div class="mtc-foot">
            <span class="amount">{{ formatMoney(row.task.reward) }}</span>
            <div class="row-actions">
              <el-button link type="primary" :aria-label="t('myTasks.detailAria', { title: row.task.title })" @click="openDetail(row.task)">{{ t('myTasks.actionDetail') }}</el-button>
              <template v-if="row.role === 'accepted' && row.task.status !== '已完成'">
                <el-button link type="success" :aria-label="t('myTasks.finishAria', { title: row.task.title })" @click="askFinish(row.task)">{{ t('myTasks.actionFinish') }}</el-button>
                <el-button link type="danger" :aria-label="t('myTasks.quitAria', { title: row.task.title })" @click="askQuit(row.task)">{{ t('myTasks.actionQuit') }}</el-button>
              </template>
              <el-button v-else link :aria-label="t('myTasks.contactAria', { title: row.task.title })" @click="router.push('/messages')">
                <el-icon aria-hidden="true"><ChatDotRound /></el-icon> {{ t('myTasks.actionContact') }}
              </el-button>
            </div>
          </div>
        </article>
      </div>

      <EmptyState
        v-else
        :title="activeTab === 'published' ? t('myTasks.emptyTitlePublished') : t('myTasks.emptyTitleDefault')"
        :description="t('myTasks.emptyDesc')"
        :icon="Files"
      >
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="router.push('/tasks')">{{ t('myTasks.browseHall') }}</el-button>
        <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="router.push('/publish')">{{ t('action.publish') }}</el-button>
      </EmptyState>
    </section>

    <el-dialog v-model="detailVisible" :title="t('myTasks.detailTitle')" width="560px" class="collage-dialog">
      <div v-if="currentTask" class="detail-body">
        <div class="detail-head">
          <el-tag effect="light">{{ enumLabel(currentTask.category, 'category') }}</el-tag>
          <StatusTag :status="currentTask.urgency" :dot="false" />
          <StatusTag :status="currentTask.status" />
          <span class="detail-id">{{ currentTask.id }}</span>
        </div>
        <h3>{{ currentTask.title }}</h3>
        <p class="detail-desc">{{ currentTask.description }}</p>
        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item :label="t('myTasks.rewardLabel')">{{ formatMoney(currentTask.reward) }}</el-descriptions-item>
          <el-descriptions-item :label="t('myTasks.deadlineLabel')">{{ localizeDeadline(currentTask.deadline) }}</el-descriptions-item>
          <el-descriptions-item :label="t('myTasks.regionLabel')">{{ localizeLocation(currentTask.location) }}</el-descriptions-item>
          <el-descriptions-item :label="t('myTasks.distanceLabel')">{{ currentTask.distance }}</el-descriptions-item>
          <el-descriptions-item :label="t('myTasks.publisherLabel')">{{ localizePerson(currentTask.publisher) }}</el-descriptions-item>
          <el-descriptions-item :label="t('myTasks.createdLabel')">{{ currentTask.createdAt }}</el-descriptions-item>
          <el-descriptions-item :label="t('myTasks.languageLabel')" :span="2">
            <LangTags :tags="currentTask.langTags" :max="5" show-empty :prefix-sr="t('task.languagePrefix')" />
          </el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <div class="detail-footer">
          <el-button :aria-label="t('myTasks.closeAria')" @click="detailVisible = false">{{ t('common.close') }}</el-button>
          <el-button type="primary" plain :aria-label="t('myTasks.contactAriaOther', { title: currentTask?.title || '' })" @click="router.push('/messages')">
            <el-icon aria-hidden="true"><ChatDotRound /></el-icon> {{ t('myTasks.contactOther') }}
          </el-button>
        </div>
      </template>
    </el-dialog>

    <ConfirmDialog
      v-model="dialogVisible"
      :title="dialogTitle"
      :message="dialogMessage"
      :type="dialogType"
      :confirm-text="dialogType === 'danger' ? t('myTasks.confirmQuit') : t('myTasks.confirmFinish')"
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
  font-size: 11px;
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
/* 任务名改为原生 button：整格可点、键盘可达、焦点环覆盖整格 */
.task-cell {
  display: grid;
  gap: 4px;
  width: 100%;
  min-height: 44px;
  padding: 4px 6px;
  border: 0;
  border-radius: 8px;
  background: none;
  text-align: left;
  font: inherit;
  cursor: pointer;
}
.task-cell strong { color: var(--color-text-primary); font-size: var(--text-base); font-weight: var(--weight-medium); }
.task-cell:hover strong { color: var(--color-primary-dark); }
.task-cell span { color: var(--color-text-placeholder); font-size: 11px; }
.inline-meta { display: grid; gap: 2px; color: var(--color-text-secondary); font-size: var(--text-xs); }
.inline-meta span { display: inline-flex; align-items: center; gap: 4px; }
.inline-meta small { color: var(--color-text-placeholder); font-size: 11px; }
.amount { color: var(--color-primary-dark); font-family: var(--font-data); font-size: var(--text-base); font-weight: 800; }
.row-actions { display: flex; align-items: center; gap: 2px; }

.detail-head { display: flex; align-items: center; gap: 7px; }
.detail-id { margin-left: auto; color: var(--color-text-placeholder); font-size: 11px; }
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
.mobile-task-list { display: none; }
@media (max-width: 768px) {
  .table-card { padding: 4px 10px 14px; }
  .tabs-row { gap: 7px; }
  .tab-chip { padding: 8px 11px; }
  .table-wrap { display: none; }
  .mobile-task-list {
    display: grid;
    gap: 12px;
    padding-top: 10px;
  }
  .mobile-task-card {
    display: flex;
    flex-direction: column;
    gap: 9px;
    min-width: 0;
    padding: 13px 12px;
    border: 1.5px solid #e3d2b4;
    border-radius: 14px;
    background: #fffdf7;
    box-shadow: var(--shadow-sm);
    overflow-wrap: anywhere;
  }
  .mtc-top {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 6px;
  }
  .mobile-task-card .task-cell { padding: 2px 0; text-align: left; }
  .mobile-task-card .task-cell strong { font-size: var(--text-md); line-height: 1.45; }
  .mtc-meta {
    display: grid;
    gap: 5px;
    color: var(--color-text-muted);
    font-size: var(--text-xs);
    line-height: 1.5;
  }
  .mtc-meta span { display: flex; align-items: flex-start; gap: 5px; min-width: 0; }
  .mtc-meta .el-icon { margin-top: 2px; flex-shrink: 0; }
  .mtc-foot {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 8px;
    padding-top: 9px;
    border-top: 1px solid var(--color-border-soft);
  }
  .mtc-foot .amount { font-size: var(--text-md); }
  .mtc-foot .row-actions { flex-wrap: wrap; gap: 2px 4px; justify-content: flex-end; }
  .mtc-foot .row-actions .el-button { margin-left: 0; min-height: 44px; padding: 8px 6px; }
  .detail-head { flex-wrap: wrap; gap: 6px; }
  .detail-id { margin-left: 0; width: 100%; }
  .detail-body h3 { font-size: 17px; line-height: 1.45; overflow-wrap: anywhere; }
  .detail-desc { overflow-wrap: anywhere; }
  .detail-footer .el-button { margin-left: 0; }
}
</style>
