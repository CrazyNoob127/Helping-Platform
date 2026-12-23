<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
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

const keyword = ref('')
const resultFilter = ref('全部')
const currentPage = ref(1)
const pageSize = 7

const records = ref<AdminMatchRecord[]>([])

const detailVisible = ref(false)
const currentRecord = ref<AdminMatchRecord | null>(null)

const results = ['全部', '已匹配', '匹配中', '已关闭']

const stats = computed<StatItem[]>(() => {
  const matched = records.value.filter((item) => item.result === '已匹配')
  const avg = records.value.length
    ? Math.round(records.value.reduce((sum, item) => sum + item.bestScore, 0) / records.value.length)
    : 0
  const candidates = records.value.reduce((sum, item) => sum + item.candidates, 0)
  const best = records.value.length ? Math.max(...records.value.map((item) => item.bestScore)) : 0
  return [
    { label: '候选用户总量', value: candidates, icon: User, color: '#2563EB', bg: '#EFF6FF', hint: '全部匹配记录的候选规模' },
    { label: '匹配记录总数', value: records.value.length, icon: Promotion, color: '#0D9488', bg: '#F0FDFA', hint: '来自数据库 match_record' },
    { label: '平均匹配得分', value: avg, suffix: ' 分', icon: Star, color: '#7C3AED', bg: '#F5F3FF', hint: `最高 ${best} 分 · ${matched.length} 条已匹配` },
    { label: '匹配成功记录', value: matched.length, icon: CircleCheck, color: '#10B981', bg: '#ECFDF5', hint: '结果为已匹配的记录' }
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
    const matchResult = resultFilter.value === '全部' || item.result === resultFilter.value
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
    `匹配记录_${Date.now()}.csv`,
    ['匹配编号', '匹配任务', '任务分类', '候选人数', '最高分', '匹配结果', '首选推荐', '创建时间'],
    filteredRecords.value.map((item) => [
      item.id,
      item.taskTitle,
      item.category,
      item.candidates,
      item.bestScore,
      item.result,
      item.recommended[0]?.name ?? '',
      item.createdAt
    ])
  )
  ElMessage.success(`已导出 ${filteredRecords.value.length} 条匹配记录`)
}

function resetFilters() {
  keyword.value = ''
  resultFilter.value = '全部'
  currentPage.value = 1
}

function openDetail(record: AdminMatchRecord) {
  currentRecord.value = record
  detailVisible.value = true
}

async function rematch(record: AdminMatchRecord) {
  const taskId = (record as unknown as { taskId?: string }).taskId
  if (!taskId) {
    ElMessage.warning('该记录缺少任务编号，无法重新匹配')
    return
  }
  try {
    await runMatch(taskId, 3)
    ElMessage.success(`已重新发起「${record.taskTitle}」的智能匹配`)
    records.value = await fetchMatches()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '重新匹配失败')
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

onMounted(async () => {
  try {
    records.value = await fetchMatches()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '匹配记录加载失败')
  }
})

// 读取「系统设置」里真正生效的权重，确认算法参数与配置一致
async function syncParams() {
  try {
    const config = await fetchConfig()
    ElMessage.success(
      `当前生效权重：距离 ${config.weightDistance}% · 技能 ${config.weightSkill}% · 评价 ${config.weightRating}% · 完成率 ${config.weightCompleted}% · 空闲 ${config.weightIdle}%`
    )
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '配置读取失败')
  }
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="智能匹配管理"
      description="查看每次智能匹配的候选规模、推荐用户与综合评分，必要时人工干预重排。"
      :breadcrumb="[{ label: '管理端', to: '/admin/dashboard' }, { label: '智能匹配管理' }]"
    >
      <template #actions>
        <el-button @click="resetFilters"><el-icon><Refresh /></el-icon> 重置</el-button>
        <el-button type="primary" @click="syncParams">
          <el-icon><Connection /></el-icon> 查看生效权重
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
        <h3>匹配调度概览</h3>
        <p>平台依据「距离 · 技能 · 信用」三维加权计算匹配得分，得分 ≥ 88 时自动推荐为首选帮助者。</p>
        <div class="overview-metrics">
          <div><span>候选用户池</span><strong>{{ candidateTotal }}</strong><small>人</small></div>
          <div><span>首选推荐占比</span><strong>{{ firstPickRate }}</strong><small>%</small></div>
          <div><span>覆盖任务数</span><strong>{{ coveredTasks }}</strong><small>个</small></div>
        </div>
      </div>
      <div class="overview-bars">
        <div class="bar-row">
          <span>模拟距离</span>
          <i><b style="width: 35%"></b></i>
          <em>35%</em>
        </div>
        <div class="bar-row">
          <span>技能匹配</span>
          <i><b style="width: 30%"></b></i>
          <em>30%</em>
        </div>
        <div class="bar-row">
          <span>用户评价</span>
          <i><b style="width: 15%"></b></i>
          <em>15%</em>
        </div>
        <div class="bar-row">
          <span>完成率 + 空闲</span>
          <i><b style="width: 20%"></b></i>
          <em>10%+10%</em>
        </div>
      </div>
    </section>

    <section class="filter-bar">
      <el-input v-model="keyword" class="search-input" clearable placeholder="搜索匹配编号、任务名称或推荐用户" :prefix-icon="Search" />
      <el-select v-model="resultFilter" class="select">
        <el-option v-for="item in results" :key="item" :label="item === '全部' ? '全部匹配结果' : item" :value="item" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">共 {{ filteredRecords.length }} 条匹配记录</span>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>匹配记录<span>来自 match_record，权重取自「系统设置」并实时生效</span></h3>
        <el-button text type="primary" @click="exportMatches">
          <el-icon><Download /></el-icon> 导出记录
        </el-button>
      </div>

      <el-table v-if="pagedRecords.length" :data="pagedRecords" style="width: 100%">
        <el-table-column prop="id" label="匹配编号" width="146" />
        <el-table-column label="匹配任务" min-width="250">
          <template #default="{ row }">
            <div class="task-cell">
              <span class="task-title">{{ row.taskTitle }}</span>
              <el-tag size="small" effect="plain">{{ row.category }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="candidates" label="匹配人数" width="100">
          <template #default="{ row }">
            <span class="candidate-count"><el-icon><User /></el-icon>{{ row.candidates }}</span>
          </template>
        </el-table-column>
        <el-table-column label="推荐用户" min-width="170">
          <template #default="{ row }">
            <div class="avatar-stack">
              <el-avatar v-for="user in row.recommended" :key="user.name" :size="26" class="avatar-soft">{{ user.avatar }}</el-avatar>
              <span class="avatar-more">{{ row.recommended[0]?.name }}{{ row.recommended.length > 1 ? ' 等' : '' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="综合评分" width="168">
          <template #default="{ row }">
            <div class="score-cell">
              <span>{{ row.bestScore }} 分</span>
              <i><b :style="{ width: `${row.bestScore}%` }"></b></i>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="匹配结果" width="108">
          <template #default="{ row }">
            <StatusTag :status="row.result" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="匹配时间" width="116" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">
              <el-icon><View /></el-icon>详情
            </el-button>
            <el-button link type="warning" size="small" @click="rematch(row)">
              <el-icon><Loading /></el-icon>重匹配
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-else
        title="没有匹配的调度记录"
        description="换个任务名称或调整匹配结果筛选后重试。"
        :icon="Connection"
      >
        <el-button type="primary" plain @click="resetFilters">重置筛选</el-button>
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

    <el-dialog v-model="detailVisible" title="匹配结果详情" width="640px">
      <div v-if="currentRecord" class="detail-body">
        <div class="detail-head">
          <div>
            <h3>{{ currentRecord.taskTitle }}</h3>
            <p>{{ currentRecord.id }} · {{ currentRecord.category }} · {{ currentRecord.createdAt }}</p>
          </div>
          <StatusTag :status="currentRecord.result" />
        </div>

        <div class="detail-summary">
          <div><span>候选用户</span><strong>{{ currentRecord.candidates }} 人</strong></div>
          <div><span>最高得分</span><strong>{{ currentRecord.bestScore }} 分</strong></div>
          <div><span>推荐人数</span><strong>{{ currentRecord.recommended.length }} 人</strong></div>
        </div>

        <h4 class="detail-sub">推荐用户排序</h4>
        <ul class="candidate-list">
          <li v-for="(user, index) in currentRecord.recommended" :key="user.name">
            <span class="rank" :class="{ first: index === 0 }">{{ index + 1 }}</span>
            <el-avatar :size="34" class="avatar-soft">{{ user.avatar }}</el-avatar>
            <div class="candidate-info">
              <strong>{{ user.name }}<el-tag v-if="index === 0" size="small" type="success" effect="light">首选</el-tag></strong>
              <span>距离 {{ user.distance }} · 技能 {{ user.skillScore }} · 信用 {{ user.creditScore }}</span>
            </div>
            <div class="candidate-score">
              <MatchScore
                :score="user.score"
                label="综合"
                :facets="[
                  { label: '距离', value: distanceScore(user.distance) },
                  { label: '技能', value: user.skillScore },
                  { label: '信用', value: user.creditScore }
                ]"
              />
            </div>
          </li>
        </ul>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button type="primary" plain @click="rematchCurrent">
          重新匹配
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
.avatar-stack { display: flex; align-items: center; gap: 4px; }
.avatar-stack .el-avatar { border: 1.5px solid #fff; }
.avatar-more { margin-left: 4px; color: var(--color-text-muted); font-size: 10px; }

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
