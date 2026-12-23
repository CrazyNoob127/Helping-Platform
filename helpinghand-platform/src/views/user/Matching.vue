<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Connection, MagicStick, Location, Aim, Refresh, Select,
  DataLine, User, Money, Clock, Tickets, Star
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import UserCard from '../../components/common/UserCard.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import { helpers as mockHelpers, matchingTips, type Helper } from '../../mock/matching'
import { useTaskStore } from '../../stores/task'
import { fetchUsers } from '../../api/user'
import { runMatch } from '../../api/match'

const router = useRouter()
const taskStore = useTaskStore()

const taskId = ref(taskStore.tasks[0]?.id ?? '')
const maxDistance = ref(3)
const preferredCategories = ref<string[]>([])
const minRating = ref(0)
const maxResponse = ref(0)
const sortBy = ref<'score' | 'distance' | 'rating'>('score')
const matching = ref(false)
const searched = ref(false)
const stage = ref(0)
const progress = ref(0)
const helpers = ref<Helper[]>([])
let timer: ReturnType<typeof setInterval> | null = null

const categoryOptions = ['生活帮助', '代买代办', '技能服务', '陪伴关怀', '学习辅导']

interface MatchedHelper extends Helper {
  score: number
  reasons: string[]
}

const results = ref<MatchedHelper[]>([])

const selectedTask = computed(() => taskStore.tasks.find((task) => task.id === taskId.value) ?? taskStore.tasks[0])

function responseMinutes(helper: Helper): number {
  const match = /(\d+)\s*分钟/.exec(helper.responseTime)
  return match ? Number(match[1]) : 99
}

function matchesFilters(helper: Helper): boolean {
  if (Number.parseFloat(helper.distance) > maxDistance.value) return false
  if (
    preferredCategories.value.length &&
    !preferredCategories.value.includes(helper.category) &&
    !helper.skills.some((skill) => preferredCategories.value.includes(skill))
  ) return false
  if (minRating.value > 0 && helper.rating < minRating.value) return false
  if (maxResponse.value > 0 && responseMinutes(helper) > maxResponse.value) return false
  return true
}

const candidates = computed(() => helpers.value.filter(matchesFilters))

const sortedResults = computed(() => {
  const arr = [...results.value]
  if (sortBy.value === 'distance') {
    arr.sort((a, b) => Number.parseFloat(a.distance) - Number.parseFloat(b.distance))
  } else if (sortBy.value === 'rating') {
    arr.sort((a, b) => b.rating - a.rating)
  }
  return arr
})

function toggleCategory(category: string) {
  preferredCategories.value = preferredCategories.value.includes(category)
    ? preferredCategories.value.filter((item) => item !== category)
    : [...preferredCategories.value, category]
}

const stages = [
  { title: '解析任务需求', desc: '识别分类、区域与技能要求' },
  { title: '计算模拟距离', desc: '按虚拟社区距离换算通勤成本' },
  { title: '匹配技能标签', desc: '比对候选伙伴的历史技能记录' },
  { title: '评估信用评分', desc: '综合评分、完成率与响应速度' },
  { title: '生成推荐名单', desc: '输出匹配得分与推荐理由' }
]

// 上一次调用后端匹配接口的真实耗时（毫秒），未匹配过则为空
const matchCost = ref<number | null>(null)

const summary = computed(() => {
  if (!results.value.length) return null
  const total = results.value.reduce((sum, item) => sum + item.score, 0)
  return {
    best: results.value[0].score,
    average: Math.round(total / results.value.length),
    count: results.value.length
  }
})

