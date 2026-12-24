<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
import {
  Search, Refresh, Connection, User, CircleCheck, Loading,
  View, Promotion, Download, Star
} from '@element-plus/icons-vue'
import PageHeader from '../components/common/PageHeader.vue'
import StatisticCard from '../components/common/StatisticCard.vue'
import StatusTag from '../components/common/StatusTag.vue'
import EmptyState from '../components/common/EmptyState.vue'
import MatchScore from '../components/common/MatchScore.vue'
import type { AdminMatchRecord } from '../mock/admin'
import { fetchMatches, fetchConfig } from '../api/admin'
import { runMatch } from '../api/match'
import type { StatItem } from '../types/common'
import { exportCsv } from '../utils/csv'
import { enumLabel } from '../i18n/enums'
import { localizePerson } from '../i18n/data'

const { t } = useI18n()

const ALL = '全部'
const keyword = ref('')
const resultFilter = ref(ALL)
const currentPage = ref(1)
const pageSize = 7

const records = ref<AdminMatchRecord[]>([])

const detailVisible = ref(false)
const currentRecord = ref<AdminMatchRecord | null>(null)

const resultValues = [ALL, '已匹配', '匹配中', '已关闭']
const resultOptions = computed(() => resultValues.map((value) => ({
  value,
  label: value === ALL ? t('adminMatch.filterAllResults') : enumLabel(value, 'matchState')
})))

const stats = computed<StatItem[]>(() => {
  const matched = records.value.filter((item) => item.result === '已匹配')
  const avg = records.value.length
    ? Math.round(records.value.reduce((sum, item) => sum + item.bestScore, 0) / records.value.length)
    : 0
  const candidates = records.value.reduce((sum, item) => sum + item.candidates, 0)
  const best = records.value.length ? Math.max(...records.value.map((item) => item.bestScore)) : 0
  return [
    { label: t('adminMatch.statCandidates'), value: candidates, icon: User, color: '#2563EB', bg: '#EFF6FF', hint: t('adminMatch.statCandidatesHint') },
    { label: t('adminMatch.statRecords'), value: records.value.length, icon: Promotion, color: '#0D9488', bg: '#F0FDFA', hint: t('adminMatch.statRecordsHint') },
    { label: t('adminMatch.statAvg'), value: avg, suffix: t('adminMatch.unitScore'), icon: Star, color: '#7C3AED', bg: '#F5F3FF', hint: t('adminMatch.statAvgHint', { best, n: matched.length }) },
    { label: t('adminMatch.statMatched'), value: matched.length, icon: CircleCheck, color: '#10B981', bg: '#ECFDF5', hint: t('adminMatch.statMatchedHint') }
  ]
})

const filteredRecords = computed(() => {
  const key = keyword.value.trim().toLowerCase()
  return records.value.filter((item) => {
    const matchKeyword = !key
      || item.id.toLowerCase().includes(key)
      || item.taskTitle.toLowerCase().includes(key)
      || item.category.includes(key)
      || item.recommended.some((user) => user.name.includes(key))
    const matchResult = resultFilter.value === ALL || item.result === resultFilter.value
    return matchKeyword && matchResult
  })
})

const pagedRecords = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredRecords.value.slice(start, start + pageSize)
})

const candidateTotal = computed(() => records.value.reduce((sum, item) => sum + item.candidates, 0))
// 首选推荐 = 最高匹配分达到 88 分的记录；覆盖任务 = 去重后的任务标题数
const firstPickRate = computed(() => {
  if (!records.value.length) return 0
  const hit = records.value.filter((item) => item.bestScore >= 88).length
  return Math.round((hit / records.value.length) * 100)
})
const coveredTasks = computed(() => new Set(records.value.map((item) => item.taskTitle)).size)

// 导出当前筛选结果为真实 CSV 文件
function exportMatches() {
  exportCsv(
    t('adminMatch.csvFileName', { ts: Date.now() }),
    tList<string>('adminMatch.csvHeaders'),
    filteredRecords.value.map((item) => [
      item.id,
      item.taskTitle,
      enumLabel(item.category, 'category'),
      item.candidates,
      item.bestScore,
      enumLabel(item.result, 'matchState'),
      localizePerson(item.recommended[0]?.name),
      item.createdAt
    ])
  )
  ElMessage.success(t('adminMatch.toastExported', { n: filteredRecords.value.length }))
}

function resetFilters() {
  keyword.value = ''
  resultFilter.value = ALL
  currentPage.value = 1
}

function openDetail(record: AdminMatchRecord) {
  currentRecord.value = record
  detailVisible.value = true
}

