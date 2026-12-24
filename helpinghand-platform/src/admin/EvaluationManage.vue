<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
import { localizePerson } from '../i18n/data'
import {
  Search, Refresh, Star, ChatDotRound, CircleCheck, Warning,
  View, Download
} from '@element-plus/icons-vue'
import PageHeader from '../components/common/PageHeader.vue'
import StatisticCard from '../components/common/StatisticCard.vue'
import EmptyState from '../components/common/EmptyState.vue'
import type { AdminEvaluation } from '../mock/admin'
import { fetchEvaluations, verifyEvaluation } from '../api/admin'
import type { StatItem } from '../types/common'
import { exportCsv } from '../utils/csv'

const { t } = useI18n()

/** 星级筛选值用「档位码」而不是展示文案，切换语言不影响筛选逻辑 */
type RatingBucket = 'all' | 'five' | 'four' | 'low'
const keyword = ref('')
const ratingBucket = ref<RatingBucket>('all')
const currentPage = ref(1)
const pageSize = 6

const evaluations = ref<AdminEvaluation[]>([])

const detailVisible = ref(false)
const currentEvaluation = ref<AdminEvaluation | null>(null)
const verifying = ref(false)

const ratingOptions = computed(() => [
  { value: 'all' as RatingBucket, label: t('adminEval.filterAllRating') },
  { value: 'five' as RatingBucket, label: t('adminEval.filterRating5') },
  { value: 'four' as RatingBucket, label: t('adminEval.filterRating4') },
  { value: 'low' as RatingBucket, label: t('adminEval.filterRatingLow') }
])

const stats = computed<StatItem[]>(() => {
  const total = evaluations.value.length
  const avg = total
    ? (evaluations.value.reduce((sum, item) => sum + item.rating, 0) / total).toFixed(1)
    : '0.0'
  const good = evaluations.value.filter((item) => item.rating >= 4).length
  const rate = total ? ((good / total) * 100).toFixed(1) : '0.0'
  const pendingVerify = evaluations.value.filter((item) => item.verified !== 1).length
  return [
    { label: t('adminEval.statTotal'), value: total, icon: ChatDotRound, color: '#2563EB', bg: '#EFF6FF', hint: t('adminEval.statTotalHint') },
    { label: t('adminEval.statAvg'), value: avg, suffix: t('adminEval.unitStar'), icon: Star, color: '#F59E0B', bg: '#FFFBEB', hint: t('adminEval.statAvgHint') },
    { label: t('adminEval.statGood'), value: rate, suffix: '%', icon: CircleCheck, color: '#10B981', bg: '#ECFDF5', hint: t('adminEval.statGoodHint') },
    { label: t('adminEval.statPending'), value: pendingVerify, icon: Warning, color: '#EF4444', bg: '#FEF2F2', hint: t('adminEval.statPendingHint') }
  ]
})

const filteredEvaluations = computed(() => {
  const key = keyword.value.trim().toLowerCase()
  return evaluations.value.filter((item) => {
    const matchKeyword = !key
      || item.id.toLowerCase().includes(key)
      || item.taskTitle.toLowerCase().includes(key)
      || item.reviewer.includes(key)
      || item.reviewee.includes(key)
      || item.content.includes(key)
    let matchRating = true
    if (ratingBucket.value === 'five') matchRating = item.rating === 5
    else if (ratingBucket.value === 'four') matchRating = item.rating === 4
    else if (ratingBucket.value === 'low') matchRating = item.rating <= 3
    return matchKeyword && matchRating
  })
})

const pagedEvaluations = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredEvaluations.value.slice(start, start + pageSize)
})

function resetFilters() {
  keyword.value = ''
  ratingBucket.value = 'all'
  currentPage.value = 1
}

function openDetail(evaluation: AdminEvaluation) {
  currentEvaluation.value = evaluation
  detailVisible.value = true
}

// 导出当前筛选结果为真实 CSV 文件
function exportEvaluations() {
  exportCsv(
    t('adminEval.csvFileName', { ts: Date.now() }),
    tList<string>('adminEval.csvHeaders'),
    filteredEvaluations.value.map((item) => [
      item.id,
      item.taskTitle,
      item.reviewer,
      item.reviewee,
      item.rating,
      item.content,
      item.date
    ])
  )
  ElMessage.success(t('adminEval.toastExported', { n: filteredEvaluations.value.length }))
}

// 核验评价：真实写入 user_evaluation.verified
async function verifyCurrent() {
  if (!currentEvaluation.value || verifying.value) return
  verifying.value = true
  try {
    const updated = await verifyEvaluation(currentEvaluation.value.id)
    currentEvaluation.value.verified = updated.verified ?? 1
    const target = evaluations.value.find((item) => item.id === updated.id)
    if (target) target.verified = 1
    ElMessage.success(t('adminEval.toastVerified'))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminEval.toastVerifyFail'))
  } finally {
    verifying.value = false
  }
}

