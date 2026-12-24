<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import {
  ArrowRight, Plus, Connection, Location, Star, Bell, Document
} from '@element-plus/icons-vue'
import TaskCard from '../../components/common/TaskCard.vue'
import LangTags from '../../components/common/LangTags.vue'
import MatchCore from '../../components/home/MatchCore.vue'
import { fetchOverview, type OverviewActivity, type OverviewAnnouncement } from '../../api/overview'
import type { DashboardData } from '../../api/admin'
import { useTaskStore } from '../../stores/task'
import { useUserStore } from '../../stores/user'
import type { HelpTask } from '../../mock/tasks'
import { currentLocale } from '../../i18n'
import { enumLabel } from '../../i18n/enums'
import { localizeLocation, localizePerson } from '../../i18n/data'
import { formatNumber } from '../../utils/locale-format'

const router = useRouter()
const taskStore = useTaskStore()
const userStore = useUserStore()
const { t, d } = useI18n()

/** 热门任务的语言摘要：用于无障碍名称，最多预览 2 个标签，未填写显示「未指定」 */
function hotLangText(tags?: string[]): string {
  const list = (tags ?? []).filter(Boolean)
  return list.length ? list.slice(0, 2).join(' / ') : t('langTag.notSpecified')
}

/** 今天的日期随语言切换：中文「12月24日星期三」，英文「Wednesday, December 24」 */
const today = computed(() => d(new Date(), 'long'))

const nearbyTasks = computed(() => taskStore.tasks.slice(0, 3))
// 首页热门任务展示 6 条：卡片按自身内容高度排布即可铺满左栏，不再靠拉高卡片去填满
const hotTasks = computed(() => [...taskStore.tasks].sort((a, b) => b.reward - a.reward).slice(0, 6))

// 英雄区三个指标、最近距离、动态与公告都取自后端 /api/overview 的实时数据
const overview = ref<DashboardData['summary'] | null>(null)
const nearestDistanceKm = ref<number | null>(null)
const activities = ref<OverviewActivity[]>([])
const announcementList = ref<OverviewAnnouncement[]>([])

const heroMetrics = computed(() => [
  { value: overview.value ? String(overview.value.doingCount) : '—', label: t('home.metricDoing') },
  { value: overview.value ? String(overview.value.userCount) : '—', label: t('home.metricUsers') },
  { value: overview.value ? `${overview.value.completionRate}%` : '—', label: t('home.metricRate') }
])

// 距离统一按「米」展示，超过 1km 才切成公里
const nearestLabel = computed(() => {
  const km = nearestDistanceKm.value
  if (km === null || Number.isNaN(km)) return '—'
  return km < 1 ? `${Math.round(km * 1000)}m` : `${formatNumber(km, 1)}km`
})

function goTasks() {
  router.push('/tasks')
}

function goTaskDetail(id: string) {
  router.push({ path: '/tasks', query: { id } })
}

function goPublish() {
  router.push('/publish')
}

function handleSelect(task: HelpTask) {
  goTaskDetail(task.id)
}

function showAnnouncement(item?: { title: string }) {
  ElMessage.info(item ? t('home.noticeDetail', { title: item.title }) : t('home.noticePlaceholder'))
}

async function loadHomeData() {
  taskStore.loadTasks().catch(() => {
    // 首页允许在后端未启动时静默降级
  })
  try {
    const data = await fetchOverview()
    overview.value = data.summary ?? null
    nearestDistanceKm.value = data.nearestDistanceKm ?? null
    activities.value = data.activities ?? []
    announcementList.value = data.announcements ?? []
  } catch {
    // 后端未启动时指标保持占位符
  }
}

onMounted(loadHomeData)
// 语言切换后重新拉取一次：后端返回的公告 / 动态文案按 Accept-Language 本地化，需按新语言重取
watch(currentLocale, () => {
  loadHomeData()
})