async function rematch(record: AdminMatchRecord) {
  const taskId = (record as unknown as { taskId?: string }).taskId
  if (!taskId) {
    ElMessage.warning(t('adminMatch.toastNoTaskId'))
    return
  }
  try {
    await runMatch(taskId, 3)
    ElMessage.success(t('adminMatch.toastRematched', { title: record.taskTitle }))
    records.value = await fetchMatches()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminMatch.toastRematchFail'))
  }
}

function rematchCurrent() {
  detailVisible.value = false
  if (currentRecord.value) rematch(currentRecord.value)
}

/** 模拟距离评分：距离越近得分越高 */
function distanceScore(distance: string) {
  const km = Number.parseFloat(distance) || 0
  return Math.max(30, Math.round(100 - km * 14))
}

const facetLabels = computed(() => ({
  overall: t('adminMatch.facetOverall'),
  distance: t('adminMatch.facetDistance'),
  skill: t('adminMatch.facetSkill'),
  credit: t('adminMatch.facetCredit')
}))

onMounted(async () => {
  try {
    records.value = await fetchMatches()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminMatch.toastLoadFail'))
  }
})

// 读取「系统设置」里真正生效的权重，确认算法参数与配置一致
async function syncParams() {
  try {
    const config = await fetchConfig()
    ElMessage.success(t('adminMatch.toastWeights', {
      distance: config.weightDistance,
      skill: config.weightSkill,
      rating: config.weightRating,
      completed: config.weightCompleted,
      idle: config.weightIdle
    }))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminMatch.toastConfigFail'))
  }
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('adminMatch.title')"
      :description="t('adminMatch.desc')"
      :breadcrumb="[{ label: t('adminDashboard.breadcrumbAdmin'), to: '/admin/dashboard' }, { label: t('adminMatch.title') }]"
    >
      <template #actions>
        <el-button @click="resetFilters"><el-icon><Refresh /></el-icon> {{ t('adminMatch.reset') }}</el-button>
        <el-button type="primary" @click="syncParams">
          <el-icon><Connection /></el-icon> {{ t('adminMatch.viewWeights') }}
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
        :change="item.change"
        :hint="item.hint"
      />
    </section>

    <section class="match-overview">
      <div class="overview-main">
        <h3>{{ t('adminMatch.overviewTitle') }}</h3>
        <p>{{ t('adminMatch.overviewDesc') }}</p>
        <div class="overview-metrics">
          <div><span>{{ t('adminMatch.metricPool') }}</span><strong>{{ candidateTotal }}</strong><small>{{ t('unit.people') }}</small></div>
          <div><span>{{ t('adminMatch.metricFirstPick') }}</span><strong>{{ firstPickRate }}</strong><small>%</small></div>
          <div><span>{{ t('adminMatch.metricCovered') }}</span><strong>{{ coveredTasks }}</strong><small>{{ t('unit.items') }}</small></div>
        </div>
      </div>
      <div class="overview-bars">
        <div class="bar-row">
          <span>{{ t('adminMatch.barDistance') }}</span>
          <i><b style="width: 35%"></b></i>
          <em>35%</em>
        </div>
        <div class="bar-row">
          <span>{{ t('adminMatch.barSkill') }}</span>
          <i><b style="width: 30%"></b></i>
          <em>30%</em>
        </div>
        <div class="bar-row">
          <span>{{ t('adminMatch.barRating') }}</span>
          <i><b style="width: 15%"></b></i>
          <em>15%</em>
        </div>
        <div class="bar-row">
          <span>{{ t('adminMatch.barCompletion') }}</span>
          <i><b style="width: 20%"></b></i>
          <em>10%+10%</em>
        </div>
      </div>
    </section>

    <section class="filter-bar">
      <el-input v-model="keyword" class="search-input" clearable :placeholder="t('adminMatch.searchPlaceholder')" :aria-label="t('adminMatch.searchPlaceholder')" :prefix-icon="Search" />
      <el-select v-model="resultFilter" class="select" :aria-label="t('adminMatch.filterAllResults')">
        <el-option v-for="item in resultOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">{{ t('adminMatch.filterResult', { n: filteredRecords.length }) }}</span>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>{{ t('adminMatch.listTitle') }}<span>{{ t('adminMatch.listDesc') }}</span></h3>
        <el-button text type="primary" @click="exportMatches">
          <el-icon><Download /></el-icon> {{ t('adminMatch.exportRecords') }}
        </el-button>
      </div>

      <el-table v-if="pagedRecords.length" :data="pagedRecords" style="width: 100%">
        <el-table-column prop="id" :label="t('adminMatch.colId')" width="150" class-name="col-nowrap" />
        <el-table-column :label="t('adminMatch.colTask')" min-width="170">
          <template #default="{ row }">
            <div class="task-cell">
              <span class="task-title">{{ row.taskTitle }}</span>
              <el-tag size="small" effect="plain">{{ enumLabel(row.category, 'category') }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="candidates" :label="t('adminMatch.colCandidates')" width="84">
          <template #default="{ row }">
            <span class="candidate-count"><el-icon><User /></el-icon>{{ row.candidates }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('adminMatch.colRecommended')" min-width="164">
          <template #default="{ row }">
            <div class="avatar-stack">
              <el-avatar v-for="user in row.recommended.slice(0, 3)" :key="user.name" :size="26" class="avatar-soft">{{ user.avatar }}</el-avatar>
              <span class="avatar-more">{{ localizePerson(row.recommended[0]?.name) }}{{ row.recommended.length > 1 ? t('adminMatch.moreUsers') : '' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('adminMatch.colScore')" width="132">
          <template #default="{ row }">
            <div class="score-cell">
              <span>{{ row.bestScore }}{{ t('adminMatch.unitScore') }}</span>
              <i><b :style="{ width: `${row.bestScore}%` }"></b></i>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('adminMatch.colResult')" width="104">
          <template #default="{ row }">
            <StatusTag :status="row.result" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" :label="t('adminMatch.colTime')" width="100" />
        <el-table-column :label="t('adminMatch.colActions')" width="146" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">
              <el-icon><View /></el-icon>{{ t('adminMatch.actionDetail') }}
            </el-button>
            <el-button link type="warning" size="small" @click="rematch(row)">
              <el-icon><Loading /></el-icon>{{ t('adminMatch.actionRematch') }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-else
        :title="t('adminMatch.emptyTitle')"
        :description="t('adminMatch.emptyDesc')"
        :icon="Connection"
      >
        <el-button type="primary" plain @click="resetFilters">{{ t('adminMatch.resetFilter') }}</el-button>
      </EmptyState>

      <el-pagination
        v-if="filteredRecords.length > pageSize"
        v-model:current-page="currentPage"
        :page-size="pageSize"
        :total="filteredRecords.length"
        layout="total, prev, pager, next"
        background
      />
    </section>

    <el-dialog v-model="detailVisible" :title="t('adminMatch.detailTitle')" width="680px">
      <div v-if="currentRecord" class="detail-body">
        <div class="detail-head">
          <div>
            <h3>{{ currentRecord.taskTitle }}</h3>
            <p>{{ currentRecord.id }} · {{ enumLabel(currentRecord.category, 'category') }} · {{ currentRecord.createdAt }}</p>
          </div>
          <StatusTag :status="currentRecord.result" />
        </div>

        <div class="detail-summary">
          <div><span>{{ t('adminMatch.labelCandidates') }}</span><strong>{{ currentRecord.candidates }}{{ t('adminMatch.unitPerson') }}</strong></div>
          <div><span>{{ t('adminMatch.labelBest') }}</span><strong>{{ currentRecord.bestScore }}{{ t('adminMatch.unitScore') }}</strong></div>
          <div><span>{{ t('adminMatch.labelRecommended') }}</span><strong>{{ currentRecord.recommended.length }}{{ t('adminMatch.unitPerson') }}</strong></div>
        </div>

        <h4 class="detail-sub">{{ t('adminMatch.detailSub') }}</h4>
        <ul class="candidate-list">
          <li v-for="(user, index) in currentRecord.recommended" :key="user.name">
            <span class="rank" :class="{ first: index === 0 }">{{ index + 1 }}</span>
            <el-avatar :size="34" class="avatar-soft">{{ user.avatar }}</el-avatar>
            <div class="candidate-info">
              <strong>{{ localizePerson(user.name) }}<el-tag v-if="index === 0" size="small" type="success" effect="light">{{ t('adminMatch.firstPick') }}</el-tag></strong>
              <span>{{ t('adminMatch.candidateMeta', { distance: user.distance, skill: user.skillScore, credit: user.creditScore }) }}</span>
            </div>
            <div class="candidate-score">
              <MatchScore
                :score="user.score"
                :label="facetLabels.overall"
                :facets="[
                  { label: facetLabels.distance, value: distanceScore(user.distance) },
                  { label: facetLabels.skill, value: user.skillScore },
                  { label: facetLabels.credit, value: user.creditScore }
                ]"
              />
            </div>
          </li>
        </ul>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">{{ t('adminMatch.close') }}</el-button>
        <el-button type="primary" plain @click="rematchCurrent">
          {{ t('adminMatch.rematch') }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.stats-4 { grid-template-columns: repeat(4, 1fr); }
.search-input { width: 320px; }
.select { width: 150px; }
.filter-result { color: var(--color-text-muted); font-size: var(--text-xs); }

.match-overview {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 24px;
  padding: 20px 24px;
  border: 1px solid var(--color-primary-soft-2);
  border-radius: var(--radius-lg);
  background: linear-gradient(120deg, #f5f9ff, #ffffff 62%);
}
.overview-main h3 { margin: 0 0 6px; color: var(--color-text-primary); font-size: var(--text-md); }
.overview-main p { margin: 0; max-width: 560px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.8; }
.overview-metrics { display: flex; gap: 28px; margin-top: 14px; }
.overview-metrics div { display: flex; align-items: baseline; gap: 4px; }
.overview-metrics span { display: block; margin-right: 6px; color: var(--color-text-muted); font-size: 10px; }
.overview-metrics strong { color: var(--color-primary); font-family: var(--font-number); font-size: var(--text-lg); font-weight: 800; }
.overview-metrics small { color: var(--color-text-muted); font-size: 10px; }

.overview-bars { display: grid; gap: 10px; align-content: center; }
.bar-row { display: grid; grid-template-columns: 60px 1fr 38px; align-items: center; gap: 10px; }
.bar-row span { color: var(--color-text-secondary); font-size: 10px; }
.bar-row i { display: block; height: 6px; overflow: hidden; border-radius: var(--radius-pill); background: #e6eefc; }
.bar-row b { display: block; height: 100%; border-radius: var(--radius-pill); background: linear-gradient(90deg, #93c5fd, var(--color-primary)); }
.bar-row em { color: var(--color-text-secondary); font-family: var(--font-number); font-size: 10px; font-style: normal; text-align: right; }

.task-cell { display: flex; align-items: center; gap: 6px; }
.task-title { color: var(--color-text-primary); font-size: var(--text-base); }
.candidate-count { display: inline-flex; align-items: center; gap: 4px; color: var(--color-text-secondary); font-family: var(--font-number); }
.avatar-stack { display: flex; align-items: center; gap: 4px; flex-wrap: nowrap; min-width: 0; }
.avatar-stack .el-avatar { border: 1.5px solid #fff; flex: none; }
.avatar-more { margin-left: 4px; color: var(--color-text-muted); font-size: 10px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.col-nowrap .cell { white-space: nowrap; }

.score-cell { display: grid; gap: 4px; }
.score-cell span { color: var(--color-text-primary); font-family: var(--font-number); font-size: 10px; font-weight: 600; }
.score-cell i { display: block; height: 5px; overflow: hidden; border-radius: var(--radius-pill); background: var(--color-bg-hover); }
.score-cell b { display: block; height: 100%; border-radius: var(--radius-pill); background: linear-gradient(90deg, #93c5fd, var(--color-primary)); }

.detail-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
.detail-head h3 { margin: 0 0 5px; color: var(--color-text-primary); font-size: var(--text-md); }
.detail-head p { margin: 0; color: var(--color-text-muted); font-size: var(--text-xs); }
.detail-summary { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; margin: 16px 0; }
.detail-summary div { display: grid; gap: 4px; padding: 12px 14px; border-radius: var(--radius-md); background: var(--color-primary-soft); }
.detail-summary span { color: var(--color-text-muted); font-size: 10px; }
.detail-summary strong { color: var(--color-text-primary); font-family: var(--font-number); font-size: var(--text-base); }
.detail-sub { margin: 0 0 10px; color: var(--color-text-secondary); font-size: var(--text-xs); font-weight: var(--weight-semibold); }

.candidate-list { display: grid; gap: 10px; margin: 0; padding: 0; list-style: none; }
.candidate-list li {
  display: grid;
  grid-template-columns: 24px 34px 1fr 180px;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
}
.candidate-list li:first-child { border-color: #bbf7d0; background: #f6fffa; }
.rank {
  width: 22px;
  height: 22px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: var(--color-bg-hover);
  color: var(--color-text-muted);
  font-family: var(--font-number);
  font-size: 10px;
  font-weight: 700;
}
.rank.first { background: var(--color-success); color: #fff; }
.candidate-info { display: grid; gap: 3px; }
.candidate-info strong { display: flex; align-items: center; gap: 6px; color: var(--color-text-primary); font-size: var(--text-base); }
.candidate-info span { color: var(--color-text-muted); font-size: 10px; }
.candidate-score :deep(.score-label) { display: none; }
.candidate-score :deep(.score-value) { font-size: var(--text-base); }

@media (max-width: 1180px) {
  .stats-4 { grid-template-columns: repeat(2, 1fr); }
  .match-overview { grid-template-columns: 1fr; }
  .search-input { width: 100%; }
  .select { flex: 1; }
}
@media (max-width: 900px) {
  .stats-4 { grid-template-columns: 1fr; }
  .detail-summary { grid-template-columns: 1fr; }
  .candidate-list li { grid-template-columns: 24px 34px 1fr; }
  .candidate-score { grid-column: span 3; }
}
</style>

