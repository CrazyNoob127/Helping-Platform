<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Search, Plus, Location, Clock, Compass, Filter,
  ChatDotRound, User, Money, Tickets
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import TaskCard from '../../components/common/TaskCard.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import { categories } from '../../mock/home'
import { useTaskStore } from '../../stores/task'
import type { HelpTask } from '../../mock/tasks'

const route = useRoute()
const router = useRouter()
const taskStore = useTaskStore()

const keyword = ref('')
const activeCategory = ref('全部')
const activeRegion = ref('全部')
const activeUrgency = ref('全部')
const sortBy = ref<'latest' | 'reward' | 'distance'>('latest')
const currentPage = ref(1)
const pageSize = ref(6)
const detailVisible = ref(false)
const currentTask = ref<HelpTask | null>(null)

const categoryOptions = ['全部', ...categories.map((item) => item.name)]
const regionOptions = computed(() => {
  const set = new Set(taskStore.tasks.map((task) => task.location.split('·')[0].trim()))
  return ['全部', ...Array.from(set)]
})
const urgencyOptions = ['全部', '紧急', '普通']
const sortOptions = [
  { label: '最新发布', value: 'latest' },
  { label: '悬赏最高', value: 'reward' },
  { label: '距离最近', value: 'distance' }
]

const filteredTasks = computed(() => {
  const key = keyword.value.trim()
  const list = taskStore.tasks.filter((task) => {
    const matchCategory = activeCategory.value === '全部' || task.category === activeCategory.value
    const matchRegion = activeRegion.value === '全部' || task.location.startsWith(activeRegion.value)
    const matchUrgency = activeUrgency.value === '全部' || task.urgency === activeUrgency.value
    const matchKeyword = !key
      || task.title.includes(key)
      || task.description.includes(key)
      || task.publisher.includes(key)
      || task.id.toLowerCase().includes(key.toLowerCase())
      || task.tags.some((tag) => tag.includes(key))
    return matchCategory && matchRegion && matchUrgency && matchKeyword
  })

  if (sortBy.value === 'reward') return [...list].sort((a, b) => b.reward - a.reward)
  if (sortBy.value === 'distance') return [...list].sort((a, b) => parseFloat(a.distance) - parseFloat(b.distance))
  return list
})

const total = computed(() => filteredTasks.value.length)
const pagedTasks = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value
  return filteredTasks.value.slice(start, start + pageSize.value)
})

watch([keyword, activeCategory, activeRegion, activeUrgency, sortBy, pageSize], () => {
  currentPage.value = 1
})

function openDetail(task: HelpTask) {
  currentTask.value = task
  detailVisible.value = true
}

async function acceptTask() {
  if (!currentTask.value) return
  try {
    const ok = await taskStore.acceptTask(currentTask.value.id)
    if (ok) {
      ElMessage.success('已接受该任务，可在「我的任务」查看进度')
      detailVisible.value = false
    } else {
      ElMessage.info('该任务当前不可接单')
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '接单失败，请稍后重试')
  }
}

function resetFilters() {
  keyword.value = ''
  activeCategory.value = '全部'
  activeRegion.value = '全部'
  activeUrgency.value = '全部'
  sortBy.value = 'latest'
  currentPage.value = 1
}

// 支持从首页带分类或任务 ID 跳转
watch(
  () => route.query,
  (query) => {
    if (typeof query.category === 'string' && categoryOptions.includes(query.category)) {
      activeCategory.value = query.category
    }
    if (typeof query.id === 'string') {
      const target = taskStore.findTask(query.id)
      if (target) openDetail(target)
    }
  },
  { immediate: true }
)

