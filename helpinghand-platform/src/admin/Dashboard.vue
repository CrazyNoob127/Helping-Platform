<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import type { EChartsOption } from 'echarts'
import VChart from 'vue-echarts'
import {
  Download, Refresh, ArrowRight, User, Tickets, Money,
  TrendCharts, PieChart, Histogram
} from '@element-plus/icons-vue'
import '../utils/echarts'
import PageHeader from '../components/common/PageHeader.vue'
import StatisticCard from '../components/common/StatisticCard.vue'
import StatusTag from '../components/common/StatusTag.vue'
import { resolveIcon } from '../utils/icons'
import {
  dashboardStats as mockStats,
  taskTrend as mockTrend,
  categoryStats as mockCategories,
  completionStats as mockCompletion,
  latestTasks as mockLatest
} from '../mock/admin'
import { fetchDashboard } from '../api/admin'
import { exportCsv } from '../utils/csv'
import { enumLabel } from '../i18n/enums'
import { currentLocale } from '../i18n'
import { localizePerson } from '../i18n/data'
import { formatMoney, formatNumber } from '../utils/locale-format'

const router = useRouter()
const { t } = useI18n()

type StatItem = (typeof mockStats[number] & { hint?: string })

const rawStats = ref<StatItem[]>(mockStats)
const trendData = ref(mockTrend)
const categoryData = ref<{ name: string; value: number }[]>(mockCategories)
const completionData = ref(mockCompletion)
// 任务完成率（已完成 / 全部任务），来自后端 summary
const completionRate = ref('—')
const latestTaskRows = ref(mockLatest)
const amountInfo = ref({ average: 0, pending: 0, today: 0 })

/** 统计卡标题由前端 key 映射，避免依赖后端中文 label */
const STAT_LABEL_KEY: Record<string, string> = {
  users: 'adminDashboard.statUsers',
  tasks: 'adminDashboard.statTasks',
  done: 'adminDashboard.statCompleted',
  doing: 'adminDashboard.statDoing',
  amount: 'adminDashboard.statAmount'
}

const statCards = computed(() => rawStats.value.map((item) => ({
  ...item,
  label: STAT_LABEL_KEY[item.key] ? t(STAT_LABEL_KEY[item.key]) : item.label
})))

const chartFont = 'Inter, "Microsoft YaHei", sans-serif'
const palette = ['#2563EB', '#60A5FA', '#10B981', '#F59E0B', '#7C3AED', '#94A3B8']

const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  legend: {
    data: [t('adminDashboard.legendPublished'), t('adminDashboard.legendCompleted')],
    right: 8,
    top: 0,
    icon: 'roundRect',
    itemWidth: 10,
    itemHeight: 6,
    textStyle: { color: '#64748B', fontSize: 11, fontFamily: chartFont }
  },
  grid: { left: 8, right: 12, top: 40, bottom: 4, containLabel: true },
  xAxis: {
    type: 'category',
    data: trendData.value.days,
    boundaryGap: false,
    axisLine: { lineStyle: { color: '#E2E8F0' } },
    axisTick: { show: false },
    axisLabel: { color: '#94A3B8', fontSize: 10, fontFamily: chartFont }
  },
  yAxis: {
    type: 'value',
    splitLine: { lineStyle: { color: '#F1F5F9' } },
    axisLabel: { color: '#94A3B8', fontSize: 10, fontFamily: chartFont }
  },
  series: [
    {
      name: t('adminDashboard.legendPublished'),
      type: 'line',
      smooth: true,
      showSymbol: false,
      data: trendData.value.published,
      lineStyle: { width: 2.5, color: '#2563EB' },
      itemStyle: { color: '#2563EB' },
      areaStyle: {
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 0,
          y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(37,99,235,0.18)' },
            { offset: 1, color: 'rgba(37,99,235,0.01)' }
          ]
        }
      }
    },
    {
      name: t('adminDashboard.legendCompleted'),
      type: 'line',
      smooth: true,
      showSymbol: false,
      data: trendData.value.completed,
      lineStyle: { width: 2.5, color: '#10B981' },
      itemStyle: { color: '#10B981' }
    }
  ]
}))

const categoryOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'item', formatter: t('adminDashboard.chartTooltipItem') },
  legend: {
    orient: 'vertical',
    right: 6,
    top: 'center',
    icon: 'circle',
    itemWidth: 7,
    itemHeight: 7,
    textStyle: { color: '#64748B', fontSize: 10, fontFamily: chartFont }
  },
  color: palette,
  series: [
    {
      type: 'pie',
      radius: ['48%', '72%'],
      center: ['36%', '52%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: '#fff', borderWidth: 3 },
      label: { show: false },
      data: categoryData.value.map((item) => ({ ...item, name: enumLabel(item.name, 'category') }))
    }
  ]
}))

const completionOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  grid: { left: 8, right: 24, top: 12, bottom: 4, containLabel: true },
  xAxis: {
    type: 'value',
    splitLine: { lineStyle: { color: '#F1F5F9' } },
    axisLabel: { color: '#94A3B8', fontSize: 10, fontFamily: chartFont }
  },
  yAxis: {
    type: 'category',
    data: completionData.value.labels.map((label) => enumLabel(label, 'status')),
    axisLine: { show: false },
    axisTick: { show: false },
    axisLabel: { color: '#64748B', fontSize: 11, fontFamily: chartFont }
  },
  series: [
    {
      type: 'bar',
      data: completionData.value.values,
      barWidth: 12,
      itemStyle: {
        borderRadius: [0, 6, 6, 0],
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 1,
          y2: 0,
          colorStops: [
            { offset: 0, color: '#93C5FD' },
            { offset: 1, color: '#2563EB' }
          ]
        }
      }
    }
  ]
}))

const totalAmount = computed(() => statCards.value.find((item) => item.key === 'amount')?.value ?? '0')
const totalAmountText = computed(() => (currentLocale.value === 'en-US' ? `CNY ${totalAmount.value}` : totalAmount.value))

const quickStats = computed(() => {
  // 完成情况图例为中文枚举（后端返回），这里按「待接单 / 进行中」定位
  const waitingIndex = completionData.value.labels.findIndex((label) => label === '待接单' || label === 'Unclaimed')
  const doingIndex = completionData.value.labels.findIndex((label) => label === '进行中' || label === 'In progress')
  return {
    users: statCards.value.find((item) => item.key === 'users')?.value ?? '0',
    tasks: statCards.value.find((item) => item.key === 'tasks')?.value ?? '0',
    waiting: waitingIndex >= 0 ? completionData.value.values[waitingIndex] : (doingIndex >= 0 ? completionData.value.values[doingIndex] : 0)
  }
})

async function loadDashboard() {
  try {
    const data = await fetchDashboard()
    if (data.stats?.length) rawStats.value = data.stats
    if (data.summary) completionRate.value = data.summary.completionRate
    if (data.trend) trendData.value = data.trend
    if (data.categoryStats?.length) categoryData.value = data.categoryStats
    if (data.completionStats) completionData.value = data.completionStats
    if (data.latestTasks?.length) latestTaskRows.value = data.latestTasks
    if (data.amount) {
      amountInfo.value = {
        average: Number(data.amount.average),
        pending: Number(data.amount.pending),
        today: Number(data.amount.today)
      }
    }
    return true
  } catch {
    // 接口不可用时不再展示演示数字，改为占位并提示，避免出现"假数据"
    rawStats.value = mockStats.map((item) => ({ ...item, value: '—', change: '', hint: t('adminDashboard.statHintOffline') }))
    completionRate.value = '—'
    latestTaskRows.value = []
    ElMessage.error(t('adminDashboard.toastLoadFail'))
    return false
  }
}

async function refreshDashboard() {
  const ok = await loadDashboard()
  if (ok) {
    ElMessage.success(t('adminDashboard.toastRefreshed'))
  } else {
    ElMessage.error(t('adminDashboard.toastRefreshFail'))
  }
}

onMounted(loadDashboard)
// 语言切换后重新取数：统计卡提示、动态与状态分布文案由后端按 Accept-Language 返回
watch(currentLocale, () => {
  loadDashboard()
})