onMounted(async () => {
  try {
    evaluations.value = await fetchEvaluations()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminEval.toastLoadFail'))
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('adminEval.title')"
      :description="t('adminEval.desc')"
      :breadcrumb="[{ label: t('adminDashboard.breadcrumbAdmin'), to: '/admin/dashboard' }, { label: t('adminEval.title') }]"
    >
      <template #actions>
        <el-button @click="resetFilters"><el-icon><Refresh /></el-icon> {{ t('adminEval.reset') }}</el-button>
        <el-button type="primary" @click="exportEvaluations">
          <el-icon><Download /></el-icon> {{ t('adminEval.exportEval') }}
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

    <section class="filter-bar">
      <el-input v-model="keyword" class="search-input" clearable :placeholder="t('adminEval.searchPlaceholder')" :aria-label="t('adminEval.searchPlaceholder')" :prefix-icon="Search" />
      <el-select v-model="ratingBucket" class="select" :aria-label="t('adminEval.filterAllRating')">
        <el-option v-for="item in ratingOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">{{ t('adminEval.filterResult', { n: filteredEvaluations.length }) }}</span>
    </section>

    <section class="evaluation-grid">
      <article v-for="item in pagedEvaluations" :key="item.id" class="evaluation-card">
        <header class="eval-head">
          <div class="eval-person">
            <el-avatar :size="34" class="avatar-soft">{{ item.reviewer.slice(0, 1) }}</el-avatar>
            <div>
              <strong>{{ localizePerson(item.reviewer) }}<span>{{ t('adminEval.reviewedPrefix') }}</span>{{ localizePerson(item.reviewee) }}</strong>
              <p>{{ item.id }} · {{ item.date }}</p>
            </div>
          </div>
          <el-rate :model-value="item.rating" disabled size="small" />
        </header>

        <p class="eval-content">{{ item.content }}</p>

        <footer class="eval-foot">
          <span class="eval-task">{{ t('adminEval.taskPrefix') }}{{ item.taskTitle }}</span>
          <el-tag v-if="item.verified === 1" type="success" size="small" effect="plain">{{ t('adminEval.verified') }}</el-tag>
          <el-button link type="primary" size="small" @click="openDetail(item)">
            <el-icon><View /></el-icon>{{ t('adminEval.actionDetail') }}
          </el-button>
        </footer>
      </article>

      <EmptyState
        v-if="!pagedEvaluations.length"
        class="eval-empty"
        :title="t('adminEval.emptyTitle')"
        :description="t('adminEval.emptyDesc')"
        :icon="ChatDotRound"
      >
        <el-button type="primary" plain @click="resetFilters">{{ t('adminEval.resetFilter') }}</el-button>
      </EmptyState>
    </section>

    <div v-if="filteredEvaluations.length > pageSize" class="pager-wrap">
      <el-pagination
        v-model:current-page="currentPage"
        :page-size="pageSize"
        :total="filteredEvaluations.length"
        layout="total, prev, pager, next"
        background
      />
    </div>

    <el-dialog v-model="detailVisible" :title="t('adminEval.detailTitle')" width="520px">
      <div v-if="currentEvaluation" class="detail-body">
        <div class="detail-stars">
          <el-rate :model-value="currentEvaluation.rating" disabled />
          <span>{{ currentEvaluation.rating }}.0{{ t('unit.score') }}</span>
        </div>
        <p class="detail-content">“{{ currentEvaluation.content }}”</p>
        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item :label="t('adminEval.labelReviewer')">{{ currentEvaluation.reviewer }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminEval.labelReviewee')">{{ currentEvaluation.reviewee }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminEval.labelTask')" :span="2">{{ currentEvaluation.taskTitle }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminEval.labelId')">{{ currentEvaluation.id }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminEval.labelDate')">{{ currentEvaluation.date }}</el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">{{ t('adminEval.close') }}</el-button>
        <el-button
          type="primary"
          plain
          :loading="verifying"
          :disabled="currentEvaluation?.verified === 1"
          @click="verifyCurrent"
        >
          {{ currentEvaluation?.verified === 1 ? t('adminEval.verified') : t('adminEval.markVerified') }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.stats-4 { grid-template-columns: repeat(4, 1fr); }
.search-input { width: 330px; }
.select { width: 140px; }
.filter-result { color: var(--color-text-muted); font-size: var(--text-xs); }

.evaluation-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 16px; }

.evaluation-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 18px 20px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: #fff;
  transition: border-color var(--transition-base), box-shadow var(--transition-base);
}
.evaluation-card:hover { border-color: var(--color-primary-soft-2); box-shadow: var(--shadow-sm); }
.eval-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
.eval-person { display: flex; align-items: center; gap: 10px; }
.eval-person strong {
  display: flex;
  align-items: center;
  gap: 5px;
  color: var(--color-text-primary);
  font-size: var(--text-base);
  font-weight: var(--weight-semibold);
}
.eval-person strong span { color: var(--color-text-placeholder); font-size: 10px; font-weight: 400; }
.eval-person p { margin: 3px 0 0; color: var(--color-text-placeholder); font-family: var(--font-number); font-size: 10px; }
.eval-content {
  margin: 0;
  padding: 12px 14px;
  border-radius: var(--radius-md);
  background: var(--color-bg-subtle);
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
  line-height: 1.8;
}
.eval-foot { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.eval-task {
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: 10px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.eval-empty { grid-column: span 2; }
.pager-wrap { display: flex; justify-content: flex-end; }

.detail-stars { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.detail-stars span { color: var(--color-warning); font-family: var(--font-number); font-size: var(--text-sm); font-weight: 700; }
.detail-content {
  margin: 0 0 14px;
  padding: 14px 16px;
  border-left: 3px solid var(--color-primary-light);
  border-radius: var(--radius-sm);
  background: var(--color-primary-soft);
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
  line-height: 1.9;
}

@media (max-width: 1180px) {
  .stats-4 { grid-template-columns: repeat(2, 1fr); }
  .evaluation-grid { grid-template-columns: 1fr; }
  .eval-empty { grid-column: span 1; }
  .search-input { width: 100%; }
  .select { flex: 1; }
}
@media (max-width: 900px) {
  .stats-4 { grid-template-columns: 1fr; }
}
</style>
