<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Search, Refresh, Money, CircleCheck, Clock, Wallet,
  View, Download, Document
} from '@element-plus/icons-vue'
import PageHeader from '../components/common/PageHeader.vue'
import StatisticCard from '../components/common/StatisticCard.vue'
import StatusTag from '../components/common/StatusTag.vue'
import EmptyState from '../components/common/EmptyState.vue'
import type { AdminOrder } from '../mock/admin'
import { fetchOrders } from '../api/admin'
import { confirmOrder } from '../api/order'
import type { StatItem } from '../types/common'
import { exportCsv } from '../utils/csv'

const keyword = ref('')
const statusFilter = ref('全部')
const currentPage = ref(1)
const pageSize = 8

const orders = ref<AdminOrder[]>([])

const detailVisible = ref(false)
const currentOrder = ref<AdminOrder | null>(null)

const statuses = ['全部', '待处理', '进行中', '已完成', '已取消']

const stats = computed<StatItem[]>(() => {
  const finished = orders.value.filter((item) => item.status === '已完成')
  const total = orders.value.reduce((sum, item) => sum + item.amount, 0)
  const settled = finished.reduce((sum, item) => sum + item.amount, 0)
  return [
    { label: '订单总量', value: orders.value.length, icon: Document, color: '#2563EB', bg: '#EFF6FF', hint: '来自数据库 task_order' },
    { label: '进行中订单', value: orders.value.filter((item) => item.status === '进行中').length, icon: Clock, color: '#F59E0B', bg: '#FFFBEB', hint: '含待确认完成' },
    { label: '已完成订单', value: finished.length, icon: CircleCheck, color: '#10B981', bg: '#ECFDF5', hint: `已结算 ¥${settled}` },
    { label: '累计成交额', value: total.toLocaleString(), icon: Money, color: '#7C3AED', bg: '#F5F3FF', suffix: ' 元', hint: `共 ${orders.value.length} 笔订单` }
  ]
})

const filteredOrders = computed(() => {
  const key = keyword.value.trim().toLowerCase()
  return orders.value.filter((item) => {
    const matchKeyword = !key
      || item.id.toLowerCase().includes(key)
      || item.taskTitle.toLowerCase().includes(key)
      || item.client.includes(key)
      || item.helper.includes(key)
    const matchStatus = statusFilter.value === '全部' || item.status === statusFilter.value
    return matchKeyword && matchStatus
  })
})

const pagedOrders = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredOrders.value.slice(start, start + pageSize)
})

function resetFilters() {
  keyword.value = ''
  statusFilter.value = '全部'
  currentPage.value = 1
}

function openDetail(order: AdminOrder) {
  currentOrder.value = order
  detailVisible.value = true
}

async function completeOrder(order: AdminOrder) {
  if (order.status !== '进行中') return
  try {
    await confirmOrder(order.id)
    ElMessage.success(`订单 ${order.id} 已标记完成`)
    orders.value = await fetchOrders()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败，请稍后重试')
  }
}

// 导出当前筛选结果为真实 CSV 文件
function exportOrders() {
  exportCsv(
    `订单列表_${Date.now()}.csv`,
    ['订单编号', '任务标题', '委托方', '帮助者', '悬赏金额', '状态', '创建时间', '完成时间'],
    filteredOrders.value.map((order) => [
      order.id,
      order.taskTitle,
      order.client,
      order.helper,
      order.amount,
      order.status,
      order.createdAt,
      order.finishedAt
    ])
  )
  ElMessage.success(`已导出 ${filteredOrders.value.length} 条订单数据`)
}

