<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
import {
  Connection, MagicStick, Location, Aim, Refresh, Select,
  DataLine, User, Money, Clock, Tickets, Star
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import UserCard from '../../components/common/UserCard.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import LangTagInput from '../../components/common/LangTagInput.vue'
import LangTags from '../../components/common/LangTags.vue'
import { helpers as mockHelpers, type Helper } from '../../mock/matching'
import { useTaskStore } from '../../stores/task'
import { fetchCurrentUser, fetchUsers } from '../../api/user'
import { runMatch } from '../../api/match'
import { categories } from '../../mock/home'
import { currentLocale } from '../../i18n'
import { enumLabel } from '../../i18n/enums'
import { localizeDeadline, localizeLocation, localizeSkill } from '../../i18n/data'
import { formatNumber } from '../../utils/locale-format'
import { matchedLangTags } from '../../utils/lang-tags'
import { clearHomeMatchSnapshot, readHomeMatchSnapshot, type HomeMatchSnapshot } from '../../utils/homeMatch'

const router = useRouter()
const taskStore = useTaskStore()
const { t } = useI18n()

const taskId = ref(taskStore.tasks[0]?.id ?? '')
const maxDistance = ref(3)
const preferredCategories = ref<string[]>([])
const minRating = ref(0)
const maxResponse = ref(0)
const sortBy = ref<'score' | 'distance' | 'rating'>('score')
/** 匹配条件：沟通语言标签（用户自由填写；默认读取个人偏好，否则取所选任务的语言要求） */
const langTags = ref<string[]>([])
const langSuggestions = computed(() => tList<string>('langTag.suggestions'))
const profileLangTags = ref<string[]>([])
const langTouched = ref(false)
/** 后端 / 本地降级返回的语言条件说明（随语言切换刷新） */
const matchLangNote = ref('')
const matching = ref(false)
const searched = ref(false)
const stage = ref(0)
const progress = ref(0)
const helpers = ref<Helper[]>([])
let timer: ReturnType<typeof setInterval> | null = null

const categoryOptions = ref<string[]>(categories.map((item) => item.name))

interface MatchedHelper extends Helper {
  score: number
  reasons: string[]
}

const results = ref<MatchedHelper[]>([])

const selectedTask = computed(() => taskStore.tasks.find((task) => task.id === taskId.value) ?? taskStore.tasks[0])

/** 默认语言条件：个人语言偏好优先，其次所选任务的语言要求 */
function defaultLangTags(): string[] {
  if (profileLangTags.value.length) return [...profileLangTags.value]
  return [...(selectedTask.value?.langTags ?? [])]
}

watch(taskId, () => {
  if (!langTouched.value) langTags.value = defaultLangTags()
})

/** 语言条件提示：匹配中 / 结果 / 占位区共用，随语言切换自动重译 */
const langConditionText = computed(() => {
  const list = langTags.value.filter(Boolean)
  if (!list.length) return t('matching.langConditionNone')
  return t('matching.langConditionActive', { tags: list.join(' / ') })
})

function responseMinutes(helper: Helper): number {
  if (helper.responseMinutes != null) return helper.responseMinutes
  const match = /\d+/.exec(helper.responseTime)
  return match ? Number(match[0]) : 99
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

// 五个匹配阶段文案跟随语言切换
const stages = computed(() => [1, 2, 3, 4, 5].map((index) => ({
  key: index,
  title: t(`matching.stage${index}Title`),
  desc: t(`matching.stage${index}Desc`)
})))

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

const rangeLabel = computed(() => t('matching.fieldRange', { n: formatNumber(maxDistance.value) }))
const rewardText = computed(() =>
  currentLocale.value === 'en-US'
    ? `CNY ${formatNumber(selectedTask.value?.reward ?? 0)}`
    : `¥${formatNumber(selectedTask.value?.reward ?? 0)}`
)

function scrollToResults() {
  const target = document.querySelector('.result-column')
  const reduced = typeof window !== 'undefined' &&
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches
  target?.scrollIntoView({ behavior: reduced ? 'auto' : 'smooth', block: 'start' })
}

/** 匹配进度/结果的读屏播报：只存 key 与参数，切换语言后自动重译 */
const announceState = reactive<{ key: string; params: Record<string, unknown> }>({ key: '', params: {} })
const announce = computed(() => (announceState.key ? t(announceState.key, announceState.params) : ''))

async function say(key: string, params: Record<string, unknown> = {}) {
  announceState.key = ''
  await nextTick()
  announceState.params = params
  announceState.key = key
}

function mapCandidate(item: {
  id: string; name: string; avatar: string; category: string; skills: string[]
  distance: string; rating: number; helpedCount: number; responseTime: string
  intro: string; score: number; reasons: string[]
  langTags?: string[]; langMatched?: boolean; langMatchNote?: string
}): MatchedHelper {
  return {
    id: item.id,
    name: item.name,
    avatar: item.avatar,
    category: item.category,
    skills: item.skills,
    distance: item.distance,
    rating: item.rating,
    helpedCount: item.helpedCount,
    responseTime: item.responseTime,
    responseMinutes: responseMinutes({ responseTime: item.responseTime } as Helper),
    intro: item.intro,
    score: item.score,
    reasons: item.reasons,
    langTags: item.langTags ?? [],
    langMatched: Boolean(item.langMatched),
    langNote: item.langMatched ? (item.langMatchNote || '') : ''
  }
}

async function startMatching() {
  if (matching.value) return
  matching.value = true
  searched.value = false
  results.value = []
  stage.value = 0
  progress.value = 0
  // 语言条件存在时，播报里体现「正在匹配可 xx 沟通的附近邻居」；只在开始 / 结束各播报一次
  if (langTags.value.length) say('matching.announceStartLang', { tags: langTags.value.join(' / ') })
  else say('matching.announceStart')

  timer = setInterval(() => {
    progress.value = Math.min(96, progress.value + 4)
    stage.value = Math.min(stages.value.length - 1, Math.floor(progress.value / 20))
  }, 90)

  await new Promise((resolve) => setTimeout(resolve, 1800))
  if (timer) clearInterval(timer)
  timer = null
  progress.value = 100
  stage.value = stages.value.length - 1

  await new Promise((resolve) => setTimeout(resolve, 220))
  const apiStart = Date.now()
  const condition = [...langTags.value]
  try {
    const result = await runMatch(taskId.value || '', maxDistance.value, condition)
    matchCost.value = Date.now() - apiStart
    matchLangNote.value = result.langMatchNote || (condition.length ? langConditionText.value : '')
    results.value = result.candidates
      .map((item) => mapCandidate(item))
      .filter(matchesFilters)
    matching.value = false
    searched.value = true
    if (results.value.length) {
      if (condition.length) say('matching.announceDoneLang', { n: results.value.length, tags: condition.join(' / ') })
      else say('matching.announceDone', { n: results.value.length })
      ElMessage.success(t('matching.toastComplete', { n: results.value.length }))
      scrollToResults()
    } else {
      say('matching.announceNone')
      ElMessage.info(t('matching.toastNone'))
    }
  } catch {
    // 后端未启动时按当前条件使用本地候选数据降级，便于演示筛选、语言宽松匹配与排序
    matching.value = false
    searched.value = true
    const fallback: MatchedHelper[] = candidates.value.map((helper, index) => {
      const helperLangs = helper.langTags ?? []
      const matched = matchedLangTags(helperLangs, condition)
      const langMatched = matched.length > 0
      const baseScore = Math.max(60, Math.round(70 + helper.rating * 5 - responseMinutes(helper) * 2 - index))
      return {
        ...helper,
        responseMinutes: responseMinutes(helper),
        score: Math.max(60, Math.min(99, baseScore + (langMatched ? 6 : 0))),
        langTags: helperLangs,
        langMatched,
        langNote: langMatched ? t('matching.fallbackLangNote', { tags: matched.join(' / ') }) : '',
        reasons: [
          ...(langMatched ? [t('matching.fallbackReasonLanguage', { tags: matched.join(' / ') })] : []),
          t('matching.fallbackReasonCategory', { cat: enumLabel(helper.category, 'category') }),
          t('matching.fallbackReasonDistance', { d: helper.distance }),
          t('matching.fallbackReasonRating', { r: helper.rating })
        ]
      }
    })
    // 语言条件命中的邻居优先，其次按得分倒序（与后端排序口径一致）
    fallback.sort((a, b) => Number(Boolean(b.langMatched)) - Number(Boolean(a.langMatched)) || b.score - a.score)
    results.value = fallback
    matchLangNote.value = condition.length
      ? t('matching.langConditionActive', { tags: condition.join(' / ') })
      : t('matching.langConditionNone')
    if (results.value.length) {
      say('matching.announceDemo', { n: results.value.length })
      ElMessage.info(t('matching.toastDemo'))
      scrollToResults()
    } else {
      say('matching.announceNoneDemo')
      ElMessage.info(t('matching.toastNoneDemo'))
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
  langTouched.value = false
  langTags.value = defaultLangTags()
  matchLangNote.value = ''
  results.value = []
  searched.value = false
  stage.value = 0
  progress.value = 0
  say('matching.announceReset')
}

function contact(helper: Helper) {
  ElMessage.success(t('matching.toastContact', { name: helper.name }))
  router.push('/messages')
}

function viewProfile() {
  router.push('/profile')
}

/** 语言切换后，重新向后端取一次推荐理由（后端按 Accept-Language 返回本地化文案） */
async function refreshLocalizedReasons() {
  if (!searched.value || !results.value.length || matching.value) return
  try {
    const result = await runMatch(taskId.value || '', maxDistance.value, [...langTags.value])
    const ids = new Set(result.candidates.map((item) => item.id))
    matchLangNote.value = result.langMatchNote || ''
    results.value = results.value.map((item) => {
      const fresh = result.candidates.find((candidate) => candidate.id === item.id)
      if (!fresh || !ids.has(item.id)) return item
      return {
        ...item,
        reasons: fresh.reasons,
        langTags: fresh.langTags ?? item.langTags,
        langMatched: Boolean(fresh.langMatched),
        langNote: fresh.langMatched ? (fresh.langMatchNote || '') : ''
      }
    })
  } catch {
    // 后端不可用时保留本地演示数据（reason 已按当前语言生成）
    matchLangNote.value = langTags.value.length
      ? t('matching.langConditionActive', { tags: langTags.value.join(' / ') })
      : t('matching.langConditionNone')
  }
}

watch(currentLocale, () => {
  void refreshLocalizedReasons()
})

/** 接收首页「一键智能匹配」的结果快照，保证 /matching 打开即展示同一批候选人与条件 */
function applyHomeMatchSnapshot(snapshot: HomeMatchSnapshot) {
  if (snapshot.taskId && taskStore.tasks.some((task) => task.id === snapshot.taskId)) {
    taskId.value = snapshot.taskId
  }
  maxDistance.value = snapshot.maxDistance || 3
  langTouched.value = true
  langTags.value = [...snapshot.langTags]
  matchCost.value = snapshot.costMs

  // 首页请求尚未返回或失败时，自动按同一条件在匹配页重跑一次
  if (!snapshot.result) {
    void startMatching()
    return
  }

  searched.value = true
  matching.value = false
  stage.value = stages.value.length - 1
  progress.value = 100
  matchLangNote.value = snapshot.result.langMatchNote || (langTags.value.length ? langConditionText.value : '')
  results.value = snapshot.result.candidates
    .map((item) => mapCandidate(item))
    .filter(matchesFilters)

  if (results.value.length) {
    if (langTags.value.length) say('matching.announceDoneLang', { n: results.value.length, tags: langTags.value.join(' / ') })
    else say('matching.announceDone', { n: results.value.length })
  } else {
    say('matching.announceNone')
  }
  nextTick(() => scrollToResults())
}

onMounted(async () => {
  try {
    await taskStore.loadTasks()
    if (!taskId.value && taskStore.tasks.length) taskId.value = taskStore.tasks[0].id
  } catch {
    // 任务加载失败时仍允许使用已有数据
  }
  // 个人语言偏好：读取当前用户的沟通语言标签作为默认匹配条件；没有则回退到所选任务的语言要求
  try {
    const me = await fetchCurrentUser()
    const saved = ((me as unknown as { langTags?: string[] }).langTags ?? []).filter(Boolean)
    profileLangTags.value = saved
  } catch {
    // 未登录或接口不可用时忽略，回退到任务语言要求
  }
  // 个人偏好就绪后覆盖默认值（用户已手动改过语言条件则保持不变）
  if (!langTouched.value) langTags.value = defaultLangTags()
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
        responseTime: (user as unknown as { responseTime?: string }).responseTime || '',
        responseMinutes: Number(/\d+/.exec((user as unknown as { responseTime?: string }).responseTime || '10')?.[0] ?? 10),
        intro: (user as unknown as { intro?: string }).intro || '',
        langTags: ((user as unknown as { langTags?: string[] }).langTags ?? []).filter(Boolean)
      }))
  } catch {
    helpers.value = mockHelpers.map((item) => ({
      ...item,
      skills: [...item.skills],
      langTags: [...(item.langTags ?? [])],
      responseMinutes: Number(/\d+/.exec(item.responseTime)?.[0] ?? 10)
    }))
  }
  try {
    const list = await import('../../api/task').then((mod) => mod.fetchCategories())
    if (list.length) categoryOptions.value = list.map((item) => item.name)
  } catch {
    // 保留默认分类
  }

  // 从首页「查看匹配结果」进入时，应用首页已生成的条件与候选人结果
  const homeSnapshot = readHomeMatchSnapshot()
  if (homeSnapshot) {
    clearHomeMatchSnapshot()
    applyHomeMatchSnapshot(homeSnapshot)
  }
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('matching.title')"
      :description="t('matching.desc')"
      :breadcrumb="[{ label: t('nav.home'), to: '/home' }, { label: t('matching.title') }]"
    >
      <template #actions>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" :aria-label="t('matching.resetAria')" @click="resetForm">
          <el-icon aria-hidden="true"><Refresh /></el-icon> {{ t('matching.resetConditions') }}
        </el-button>
        <el-button
          type="primary"
          class="btn-sticker btn-sticker--sm"
          :loading="matching"
          :aria-busy="matching"
          :aria-label="t('matching.startTopAria')"
          @click="startMatching"
        >
          <el-icon aria-hidden="true"><MagicStick /></el-icon> {{ t('matching.startMatch') }}
        </el-button>
      </template>
    </PageHeader>

    <p class="sr-only" role="status" aria-live="polite">{{ announce }}</p>

    <div class="matching-layout">
      <!-- 左：条件配置 -->
      <section class="config-column" aria-labelledby="config-title">
        <div class="config-card">
          <h2 id="config-title"><el-icon aria-hidden="true"><Aim /></el-icon> {{ t('matching.configTitle') }}</h2>

          <el-form label-position="top" class="config-form" :aria-label="t('matching.formAria')">
            <el-form-item :label="t('matching.fieldTask')">
              <el-select v-model="taskId" class="full" size="large" :placeholder="t('matching.taskPlaceholder')" :aria-label="t('matching.fieldTask')">
                <el-option
                  v-for="task in taskStore.tasks"
                  :key="task.id"
                  :label="t('matching.taskOption', { title: task.title, category: enumLabel(task.category, 'category') })"
                  :value="task.id"
                />
              </el-select>
            </el-form-item>

            <el-form-item :label="t('matching.fieldLanguage')">
              <LangTagInput
                v-model="langTags"
                input-id="matching-lang-tags"
                :suggestions="langSuggestions"
                :aria-label="t('matching.fieldLanguage')"
                @change="langTouched = true"
              />
              <p class="lang-hint">{{ t('matching.langHint') }}</p>
            </el-form-item>

            <el-form-item :label="rangeLabel">
              <el-slider
                v-model="maxDistance"
                :min="0.5"
                :max="5"
                :step="0.5"
                show-stops
                :aria-label="t('matching.rangeAria', { n: formatNumber(maxDistance) })"
              />
              <span class="sr-only">{{ t('matching.rangeSr', { n: formatNumber(maxDistance) }) }}</span>
            </el-form-item>

            <el-form-item :label="t('matching.fieldCategory')">
              <div class="chip-group">
                <button
                  v-for="category in categoryOptions"
                  :key="category"
                  type="button"
                  class="chip"
                  :class="{ on: preferredCategories.includes(category) }"
                  :aria-pressed="preferredCategories.includes(category)"
                  @click="toggleCategory(category)"
                >
                  {{ enumLabel(category, 'category') }}
                </button>
              </div>
            </el-form-item>

            <el-form-item :label="t('matching.fieldCredit')">
              <div class="chip-group">
                <button type="button" class="chip" :class="{ on: minRating === 0 }" :aria-pressed="minRating === 0" @click="minRating = 0">{{ t('matching.anyLabel') }}</button>
                <button type="button" class="chip" :class="{ on: minRating === 4.5 }" :aria-pressed="minRating === 4.5" @click="minRating = 4.5">{{ t('matching.rating45') }}</button>
                <button type="button" class="chip" :class="{ on: minRating === 4.8 }" :aria-pressed="minRating === 4.8" @click="minRating = 4.8">{{ t('matching.rating48') }}</button>
              </div>
            </el-form-item>

            <el-form-item :label="t('matching.fieldResponse')">
              <div class="chip-group">
                <button type="button" class="chip" :class="{ on: maxResponse === 0 }" :aria-pressed="maxResponse === 0" @click="maxResponse = 0">{{ t('matching.anyLabel') }}</button>
                <button type="button" class="chip" :class="{ on: maxResponse === 10 }" :aria-pressed="maxResponse === 10" @click="maxResponse = 10">{{ t('matching.within10') }}</button>
                <button type="button" class="chip" :class="{ on: maxResponse === 15 }" :aria-pressed="maxResponse === 15" @click="maxResponse = 15">{{ t('matching.within15') }}</button>
              </div>
            </el-form-item>

            <el-form-item :label="t('matching.fieldSort')">
              <div class="chip-group">
                <button type="button" class="chip" :class="{ on: sortBy === 'score' }" :aria-pressed="sortBy === 'score'" @click="sortBy = 'score'">{{ t('matching.sortScore') }}</button>
                <button type="button" class="chip" :class="{ on: sortBy === 'distance' }" :aria-pressed="sortBy === 'distance'" @click="sortBy = 'distance'">{{ t('matching.sortDistance') }}</button>
                <button type="button" class="chip" :class="{ on: sortBy === 'rating' }" :aria-pressed="sortBy === 'rating'" @click="sortBy = 'rating'">{{ t('matching.sortRating') }}</button>
              </div>
            </el-form-item>

            <div class="candidate-strip">
              <div>
                <strong>{{ candidates.length }}</strong>
                <span>{{ t('matching.unitCandidates') }}</span>
              </div>
              <div class="strip-divider" aria-hidden="true"></div>
              <div>
                <strong>{{ helpers.length }}</strong>
                <span>{{ t('matching.unitOnline') }}</span>
              </div>
              <div class="strip-divider" aria-hidden="true"></div>
              <div>
                <strong>{{ matchCost === null ? '—' : `${matchCost}ms` }}</strong>
                <span>{{ t('matching.unitLastCost') }}</span>
              </div>
            </div>

            <el-button
              type="primary"
              size="large"
              class="match-button btn-sticker"
              :loading="matching"
              :aria-busy="matching"
              :aria-label="t('matching.startFormAria')"
              @click="startMatching"
            >
              <el-icon aria-hidden="true"><MagicStick /></el-icon> {{ t('matching.startMatch') }}
            </el-button>
          </el-form>

          <ul class="tips">
            <li v-for="tip in (tList<string>('matching.tips'))" :key="tip"><el-icon aria-hidden="true"><Select /></el-icon>{{ tip }}</li>
          </ul>
        </div>

        <div v-if="selectedTask" class="task-summary">
          <div class="summary-head">
            <h3><el-icon aria-hidden="true"><Tickets /></el-icon> {{ t('matching.currentTask') }}</h3>
            <StatusTag :status="selectedTask.status" />
          </div>
          <strong class="summary-title">{{ selectedTask.title }}</strong>
          <div class="summary-meta">
            <span><el-icon aria-hidden="true"><Money /></el-icon><span class="sr-only">{{ t('matching.rewardSr') }}</span>{{ rewardText }}</span>
            <span><el-icon aria-hidden="true"><Location /></el-icon><span class="sr-only">{{ t('matching.locationSr') }}</span>{{ localizeLocation(selectedTask.location) }}</span>
            <span><el-icon aria-hidden="true"><Clock /></el-icon><span class="sr-only">{{ t('matching.deadlineSr') }}</span>{{ localizeDeadline(selectedTask.deadline) }}</span>
          </div>
          <p>{{ selectedTask.description }}</p>
          <div class="summary-tags">
            <el-tag v-for="tag in selectedTask.tags" :key="tag" size="small" effect="plain">{{ localizeSkill(tag) }}</el-tag>
          </div>
          <div class="summary-langs">
            <span class="summary-langs-label">{{ t('matching.taskLangLabel') }}</span>
            <LangTags :tags="selectedTask.langTags" :max="3" show-empty size="xs" />
          </div>
        </div>
      </section>

      <!-- 右：匹配过程与结果 -->
      <section class="result-column" aria-labelledby="result-title">
        <h2 id="result-title" class="sr-only">{{ t('matching.resultTitle') }}</h2>

        <!-- 就近匹配雷达地图（装饰性示意，纯 CSS，读屏使用下方等价列表） -->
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
          <span class="map-caption">{{ t('matching.mapCaption') }}</span>
        </div>
        <div v-show="!matching" class="sr-only">
          <p>{{ t('matching.radarSrTitle') }}</p>
          <ul>
            <li>{{ t('matching.radarCenter', { loc: localizeLocation(selectedTask?.location) }) }}</li>
            <li>{{ t('matching.radarRings') }}</li>
            <li>{{ t('matching.radarNear80') }}</li>
            <li>{{ t('matching.radarNear120') }}</li>
            <li>{{ t('matching.radarNear260') }}</li>
          </ul>
        </div>

        <!-- 匹配动画 -->
        <div v-if="matching" class="matching-progress">
          <div class="progress-head">
            <span class="progress-icon" aria-hidden="true"><el-icon :size="22"><Connection /></el-icon></span>
            <div>
              <strong>{{ t('matching.progressTitle') }}</strong>
              <p>{{ t('matching.progressDesc', { n: candidates.length }) }}</p>
              <p class="lang-condition">{{ langConditionText }}</p>
            </div>
            <span class="progress-value" aria-hidden="true">{{ progress }}%</span>
          </div>
          <el-progress
            :percentage="progress"
            :show-text="false"
            :stroke-width="6"
            color="#C0492A"
            :aria-label="t('matching.progressAria', { p: progress })"
          />
          <ul class="stage-list">
            <li
              v-for="(item, index) in stages"
              :key="item.key"
              :class="{ done: index < stage, active: index === stage }"
            >
              <span class="stage-dot" aria-hidden="true"></span>
              <div>
                <strong>{{ item.title }}</strong>
                <small>{{ item.desc }}</small>
                <span class="sr-only">——{{ index < stage ? t('matching.stageDone') : index === stage ? t('matching.stageActive') : t('matching.stagePending') }}</span>
              </div>
            </li>
          </ul>
        </div>

        <template v-else-if="results.length">
          <div class="result-head">
            <div>
              <h2>{{ t('matching.resultTitle') }}</h2>
              <p v-if="summary">
                {{ t('matching.resultSub', { best: summary.best, avg: summary.average, count: summary.count }) }}
              </p>
              <p class="lang-condition done">{{ matchLangNote || langConditionText }}</p>
            </div>
            <el-tag effect="light">{{ t('matching.doneTag') }}</el-tag>
          </div>

          <div class="summary-metrics">
            <div><span>{{ t('matching.metricBest') }}</span><strong>{{ summary?.best }}%</strong></div>
            <div><span>{{ t('matching.metricAvg') }}</span><strong>{{ summary?.average }}%</strong></div>
            <div><span>{{ t('matching.metricCount') }}</span><strong>{{ summary?.count }}</strong></div>
            <div><span>{{ t('matching.metricRange') }}</span><strong>{{ formatNumber(maxDistance) }} km</strong></div>
          </div>

          <UserCard
            v-for="(helper, index) in sortedResults"
            :key="helper.id"
            :helper="helper"
            :score="helper.score"
            :reasons="helper.reasons"
            :best="index === 0"
            :action-text="t('matching.actionContact')"
            @contact="contact"
            @profile="viewProfile"
          />
        </template>

        <EmptyState
          v-else-if="searched"
          :title="t('matching.emptyTitle')"
          :description="t('matching.emptyDesc')"
          :icon="Connection"
        >
          <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="maxDistance = 5">{{ t('matching.widenRange') }}</el-button>
          <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="startMatching">{{ t('matching.rematch') }}</el-button>
        </EmptyState>

        <div v-else class="placeholder-card">
          <span class="placeholder-icon" aria-hidden="true"><el-icon :size="26"><DataLine /></el-icon></span>
          <strong>{{ t('matching.placeholderTitle') }}</strong>
          <p>{{ t('matching.placeholderDesc') }}</p>
          <p class="lang-condition preview">{{ langConditionText }}</p>
          <div class="placeholder-points">
            <span><el-icon aria-hidden="true"><User /></el-icon>{{ t('matching.pointSkill') }}</span>
            <span><el-icon aria-hidden="true"><Location /></el-icon>{{ t('matching.pointDistance') }}</span>
            <span><el-icon aria-hidden="true"><Star /></el-icon>{{ t('matching.pointCredit') }}</span>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped lang="scss">
html[lang='en-US'] .config-form :deep(.el-form-item__label) {
  letter-spacing: 0;
  line-height: 1.5;
}

/* 沟通语言条件：提示、进度与结果说明统一为暖色便签语气，长文本自动换行不溢出 */
.lang-hint { margin: 6px 0 0; color: var(--color-text-muted); font-size: 11px; line-height: 1.6; }
.lang-condition {
  margin: 4px 0 0;
  color: var(--color-text-secondary);
  font-size: var(--text-xs);
  font-weight: 600;
  line-height: 1.6;
  overflow-wrap: anywhere;
}
.lang-condition.done { color: var(--color-primary-dark); font-weight: 700; }
.lang-condition.preview { margin-top: 8px; color: var(--color-text-muted); }
.summary-langs {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 9px;
  min-width: 0;
}
.summary-langs-label { color: var(--color-text-muted); font-size: 11px; font-weight: 700; white-space: nowrap; }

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
  padding: 8px 13px;
  min-height: 36px;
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
.candidate-strip span { color: var(--color-text-muted); font-size: 11px; }
.strip-divider { width: 1px; height: 22px; background: var(--color-border-light); }
.match-button { width: 100%; margin-top: 2px; }
.tips { display: grid; gap: 7px; margin: 16px 0 0; padding: 13px 14px; border: 1.5px dashed #d8c39e; border-radius: 12px; background: #fdf6e7; list-style: none; }
.tips li { display: flex; align-items: flex-start; gap: 6px; color: #5b3d1c; font-size: 11px; line-height: 1.7; }
.tips .el-icon { margin-top: 2px; color: var(--color-success); font-size: 12px; }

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
.summary-meta { display: flex; flex-wrap: wrap; gap: 12px; color: var(--color-text-muted); font-size: 11px; }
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
.summary-metrics span { color: var(--color-text-muted); font-size: 11px; }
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
.progress-head p { margin: 4px 0 0; color: var(--color-text-muted); font-size: 11px; }
.progress-value { margin-left: auto; color: var(--color-primary-dark); font-family: var(--font-number); font-size: var(--text-xl); font-weight: 800; }
.stage-list { display: grid; gap: 12px; margin: 20px 0 0; padding: 0; list-style: none; }
/* 不用 opacity 表达未开始状态（会拉低文字对比度），改为颜色 + 文字状态 */
.stage-list li { display: flex; gap: 10px; }
.stage-list li.active strong { color: var(--color-primary-dark); }
.stage-list li:not(.done):not(.active) strong { color: var(--color-text-muted); }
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
.stage-list small { color: var(--color-text-muted); font-size: 11px; }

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
.placeholder-points span { display: flex; align-items: center; gap: 4px; color: var(--color-text-secondary); font-size: 11px; }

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
@media (max-width: 768px) {
  .config-column, .result-column { min-width: 0; }
  .config-card { padding: 14px 12px; overflow-wrap: anywhere; }
  .config-form :deep(.el-slider) { margin: 0 6px; }
  .result-head { flex-wrap: wrap; gap: 8px; }
  .result-head h2 { font-size: var(--text-md); }
  .summary-metrics { padding: 12px 10px; gap: 8px; }
  .summary-metrics div { min-width: 0; }
  .summary-metrics span { overflow-wrap: anywhere; }
  .summary-meta { gap: 8px; }
  .summary-langs-label { white-space: normal; }
  .notes { padding: 12px; }
  .tips { padding: 12px 11px; }
  .tips li { overflow-wrap: anywhere; }
  .matching-progress { padding: 16px 12px; }
  .progress-head { flex-wrap: wrap; gap: 8px; }
  .progress-head > div { flex: 1 1 140px; min-width: 0; }
  .progress-value { margin-left: 0; font-size: var(--text-lg); }
  .placeholder-card { padding: 36px 14px; }
  .match-map { height: 210px; border-width: 5px; }
  .match-map .ring-3 { width: 210px; height: 210px; }
  .match-map .ring-2 { width: 148px; height: 148px; }
  .map-tag { font-size: 9px; padding: 1px 5px; }
  .tag-1 { left: 12%; top: 24%; }
  .tag-2 { right: 8%; top: 60%; }
  .tag-3 { left: 58%; top: 14%; }
  .map-caption {
    left: 8px;
    bottom: 8px;
    max-width: calc(100% - 16px);
    font-size: 11px;
    padding: 3px 7px;
  }
}
</style>
