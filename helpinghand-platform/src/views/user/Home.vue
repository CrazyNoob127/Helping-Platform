<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowRight, Plus, Connection, Location, Star, Bell, Document
} from '@element-plus/icons-vue'
import TaskCard from '../../components/common/TaskCard.vue'
import MatchCore from '../../components/home/MatchCore.vue'
import { fetchOverview, type OverviewActivity, type OverviewAnnouncement } from '../../api/overview'
import type { DashboardData } from '../../api/admin'
import { useTaskStore } from '../../stores/task'
import { useUserStore } from '../../stores/user'
import type { HelpTask } from '../../mock/tasks'

const router = useRouter()
const taskStore = useTaskStore()
const userStore = useUserStore()

const today = new Date().toLocaleDateString('zh-CN', { month: 'long', day: 'numeric', weekday: 'long' })

const nearbyTasks = computed(() => taskStore.tasks.slice(0, 3))
const hotTasks = computed(() => [...taskStore.tasks].sort((a, b) => b.reward - a.reward).slice(0, 5))

// 英雄区三个指标、最近距离、动态与公告都取自后端 /api/overview 的实时数据
const overview = ref<DashboardData['summary'] | null>(null)
const nearestDistanceKm = ref<number | null>(null)
const activities = ref<OverviewActivity[]>([])
const announcementList = ref<OverviewAnnouncement[]>([])

const heroMetrics = computed(() => [
  { value: overview.value ? String(overview.value.doingCount) : '—', label: '进行中任务' },
  { value: overview.value ? String(overview.value.userCount) : '—', label: '互助伙伴' },
  { value: overview.value ? `${overview.value.completionRate}%` : '—', label: '任务完成率' }
])