// 导出驾驶舱报表：概览指标 + 近 7 天趋势 + 分类分布，真实生成 CSV
function exportReport() {
  const rows: (string | number)[][] = [[t('adminDashboard.csvGroupMetrics'), '', '', '']]
  statCards.value.forEach((item) => rows.push([item.label, item.value, item.hint ?? '', '']))
  rows.push(['', '', '', ''])
  rows.push([t('adminDashboard.csvGroupTrend'), '', '', ''])
  rows.push([t('adminDashboard.csvHeaderDate'), t('adminDashboard.legendPublished'), t('adminDashboard.legendCompleted'), ''])
  trendData.value.days.forEach((day, index) => {
    rows.push([day, trendData.value.published[index] ?? 0, trendData.value.completed[index] ?? 0, ''])
  })
  rows.push(['', '', '', ''])
  rows.push([t('adminDashboard.csvGroupCategory'), '', '', ''])
  rows.push([t('adminDashboard.csvHeaderCategory'), t('adminDashboard.csvHeaderTaskCount'), '', ''])
  categoryData.value.forEach((item) => rows.push([enumLabel(item.name, 'category'), item.value, '', '']))
  exportCsv(
    t('adminDashboard.csvFileName', { ts: Date.now() }),
    [t('adminDashboard.csvHeaderDimension'), t('adminDashboard.csvHeaderValue'), t('adminDashboard.csvHeaderNote'), t('adminDashboard.csvHeaderRemark')],
    rows
  )
  ElMessage.success(t('adminDashboard.toastExported'))
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('adminDashboard.title')"
      :description="t('adminDashboard.desc')"
      :breadcrumb="[{ label: t('adminDashboard.breadcrumbAdmin'), to: '/admin/dashboard' }, { label: t('adminDashboard.title') }]"
    >
      <template #actions>
        <el-button @click="refreshDashboard()">
          <el-icon><Refresh /></el-icon> {{ t('adminDashboard.refresh') }}
        </el-button>
        <el-button type="primary" @click="exportReport">
          <el-icon><Download /></el-icon> {{ t('adminDashboard.export') }}
        </el-button>
      </template>
    </PageHeader>

    <section class="stat-grid stats-5">
      <StatisticCard
        v-for="item in statCards"
        :key="item.key"
        :label="item.label"
        :value="item.value"
        :change="item.change"
        :hint="item.hint"
        :icon="resolveIcon(item.icon)"
        :color="item.color"
        :bg="item.bg"
        :suffix="item.key === 'amount' ? t('adminDashboard.unitYuan') : ''"
      />
    </section>

    <section class="chart-grid">
      <div class="chart-card">
        <div class="chart-head">
          <div>
            <h3><el-icon><TrendCharts /></el-icon> {{ t('adminDashboard.trendTitle') }}</h3>
            <p>{{ t('adminDashboard.trendDesc') }}</p>
          </div>
          <el-tag size="small" effect="plain" type="success">{{ t('adminDashboard.completionRateTag', { rate: completionRate }) }}</el-tag>
        </div>
        <VChart class="chart" :option="trendOption" autoresize />
      </div>

      <div class="chart-card">
        <div class="chart-head">
          <div>
            <h3><el-icon><PieChart /></el-icon> {{ t('adminDashboard.categoryTitle') }}</h3>
            <p>{{ t('adminDashboard.categoryDesc') }}</p>
          </div>
        </div>
        <VChart class="chart" :option="categoryOption" autoresize />
      </div>

      <div class="chart-card">
        <div class="chart-head">
          <div>
            <h3><el-icon><Histogram /></el-icon> {{ t('adminDashboard.completionTitle') }}</h3>
            <p>{{ t('adminDashboard.completionDesc') }}</p>
          </div>
        </div>
        <VChart class="chart" :option="completionOption" autoresize />
      </div>

      <div class="chart-card">
        <div class="chart-head">
          <div>
            <h3><el-icon><Money /></el-icon> {{ t('adminDashboard.amountTitle') }}</h3>
            <p>{{ t('adminDashboard.amountDesc') }}</p>
          </div>
        </div>
        <div class="amount-body">
          <div class="amount-main">
            <span>{{ t('adminDashboard.amountTotal') }}</span>
            <strong>{{ totalAmountText }}<small>{{ t('adminDashboard.unitYuan') }}</small></strong>
          </div>
          <div class="amount-split">
            <div><span>{{ t('adminDashboard.amountAverage') }}</span><strong>{{ formatNumber(amountInfo.average) }}</strong></div>
            <div><span>{{ t('adminDashboard.amountPending') }}</span><strong>{{ formatNumber(amountInfo.pending) }}</strong></div>
            <div><span>{{ t('adminDashboard.amountToday') }}</span><strong>{{ formatNumber(amountInfo.today) }}</strong></div>
          </div>
        </div>
      </div>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>{{ t('adminDashboard.latestTitle') }}<span>{{ t('adminDashboard.latestDesc') }}</span></h3>
        <el-button text type="primary" @click="router.push('/admin/tasks')">
          {{ t('adminDashboard.viewAllTasks') }} <el-icon><ArrowRight /></el-icon>
        </el-button>
      </div>
      <el-table :data="latestTaskRows" style="width: 100%">
        <el-table-column prop="id" :label="t('adminDashboard.colId')" width="130" />
        <el-table-column prop="title" :label="t('adminDashboard.colTitle')" min-width="240" show-overflow-tooltip />
        <el-table-column :label="t('adminDashboard.colPublisher')" width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ localizePerson(row.publisher) }}</template>
        </el-table-column>
        <el-table-column prop="category" :label="t('adminDashboard.colCategory')" width="130">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ enumLabel(row.category, 'category') }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reward" :label="t('adminDashboard.colReward')" width="120">
          <template #default="{ row }">
            <span class="amount">{{ formatMoney(row.reward) }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('adminDashboard.colStatus')" width="120">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column prop="time" :label="t('adminDashboard.colTime')" width="120" />
      </el-table>
    </section>

    <section class="quick-links">
      <button class="quick-link" type="button" @click="router.push('/admin/users')">
        <span class="quick-icon"><el-icon><User /></el-icon></span>
        <div><strong>{{ t('adminDashboard.quickUsers') }}</strong><span>{{ t('adminDashboard.quickUsersDesc', { n: quickStats.users }) }}</span></div>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
      <button class="quick-link" type="button" @click="router.push('/admin/tasks')">
        <span class="quick-icon green"><el-icon><Tickets /></el-icon></span>
        <div><strong>{{ t('adminDashboard.quickTasks') }}</strong><span>{{ t('adminDashboard.quickTasksDesc', { n: quickStats.tasks, waiting: quickStats.waiting }) }}</span></div>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
      <button class="quick-link" type="button" @click="router.push('/admin/matches')">
        <span class="quick-icon purple"><el-icon><TrendCharts /></el-icon></span>
        <div><strong>{{ t('adminDashboard.quickMatch') }}</strong><span>{{ t('adminDashboard.quickMatchDesc') }}</span></div>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
    </section>
  </div>
</template>

<style scoped lang="scss">
.stats-5 { grid-template-columns: repeat(5, 1fr); }

.chart-grid { display: grid; grid-template-columns: 1.6fr 1fr; gap: 16px; }
.chart-card {
  display: flex;
  flex-direction: column;
  padding: 18px 20px 12px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: #fff;
}
.chart-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; margin-bottom: 6px; }
.chart-head h3 {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  color: var(--color-text-primary);
  font-size: var(--text-base);
}
.chart-head h3 .el-icon { color: var(--color-primary); }
.chart-head p { margin: 5px 0 0; color: var(--color-text-muted); font-size: 10px; }
.chart { height: 232px; width: 100%; }