// 英文环境下当前面板宽度更紧，动态里的分类与公告标签需走枚举映射
const categoryLabel = (value: string) => enumLabel(value, 'category')
const noticeTagLabel = (value: string) => enumLabel(value, 'noticeType')
const isEnglish = computed(() => currentLocale.value === 'en-US')
</script>

<template>
  <div class="home-page">
    <!-- 合并英雄区:左欢迎文案 + 右一键智能匹配舞台 -->
    <section class="home-hero" aria-labelledby="home-title">
      <div class="welcome-content">
        <div class="welcome-label" aria-hidden="true"><span></span> GOOD DAY, GOOD NEIGHBORHOOD</div>
        <h1 id="home-title">{{ t('home.greeting', { name: localizePerson(userStore.displayName) }) }}</h1>
        <p>{{ t('home.todayIntro', { date: today }) }}</p>
        <div class="welcome-actions">
          <el-button type="primary" size="large" class="btn-sticker" @click="goPublish">
            <el-icon aria-hidden="true"><Plus /></el-icon> {{ t('action.publish') }}
          </el-button>
          <el-button size="large" class="btn-sticker btn-sticker--paper" @click="goTasks()">
            {{ t('home.browseTasks') }} <el-icon aria-hidden="true"><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="hero-sellpoints">
          <span class="sell"><span aria-hidden="true">📦</span> {{ t('home.sellPost') }}</span>
          <span class="sell olive"><span aria-hidden="true">📍</span> {{ t('home.sellNearby', { dist: nearestLabel }) }}</span>
        </div>
        <div class="welcome-metrics">
          <template v-for="(metric, index) in heroMetrics" :key="metric.label">
            <div><strong>{{ metric.value }}</strong><span>{{ metric.label }}</span></div>
            <i v-if="index < heroMetrics.length - 1" aria-hidden="true"></i>
          </template>
        </div>
      </div>

      <div class="hero-match">
        <MatchCore inline />
        <div class="hero-illustration" aria-hidden="true">
          <div class="illustration-icon"><el-icon><Connection /></el-icon></div>
          <strong>{{ t('home.heroIllustration') }}</strong>
          <span>{{ t('home.heroEn') }}</span>
        </div>
        <div class="floating-note note-one" aria-hidden="true"><el-icon><Star /></el-icon> {{ t('home.noteKindness') }}</div>
        <div class="floating-note note-two" aria-hidden="true"><el-icon><Location /></el-icon> {{ t('home.noteNeighbor') }}</div>
      </div>
    </section>

    <!-- 附近悬赏推荐 -->
    <section class="section-block" aria-labelledby="nearby-title">
      <div class="section-head">
        <div>
          <h2 id="nearby-title">{{ t('home.nearbyTitle') }}</h2>
          <p class="location-tip"><el-icon aria-hidden="true"><Location /></el-icon> {{ t('home.nearbyLocation') }}</p>
        </div>
        <el-button text type="primary" :aria-label="t('home.viewMoreAria')" @click="goTasks()">
          {{ t('home.viewMore') }} <el-icon aria-hidden="true"><ArrowRight /></el-icon>
        </el-button>
      </div>
      <div v-if="nearbyTasks.length" class="task-grid">
        <TaskCard
          v-for="task in nearbyTasks"
          :key="task.id"
          :task="task"
          :action-text="t('home.taskCardAction')"
          @select="handleSelect"
          @action="handleSelect"
        />
      </div>
      <div v-else class="inline-empty">
        <el-icon aria-hidden="true"><Location /></el-icon>
        <p>{{ t('home.nearbyEmpty') }}</p>
        <el-button class="btn-sticker btn-sticker--sm" @click="goTasks()">{{ t('home.goHall') }}</el-button>
      </div>
    </section>

    <!-- 底部两栏：左热门任务 / 右动态 + 公告 -->
    <div class="home-columns">
      <section class="panel hot-panel" aria-labelledby="hot-title">
        <div class="section-head compact">
          <div>
            <h2 id="hot-title">{{ t('home.hotTitle') }}</h2>
            <p>{{ t('home.hotDesc') }}</p>
          </div>
          <el-button text type="primary" :aria-label="t('home.viewAllAria')" @click="goTasks()">
            {{ t('home.viewAll') }} <el-icon aria-hidden="true"><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div v-if="hotTasks.length" class="hot-list">
          <button
            v-for="(task, index) in hotTasks"
            :key="task.id"
            type="button"
            class="hot-item"
            :aria-label="t('home.hotItemAria', {
              title: task.title,
              category: categoryLabel(task.category),
              location: localizeLocation(task.location),
              langs: hotLangText(task.langTags),
              reward: task.reward
            })"
            @click="goTaskDetail(task.id)"
          >
            <span class="hot-rank" :class="{ top: index < 3 }" aria-hidden="true">{{ index + 1 }}</span>
            <el-avatar :size="42" class="hot-avatar avatar-soft" aria-hidden="true">{{ (task.publisher || t('home.avatarFallback')).slice(0, 1) }}</el-avatar>
            <span class="hot-copy" aria-hidden="true">
              <strong>{{ task.title }}</strong>
              <span class="hot-desc">{{ task.description }}</span>
              <span class="hot-meta">{{ categoryLabel(task.category) }} · {{ localizeLocation(task.location) }} · {{ localizePerson(task.publisher) }}</span>
              <span class="hot-langs"><LangTags :tags="task.langTags" :max="2" show-empty size="xs" /></span>
            </span>
            <span class="hot-reward" aria-hidden="true">{{ isEnglish ? `CNY ${formatNumber(task.reward)}` : `¥${formatNumber(task.reward)}` }}</span>
          </button>
        </div>
        <div v-else class="inline-empty">
          <el-icon aria-hidden="true"><Star /></el-icon>
          <p>{{ t('home.hotEmpty') }}</p>
          <el-button text type="primary" @click="goPublish">{{ t('home.goPublish') }}</el-button>
        </div>
      </section>

      <aside class="col-right" :aria-label="t('home.rightColumnAria')">
        <section class="panel activity-panel" aria-labelledby="activity-title">
          <div class="section-head compact">
            <div>
              <h2 id="activity-title">{{ t('home.activityTitle') }}</h2>
              <p>{{ t('home.activityDesc') }}</p>
            </div>
            <el-icon class="heading-icon" aria-hidden="true"><Connection /></el-icon>
          </div>
          <div class="timeline" role="list">
            <div v-for="item in activities" :key="item.name + item.time" class="timeline-item" role="listitem">
              <span class="tl-dot" aria-hidden="true"></span>
              <el-avatar :size="34" class="avatar-soft" aria-hidden="true">{{ item.avatar }}</el-avatar>
              <div class="tl-content">
                <!-- 任务标题等 UGC 保留原文；邻居昵称走人名映射 -->
                <p><strong>{{ localizePerson(item.name) }}</strong> {{ item.action }}</p>
                <span class="tl-task">{{ item.task }}</span>
              </div>
              <time>{{ item.time }}</time>
            </div>
            <div v-if="!activities.length" class="inline-empty">
              <el-icon aria-hidden="true"><Connection /></el-icon>
              <p>{{ t('home.activityEmpty') }}</p>
            </div>
          </div>
        </section>

        <section class="panel announcement-panel" aria-labelledby="announcement-title">
          <div class="section-head compact">
            <div>
              <h2 id="announcement-title">{{ t('home.noticeTitle') }}</h2>
              <p>{{ t('home.noticeDesc') }}</p>
            </div>
            <el-icon class="heading-icon" aria-hidden="true"><Bell /></el-icon>
          </div>
          <div class="announcement-list">
            <button
              v-for="item in announcementList"
              :key="item.title + item.date"
              type="button"
              class="announcement-item"
              :aria-label="t('home.noticeItemAria', {
                title: item.title,
                tag: noticeTagLabel(item.tag),
                date: item.date
              })"
              @click="showAnnouncement(item)"
            >
              <span class="ann-body" aria-hidden="true">
                <el-tag size="small" effect="plain">{{ noticeTagLabel(item.tag) }}</el-tag>
                <strong class="ann-title">{{ item.title }}</strong>
                <span class="ann-summary">{{ item.summary }}</span>
              </span>
              <time aria-hidden="true">{{ item.date }}</time>
            </button>
          </div>
          <button type="button" class="ann-more" @click="showAnnouncement()">{{ t('home.noticeMore') }}</button>
        </section>
      </aside>
    </div>

    <p class="demo-footnote">
      <el-icon aria-hidden="true"><Document /></el-icon>
      {{ t('home.demoFootnote') }}
    </p>
  </div>