function scrollToResults() {
  document.querySelector('.result-column')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

async function startMatching() {
  if (matching.value) return
  matching.value = true
  searched.value = false
  results.value = []
  stage.value = 0
  progress.value = 0

  timer = setInterval(() => {
    progress.value = Math.min(96, progress.value + 4)
    stage.value = Math.min(stages.length - 1, Math.floor(progress.value / 20))
  }, 90)

  await new Promise((resolve) => setTimeout(resolve, 1800))
  if (timer) clearInterval(timer)
  timer = null
  progress.value = 100
  stage.value = stages.length - 1

  await new Promise((resolve) => setTimeout(resolve, 220))
  const apiStart = Date.now()
  try {
    const result = await runMatch(taskId.value || '', maxDistance.value)
    matchCost.value = Date.now() - apiStart
    results.value = result.candidates
      .map((item) => ({
        id: item.id,
        name: item.name,
        avatar: item.avatar,
        category: item.category,
        skills: item.skills,
        distance: item.distance,
        rating: item.rating,
        helpedCount: item.helpedCount,
        responseTime: item.responseTime,
        intro: item.intro,
        score: item.score,
        reasons: item.reasons
      }))
      .filter(matchesFilters)
    matching.value = false
    searched.value = true
    if (results.value.length) {
      ElMessage.success(`匹配完成，为你推荐 ${results.value.length} 位互助伙伴`)
      scrollToResults()
    } else {
      ElMessage.info('当前范围内没有可匹配的伙伴，试着放宽搜索范围')
    }
  } catch {
    // 后端未启动时按当前条件使用本地候选数据降级，便于演示筛选与排序
    matching.value = false
    searched.value = true
    results.value = candidates.value.map((helper, index) => ({
      ...helper,
      score: Math.max(60, Math.round(70 + helper.rating * 5 - responseMinutes(helper) * 2 - index)),
      reasons: [`${helper.category} 技能匹配`, `距离约 ${helper.distance}`, `历史评分 ${helper.rating} 分`]
    }))
    if (results.value.length) {
      ElMessage.info('演示环境：已按当前筛选条件使用本地候选数据匹配')
    } else {
      ElMessage.info('当前条件下没有可匹配的伙伴，试着放宽筛选')
    }
  }
}

function resetForm() {
  taskId.value = taskStore.tasks[0]?.id ?? ''
  maxDistance.value = 3
  preferredCategories.value = []
  minRating.value = 0
  maxResponse.value = 0
  sortBy.value = 'score'
  results.value = []
  searched.value = false
  stage.value = 0
  progress.value = 0
}

function contact(helper: Helper) {
  ElMessage.success(`已向 ${helper.name} 发起沟通请求（演示）`)
  router.push('/messages')
}

function viewProfile() {
  router.push('/profile')
}

onMounted(async () => {
  try {
    await taskStore.loadTasks()
    if (!taskId.value && taskStore.tasks.length) taskId.value = taskStore.tasks[0].id
  } catch {
    // 任务加载失败时仍允许使用已有数据
  }
  try {
    const users = await fetchUsers()
    helpers.value = users
      .filter((user) => user.role !== '管理员')
      .map((user) => ({
        id: user.id,
        name: user.name,
        avatar: user.avatar,
        category: (user as unknown as { mainCategory?: string }).mainCategory || '生活帮助',
        skills: user.skills ?? [],
        distance: `${Number((user as unknown as { distanceKm?: number }).distanceKm ?? 3).toFixed(2)} km`,
        rating: Number(user.rating ?? 5),
        helpedCount: user.helpedCount ?? 0,
        responseTime: (user as unknown as { responseTime?: string }).responseTime || '平均 10 分钟响应',
        intro: (user as unknown as { intro?: string }).intro || ''
      }))
  } catch {
    helpers.value = mockHelpers.map((item) => ({ ...item, skills: [...item.skills] }))
  }
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="智能匹配"
      description="平台会按模拟距离、技能标签、历史评分与任务完成率计算匹配得分，为你的悬赏推荐最合适的互助伙伴。"
      :breadcrumb="[{ label: '首页', to: '/home' }, { label: '智能匹配' }]"
    >
      <template #actions>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="resetForm">
          <el-icon><Refresh /></el-icon> 重置条件
        </el-button>
        <el-button type="primary" class="btn-sticker btn-sticker--sm" :loading="matching" @click="startMatching">
          <el-icon><MagicStick /></el-icon> 开始智能匹配
        </el-button>
      </template>
    </PageHeader>

    <div class="matching-layout">
      <!-- 左：条件配置 -->
      <section class="config-column">
        <div class="config-card">
          <h2><el-icon><Aim /></el-icon> 匹配条件</h2>

          <el-form label-position="top" class="config-form">
            <el-form-item label="选择要匹配的悬赏任务">
              <el-select v-model="taskId" class="full" size="large" placeholder="选择任务">
                <el-option
                  v-for="task in taskStore.tasks"
                  :key="task.id"
                  :label="`${task.title}（${task.category}）`"
                  :value="task.id"
                />
              </el-select>
            </el-form-item>

            <el-form-item :label="`模拟搜索范围：${maxDistance} km 以内`">
              <el-slider v-model="maxDistance" :min="0.5" :max="5" :step="0.5" show-stops />
            </el-form-item>

            <el-form-item label="分类偏好（可多选，不选为不限）">
              <div class="chip-group">
                <button
                  v-for="category in categoryOptions"
                  :key="category"
                  type="button"
                  class="chip"
                  :class="{ on: preferredCategories.includes(category) }"
                  @click="toggleCategory(category)"
                >
                  {{ category }}
                </button>
              </div>
            </el-form-item>

            <el-form-item label="伙伴信用门槛">
              <div class="chip-group">
                <button type="button" class="chip" :class="{ on: minRating === 0 }" @click="minRating = 0">不限</button>
                <button type="button" class="chip" :class="{ on: minRating === 4.5 }" @click="minRating = 4.5">≥ 4.5</button>
                <button type="button" class="chip" :class="{ on: minRating === 4.8 }" @click="minRating = 4.8">≥ 4.8</button>
              </div>
            </el-form-item>

            <el-form-item label="响应速度上限">
              <div class="chip-group">
                <button type="button" class="chip" :class="{ on: maxResponse === 0 }" @click="maxResponse = 0">不限</button>
                <button type="button" class="chip" :class="{ on: maxResponse === 10 }" @click="maxResponse = 10">10 分钟内</button>
                <button type="button" class="chip" :class="{ on: maxResponse === 15 }" @click="maxResponse = 15">15 分钟内</button>
              </div>
            </el-form-item>

            <el-form-item label="结果排序">
              <div class="chip-group">
                <button type="button" class="chip" :class="{ on: sortBy === 'score' }" @click="sortBy = 'score'">综合得分</button>
                <button type="button" class="chip" :class="{ on: sortBy === 'distance' }" @click="sortBy = 'distance'">距离最近</button>
                <button type="button" class="chip" :class="{ on: sortBy === 'rating' }" @click="sortBy = 'rating'">评分最高</button>
              </div>
            </el-form-item>

            <div class="candidate-strip">
              <div>
                <strong>{{ candidates.length }}</strong>
                <span>位候选伙伴</span>
              </div>
              <div class="strip-divider"></div>
              <div>
                <strong>{{ helpers.length }}</strong>
                <span>平台在线伙伴</span>
              </div>
              <div class="strip-divider"></div>
              <div>
                <strong>{{ matchCost === null ? '—' : `${matchCost}ms` }}</strong>
                <span>上次匹配耗时</span>
              </div>
            </div>

            <el-button type="primary" size="large" class="match-button btn-sticker" :loading="matching" @click="startMatching">
              <el-icon><MagicStick /></el-icon> 开始智能匹配
            </el-button>
          </el-form>

          <ul class="tips">
            <li v-for="tip in matchingTips" :key="tip"><el-icon><Select /></el-icon>{{ tip }}</li>
          </ul>
        </div>

        <div v-if="selectedTask" class="task-summary">
          <div class="summary-head">
            <h3><el-icon><Tickets /></el-icon> 当前匹配任务</h3>
            <StatusTag :status="selectedTask.status" />
          </div>
          <strong class="summary-title">{{ selectedTask.title }}</strong>
          <div class="summary-meta">
            <span><el-icon><Money /></el-icon>¥{{ selectedTask.reward }}</span>
            <span><el-icon><Location /></el-icon>{{ selectedTask.location }}</span>
            <span><el-icon><Clock /></el-icon>{{ selectedTask.deadline }}</span>
          </div>
          <p>{{ selectedTask.description }}</p>
          <div class="summary-tags">
            <el-tag v-for="tag in selectedTask.tags" :key="tag" size="small" effect="plain">{{ tag }}</el-tag>
          </div>
        </div>
      </section>

      <!-- 右：匹配过程与结果 -->
      <section class="result-column">
        <!-- 就近匹配雷达地图（装饰性示意，纯 CSS） -->
        <div v-show="!matching" class="radar-map-card match-map" aria-hidden="true">
          <div class="map-grid"></div>
          <span class="radar-ring ring-1"></span>
          <span class="radar-ring ring-2"></span>
          <span class="radar-ring ring-3"></span>
          <span class="map-pin"><el-icon><Location /></el-icon></span>
          <span class="map-node node-1"></span>
          <span class="map-node node-2"></span>
          <span class="map-node node-3"></span>
          <span class="map-tag tag-1">120m</span>
          <span class="map-tag tag-2">260m</span>
          <span class="map-tag tag-3">80m</span>
          <span class="map-caption">📍 任务地点 · 就近匹配最近邻居</span>
        </div>
        <!-- 匹配动画 -->
        <div v-if="matching" class="matching-progress">
          <div class="progress-head">
            <span class="progress-icon"><el-icon :size="22"><Connection /></el-icon></span>
            <div>
              <strong>正在为你计算最佳匹配</strong>
              <p>正在扫描 {{ candidates.length }} 位候选伙伴，请稍候…</p>
            </div>
            <span class="progress-value">{{ progress }}%</span>
          </div>
          <el-progress :percentage="progress" :show-text="false" :stroke-width="6" color="#D45832" />
          <ul class="stage-list">
            <li v-for="(item, index) in stages" :key="item.title" :class="{ done: index < stage, active: index === stage }">
              <span class="stage-dot"></span>
              <div>
                <strong>{{ item.title }}</strong>
                <small>{{ item.desc }}</small>
              </div>
            </li>
          </ul>
        </div>

        <template v-else-if="results.length">
          <div class="result-head">
            <div>
              <h2>推荐伙伴</h2>
              <p v-if="summary">
                匹配度最高 {{ summary.best }}%，平均 {{ summary.average }}%，共 {{ summary.count }} 位候选
              </p>
            </div>
            <el-tag effect="light">匹配完成</el-tag>
          </div>

          <div class="summary-metrics">
            <div><span>最高匹配分</span><strong>{{ summary?.best }}%</strong></div>
            <div><span>平均匹配分</span><strong>{{ summary?.average }}%</strong></div>
            <div><span>候选人数</span><strong>{{ summary?.count }}</strong></div>
            <div><span>搜索范围</span><strong>{{ maxDistance }} km</strong></div>
          </div>

          <UserCard
            v-for="(helper, index) in sortedResults"
            :key="helper.id"
            :helper="helper"
            :score="helper.score"
            :reasons="helper.reasons"
            :best="index === 0"
            action-text="发起沟通"
            @contact="contact"
            @profile="viewProfile"
          />
        </template>

        <EmptyState
          v-else-if="searched"
          title="当前范围内没有匹配结果"
          description="可以放宽模拟搜索范围，或换一个分类更贴近的任务再试一次。"
          :icon="Connection"
        >
          <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="maxDistance = 5">扩大到 5 km</el-button>
          <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="startMatching">重新匹配</el-button>
        </EmptyState>

        <div v-else class="placeholder-card">
          <span class="placeholder-icon"><el-icon :size="26"><DataLine /></el-icon></span>
          <strong>还没有开始匹配</strong>
          <p>左侧选择任务并设置模拟搜索范围后，点击「开始智能匹配」，这里会展示匹配过程与推荐结果。</p>
          <div class="placeholder-points">
            <span><el-icon><User /></el-icon>技能标签匹配</span>
            <span><el-icon><Location /></el-icon>模拟距离评分</span>
            <span><el-icon><Star /></el-icon>信用与评价加权</span>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped lang="scss">
.matching-layout { display: grid; grid-template-columns: minmax(320px, 0.9fr) minmax(0, 1.55fr); gap: 18px; align-items: start; }
.config-column { display: grid; gap: 14px; position: sticky; top: 90px; }
.config-card, .task-summary {
  padding: 20px 22px;
  border: 1.5px solid #e3d2b4;
  border-radius: 16px;
  background: linear-gradient(170deg, #fffdf7, #fbf3e2);
  box-shadow: var(--shadow-sm);
}
.config-card h2 {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0 0 16px;
  color: var(--color-text-primary);
  font-family: var(--font-slogan);
  font-size: var(--text-lg);
  font-weight: 900;
}
.config-card h2 .el-icon { color: var(--color-primary); }
.config-form :deep(.el-form-item__label) { padding-bottom: 6px; }
.config-form :deep(.el-select__wrapper) { background: #fdf6e7; box-shadow: 0 0 0 1.5px #e0c9a4 inset; border-radius: 10px; }
.config-form :deep(.el-select__wrapper.is-focused) { box-shadow: 0 0 0 1.5px #d45832 inset, 0 0 0 3px rgba(212, 88, 50, 0.14); }
.config-form :deep(.el-slider__bar) { background: var(--color-primary); }
.config-form :deep(.el-slider__button) { border-color: var(--color-primary); }
.full { width: 100%; }
.chip-group { display: flex; flex-wrap: wrap; gap: 8px; }
.chip {
  padding: 6px 12px;
  border: 1.5px solid #d8c39e;
  border-radius: 9px;
  background: #fffdf7;
  color: #6b4f3a;
  font-size: var(--text-xs);
  font-weight: 600;
  cursor: pointer;
  transition: color var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast), box-shadow var(--transition-fast), transform var(--transition-fast);
}
.chip:hover { border-color: var(--color-primary); color: var(--color-primary-dark); }
.chip.on {
  border-color: #2a1b12;
  background: var(--color-primary);
  color: #fff8ec;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.85);
  transform: rotate(-1deg);
}
.candidate-strip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin: 4px 0 16px;
  padding: 12px 14px;
  border-radius: var(--radius-md);
  background: var(--color-bg-subtle);
}
.candidate-strip div { display: grid; gap: 2px; }
.candidate-strip strong { color: var(--color-primary); font-family: var(--font-number); font-size: var(--text-lg); }
.candidate-strip span { color: var(--color-text-muted); font-size: 9px; }
.strip-divider { width: 1px; height: 22px; background: var(--color-border-light); }
.match-button { width: 100%; margin-top: 2px; }
.tips { display: grid; gap: 7px; margin: 16px 0 0; padding: 13px 14px; border: 1.5px dashed #d8c39e; border-radius: 12px; background: #fdf6e7; list-style: none; }
.tips li { display: flex; align-items: flex-start; gap: 6px; color: #6b4f3a; font-size: 10px; line-height: 1.7; }
.tips .el-icon { margin-top: 2px; color: var(--color-success); font-size: 11px; }

.task-summary { display: grid; gap: 9px; }
.summary-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.summary-head h3 {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  color: var(--color-text-primary);
  font-size: var(--text-base);
}
.summary-title { color: var(--color-text-primary); font-size: var(--text-base); line-height: 1.5; }
.summary-meta { display: flex; flex-wrap: wrap; gap: 12px; color: var(--color-text-muted); font-size: 10px; }
.summary-meta span { display: flex; align-items: center; gap: 4px; }
.task-summary p { margin: 0; color: var(--color-text-muted); font-size: var(--text-xs); line-height: 1.8; }
.summary-tags { display: flex; flex-wrap: wrap; gap: 6px; }

.result-column { display: flex; flex-direction: column; gap: 14px; min-width: 0; }
.result-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding: 0 2px; }
.result-head h2 { margin: 0; color: var(--color-text-primary); font-family: var(--font-slogan); font-size: var(--text-lg); font-weight: 900; }
.result-head p { margin: 6px 0 0; color: var(--color-text-muted); font-size: var(--text-xs); }
.summary-metrics {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  padding: 14px 16px;
  border: 1.5px solid #e3d2b4;
  border-radius: 14px;
  background: linear-gradient(170deg, #fffdf7, #fbf3e2);
  box-shadow: var(--shadow-xs);
}
.summary-metrics div { display: grid; gap: 3px; }
.summary-metrics span { color: var(--color-text-muted); font-size: 10px; }
.summary-metrics strong { color: var(--color-text-primary); font-family: var(--font-number); font-size: var(--text-md); font-weight: 700; }

.matching-progress {
  padding: 22px 24px;
  border: 1.5px solid #e3d2b4;
  border-radius: 16px;
  background: linear-gradient(180deg, #fbf3e2, #fffdf7 60%);
  box-shadow: var(--shadow-sm);
}
.progress-head { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; }
.progress-icon {
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border-radius: var(--radius-md);
  color: var(--color-primary);
  background: var(--color-primary-soft-2);
}
.progress-head strong { color: var(--color-text-primary); font-size: var(--text-base); }
.progress-head p { margin: 4px 0 0; color: var(--color-text-muted); font-size: 10px; }
.progress-value { margin-left: auto; color: var(--color-primary); font-family: var(--font-number); font-size: var(--text-xl); font-weight: 800; }
.stage-list { display: grid; gap: 12px; margin: 20px 0 0; padding: 0; list-style: none; }
.stage-list li { display: flex; gap: 10px; opacity: 0.45; transition: opacity var(--transition-base); }
.stage-list li.active { opacity: 1; }
.stage-list li.done { opacity: 0.85; }
.stage-dot {
  width: 8px;
  height: 8px;
  margin-top: 5px;
  border-radius: 50%;
  background: var(--color-border);
  flex-shrink: 0;
}
.stage-list li.active .stage-dot { background: var(--color-primary); box-shadow: 0 0 0 4px var(--color-primary-soft); }
.stage-list li.done .stage-dot { background: var(--color-success); }
.stage-list strong { display: block; color: var(--color-text-primary); font-size: var(--text-xs); }
.stage-list small { color: var(--color-text-muted); font-size: 10px; }

.placeholder-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 64px 24px;
  border: 1.5px dashed #c9a876;
  border-radius: 16px;
  background: #fbf4e6;
  text-align: center;
}
.placeholder-icon {
  width: 58px;
  height: 58px;
  display: grid;
  place-items: center;
  border-radius: var(--radius-lg);
  color: var(--color-primary);
  background: var(--color-primary-soft);
}
.placeholder-card strong { color: var(--color-text-primary); font-size: var(--text-base); }
.placeholder-card p { max-width: 420px; margin: 0; color: var(--color-text-muted); font-size: var(--text-xs); line-height: 1.8; }
.placeholder-points { display: flex; flex-wrap: wrap; justify-content: center; gap: 14px; margin-top: 4px; }
.placeholder-points span { display: flex; align-items: center; gap: 4px; color: var(--color-text-secondary); font-size: 10px; }

/* 就近匹配雷达地图 */
.match-map { height: 232px; border-width: 6px; }
.match-map .ring-1 { width: 96px; height: 96px; }
.match-map .ring-2 { width: 168px; height: 168px; }
.match-map .ring-3 { width: 238px; height: 238px; }
.map-pin {
  position: absolute; left: 50%; top: 50%; z-index: 3;
  width: 30px; height: 30px; display: grid; place-items: center;
  transform: translate(-50%, -58%);
  border-radius: 50% 50% 50% 0;
  background: #d45832; color: #fff8ec; border: 2px solid #2a1b12;
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.5);
}
.map-pin .el-icon { font-size: 16px; }
.map-node {
  position: absolute; z-index: 2; width: 12px; height: 12px; border-radius: 50%;
  background: #6f7d4e; border: 2px solid #fffdf7; box-shadow: 0 0 0 3px rgba(111, 125, 78, 0.25);
}
.node-1 { left: 30%; top: 34%; }
.node-2 { right: 26%; top: 58%; background: #e8a838; box-shadow: 0 0 0 3px rgba(232, 168, 56, 0.28); }
.node-3 { left: 58%; top: 24%; background: #b84a39; box-shadow: 0 0 0 3px rgba(184, 74, 57, 0.25); }
.map-tag {
  position: absolute; z-index: 3; padding: 1px 7px;
  border: 1.5px solid #2a1b12; border-radius: 6px; background: #fffdf7;
  font-family: var(--font-data); font-size: 10px; font-weight: 800; color: #b8432a;
  box-shadow: 1.5px 1.5px 0 rgba(42, 27, 18, 0.8);
}
.tag-1 { left: 23%; top: 27%; }
.tag-2 { right: 17%; top: 60%; color: #55633a; }
.tag-3 { left: 60%; top: 17%; }
.map-caption {
  position: absolute; left: 12px; bottom: 10px; z-index: 3;
  font-family: var(--font-note); font-size: 12px; color: #5b3d1c;
  background: rgba(255, 253, 247, 0.88); border: 1px dashed #c9a876; border-radius: 8px; padding: 3px 10px;
}

@media (max-width: 1180px) {
  .matching-layout { grid-template-columns: 1fr; }
  .config-column { position: static; grid-template-columns: 1fr 1fr; align-items: start; }
}
@media (max-width: 900px) {
  .config-column { grid-template-columns: 1fr; }
  .summary-metrics { grid-template-columns: repeat(2, 1fr); }
}
</style>