// 距离统一按「米」展示，超过 1km 才切成公里
const nearestLabel = computed(() => {
  const km = nearestDistanceKm.value
  if (km === null || Number.isNaN(km)) return '—'
  return km < 1 ? `${Math.round(km * 1000)}m` : `${km}km`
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
  ElMessage.info(item ? `「${item.title}」详情为课程演示占位` : '公告中心为课程演示占位')
}

onMounted(() => {
  taskStore.loadTasks().catch(() => {
    // 首页允许在后端未启动时静默降级
  })
  fetchOverview()
    .then((data) => {
      overview.value = data.summary ?? null
      nearestDistanceKm.value = data.nearestDistanceKm ?? null
      activities.value = data.activities ?? []
      announcementList.value = data.announcements ?? []
    })
    .catch(() => {
      // 后端未启动时指标保持占位符
    })
})
</script>

<template>
  <div class="home-page">
    <!-- 合并英雄区：左欢迎文案 + 右一键智能匹配舞台 -->
    <section class="home-hero">
      <div class="welcome-content">
        <div class="welcome-label"><span></span> GOOD DAY, GOOD NEIGHBORHOOD</div>
        <h1>你好，{{ userStore.displayName }}！</h1>
        <p>今天是 {{ today }}，每一份小小的帮助，都能让社区变得更温暖。</p>
        <div class="welcome-actions">
          <el-button type="primary" size="large" class="btn-sticker" @click="goPublish">
            <el-icon><Plus /></el-icon> 发布悬赏
          </el-button>
          <el-button size="large" class="btn-sticker btn-sticker--paper" @click="goTasks()">
            浏览互助任务 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div class="hero-sellpoints">
          <span class="sell">📦 发布任务 · 邻居来帮</span>
          <span class="sell olive">📍 就近匹配 · 最近 {{ nearestLabel }}</span>
        </div>
        <div class="welcome-metrics">
          <template v-for="(metric, index) in heroMetrics" :key="metric.label">
            <div><strong>{{ metric.value }}</strong><span>{{ metric.label }}</span></div>
            <i v-if="index < heroMetrics.length - 1"></i>
          </template>
        </div>
      </div>

      <div class="hero-match">
        <MatchCore inline />
        <div class="hero-illustration">
          <div class="illustration-icon"><el-icon><Connection /></el-icon></div>
          <strong>让帮助发生</strong>
          <span>HELP EACH OTHER</span>
        </div>
        <div class="floating-note note-one"><el-icon><Star /></el-icon> 善意 +1</div>
        <div class="floating-note note-two"><el-icon><Location /></el-icon> 邻里互助</div>
      </div>
    </section>

    <!-- 附近悬赏推荐（上移至原数据区位置） -->
    <section class="section-block">
      <div class="section-head">
        <div>
          <h2>附近悬赏推荐</h2>
          <p class="location-tip"><el-icon><Location /></el-icon> 虚拟位置：阳光社区 · 演示区域</p>
        </div>
        <el-button text type="primary" @click="goTasks()">
          查看更多 <el-icon><ArrowRight /></el-icon>
        </el-button>
      </div>
      <div v-if="nearbyTasks.length" class="task-grid">
        <TaskCard
          v-for="task in nearbyTasks"
          :key="task.id"
          :task="task"
          action-text="查看任务详情"
          @select="handleSelect"
          @action="handleSelect"
        />
      </div>
      <div v-else class="inline-empty">
        <el-icon><Location /></el-icon>
        <p>附近暂时没有悬赏任务，去悬赏大厅看看，或发布第一条求助吧</p>
        <el-button class="btn-sticker btn-sticker--sm" @click="goTasks()">去悬赏大厅</el-button>
      </div>
    </section>

    <!-- 底部两栏：左热门任务 / 右动态 + 公告 -->
    <section class="home-columns">
      <div class="panel hot-panel">
        <div class="section-head compact">
          <div>
            <h2>热门任务</h2>
            <p>按悬赏金额排序，竞争热度较高</p>
          </div>
          <el-button text type="primary" @click="goTasks()">
            查看全部 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
        <div v-if="hotTasks.length" class="hot-list">
          <button v-for="(task, index) in hotTasks" :key="task.id" class="hot-item" @click="goTaskDetail(task.id)">
            <span class="hot-rank" :class="{ top: index < 3 }">{{ index + 1 }}</span>
            <el-avatar :size="36" class="hot-avatar avatar-soft">{{ (task.publisher || '邻').slice(0, 1) }}</el-avatar>
            <div class="hot-copy">
              <strong>{{ task.title }}</strong>
              <span>{{ task.category }} · {{ task.location }} · {{ task.publisher }}</span>
            </div>
            <span class="hot-reward">¥{{ task.reward }}</span>
          </button>
        </div>
        <div v-else class="inline-empty">
          <el-icon><Star /></el-icon>
          <p>暂无热门任务，发布悬赏后将按金额在此展示</p>
          <el-button text type="primary" @click="goPublish">去发布悬赏</el-button>
        </div>
      </div>

      <aside class="col-right">
        <div class="panel activity-panel">
          <div class="section-head compact">
            <div>
              <h2>最新互助动态</h2>
              <p>看看邻里之间正在发生的温暖故事</p>
            </div>
            <el-icon class="heading-icon"><Connection /></el-icon>
          </div>
          <div class="timeline">
            <div v-for="item in activities" :key="item.name + item.time" class="timeline-item">
              <span class="tl-dot"></span>
              <el-avatar :size="34" class="avatar-soft">{{ item.avatar }}</el-avatar>
              <div class="tl-content">
                <p><strong>{{ item.name }}</strong> {{ item.action }}</p>
                <span class="tl-task">{{ item.task }}</span>
              </div>
              <time>{{ item.time }}</time>
            </div>
            <div v-if="!activities.length" class="inline-empty">
              <el-icon><Connection /></el-icon>
              <p>还没有完成的互助，完成第一个任务后这里会出现动态</p>
            </div>
          </div>
        </div>

        <div class="panel announcement-panel">
          <div class="section-head compact">
            <div>
              <h2>平台公告</h2>
              <p>了解平台最新消息与活动</p>
            </div>
            <el-icon class="heading-icon"><Bell /></el-icon>
          </div>
          <div class="announcement-list">
            <button
              v-for="item in announcementList"
              :key="item.title + item.date"
              type="button"
              class="announcement-item"
              @click="showAnnouncement(item)"
            >
              <div class="ann-body">
                <el-tag size="small" effect="plain">{{ item.tag }}</el-tag>
                <p>{{ item.title }}</p>
                <span class="ann-summary">{{ item.summary }}</span>
              </div>
              <time>{{ item.date }}</time>
            </button>
          </div>
          <button type="button" class="ann-more" @click="showAnnouncement()">查看全部公告</button>
        </div>
      </aside>
    </section>

    <p class="demo-footnote">
      <el-icon><Document /></el-icon>
      当前为课程演示版本，页面数据由 Java Spring Boot 后端接口提供（MySQL 演示数据）。
    </p>
  </div>
</template>

<style scoped lang="scss">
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

/* 底部两栏 */
.home-columns {
  display: grid;
  grid-template-columns: minmax(0, 1.8fr) minmax(320px, 1fr);
  gap: 18px;
  align-items: start;
}
.col-right { display: grid; gap: 18px; }
.panel {
  padding: 20px;
  border: 1.5px solid #e3d2b4;
  border-radius: 16px;
  background: linear-gradient(170deg, #fffdf7, #fbf3e2);
  box-shadow: var(--shadow-sm);
}
.compact h2 { font-size: var(--text-md); }
.compact p { font-size: 10px; }
.heading-icon { color: #d45832; font-size: 20px; }

/* 热门任务列表 */
.hot-list { display: grid; gap: 2px; margin-top: 10px; }
.hot-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px 8px;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background var(--transition-fast);
}
.hot-item:hover { background: var(--color-bg-subtle); }
.hot-rank {
  width: 20px;
  height: 20px;
  display: grid;
  place-items: center;
  border-radius: 6px;
  color: var(--color-text-muted);
  background: var(--color-bg-hover);
  font-family: var(--font-data);
  font-size: 10px;
  font-weight: 700;
  flex-shrink: 0;
}
.hot-rank.top { color: #fff8ec; background: var(--color-primary); }
.hot-avatar { flex-shrink: 0; font-size: 12px; font-weight: 800; }
.hot-copy { flex: 1; min-width: 0; }
.hot-copy strong {
  display: block;
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: var(--text-xs);
  font-weight: var(--weight-semibold);
  white-space: nowrap;
  text-overflow: ellipsis;
}
.hot-copy span { color: var(--color-text-placeholder); font-size: 10px; }
.hot-reward { color: var(--color-primary-dark); font-family: var(--font-data); font-size: var(--text-base); font-weight: 800; flex-shrink: 0; }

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
.tl-task { color: var(--color-text-muted); font-size: 10px; }
.timeline-item time { color: var(--color-text-placeholder); font-size: 9px; white-space: nowrap; padding-top: 3px; }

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
.ann-body { flex: 1; min-width: 0; }
.ann-body p { margin: 6px 0 3px; color: var(--color-text-primary); font-size: var(--text-xs); font-weight: 700; }
.ann-summary { display: block; color: var(--color-text-muted); font-size: 10px; line-height: 1.6; }
.announcement-item time { color: var(--color-text-placeholder); font-size: 9px; white-space: nowrap; padding-top: 3px; }
.ann-more {
  margin-top: 10px;
  width: 100%;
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
  font-size: 10px;
}

@media (max-width: 1280px) {
  .task-grid { grid-template-columns: repeat(2, 1fr); }
  .home-columns { grid-template-columns: 1fr; }
}
@media (max-width: 900px) {
  .home-hero { grid-template-columns: 1fr; padding: 26px 22px; gap: 8px; }
  .hero-match { min-height: 300px; }
  .welcome-metrics { display: none; }
  .task-grid { grid-template-columns: 1fr; }
}
</style>
