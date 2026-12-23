<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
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

const keyword = ref('')
const ratingFilter = ref('全部')
const currentPage = ref(1)
const pageSize = 6

const evaluations = ref<AdminEvaluation[]>([])

const detailVisible = ref(false)
const currentEvaluation = ref<AdminEvaluation | null>(null)

const ratingOptions = ['全部', '5 星', '4 星', '3 星及以下']

const stats = computed<StatItem[]>(() => {
  const total = evaluations.value.length
  const avg = total
    ? (evaluations.value.reduce((sum, item) => sum + item.rating, 0) / total).toFixed(1)
    : '0.0'
  const good = evaluations.value.filter((item) => item.rating >= 4).length
  const rate = total ? ((good / total) * 100).toFixed(1) : '0.0'
  const pendingVerify = evaluations.value.filter((item) => item.verified !== 1).length
  return [
    { label: '评价总量', value: total, icon: ChatDotRound, color: '#2563EB', bg: '#EFF6FF', hint: '来自数据库 user_evaluation' },
    { label: '平均星级', value: avg, suffix: ' 星', icon: Star, color: '#F59E0B', bg: '#FFFBEB', hint: '仅统计已完成任务' },
    { label: '好评率', value: rate, suffix: '%', icon: CircleCheck, color: '#10B981', bg: '#ECFDF5', hint: '4 星及以上评价占比' },
    { label: '待核验评价', value: pendingVerify, icon: Warning, color: '#EF4444', bg: '#FEF2F2', hint: '尚未人工核验，可点详情核验' }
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
    if (ratingFilter.value === '5 星') matchRating = item.rating === 5
    else if (ratingFilter.value === '4 星') matchRating = item.rating === 4
    else if (ratingFilter.value === '3 星及以下') matchRating = item.rating <= 3
    return matchKeyword && matchRating
  })
})

const pagedEvaluations = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredEvaluations.value.slice(start, start + pageSize)
})

function resetFilters() {
  keyword.value = ''
  ratingFilter.value = '全部'
  currentPage.value = 1
}

function openDetail(evaluation: AdminEvaluation) {
  currentEvaluation.value = evaluation
  detailVisible.value = true
}

// 导出当前筛选结果为真实 CSV 文件
function exportEvaluations() {
  exportCsv(
    `评价列表_${Date.now()}.csv`,
    ['评价编号', '任务标题', '评价人', '被评价人', '评分', '评价内容', '评价时间'],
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
  ElMessage.success(`已导出 ${filteredEvaluations.value.length} 条评价数据`)
}

// 核验评价：真实写入 user_evaluation.verified
const verifying = ref(false)

async function verifyCurrent() {
  if (!currentEvaluation.value || verifying.value) return
  verifying.value = true
  try {
    const updated = await verifyEvaluation(currentEvaluation.value.id)
    currentEvaluation.value.verified = updated.verified ?? 1
    const target = evaluations.value.find((item) => item.id === updated.id)
    if (target) target.verified = 1
    ElMessage.success('该评价已核验并记录')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '核验失败')
  } finally {
    verifying.value = false
  }
}

onMounted(async () => {
  try {
    evaluations.value = await fetchEvaluations()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '评价列表加载失败')
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="评价管理"
      description="汇总互助完成后的双向评价，监控服务质量与评价争议。"
      :breadcrumb="[{ label: '管理端', to: '/admin/dashboard' }, { label: '评价管理' }]"
    >
      <template #actions>
        <el-button @click="resetFilters"><el-icon><Refresh /></el-icon> 重置</el-button>
        <el-button type="primary" @click="exportEvaluations">
          <el-icon><Download /></el-icon> 导出评价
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
      <el-input v-model="keyword" class="search-input" clearable placeholder="搜索评价编号、任务、评价人或被评价人" :prefix-icon="Search" />
      <el-select v-model="ratingFilter" class="select">
        <el-option v-for="item in ratingOptions" :key="item" :label="item === '全部' ? '全部星级' : item" :value="item" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">共 {{ filteredEvaluations.length }} 条评价</span>
    </section>

    <section class="evaluation-grid">
      <article v-for="item in pagedEvaluations" :key="item.id" class="evaluation-card">
        <header class="eval-head">
          <div class="eval-person">
            <el-avatar :size="34" class="avatar-soft">{{ item.reviewer.slice(0, 1) }}</el-avatar>
            <div>
              <strong>{{ item.reviewer }}<span>评价了</span>{{ item.reviewee }}</strong>
              <p>{{ item.id }} · {{ item.date }}</p>
            </div>
          </div>
          <el-rate :model-value="item.rating" disabled size="small" />
        </header>

        <p class="eval-content">{{ item.content }}</p>

        <footer class="eval-foot">
          <span class="eval-task">关联任务：{{ item.taskTitle }}</span>
          <el-tag v-if="item.verified === 1" type="success" size="small" effect="plain">已核验</el-tag>
          <el-button link type="primary" size="small" @click="openDetail(item)">
            <el-icon><View /></el-icon>详情
          </el-button>
        </footer>
      </article>

      <EmptyState
        v-if="!pagedEvaluations.length"
        class="eval-empty"
        title="没有匹配的评价"
        description="调整关键词或星级筛选后重试。"
        :icon="ChatDotRound"
      >
        <el-button type="primary" plain @click="resetFilters">重置筛选</el-button>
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

    <el-dialog v-model="detailVisible" title="评价详情" width="520px">
      <div v-if="currentEvaluation" class="detail-body">
        <div class="detail-stars">
          <el-rate :model-value="currentEvaluation.rating" disabled />
          <span>{{ currentEvaluation.rating }}.0 分</span>
        </div>
        <p class="detail-content">“{{ currentEvaluation.content }}”</p>
        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item label="评价人">{{ currentEvaluation.reviewer }}</el-descriptions-item>
          <el-descriptions-item label="被评价人">{{ currentEvaluation.reviewee }}</el-descriptions-item>
          <el-descriptions-item label="关联任务" :span="2">{{ currentEvaluation.taskTitle }}</el-descriptions-item>
          <el-descriptions-item label="评价编号">{{ currentEvaluation.id }}</el-descriptions-item>
          <el-descriptions-item label="评价时间">{{ currentEvaluation.date }}</el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button
          type="primary"
          plain
          :loading="verifying"
          :disabled="currentEvaluation?.verified === 1"
          @click="verifyCurrent"
        >
          {{ currentEvaluation?.verified === 1 ? '已核验' : '标记已核验' }}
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
