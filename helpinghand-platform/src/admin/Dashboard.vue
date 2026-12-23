<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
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

const router = useRouter()

const statCards = ref<(typeof mockStats[number] & { hint?: string })[]>(mockStats)
const trendData = ref(mockTrend)
const categoryData = ref<{ name: string; value: number }[]>(mockCategories)
const completionData = ref(mockCompletion)
// 任务完成率（已完成 / 全部任务），来自后端 summary
const completionRate = ref('—')
const latestTaskRows = ref(mockLatest)
const amountInfo = ref({ average: '¥34.8', pending: '¥6,720', today: '¥1,260' })

const chartFont = 'Inter, "Microsoft YaHei", sans-serif'
const palette = ['#2563EB', '#60A5FA', '#10B981', '#F59E0B', '#7C3AED', '#94A3B8']

const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  legend: {
    data: ['发布量', '完成量'],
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
      name: '发布量',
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
      name: '完成量',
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
  tooltip: { trigger: 'item', formatter: '{b}: {c}（{d}%）' },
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
      data: categoryData.value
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
    data: completionData.value.labels,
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

const quickStats = computed(() => {
  const waitingIndex = completionData.value.labels.indexOf('待接单')
  return {
    users: statCards.value.find((item) => item.key === 'users')?.value ?? '0',
    tasks: statCards.value.find((item) => item.key === 'tasks')?.value ?? '0',
    waiting: waitingIndex >= 0 ? completionData.value.values[waitingIndex] : 0
  }
})

async function loadDashboard() {
  try {
    const data = await fetchDashboard()
    if (data.stats?.length) statCards.value = data.stats
    if (data.summary) completionRate.value = data.summary.completionRate
    if (data.trend) trendData.value = data.trend
    if (data.categoryStats?.length) categoryData.value = data.categoryStats
    if (data.completionStats) completionData.value = data.completionStats
    if (data.latestTasks?.length) latestTaskRows.value = data.latestTasks
    if (data.amount) {
      amountInfo.value = {
        average: `¥${data.amount.average}`,
        pending: `¥${Number(data.amount.pending).toLocaleString()}`,
        today: `¥${Number(data.amount.today).toLocaleString()}`
      }
    }
    return true
  } catch {
    // 接口不可用时不再展示演示数字，改为占位并提示，避免出现"假数据"
    statCards.value = mockStats.map((item) => ({ ...item, value: '—', change: '', hint: '接口未连接，点击刷新重试' }))
    completionRate.value = '—'
    latestTaskRows.value = []
    ElMessage.error('驾驶舱数据加载失败，请确认后端已启动')
    return false
  }
}

async function refreshDashboard() {
  const ok = await loadDashboard()
  if (ok) {
    ElMessage.success('数据已刷新')
  } else {
    ElMessage.error('刷新失败，请确认后端已启动')
  }
}

onMounted(loadDashboard)

// 导出驾驶舱报表：概览指标 + 近 7 天趋势 + 分类分布，真实生成 CSV
function exportReport() {
  const rows: (string | number)[][] = [['【核心指标】', '', '', '']]
  statCards.value.forEach((item) => rows.push([item.label, item.value, item.hint ?? '', '']))
  rows.push(['', '', '', ''])
  rows.push(['【近 7 天任务趋势】', '', '', ''])
  rows.push(['日期', '发布量', '完成量', '', ''])
  trendData.value.days.forEach((day, index) => {
    rows.push([day, trendData.value.published[index] ?? 0, trendData.value.completed[index] ?? 0, ''])
  })
  rows.push(['', '', '', ''])
  rows.push(['【任务分类分布】', '', '', ''])
  rows.push(['分类', '任务数', '', '', ''])
  categoryData.value.forEach((item) => rows.push([item.name, item.value, '', '']))
  exportCsv(
    `平台运营报表_${Date.now()}.csv`,
    ['维度', '数值', '说明', '备注'],
    rows
  )
  ElMessage.success('报表已导出为 CSV 文件')
}
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="数据驾驶舱"
      description="平台运营数据整体概览，包含用户、悬赏、订单与智能匹配的核心指标。"
      :breadcrumb="[{ label: '管理端', to: '/admin/dashboard' }, { label: '数据驾驶舱' }]"
    >
      <template #actions>
        <el-button @click="refreshDashboard()">
          <el-icon><Refresh /></el-icon> 刷新数据
        </el-button>
        <el-button type="primary" @click="exportReport">
          <el-icon><Download /></el-icon> 导出报表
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
        :suffix="item.key === 'amount' ? ' 元' : ''"
      />
    </section>

    <section class="chart-grid">
      <div class="chart-card">
        <div class="chart-head">
          <div>
            <h3><el-icon><TrendCharts /></el-icon> 任务趋势（近 7 天）</h3>
            <p>悬赏发布量与完成量的变化趋势</p>
          </div>
          <el-tag size="small" effect="plain" type="success">完成率 {{ completionRate }}%</el-tag>
        </div>
        <VChart class="chart" :option="trendOption" autoresize />
      </div>

      <div class="chart-card">
        <div class="chart-head">
          <div>
            <h3><el-icon><PieChart /></el-icon> 任务分类统计</h3>
            <p>按互助服务分类的任务占比</p>
          </div>
        </div>
        <VChart class="chart" :option="categoryOption" autoresize />
      </div>

      <div class="chart-card">
        <div class="chart-head">
          <div>
            <h3><el-icon><Histogram /></el-icon> 任务完成情况</h3>
            <p>各状态任务数量分布</p>
          </div>
        </div>
        <VChart class="chart" :option="completionOption" autoresize />
      </div>

      <div class="chart-card">
        <div class="chart-head">
          <div>
            <h3><el-icon><Money /></el-icon> 悬赏金额概览</h3>
            <p>累计悬赏金额与平均客单价</p>
          </div>
        </div>
        <div class="amount-body">
          <div class="amount-main">
            <span>累计悬赏金额</span>
            <strong>{{ totalAmount }}<small> 元</small></strong>
          </div>
          <div class="amount-split">
            <div><span>平均客单价</span><strong>{{ amountInfo.average }}</strong></div>
            <div><span>待结算金额</span><strong>{{ amountInfo.pending }}</strong></div>
            <div><span>今日新增</span><strong>{{ amountInfo.today }}</strong></div>
          </div>
        </div>
      </div>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>最新任务动态<span>实时同步平台新增悬赏</span></h3>
        <el-button text type="primary" @click="router.push('/admin/tasks')">
          查看全部任务 <el-icon><ArrowRight /></el-icon>
        </el-button>
      </div>
      <el-table :data="latestTaskRows" style="width: 100%">
        <el-table-column prop="id" label="任务编号" width="130" />
        <el-table-column prop="title" label="任务标题" min-width="240" show-overflow-tooltip />
        <el-table-column prop="publisher" label="发布用户" width="110" />
        <el-table-column prop="category" label="分类" width="110">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.category }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reward" label="悬赏金额" width="108">
          <template #default="{ row }">
            <span class="amount">¥{{ row.reward }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column prop="time" label="发布时间" width="110" />
      </el-table>
    </section>

    <section class="quick-links">
      <button class="quick-link" type="button" @click="router.push('/admin/users')">
        <span class="quick-icon"><el-icon><User /></el-icon></span>
        <div><strong>用户管理</strong><span>{{ quickStats.users }} 位用户</span></div>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
      <button class="quick-link" type="button" @click="router.push('/admin/tasks')">
        <span class="quick-icon green"><el-icon><Tickets /></el-icon></span>
        <div><strong>悬赏管理</strong><span>{{ quickStats.tasks }} 条悬赏，{{ quickStats.waiting }} 条待接单</span></div>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
      <button class="quick-link" type="button" @click="router.push('/admin/matches')">
        <span class="quick-icon purple"><el-icon><TrendCharts /></el-icon></span>
        <div><strong>智能匹配管理</strong><span>查看匹配记录与候选得分明细</span></div>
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