onMounted(async () => {
  try {
    orders.value = await fetchOrders()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '订单列表加载失败')
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="订单管理"
      description="跟踪每一次互助委托的订单状态、委托双方与悬赏金额结算情况。"
      :breadcrumb="[{ label: '管理端', to: '/admin/dashboard' }, { label: '订单管理' }]"
    >
      <template #actions>
        <el-button @click="resetFilters"><el-icon><Refresh /></el-icon> 重置</el-button>
        <el-button type="primary" @click="exportOrders">
          <el-icon><Download /></el-icon> 导出订单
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
      <el-input v-model="keyword" class="search-input" clearable placeholder="搜索订单编号、任务名称或委托双方" :prefix-icon="Search" />
      <el-select v-model="statusFilter" class="select">
        <el-option v-for="item in statuses" :key="item" :label="item === '全部' ? '全部状态' : item" :value="item" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">共 {{ filteredOrders.length }} 条订单</span>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>订单列表<span>订单状态流转：待处理 → 进行中 → 已完成</span></h3>
      </div>

      <el-table v-if="pagedOrders.length" :data="pagedOrders" style="width: 100%">
        <el-table-column prop="id" label="订单编号" width="152" />
        <el-table-column prop="taskTitle" label="任务名称" min-width="250" show-overflow-tooltip />
        <el-table-column prop="client" label="委托方" width="104" />
        <el-table-column prop="helper" label="受托方" width="104" />
        <el-table-column prop="amount" label="悬赏金额" width="104">
          <template #default="{ row }">
            <span class="amount">¥{{ row.amount }}</span>
          </template>
        </el-table-column>
        <el-table-column label="订单状态" width="110">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="下单时间" width="116" />
        <el-table-column prop="finishedAt" label="完成时间" width="116" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">
              <el-icon><View /></el-icon>详情
            </el-button>
            <el-button
              link
              type="success"
              size="small"
              :disabled="row.status !== '进行中'"
              @click="completeOrder(row)"
            >
              <el-icon><CircleCheck /></el-icon>标记完成
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-else
        title="没有匹配的订单"
        description="当前筛选条件下暂无订单记录，请调整关键词或状态后重试。"
        :icon="Document"
      >
        <el-button type="primary" plain @click="resetFilters">重置筛选</el-button>
      </EmptyState>

      <el-pagination
        v-if="filteredOrders.length > pageSize"
        v-model:current-page="currentPage"
        :page-size="pageSize"
        :total="filteredOrders.length"
        layout="total, prev, pager, next"
        background
      />
    </section>

    <el-dialog v-model="detailVisible" title="订单详情" width="560px">
      <div v-if="currentOrder" class="detail-body">
        <div class="order-head">
          <span class="order-icon"><el-icon><Wallet /></el-icon></span>
          <div>
            <h3>{{ currentOrder.taskTitle }}</h3>
            <p>{{ currentOrder.id }}</p>
          </div>
          <StatusTag :status="currentOrder.status" />
        </div>

        <el-steps
          :active="currentOrder.status === '已完成' ? 3 : (currentOrder.status === '进行中' ? 2 : (currentOrder.status === '已取消' ? 0 : 1))"
          finish-status="success"
          simple
          class="order-steps"
        >
          <el-step title="待处理" />
          <el-step title="进行中" />
          <el-step title="已完成" />
        </el-steps>

        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item label="委托方">{{ currentOrder.client }}</el-descriptions-item>
          <el-descriptions-item label="受托方">{{ currentOrder.helper }}</el-descriptions-item>
          <el-descriptions-item label="悬赏金额">¥{{ currentOrder.amount }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ currentOrder.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="完成时间">{{ currentOrder.finishedAt }}</el-descriptions-item>
          <el-descriptions-item label="结算方式">平台担保（演示）</el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.stats-4 { grid-template-columns: repeat(4, 1fr); }
.search-input { width: 320px; }
.select { width: 140px; }
.filter-result { color: var(--color-text-muted); font-size: var(--text-xs); }

.amount { color: var(--color-warning); font-family: var(--font-number); font-weight: 700; }

.order-head { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; }
.order-icon {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: var(--radius-md);
  color: var(--color-primary);
  background: var(--color-primary-soft);
  font-size: 18px;
  flex-shrink: 0;
}
.order-head div { flex: 1; }
.order-head h3 { margin: 0 0 4px; color: var(--color-text-primary); font-size: var(--text-md); }
.order-head p { margin: 0; color: var(--color-text-muted); font-size: var(--text-xs); font-family: var(--font-number); }
.order-steps { margin-bottom: 16px; }

@media (max-width: 1180px) {
  .stats-4 { grid-template-columns: repeat(2, 1fr); }
  .search-input { width: 100%; }
  .select { flex: 1; }
}
@media (max-width: 900px) {
  .stats-4 { grid-template-columns: 1fr; }
}
</style>
