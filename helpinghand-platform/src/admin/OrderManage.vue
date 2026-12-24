<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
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
import { enumLabel } from '../i18n/enums'
import { localizePerson } from '../i18n/data'
import { currentLocale } from '../i18n'
import { formatMoney, formatNumber } from '../utils/locale-format'

const { t } = useI18n()

const ALL = '全部'
const keyword = ref('')
const statusFilter = ref(ALL)
const currentPage = ref(1)
const pageSize = 8

const orders = ref<AdminOrder[]>([])

const detailVisible = ref(false)
const currentOrder = ref<AdminOrder | null>(null)

const statusValues = [ALL, '待处理', '进行中', '已完成', '已取消']
const statusOptions = computed(() => statusValues.map((value) => ({
  value,
  label: value === ALL ? t('adminOrders.filterAllStatuses') : enumLabel(value, 'order')
})))

const stats = computed<StatItem[]>(() => {
  const finished = orders.value.filter((item) => item.status === '已完成')
  const total = orders.value.reduce((sum, item) => sum + item.amount, 0)
  const settled = finished.reduce((sum, item) => sum + item.amount, 0)
  return [
    { label: t('adminOrders.statTotal'), value: orders.value.length, icon: Document, color: '#2563EB', bg: '#EFF6FF', hint: t('adminOrders.statTotalHint') },
    { label: t('adminOrders.statDoing'), value: orders.value.filter((item) => item.status === '进行中').length, icon: Clock, color: '#F59E0B', bg: '#FFFBEB', hint: t('adminOrders.statDoingHint') },
    { label: t('adminOrders.statDone'), value: finished.length, icon: CircleCheck, color: '#10B981', bg: '#ECFDF5', hint: t('adminOrders.statDoneHint', { amount: formatMoney(settled) }) },
    { label: t('adminOrders.statAmount'), value: formatNumber(total), icon: Money, color: '#7C3AED', bg: '#F5F3FF', suffix: currentLocale.value === 'en-US' ? ' CNY' : ' 元', hint: t('adminOrders.statAmountHint', { n: orders.value.length }) }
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
    const matchStatus = statusFilter.value === ALL || item.status === statusFilter.value
    return matchKeyword && matchStatus
  })
})

const pagedOrders = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredOrders.value.slice(start, start + pageSize)
})

function resetFilters() {
  keyword.value = ''
  statusFilter.value = ALL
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
    ElMessage.success(t('adminOrders.toastCompleted', { id: order.id }))
    orders.value = await fetchOrders()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminOrders.toastFail'))
  }
}

// 导出当前筛选结果为真实 CSV 文件
function exportOrders() {
  exportCsv(
    t('adminOrders.csvFileName', { ts: Date.now() }),
    tList<string>('adminOrders.csvHeaders'),
    filteredOrders.value.map((order) => [
      order.id,
      order.taskTitle,
      localizePerson(order.client),
      localizePerson(order.helper),
      order.amount,
      enumLabel(order.status, 'order'),
      order.createdAt,
      order.finishedAt
    ])
  )
  ElMessage.success(t('adminOrders.toastExported', { n: filteredOrders.value.length }))
}

onMounted(async () => {
  try {
    orders.value = await fetchOrders()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('adminOrders.toastLoadFail'))
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('adminOrders.title')"
      :description="t('adminOrders.desc')"
      :breadcrumb="[{ label: t('adminDashboard.breadcrumbAdmin'), to: '/admin/dashboard' }, { label: t('adminOrders.title') }]"
    >
      <template #actions>
        <el-button @click="resetFilters"><el-icon><Refresh /></el-icon> {{ t('adminOrders.reset') }}</el-button>
        <el-button type="primary" @click="exportOrders">
          <el-icon><Download /></el-icon> {{ t('adminOrders.exportOrders') }}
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
      <el-input v-model="keyword" class="search-input" clearable :placeholder="t('adminOrders.searchPlaceholder')" :aria-label="t('adminOrders.searchPlaceholder')" :prefix-icon="Search" />
      <el-select v-model="statusFilter" class="select" :aria-label="t('adminOrders.filterAllStatuses')">
        <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <div class="filter-spacer"></div>
      <span class="filter-result">{{ t('adminOrders.filterResult', { n: filteredOrders.length }) }}</span>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <h3>{{ t('adminOrders.listTitle') }}<span>{{ t('adminOrders.listDesc') }}</span></h3>
      </div>

      <el-table v-if="pagedOrders.length" :data="pagedOrders" style="width: 100%">
        <el-table-column prop="id" :label="t('adminOrders.colId')" width="146" class-name="col-nowrap" />
        <el-table-column prop="taskTitle" :label="t('adminOrders.colTask')" min-width="160" show-overflow-tooltip />
        <el-table-column :label="t('adminOrders.colClient')" min-width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ localizePerson(row.client) }}</template>
        </el-table-column>
        <el-table-column :label="t('adminOrders.colHelper')" min-width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ localizePerson(row.helper) }}</template>
        </el-table-column>
        <el-table-column prop="amount" :label="t('adminOrders.colAmount')" width="100">
          <template #default="{ row }">
            <span class="amount">{{ formatMoney(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('adminOrders.colStatus')" width="116">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" :label="t('adminOrders.colCreated')" width="96" />
        <el-table-column prop="finishedAt" :label="t('adminOrders.colFinished')" width="96" />
        <el-table-column :label="t('adminOrders.colActions')" width="152" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">
              <el-icon><View /></el-icon>{{ t('adminOrders.actionDetail') }}
            </el-button>
            <el-button
              link
              type="success"
              size="small"
              :disabled="row.status !== '进行中'"
              @click="completeOrder(row)"
            >
              <el-icon><CircleCheck /></el-icon>{{ t('adminOrders.actionComplete') }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-else
        :title="t('adminOrders.emptyTitle')"
        :description="t('adminOrders.emptyDesc')"
        :icon="Document"
      >
        <el-button type="primary" plain @click="resetFilters">{{ t('adminOrders.resetFilter') }}</el-button>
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

    <el-dialog v-model="detailVisible" :title="t('adminOrders.detailTitle')" width="560px">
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
          <el-step :title="t('adminOrders.stepPending')" />
          <el-step :title="t('adminOrders.stepDoing')" />
          <el-step :title="t('adminOrders.stepDone')" />
        </el-steps>

        <el-descriptions :column="2" size="small" border>
          <el-descriptions-item :label="t('adminOrders.labelClient')">{{ localizePerson(currentOrder.client) }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminOrders.labelHelper')">{{ localizePerson(currentOrder.helper) }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminOrders.labelAmount')">{{ formatMoney(currentOrder.amount) }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminOrders.labelCreated')">{{ currentOrder.createdAt }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminOrders.labelFinished')">{{ currentOrder.finishedAt }}</el-descriptions-item>
          <el-descriptions-item :label="t('adminOrders.labelSettlement')">{{ t('adminOrders.settlementValue') }}</el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">{{ t('adminOrders.close') }}</el-button>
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
.col-nowrap .cell { white-space: nowrap; }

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