</template>

<style scoped lang="scss">
/* 英文下首页各区标题更长，收紧小标题行高与按钮字距 */
html[lang='en-US'] .section-head h2 {
  letter-spacing: -0.01em;
}

html[lang='en-US'] .welcome-actions :deep(.el-button) {
  letter-spacing: 0;
}

.home-page { display: flex; flex-direction: column; gap: 26px; }
.section-block { display: flex; flex-direction: column; gap: 15px; }
.section-block .section-head h2 { font-family: var(--font-slogan); font-weight: 900; letter-spacing: 0.5px; }

/* 合并英雄区 */
.home-hero {
  position: relative;
  overflow: hidden;
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(340px, 0.85fr);
  align-items: center;
  gap: 24px;
  padding: 34px 40px;
  border: 1.5px solid #e3d2b4;
  border-radius: 20px;
  color: #2a1b12;
  background:
    radial-gradient(900px 300px at 88% 12%, rgba(232, 168, 56, 0.18), transparent 60%),
    linear-gradient(135deg, #f7eeda 0%, #efdfc4 55%, #e6d0aa 100%);
  box-shadow: var(--shadow-paper);
}
.home-hero::after {
  content: "";
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image: radial-gradient(rgba(122, 84, 48, 0.06) 1px, transparent 1.4px);
  background-size: 22px 22px;
}
.welcome-content { position: relative; z-index: 2; max-width: 620px; }
.welcome-label {
  display: flex;
  align-items: center;
  gap: 9px;
  color: #b8432a;
  font-family: var(--font-stamp);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 1.8px;
}
.welcome-label span { width: 6px; height: 6px; border-radius: 50%; background: #d45832; box-shadow: 0 0 0 3px rgba(212, 88, 50, 0.18); }
.welcome-content h1 { margin: 16px 0 8px; font-family: var(--font-slogan); font-size: 30px; font-weight: 900; letter-spacing: 1px; color: #2a1b12; }
.welcome-content p { margin: 0; color: #6b4f3a; font-size: var(--text-sm); }
.welcome-actions { display: flex; gap: 12px; margin-top: 22px; }
.welcome-actions .el-button { height: 42px; }
.hero-sellpoints { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 16px; }
.hero-sellpoints .sell {
  display: inline-flex; align-items: center; gap: 6px;
  padding: 5px 12px; border: 1.5px solid #2a1b12; border-radius: 8px;
  background: #fffdf7; font-family: var(--font-stamp); font-weight: 700; font-size: 11px;
  color: #b8432a; box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.85); transform: rotate(-1deg);
}
.hero-sellpoints .sell.olive { color: #55633a; transform: rotate(1.2deg); }
.welcome-metrics { display: flex; align-items: center; gap: 20px; margin-top: 26px; }
.welcome-metrics div { display: flex; align-items: baseline; gap: 7px; }
.welcome-metrics strong { font-family: var(--font-data); font-size: var(--text-lg); color: #2a1b12; }
.welcome-metrics span { color: #8a6a45; font-size: 10px; }
.welcome-metrics i { width: 1px; height: 14px; background: #d8c39e; }

.hero-match { position: relative; z-index: 1; min-height: 330px; }
.hero-illustration {
  position: absolute;
  top: 4px;
  right: 4px;
  width: 132px;
  padding: 12px 8px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  border: 1.5px dashed #c9a876;
  border-radius: 14px;
  background: rgba(255, 253, 247, 0.75);
  box-shadow: var(--shadow-paper);
  transform: rotate(4deg);
  z-index: 3;
}
.illustration-icon { font-size: 30px; color: #d45832; }
.hero-illustration strong { font-family: var(--font-slogan); font-size: var(--text-md); font-weight: 900; color: #2a1b12; }
.hero-illustration span { font-size: 8px; letter-spacing: 2px; color: #8a6a45; font-family: var(--font-stamp); }
.floating-note {
  position: absolute;
  z-index: 3;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 12px;
  border: 1.5px solid #e3d2b4;
  border-radius: 8px;
  color: #b8432a;
  background: #fffdf7;
  font-size: 10px;
  font-weight: 800;
  box-shadow: 3px 3px 0 rgba(42, 27, 18, 0.14);
}
.note-one { top: 12px; left: 4px; }
.note-two { bottom: 16px; left: 14px; }

/* 附近悬赏 */
.task-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 15px; }
.location-tip { display: flex; align-items: center; gap: 4px; }
.inline-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 28px 16px;
  border: 1.5px dashed #d8c39e;
  border-radius: 14px;
  background: rgba(253, 246, 231, 0.6);
  color: var(--color-text-muted);
  font-size: 12px;
  text-align: center;
}
.inline-empty .el-icon { font-size: 26px; color: var(--color-primary); }
.inline-empty p { margin: 0; }

/* 底部两栏：左栏 minmax(0, 1.8fr) 可收缩，两栏等高（顶部/底部对齐） */
.home-columns {
  display: grid;
  grid-template-columns: minmax(0, 1.8fr) minmax(320px, 1fr);
  gap: 18px;
  align-items: stretch;
}
.home-columns > * { min-width: 0; }
.col-right { display: grid; gap: 18px; align-content: start; min-width: 0; }
.panel {
  min-width: 0;
  padding: 20px;
  border: 1.5px solid #e3d2b4;
  border-radius: 16px;
  background: linear-gradient(170deg, #fffdf7, #fbf3e2);
  box-shadow: var(--shadow-sm);
}
.compact h2 { font-size: var(--text-md); }
.compact p { font-size: 11px; }
.heading-icon { color: #d45832; font-size: 20px; }

/* 热门任务：左栏面板纵向撑满，列表与卡片随左栏宽度自适应 */
.hot-panel { display: flex; flex-direction: column; }
.hot-panel .inline-empty { flex: 1; justify-content: center; }

/* 单列卡片列表：卡片宽度始终等于左栏内容宽度，不设固定像素宽 */
.hot-list {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-top: 14px;
  min-width: 0;
}
.hot-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 14px;
  /* 以内容高度为基准，仅吸收少量多余空间，不把卡片拉高 */
  flex: 1 1 auto;
  width: 100%;
  min-width: 0;
  min-height: 96px;
  box-sizing: border-box;
  padding: 16px 20px;
  border: 1.5px solid #e3d2b4;
  border-radius: 14px;
  background: #fffdf7;
  box-shadow: 2px 2px 0 #e6d3ae;
  text-align: left;
  cursor: pointer;
  transition:
    transform var(--transition-fast),
    border-color var(--transition-fast),
    box-shadow var(--transition-fast),
    background var(--transition-fast);
}
.hot-item:hover {
  border-color: var(--color-primary);
  background: #fffefb;
  box-shadow: 3px 3px 0 #e0c79c;
  transform: translateY(-1px);
}
.hot-item:focus-visible { outline: 2px solid var(--focus-ring); outline-offset: 2px; }
.hot-rank {
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  color: var(--color-text-muted);
  background: var(--color-bg-hover);
  font-family: var(--font-data);
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
}
.hot-rank.top { color: #fff8ec; background: var(--color-primary); }
.hot-avatar { flex-shrink: 0; font-size: 13px; font-weight: 800; }
.hot-copy { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 4px; }
.hot-copy strong {
  display: block;
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: var(--text-md);
  font-weight: var(--weight-semibold);
  line-height: 1.35;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.hot-desc {
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
  line-height: 1.5;
  overflow-wrap: anywhere;
}
.hot-meta {
  display: block;
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: var(--text-sm);
  line-height: 1.4;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.hot-langs { display: flex; min-width: 0; max-width: 100%; margin-top: 2px; }
.hot-reward {
  flex-shrink: 0;
  color: var(--color-primary-dark);
  font-family: var(--font-data);
  font-size: var(--text-lg);
  font-weight: 800;
  white-space: nowrap;
}

/* 动态时间线 */
.timeline { position: relative; display: grid; gap: 14px; margin-top: 12px; padding-left: 6px; }
.timeline-item { position: relative; display: flex; gap: 10px; align-items: flex-start; padding-left: 14px; }
.timeline-item::before {
  content: "";
  position: absolute;
  left: 4px;
  top: 34px;
  bottom: -14px;
  width: 2px;
  background: repeating-linear-gradient(180deg, #d8c39e 0 4px, transparent 4px 8px);
}
.timeline-item:last-child::before { display: none; }
.tl-dot {
  position: absolute;
  left: 0;
  top: 14px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: #d45832;
  border: 2px solid #fffdf7;
  box-shadow: 0 0 0 2px rgba(212, 88, 50, 0.25);
  z-index: 1;
}
.tl-content { flex: 1; min-width: 0; }
.tl-content p { margin: 0 0 3px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.6; }
.tl-content p strong { color: var(--color-text-primary); }
.tl-task { color: var(--color-text-muted); font-size: 11px; }
.timeline-item time { color: var(--color-text-placeholder); font-size: 11px; white-space: nowrap; padding-top: 3px; }

/* 公告便签 */
.announcement-list { display: grid; gap: 8px; margin-top: 12px; }
.announcement-item {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  width: 100%;
  text-align: left;
  padding: 11px 12px;
  border: 1.5px solid #e3d2b4;
  border-radius: 12px;
  background: #fdf6e7;
  cursor: pointer;
  transition: border-color var(--transition-fast), transform var(--transition-fast), box-shadow var(--transition-fast);
}
.announcement-item:hover { border-color: var(--color-primary); transform: translateY(-1px); box-shadow: var(--shadow-xs); }
.ann-body { flex: 1; min-width: 0; display: block; }
.ann-body p,
.ann-title { display: block; margin: 6px 0 3px; color: var(--color-text-primary); font-size: var(--text-xs); font-weight: 700; }
.ann-summary { display: block; color: var(--color-text-muted); font-size: 11px; line-height: 1.6; }
.announcement-item time { color: var(--color-text-placeholder); font-size: 11px; white-space: nowrap; padding-top: 3px; }
.ann-more {
  margin-top: 10px;
  width: 100%;
  min-height: var(--tap-min);
  padding: 8px;
  border: 1.5px dashed #c9a876;
  border-radius: 10px;
  background: transparent;
  color: var(--color-primary-dark);
  font-size: 11px;
  font-weight: 700;
  cursor: pointer;
  transition: background var(--transition-fast);
}
.ann-more:hover { background: var(--color-primary-soft); }

.demo-footnote {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin: 0;
  color: var(--color-text-placeholder);
  font-size: 11px;
}

@media (max-width: 1280px) {
  .task-grid { grid-template-columns: repeat(2, 1fr); }
  .home-columns { grid-template-columns: 1fr; }
  /* 单列堆叠时卡片按内容高度排布，宽度仍占满内容区 */
  .hot-list { flex: initial; }
  .hot-item { flex: 0 0 auto; }
}
@media (max-width: 900px) {
  .home-hero { grid-template-columns: 1fr; padding: 26px 22px; gap: 8px; }
  .hero-match { min-height: 300px; }
  .welcome-metrics { display: none; }
  .task-grid { grid-template-columns: 1fr; }
}
/* 窄屏（手机）：收紧卡片内边距与头像/名次尺寸，标题允许两行换行，避免文字被过度裁剪 */
@media (max-width: 640px) {
  .hot-item { padding: 12px 14px; gap: 10px; }
  .hot-rank { width: 22px; height: 22px; font-size: 11px; }
  .hot-avatar { --el-avatar-size: 34px !important; font-size: 12px; }
  .hot-copy strong {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    /* 预留两行标题高度，保证移动端每张卡片等高 */
    min-height: 2.7em;
    white-space: normal;
    overflow-wrap: anywhere;
  }
  .hot-desc { -webkit-line-clamp: 2; }
  .hot-meta { white-space: normal; overflow: visible; text-overflow: clip; }
  .hot-reward { font-size: var(--text-md); }
}

/* 移动端（≤768px）：英雄区纵向紧凑、贴纸卡改为静态不遮挡匹配按钮、统计 2×2/3 列展示 */
@media (max-width: 768px) {
  .home-page { gap: 20px; }
  .home-hero {
    padding: 20px 16px 16px;
    gap: 6px;
    border-radius: 16px;
  }
  .welcome-label {
    flex-wrap: wrap;
    gap: 6px;
    font-size: 9px;
    letter-spacing: 1px;
    line-height: 1.5;
  }
  .welcome-content h1 {
    margin: 12px 0 6px;
    font-size: clamp(22px, 6.4vw, 30px);
    line-height: 1.35;
    overflow-wrap: anywhere;
  }
  .welcome-content p { font-size: var(--text-base); line-height: 1.65; }
  .welcome-actions {
    flex-wrap: wrap;
    gap: 10px;
    margin-top: 16px;
  }
  .welcome-actions .el-button {
    flex: 1 1 140px;
    margin-left: 0;
    height: auto;
    min-height: 46px;
    padding: 10px 14px;
    white-space: normal;
  }
  .hero-sellpoints { gap: 8px; margin-top: 12px; }
  .hero-sellpoints .sell { font-size: 10px; padding: 4px 9px; max-width: 100%; }
  /* 原 ≤900 隐藏统计；手机端恢复为可换行网格，避免信息丢失 */
  .welcome-metrics {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 8px;
    margin-top: 16px;
  }
  .welcome-metrics div {
    flex-direction: column;
    align-items: flex-start;
    gap: 2px;
    min-width: 0;
    padding: 8px 9px;
    border: 1.5px dashed #d8c39e;
    border-radius: 10px;
    background: rgba(255, 253, 247, 0.72);
  }
  .welcome-metrics strong { font-size: var(--text-lg); line-height: 1.2; }
  .welcome-metrics span { font-size: 10px; line-height: 1.35; overflow-wrap: anywhere; }
  .welcome-metrics i { display: none; }

  .hero-match {
    min-height: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    padding-top: 4px;
  }
  /* 贴纸卡改为正常文档流，绝不再绝对定位压住圆形匹配按钮 */
  .hero-illustration {
    position: static;
    width: auto;
    max-width: 240px;
    margin: 12px auto 2px;
    padding: 8px 12px;
    flex-direction: row;
    gap: 8px;
    transform: none;
    box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.12);
  }
  .illustration-icon { font-size: 20px; }
  .hero-illustration strong { font-size: var(--text-base); }
  .hero-illustration span { font-size: 8px; letter-spacing: 1.2px; }
  /* 飘动纸条在窄屏隐藏，避免超出视口与遮挡 */
  .floating-note { display: none; }

  .home-columns { gap: 14px; }
  .panel { padding: 16px 14px; }
  .hot-item { min-height: 84px; }
  .timeline-item time,
  .announcement-item time { flex-shrink: 0; }
  .demo-footnote {
    flex-wrap: wrap;
    text-align: center;
    line-height: 1.6;
    padding: 0 6px;
  }
}

@media (max-width: 480px) {
  .welcome-metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .welcome-metrics div:last-of-type { grid-column: 1 / -1; }
  .hero-sellpoints .sell { width: 100%; justify-content: center; }
}
</style>