.amount-body { display: grid; gap: 14px; padding: 10px 0 12px; }
.amount-main { display: grid; gap: 4px; }
.amount-main span { color: var(--color-text-muted); font-size: 10px; }
.amount-main strong { color: var(--color-text-primary); font-family: var(--font-number); font-size: 28px; font-weight: 800; }
.amount-main small { color: var(--color-text-muted); font-size: var(--text-xs); font-weight: 500; }
.amount-split { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
.amount-split div {
  display: grid;
  gap: 3px;
  padding: 10px;
  border-radius: var(--radius-md);
  background: var(--color-bg-subtle);
}
.amount-split span { color: var(--color-text-muted); font-size: 9px; }
.amount-split strong { color: var(--color-text-primary); font-family: var(--font-number); font-size: var(--text-base); }

.amount { color: var(--color-warning); font-family: var(--font-number); font-weight: 700; }

.quick-links { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; }
.quick-link {
  display: flex;
  align-items: center;
  gap: 13px;
  padding: 16px 18px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
  background: #fff;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--transition-base), box-shadow var(--transition-base);
}
.quick-link:hover { border-color: var(--color-primary-soft-2); box-shadow: var(--shadow-sm); }
.quick-icon {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: var(--radius-md);
  color: var(--color-primary);
  background: var(--color-primary-soft);
  font-size: 18px;
  flex-shrink: 0;
}
.quick-icon.green { color: var(--color-success); background: var(--color-success-soft); }
.quick-icon.purple { color: var(--color-purple); background: var(--color-purple-soft); }
.quick-link div { flex: 1; display: grid; gap: 3px; }
.quick-link strong { color: var(--color-text-primary); font-size: var(--text-base); }
.quick-link span { color: var(--color-text-muted); font-size: 10px; }
.quick-arrow { color: var(--color-text-placeholder); }

@media (max-width: 1440px) {
  .stats-5 { grid-template-columns: repeat(3, 1fr); }
}
@media (max-width: 1180px) {
  .chart-grid { grid-template-columns: 1fr; }
  .quick-links { grid-template-columns: 1fr; }
  .stats-5 { grid-template-columns: repeat(2, 1fr); }
}
@media (max-width: 900px) {
  .stats-5 { grid-template-columns: 1fr; }
  .amount-split { grid-template-columns: 1fr; }
}
</style>