onMounted(async () => {
  try {
    await taskStore.loadTasks()
    const targetId = typeof route.query.id === 'string' ? route.query.id : ''
    if (targetId) {
      const target = taskStore.findTask(targetId)
      if (target) openDetail(target)
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '任务加载失败')
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="悬赏大厅"
      description="附近居民发布的互助需求都在这里。按分类、区域和紧急程度筛选，挑一个力所能及的任务。"
      :breadcrumb="[{ label: '首页', to: '/home' }, { label: '悬赏大厅' }]"
    >
      <template #actions>
        <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="router.push('/publish')">
          <el-icon><Plus /></el-icon> 发布悬赏
        </el-button>
      </template>
    </PageHeader>

    <!-- 分类导航 -->
    <section class="category-nav">
      <button
        v-for="item in categoryOptions"
        :key="item"
        type="button"
        class="category-chip"
        :class="{ active: activeCategory === item }"
        @click="activeCategory = item"
      >
        {{ item }}
        <small v-if="item !== '全部'">
          {{ taskStore.tasks.filter((task) => task.category === item).length }}
        </small>
      </button>
    </section>

    <!-- 筛选栏 -->
    <section class="filter-bar">
      <el-input
        v-model="keyword"
        class="search-input ticket-input"
        clearable
        placeholder="搜索任务标题、编号、技能或发布者"
        :prefix-icon="Search"
      />
      <el-select v-model="activeRegion" class="region-select" placeholder="选择区域">
        <el-option v-for="region in regionOptions" :key="region" :label="region === '全部' ? '全部区域' : region" :value="region" />
      </el-select>
      <el-select v-model="activeUrgency" class="urgency-select" placeholder="紧急程度">
        <el-option v-for="item in urgencyOptions" :key="item" :label="item === '全部' ? '全部紧急程度' : item" :value="item" />
      </el-select>
      <el-select v-model="sortBy" class="sort-select" placeholder="排序方式">
        <el-option v-for="item in sortOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <div class="filter-spacer"></div>
      <el-button text class="reset-button" @click="resetFilters">
        <el-icon><Filter /></el-icon> 重置筛选
      </el-button>
    </section>

    <!-- 结果统计 -->
    <div class="result-bar">
      <div>
        <span>共找到 <strong>{{ total }}</strong> 条需求</span>
        <el-divider direction="vertical" />
        <span class="result-tip">虚拟位置：阳光社区 · 演示区域</span>
      </div>
      <el-radio-group v-model="pageSize" size="small" class="page-size">
        <el-radio-button :value="6">每页 6 条</el-radio-button>
        <el-radio-button :value="9">每页 9 条</el-radio-button>
      </el-radio-group>
    </div>

    <!-- 任务卡片列表 -->
    <section v-if="pagedTasks.length" class="task-grid">
      <TaskCard
        v-for="task in pagedTasks"
        :key="task.id"
        :task="task"
        @select="openDetail"
        @action="openDetail"
      />
    </section>
    <EmptyState
      v-else
      title="没有找到符合条件的悬赏"
      description="试着调整分类、区域或关键词，或者先去发布一条自己的需求。"
      :icon="Tickets"
    >
      <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="resetFilters">清空筛选条件</el-button>
      <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="router.push('/publish')">发布悬赏</el-button>
    </EmptyState>

    <div v-if="total > pageSize" class="pagination-bar">
      <el-pagination
        v-model:current-page="currentPage"
        :page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next, jumper"
        background
      />
    </div>

    <!-- 任务详情 -->
    <el-dialog v-model="detailVisible" width="600px" title="任务详情" class="collage-dialog">
      <div v-if="currentTask" class="dialog-body">
        <div class="dialog-head">
          <el-tag effect="light">{{ currentTask.category }}</el-tag>
          <StatusTag :status="currentTask.urgency" :dot="false" />
          <StatusTag :status="currentTask.status" />
          <span class="dialog-id">编号 {{ currentTask.id }}</span>
        </div>
        <h2>{{ currentTask.title }}</h2>
        <p class="dialog-desc">{{ currentTask.description }}</p>

        <div class="dialog-tags">
          <el-tag v-for="tag in currentTask.tags" :key="tag" size="small" type="info" effect="plain">#{{ tag }}</el-tag>
        </div>

        <el-descriptions :column="2" size="small" class="dialog-meta" border>
          <el-descriptions-item label="悬赏金额">
            <span class="dialog-reward"><el-icon><Money /></el-icon> ¥{{ currentTask.reward }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="时间要求">{{ currentTask.deadline }}</el-descriptions-item>
          <el-descriptions-item label="任务区域"><el-icon><Location /></el-icon> {{ currentTask.location }}</el-descriptions-item>
          <el-descriptions-item label="模拟距离"><el-icon><Compass /></el-icon> {{ currentTask.distance }}</el-descriptions-item>
          <el-descriptions-item label="发布者">{{ currentTask.publisher }}</el-descriptions-item>
          <el-descriptions-item label="发布时间"><el-icon><Clock /></el-icon> {{ currentTask.createdAt }}</el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="detailVisible = false">稍后再说</el-button>
          <el-button @click="router.push('/messages')">
            <el-icon><ChatDotRound /></el-icon> 先聊聊
          </el-button>
          <el-button type="primary" @click="acceptTask">
            <el-icon><User /></el-icon> 接受任务
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.category-nav { display: flex; flex-wrap: wrap; gap: 8px; }
.category-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  border: 1.5px solid #e3d2b4;
  border-radius: 999px;
  color: var(--color-text-secondary);
  background: #fffdf7;
  font-size: var(--text-sm);
  font-weight: 600;
  cursor: pointer;
  transition: color var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast), transform var(--transition-fast);
}
.category-chip small {
  padding: 0 5px;
  border-radius: var(--radius-pill);
  color: var(--color-text-muted);
  background: var(--color-bg-hover);
  font-size: 9px;
}
.category-chip:hover { color: var(--color-primary-dark); border-color: var(--color-primary); background: var(--color-primary-soft); }
.category-chip.active {
  color: var(--color-primary-dark);
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  font-weight: 800;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.12);
  transform: rotate(-1deg);
}
.category-chip.active small { color: var(--color-primary-dark); background: #f6d9c9; }

.search-input { width: 300px; }
.region-select { width: 150px; }
.urgency-select { width: 160px; }
.sort-select { width: 140px; }
.reset-button { color: var(--color-text-muted); }

.result-bar { display: flex; align-items: center; justify-content: space-between; gap: 12px; color: var(--color-text-muted); font-size: var(--text-xs); }
.result-bar strong { color: var(--color-primary); font-family: var(--font-number); font-size: var(--text-base); }
.result-tip { color: var(--color-text-placeholder); }

.task-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 15px; }
.pagination-bar { display: flex; justify-content: flex-end; }

.dialog-head { display: flex; align-items: center; gap: 8px; }
.dialog-id { margin-left: auto; color: var(--color-text-placeholder); font-size: 10px; }
.dialog-body h2 { margin: 14px 0 10px; color: var(--color-text-primary); font-family: var(--font-slogan); font-size: var(--text-lg); font-weight: 900; }
.dialog-desc { margin: 0; color: var(--color-text-secondary); font-size: var(--text-sm); line-height: 1.9; }
.dialog-tags { display: flex; flex-wrap: wrap; gap: 7px; margin: 14px 0; }
.dialog-meta { margin-top: 6px; }
.dialog-reward { color: var(--color-primary-dark); font-family: var(--font-data); font-weight: 800; }
.dialog-footer { display: flex; justify-content: flex-end; gap: 10px; }

@media (max-width: 1280px) {
  .task-grid { grid-template-columns: repeat(2, 1fr); }
  .search-input { width: 240px; }
}
@media (max-width: 900px) {
  .task-grid { grid-template-columns: 1fr; }
  .search-input, .region-select, .urgency-select, .sort-select { width: 100%; }
  .result-bar { flex-direction: column; align-items: flex-start; }
}
</style>
