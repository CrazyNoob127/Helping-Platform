<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import {
  Search, Plus, Location, Clock, Compass, Filter,
  ChatDotRound, User, Money, Tickets
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import TaskCard from '../../components/common/TaskCard.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import LangTags from '../../components/common/LangTags.vue'
import { categories } from '../../mock/home'
import { useTaskStore } from '../../stores/task'
import type { HelpTask } from '../../mock/tasks'
import { enumLabel } from '../../i18n/enums'
import { currentLocale, tList } from '../../i18n'
import { localizeDeadline, localizeLocation, localizePerson, localizeRegion, localizeSkill } from '../../i18n/data'
import { formatNumber } from '../../utils/locale-format'
import { langTagMatches, taskMatchesLang } from '../../utils/lang-tags'

const route = useRoute()
const router = useRouter()
const taskStore = useTaskStore()
const { t } = useI18n()

const ALL = '全部'

const keyword = ref('')
const activeCategory = ref(ALL)
const activeRegion = ref(ALL)
const activeUrgency = ref(ALL)
/** 沟通语言筛选：自由关键词（支持逗号分隔多词、包含任一宽松匹配），空串表示全部 */
const activeLang = ref('')
const sortBy = ref<'latest' | 'reward' | 'distance'>('latest')
const currentPage = ref(1)
const pageSize = ref(6)
const detailVisible = ref(false)
const currentTask = ref<HelpTask | null>(null)

const categoryOptions = [ALL, ...categories.map((item) => item.name)]
const regionOptions = computed(() => {
  const set = new Set(taskStore.tasks.map((task) => task.location.split('·')[0].trim()))
  return [ALL, ...Array.from(set)]
})
const urgencyOptions = [ALL, '紧急', '普通']
// 常用语言快捷标签：随当前语言切换，点击后按原文作为筛选关键词（中英写法通过同义词互通）
const langSuggestions = computed(() => tList<string>('langTag.suggestions'))
const langFilterActive = computed(() => activeLang.value.trim().length > 0)
const isLangPreset = (preset: string) => langFilterActive.value && langTagMatches(preset, activeLang.value)
function toggleLangPreset(preset: string) {
  activeLang.value = isLangPreset(preset) ? '' : preset
}
// 排序选项的 label 用 computed 读取 t，语言切换后自动更新
const sortOptions = computed(() => [
  { label: t('taskHall.sortLatest'), value: 'latest' as const },
  { label: t('taskHall.sortReward'), value: 'reward' as const },
  { label: t('taskHall.sortDistance'), value: 'distance' as const }
])

/** 分类/紧急程度以中文枚举作为数据值，界面按当前语言显示 */
const categoryLabel = (value: string) => (value === ALL ? t('taskHall.all') : enumLabel(value, 'category'))
const urgencyLabel = (value: string) => (value === ALL ? t('taskHall.allUrgency') : enumLabel(value, 'urgency'))

const filteredTasks = computed(() => {
  const key = keyword.value.trim()
  const list = taskStore.tasks.filter((task) => {
    const matchCategory = activeCategory.value === ALL || task.category === activeCategory.value
    const matchRegion = activeRegion.value === ALL || task.location.startsWith(activeRegion.value)
    const matchUrgency = activeUrgency.value === ALL || task.urgency === activeUrgency.value
    const matchLang = taskMatchesLang(task.langTags, activeLang.value)
    const matchKeyword = !key
      || task.title.includes(key)
      || task.description.includes(key)
      || task.publisher.includes(key)
      || task.id.toLowerCase().includes(key.toLowerCase())
      || task.tags.some((tag) => tag.includes(key))
      || (task.langTags ?? []).some((tag) => tag.toLowerCase().includes(key.toLowerCase()))
    return matchCategory && matchRegion && matchUrgency && matchLang && matchKeyword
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

watch([keyword, activeCategory, activeRegion, activeUrgency, activeLang, sortBy, pageSize], () => {
  currentPage.value = 1
})

/* 结果数量播报：筛选变化后延迟 600ms 只播报一次，避免逐字键入时反复打断读屏 */
const announceState = reactive<{ key: string; params: Record<string, unknown> }>({ key: '', params: {} })
const resultAnnounce = computed(() => (announceState.key ? t(announceState.key, announceState.params) : ''))
let announceTimer: ReturnType<typeof setTimeout> | undefined
watch([total, currentPage], () => {
  if (announceTimer) clearTimeout(announceTimer)
  announceTimer = setTimeout(() => {
    announceState.key = 'taskHall.resultAnnounce'
    announceState.params = {
      total: total.value,
      page: currentPage.value,
      shown: pagedTasks.value.length
    }
  }, 600)
})
onBeforeUnmount(() => {
  if (announceTimer) clearTimeout(announceTimer)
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
      ElMessage.success(t('taskHall.accepted'))
      detailVisible.value = false
    } else {
      ElMessage.info(t('taskHall.notAcceptable'))
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('taskHall.acceptFailed'))
  }
}

function resetFilters() {
  keyword.value = ''
  activeCategory.value = ALL
  activeRegion.value = ALL
  activeUrgency.value = ALL
  activeLang.value = ''
  sortBy.value = 'latest'
  currentPage.value = 1
}

const rewardText = (value: number) => (currentLocale.value === 'en-US' ? `CNY ${formatNumber(value)}` : `¥${formatNumber(value)}`)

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
    ElMessage.error(error instanceof Error ? error.message : t('taskHall.loadFailed'))
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('taskHall.title')"
      :description="t('taskHall.desc')"
      :breadcrumb="[
        { label: t('nav.home'), to: '/home' },
        { label: t('taskHall.title') }
      ]"
    >
      <template #actions>
        <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="router.push('/publish')">
          <el-icon><Plus /></el-icon> {{ t('action.publish') }}
        </el-button>
      </template>
    </PageHeader>

    <!-- 分类导航 -->
    <nav class="category-nav" :aria-label="t('taskHall.categoryNavAria')">
      <button
        v-for="item in categoryOptions"
        :key="item"
        type="button"
        class="category-chip"
        :class="{ active: activeCategory === item }"
        :aria-pressed="activeCategory === item"
        @click="activeCategory = item"
      >
        {{ categoryLabel(item) }}
        <small v-if="item !== ALL" aria-hidden="true">
          {{ taskStore.tasks.filter((task) => task.category === item).length }}
        </small>
        <span v-if="item !== ALL" class="sr-only">
          {{ t('taskHall.categoryCount', { n: taskStore.tasks.filter((task) => task.category === item).length }) }}
        </span>
      </button>
    </nav>

    <!-- 筛选栏 -->
    <section class="filter-bar" :aria-label="t('taskHall.filterAria')">
      <el-input
        v-model="keyword"
        class="search-input ticket-input"
        clearable
        :placeholder="t('taskHall.searchPlaceholder')"
        :aria-label="t('taskHall.searchPlaceholder')"
        :prefix-icon="Search"
      />
      <el-select v-model="activeRegion" class="region-select" :placeholder="t('taskHall.regionPlaceholder')" :aria-label="t('taskHall.regionAria')">
        <el-option
          v-for="region in regionOptions"
          :key="region"
          :label="region === ALL ? t('taskHall.allRegions') : localizeRegion(region)"
          :value="region"
        />
      </el-select>
      <el-select v-model="activeUrgency" class="urgency-select" :placeholder="t('taskHall.urgencyPlaceholder')" :aria-label="t('taskHall.urgencyAria')">
        <el-option v-for="item in urgencyOptions" :key="item" :label="urgencyLabel(item)" :value="item" />
      </el-select>
      <el-select v-model="sortBy" class="sort-select" :placeholder="t('taskHall.sortPlaceholder')" :aria-label="t('taskHall.sortAria')">
        <el-option v-for="item in sortOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <div class="filter-spacer" aria-hidden="true"></div>
      <el-button text class="reset-button" :aria-label="t('taskHall.resetAria')" @click="resetFilters">
        <el-icon aria-hidden="true"><Filter /></el-icon> {{ t('taskHall.resetFilters') }}
      </el-button>
    </section>

    <!-- 沟通语言筛选：常用语言快捷标签 + 自由关键词，与分类 / 区域 / 紧急程度组合生效 -->
    <section class="lang-filter" :aria-label="t('taskHall.langFilterAria')">
      <span class="lang-filter-label">
        <el-icon aria-hidden="true"><ChatDotRound /></el-icon>
        {{ t('taskHall.langFilterLabel') }}
      </span>
      <div class="lang-chips" role="group" :aria-label="t('taskHall.langPresetsAria')">
        <button
          type="button"
          class="lang-chip"
          :class="{ active: !langFilterActive }"
          :aria-pressed="!langFilterActive"
          @click="activeLang = ''"
        >
          {{ t('taskHall.langAll') }}
        </button>
        <button
          v-for="preset in langSuggestions"
          :key="preset"
          type="button"
          class="lang-chip"
          :class="{ active: isLangPreset(preset) }"
          :aria-pressed="isLangPreset(preset)"
          @click="toggleLangPreset(preset)"
        >
          {{ preset }}
        </button>
      </div>
      <el-input
        v-model="activeLang"
        class="lang-search ticket-input"
        clearable
        :placeholder="t('taskHall.langPlaceholder')"
        :aria-label="t('taskHall.langInputAria')"
        :prefix-icon="Search"
      />
    </section>

    <!-- 结果统计 -->
    <div class="result-bar">
      <div>
        <span>{{ t('taskHall.resultFound', { n: total }) }}</span>
        <el-divider direction="vertical" />
        <span class="result-tip">{{ t('taskHall.locationTip') }}</span>
      </div>
      <el-radio-group v-model="pageSize" size="small" class="page-size" :aria-label="t('taskHall.pageSizeAria')">
        <el-radio-button :value="6">{{ t('taskHall.pageSize6') }}</el-radio-button>
        <el-radio-button :value="9">{{ t('taskHall.pageSize9') }}</el-radio-button>
      </el-radio-group>
    </div>
    <p class="sr-only" role="status" aria-live="polite">{{ resultAnnounce }}</p>

    <!-- 任务卡片列表 -->
    <section v-if="pagedTasks.length" class="task-grid" aria-labelledby="task-grid-title">
      <h2 id="task-grid-title" class="sr-only">{{ t('taskHall.gridAria', { page: currentPage }) }}</h2>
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
      :title="t('taskHall.emptyTitle')"
      :description="t('taskHall.emptyDesc')"
      :icon="Tickets"
    >
      <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="resetFilters">{{ t('taskHall.clearFilters') }}</el-button>
      <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="router.push('/publish')">{{ t('action.publish') }}</el-button>
    </EmptyState>

    <div v-if="total > pageSize" class="pagination-bar">
      <el-pagination
        v-model:current-page="currentPage"
        :page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next, jumper"
        :aria-label="t('taskHall.paginationAria')"
        background
      />
    </div>

    <!-- 任务详情 -->
    <el-dialog v-model="detailVisible" width="600px" :title="t('taskHall.detailTitle')" class="collage-dialog">
      <div v-if="currentTask" class="dialog-body">
        <div class="dialog-head">
          <el-tag effect="light">{{ enumLabel(currentTask.category, 'category') }}</el-tag>
          <StatusTag :status="currentTask.urgency" :dot="false" :prefix="t('task.urgencyPrefix')" />
          <StatusTag :status="currentTask.status" :prefix="t('task.statusPrefix')" />
          <span class="dialog-id">{{ t('taskHall.taskNo', { id: currentTask.id }) }}</span>
        </div>
        <h2>{{ currentTask.title }}</h2>
        <p class="dialog-desc">{{ currentTask.description }}</p>

        <div class="dialog-tags">
          <el-tag v-for="tag in currentTask.tags" :key="tag" size="small" type="info" effect="plain">#{{ localizeSkill(tag) }}</el-tag>
        </div>

        <div class="dialog-langs">
          <span class="dialog-langs-label">{{ t('taskHall.languages') }}</span>
          <LangTags :tags="currentTask.langTags" :max="5" show-empty :prefix-sr="t('task.languagePrefix')" />
        </div>

        <el-descriptions :column="2" size="small" class="dialog-meta" border>
          <el-descriptions-item :label="t('taskHall.reward')">
            <span class="dialog-reward"><el-icon aria-hidden="true"><Money /></el-icon> {{ rewardText(currentTask.reward) }}</span>
          </el-descriptions-item>
          <el-descriptions-item :label="t('taskHall.deadline')">{{ localizeDeadline(currentTask.deadline) }}</el-descriptions-item>
          <el-descriptions-item :label="t('taskHall.location')"><el-icon aria-hidden="true"><Location /></el-icon> {{ localizeLocation(currentTask.location) }}</el-descriptions-item>
          <el-descriptions-item :label="t('taskHall.distance')"><el-icon aria-hidden="true"><Compass /></el-icon> {{ currentTask.distance }}</el-descriptions-item>
          <el-descriptions-item :label="t('taskHall.publisher')">{{ localizePerson(currentTask.publisher) }}</el-descriptions-item>
          <el-descriptions-item :label="t('taskHall.publishedAt')"><el-icon aria-hidden="true"><Clock /></el-icon> {{ currentTask.createdAt }}</el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="detailVisible = false">{{ t('taskHall.later') }}</el-button>
          <el-button
            :aria-label="t('taskHall.chatAria', { title: currentTask?.title || t('taskHall.fallbackTask') })"
            @click="router.push('/messages')"
          >
            <el-icon aria-hidden="true"><ChatDotRound /></el-icon> {{ t('taskHall.chatFirst') }}
          </el-button>
          <el-button
            type="primary"
            :aria-label="t('taskHall.acceptAria', { title: currentTask?.title || '' })"
            @click="acceptTask"
          >
            <el-icon aria-hidden="true"><User /></el-icon> {{ t('taskHall.accept') }}
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
/* 英文筛选栏更宽：下拉框适当收窄，保证一行内不溢出 */
html[lang='en-US'] .region-select,
html[lang='en-US'] .urgency-select,
html[lang='en-US'] .sort-select {
  width: 156px;
}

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
  font-size: 11px;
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
.dialog-id { margin-left: auto; color: var(--color-text-placeholder); font-size: 11px; }
.dialog-body h2 { margin: 14px 0 10px; color: var(--color-text-primary); font-family: var(--font-slogan); font-size: var(--text-lg); font-weight: 900; }
.dialog-desc { margin: 0; color: var(--color-text-secondary); font-size: var(--text-sm); line-height: 1.9; }
.dialog-tags { display: flex; flex-wrap: wrap; gap: 7px; margin: 14px 0 0; }
.dialog-langs { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin: 10px 0 14px; min-width: 0; }
.dialog-langs-label { color: var(--color-text-muted); font-size: var(--text-xs); font-weight: 700; white-space: nowrap; }
.dialog-meta { margin-top: 0; }

/* 沟通语言筛选栏：票根风格快捷标签，自动换行不溢出 */
.lang-filter {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  border: 1.5px dashed #e0cdae;
  border-radius: 12px;
  background: #fffcf5;
  min-width: 0;
}
.lang-filter-label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--color-text-secondary);
  font-size: var(--text-xs);
  font-weight: 800;
  white-space: nowrap;
  flex-shrink: 0;
}
.lang-chips { display: flex; flex-wrap: wrap; gap: 7px; min-width: 0; }
.lang-chip {
  padding: 5px 11px;
  min-height: 32px;
  border: 1.5px solid #dfcba8;
  border-radius: 7px 10px 8px 9px / 9px 7px 10px 8px;
  color: var(--color-text-secondary);
  background: #fffdf7;
  font-size: var(--text-xs);
  font-weight: 700;
  line-height: 1.4;
  cursor: pointer;
  transition: color var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast);
}
.lang-chip:hover { color: var(--color-primary-dark); border-color: #b0803f; background: #fdf2e2; }
.lang-chip:focus-visible { outline: 2px solid var(--focus-ring); outline-offset: 2px; }
/* 选中态：芥末黄便签 + 深棕描边，始终延续暖色拼贴（不用冷蓝） */
.lang-chip.active {
  color: #4a2c0c;
  border-color: #5a3a17;
  background: #e8a838;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.16);
  transform: rotate(-0.8deg);
}
.lang-search { width: 260px; margin-left: auto; }
html[lang='en-US'] .lang-search { width: 300px; }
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
  .lang-search, html[lang='en-US'] .lang-search { width: 100%; margin-left: 0; }
}
@media (max-width: 640px) {
  .lang-filter { padding: 10px 11px; gap: 8px; }
  .lang-filter-label { width: 100%; }
  .lang-chip { padding: 5px 9px; font-size: 11px; }
}
/* 移动端：筛选栏单列、详情弹窗头部/底部自动换行、长内容不溢出 */
@media (max-width: 768px) {
  .filter-bar { padding: 12px; gap: 10px; }
  .filter-bar .filter-spacer { display: none; }
  .filter-spacer { display: none; }
  .reset-button { width: 100%; margin-left: 0 !important; }
  .category-nav { gap: 7px; }
  .category-chip { padding: 8px 11px; }
  .pagination-bar { justify-content: center; flex-wrap: wrap; min-width: 0; max-width: 100%; }
  .dialog-head { flex-wrap: wrap; gap: 6px; }
  .dialog-id { margin-left: 0; width: 100%; }
  .dialog-body h2 { margin: 10px 0 8px; font-size: 17px; line-height: 1.45; overflow-wrap: anywhere; }
  .dialog-desc { line-height: 1.75; overflow-wrap: anywhere; }
  .dialog-tags { gap: 6px; }
  .dialog-langs-label { white-space: normal; }
  .dialog-footer .el-button { margin-left: 0; }
}
@media (prefers-reduced-motion: reduce) {
  .lang-chip { transition: none; }
  .lang-chip.active { transform: none; }
}
</style>
