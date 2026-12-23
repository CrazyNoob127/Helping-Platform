<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  User, Location, Star, EditPen, SwitchButton, Medal,
  Connection, CircleCheck, Lock, Bell, ChatDotRound, Tickets
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import StatisticCard from '../../components/common/StatisticCard.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import { useUserStore } from '../../stores/user'
import { useTaskStore } from '../../stores/task'
import { fetchCurrentUser, updateUser } from '../../api/user'
import { fetchEvaluations } from '../../api/evaluation'

const router = useRouter()
const userStore = useUserStore()
const taskStore = useTaskStore()

const editing = ref(false)

const profile = reactive({
  nickname: '',
  phone: '',
  community: '',
  skills: [] as string[],
  intro: '',
  rating: 5,
  helpedCount: 0,
  publishedCount: 0,
  role: '',
  joinDate: '',
  responseTime: '',
  completedRate: 0
})

const settings = reactive({
  messageNotify: true,
  locationShare: true,
  publicProfile: true
})

interface ReviewItem {
  id: string
  reviewer: string
  avatar: string
  task: string
  rating: number
  date: string
  content: string
}

const reviews = ref<ReviewItem[]>([])

const myRows = computed(() => [
  ...taskStore.myAccepted.map((task) => ({ task, role: '承接' })),
  ...taskStore.published.map((task) => ({ task, role: '发布' }))
])

const averageRating = computed(() => {
  if (reviews.value.length) {
    return (reviews.value.reduce((sum, item) => sum + item.rating, 0) / reviews.value.length).toFixed(1)
  }
  return Number(profile.rating || 0).toFixed(1)
})

const stats = computed(() => [
  { label: '完成互助', value: profile.helpedCount, icon: CircleCheck, color: '#55633A', bg: '#EEF1E2', hint: '来自数据库的累计完成数' },
  { label: '发布悬赏', value: profile.publishedCount, icon: Connection, color: '#B8432A', bg: '#FBE9E2', hint: '含进行中的悬赏' },
  { label: '用户评分', value: averageRating.value, suffix: ' 分', icon: Star, color: '#8a6414', bg: '#FBF1DA', hint: '来自互助对象的评价' },
  { label: '互助积分', value: profile.helpedCount * 20, icon: Medal, color: '#8a5a34', bg: '#F3EADB', hint: '积分规则：完成 1 次 +20' }
])

// 信用标签按真实评分推导，加入天数按数据库 join_date 计算
const creditLabel = computed(() => {
  const rating = Number(averageRating.value) || 0
  if (rating >= 4.8) return '信用优秀'
  if (rating >= 4.5) return '信用良好'
  return '信用一般'
})

// 信用等级同样由真实评分与完成率推导
const creditGrade = computed(() => {
  const rating = Number(averageRating.value) || 0
  const completedRate = Number(profile.completedRate) || 0
  if (rating >= 4.8 && completedRate >= 90) return 'A'
  if (rating >= 4.5 && completedRate >= 75) return 'B'
  return 'C'
})

const joinedDays = computed(() => {
  if (!profile.joinDate) return null
  const start = new Date(profile.joinDate)
  if (Number.isNaN(start.getTime())) return null
  return Math.max(1, Math.floor((Date.now() - start.getTime()) / 86400000))
})

async function saveProfile() {
  if (!profile.nickname.trim()) {
    ElMessage.warning('昵称不能为空')
    return
  }
  try {
    const updated = await updateUser(userStore.userId || 'U2026001', {
      name: profile.nickname.trim(),
      phone: profile.phone,
      community: profile.community,
      skills: profile.skills,
      intro: profile.intro
    })
    profile.nickname = updated.name
    profile.skills = updated.skills ?? profile.skills
    userStore.updateProfile({ nickname: updated.name, avatar: updated.avatar })
    editing.value = false
    ElMessage.success('资料已保存')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败，请稍后重试')
  }
}

async function logout() {
  await userStore.logout()
  router.replace('/login')
}

onMounted(async () => {
  try {
    const user = await fetchCurrentUser()
    profile.nickname = user.name
    profile.phone = user.phone
    profile.community = user.community
    profile.skills = user.skills ?? []
    profile.intro = (user as unknown as { intro?: string }).intro ?? ''
    profile.rating = Number(user.rating ?? 5)
    profile.helpedCount = user.helpedCount ?? 0
    profile.publishedCount = user.publishedCount ?? 0
    const extra = user as unknown as { role?: string; joinDate?: string; responseTime?: string; completedRate?: number }
    profile.role = extra.role ?? ''
    profile.joinDate = extra.joinDate ?? ''
    profile.responseTime = extra.responseTime ?? ''
    profile.completedRate = extra.completedRate ?? 0
    const evaluations = await fetchEvaluations(user.id)
    reviews.value = evaluations.map((item) => ({
      id: item.id,
      reviewer: item.reviewer,
      avatar: item.reviewer.slice(0, 1),
      task: item.taskTitle,
      rating: item.rating,
      date: item.date,
      content: item.content
    }))
    await taskStore.loadMyTasks()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '个人资料加载失败')
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      title="个人中心"
      description="维护你的互助资料与技能标签，完整的资料可以提升匹配成功率。"
      :breadcrumb="[{ label: '首页', to: '/home' }, { label: '个人中心' }]"
    >
      <template #actions>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="editing = !editing">
          <el-icon><EditPen /></el-icon> {{ editing ? '取消编辑' : '编辑资料' }}
        </el-button>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="logout">
          <el-icon><SwitchButton /></el-icon> 退出登录
        </el-button>
      </template>
    </PageHeader>

    <!-- 用户概览 -->
    <section class="profile-hero">
      <div class="hero-main">
        <el-avatar :size="72" class="hero-avatar">{{ userStore.avatarText }}</el-avatar>
        <div class="hero-info">
          <h2>
            {{ userStore.displayName }}
            <el-tag size="small" effect="light" class="role-tag">{{ profile.role || '互助邻居' }}</el-tag>
            <el-tag size="small" type="warning" effect="plain">{{ creditLabel }}</el-tag>
          </h2>
          <p class="hero-meta">
            <span><el-icon><Location /></el-icon>{{ profile.community }}</span>
            <span v-if="joinedDays"><el-icon><User /></el-icon>加入 {{ joinedDays }} 天</span>
            <span v-if="profile.responseTime"><el-icon><ChatDotRound /></el-icon>{{ profile.responseTime }}</span>
          </p>
          <div class="hero-skills">
            <el-tag v-for="skill in profile.skills" :key="skill" size="small" effect="plain">{{ skill }}</el-tag>
          </div>
        </div>
      </div>
      <div class="hero-side">
        <div class="hero-rating">
          <strong>{{ averageRating }}</strong>
          <el-rate :model-value="Number(averageRating) || 0" disabled size="small" />
          <span>共 {{ reviews.length }} 条评价</span>
        </div>
        <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="router.push('/my-tasks')">
          <el-icon><Tickets /></el-icon> 查看我的任务
        </el-button>
      </div>
    </section>

    <section class="stats-grid">
      <StatisticCard
        v-for="item in stats"
        :key="item.label"
        :label="item.label"
        :value="item.value"
        :suffix="item.suffix"
        :icon="item.icon"
        :color="item.color"
        :bg="item.bg"
        :hint="item.hint"
      />
    </section>

    <div class="profile-layout">
      <div class="left-column">
        <section class="panel">
          <div class="panel-head">
            <h3><el-icon><User /></el-icon> 基本资料</h3>
            <span>完整资料有助于提升匹配成功率</span>
          </div>
          <el-form label-position="top" class="profile-form">
            <div class="form-row">
              <el-form-item label="昵称">
                <el-input v-model="profile.nickname" :disabled="!editing" :prefix-icon="User" />
              </el-form-item>
              <el-form-item label="联系手机">
                <el-input v-model="profile.phone" :disabled="!editing" />
              </el-form-item>
            </div>
            <el-form-item label="所在社区">
              <el-input v-model="profile.community" :disabled="!editing" :prefix-icon="Location" />
            </el-form-item>
            <el-form-item label="技能标签（回车添加）">
              <el-select
                v-model="profile.skills"
                multiple
                filterable
                allow-create
                default-first-option
                :disabled="!editing"
                class="full"
                placeholder="例如：代取快递、电脑维修"
              >
                <el-option label="代取快递" value="代取快递" />
                <el-option label="搬运" value="搬运" />
                <el-option label="电脑维修" value="电脑维修" />
                <el-option label="陪伴聊天" value="陪伴聊天" />
                <el-option label="学习辅导" value="学习辅导" />
              </el-select>
            </el-form-item>
            <el-form-item label="个人简介">
              <el-input v-model="profile.intro" type="textarea" :rows="3" maxlength="120" show-word-limit :disabled="!editing" />
            </el-form-item>
            <div v-if="editing" class="form-actions">
              <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" @click="editing = false">取消</el-button>
              <el-button type="primary" class="btn-sticker btn-sticker--sm" @click="saveProfile">保存资料</el-button>
            </div>
          </el-form>
        </section>

        <section class="panel">
          <div class="panel-head">
            <h3><el-icon><Tickets /></el-icon> 历史任务</h3>
            <router-link to="/my-tasks" class="panel-link">查看全部</router-link>
          </div>
          <div v-if="myRows.length" class="history-list">
            <div v-for="row in myRows" :key="row.task.id" class="history-item">
              <div class="history-main">
                <strong>{{ row.task.title }}</strong>
                <span>{{ row.role }} · {{ row.task.category }} · {{ row.task.createdAt }}</span>
              </div>
              <div class="history-right">
                <span class="history-amount">¥{{ row.task.reward }}</span>
                <StatusTag :status="row.task.status" />
              </div>
            </div>
          </div>
          <EmptyState
            v-else
            size="sm"
            title="还没有历史任务"
            description="去悬赏大厅接一个任务，完成后会记录在这里。"
            :icon="Tickets"
          >
            <el-button size="small" type="primary" class="btn-sticker btn-sticker--sm" @click="router.push('/tasks')">去接任务</el-button>
          </EmptyState>
        </section>

        <section class="panel">
          <div class="panel-head">
            <h3><el-icon><Star /></el-icon> 用户评价</h3>
            <span>来自互助对象的真实评价（读取 user_evaluation 表）</span>
          </div>
          <div class="review-list">
            <div v-for="item in reviews" :key="item.id" class="review-item">
              <el-avatar :size="34" class="avatar-soft">{{ item.avatar }}</el-avatar>
              <div class="review-main">
                <div class="review-top">
                  <strong>{{ item.reviewer }}</strong>
                  <el-rate :model-value="item.rating" disabled size="small" />
                  <time>{{ item.date }}</time>
                </div>
                <p>{{ item.content }}</p>
                <span class="review-task">{{ item.task }}</span>
              </div>
            </div>
          </div>
        </section>
      </div>

      <aside class="side-column">
        <section class="panel">
          <div class="panel-head">
            <h3><el-icon><Bell /></el-icon> 偏好设置</h3>
          </div>
          <div class="setting-item">
            <div>
              <strong>消息提醒</strong>
              <span>有新消息或任务进度时提醒我</span>
            </div>
            <el-switch v-model="settings.messageNotify" />
          </div>
          <div class="setting-item">
            <div>
              <strong>位置共享</strong>
              <span>允许按社区范围推荐附近任务</span>
            </div>
            <el-switch v-model="settings.locationShare" />
          </div>
          <div class="setting-item">
            <div>
              <strong>公开个人主页</strong>
              <span>允许互助伙伴查看技能标签</span>
            </div>
            <el-switch v-model="settings.publicProfile" />
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <h3><el-icon><Lock /></el-icon> 安全提示</h3>
          </div>
          <ul class="safety-list">
            <li>线下见面建议选择公共场所，并告知家人行程。</li>
            <li>不要提前向对方转账，费用建议当面结算。</li>
            <li>本平台为课程演示项目，账号与业务数据保存在本地 MySQL 数据库。</li>
          </ul>
        </section>

        <section class="panel credit-panel">
          <div class="panel-head">
            <h3><el-icon><Medal /></el-icon> 信用等级</h3>
          </div>
          <div class="credit-level">{{ creditGrade }}</div>
          <p>已完成 {{ profile.helpedCount }} 次互助、收到 {{ reviews.length }} 条评价，综合评分 {{ averageRating }} 分，当前信用等级 {{ creditGrade }}{{ creditGrade === 'A' ? '，可优先获得高悬赏任务推荐' : '，继续完成互助可提升等级' }}。</p>
        </section>
      </aside>
    </div>
  </div>
</template>

<style scoped lang="scss">
.profile-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 24px 28px;
  border: 1.5px solid #e3d2b4;
  border-radius: 18px;
  background:
    radial-gradient(520px 200px at 92% 0%, rgba(232, 168, 56, 0.16), transparent 60%),
    linear-gradient(105deg, #fbf3e2, #fffdf7 55%);
  box-shadow: var(--shadow-paper);
}
.hero-main { display: flex; align-items: center; gap: 18px; }
.hero-avatar { color: var(--color-primary-dark); background: var(--color-primary-soft-2); font-size: 24px; font-weight: 700; }
.hero-info h2 { display: flex; flex-wrap: wrap; align-items: center; gap: 9px; margin: 0 0 8px; color: var(--color-text-primary); font-size: var(--text-lg); }
.role-tag { color: var(--color-primary-dark); background: var(--color-primary-soft); border-color: transparent; }
.hero-meta { display: flex; flex-wrap: wrap; gap: 14px; margin: 0 0 10px; color: var(--color-text-muted); font-size: var(--text-xs); }
.hero-meta span { display: flex; align-items: center; gap: 5px; }
.hero-skills { display: flex; flex-wrap: wrap; gap: 6px; }
.hero-side { display: grid; gap: 10px; justify-items: end; }
.hero-rating { display: flex; align-items: center; gap: 8px; }
.hero-rating strong { color: var(--color-primary-dark); font-family: var(--font-data); font-size: var(--text-2xl); }
.hero-rating span { color: var(--color-text-muted); font-size: 10px; }

.stats-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 15px; }

.profile-layout { display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(280px, 0.85fr); gap: 16px; align-items: start; }
.left-column, .side-column { display: grid; gap: 16px; }
.panel { padding: 20px 22px; border: 1.5px solid #e3d2b4; border-radius: 16px; background: linear-gradient(170deg, #fffdf7, #fbf3e2); box-shadow: var(--shadow-sm); }
.panel-head { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; margin-bottom: 14px; }
.panel-head h3 { display: flex; align-items: center; gap: 6px; margin: 0; color: var(--color-text-primary); font-family: var(--font-slogan); font-size: var(--text-lg); font-weight: 900; }
.panel-head h3 .el-icon { color: var(--color-primary); }
.panel-head span { color: var(--color-text-placeholder); font-size: 10px; }
.panel-link { color: var(--color-primary); font-size: var(--text-xs); }

.form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
.full { width: 100%; }
.profile-form :deep(.el-input__wrapper),
.profile-form :deep(.el-textarea__inner),
.profile-form :deep(.el-select__wrapper) {
  background: #fdf6e7; border-radius: 10px; box-shadow: 0 0 0 1.5px #e0c9a4 inset;
}
.profile-form :deep(.el-input__wrapper.is-focus),
.profile-form :deep(.el-select__wrapper.is-focused) {
  box-shadow: 0 0 0 1.5px #d45832 inset, 0 0 0 3px rgba(212, 88, 50, 0.14);
}
.form-actions { display: flex; justify-content: flex-end; gap: 10px; }

.history-list { display: grid; gap: 8px; }
.history-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 13px;
  border-radius: var(--radius-md);
  background: var(--color-bg-subtle);
}
.history-main strong { display: block; color: var(--color-text-primary); font-size: var(--text-xs); font-weight: var(--weight-medium); }
.history-main span { color: var(--color-text-placeholder); font-size: 10px; }
.history-right { display: flex; align-items: center; gap: 10px; }
.history-amount { color: var(--color-primary-dark); font-family: var(--font-data); font-size: var(--text-sm); font-weight: 800; }

.review-list { display: grid; gap: 12px; }
.review-item { display: flex; gap: 11px; padding-bottom: 12px; border-bottom: 1px solid var(--color-border-soft); }
.review-item:last-child { padding-bottom: 0; border-bottom: 0; }
.review-main { min-width: 0; }
.review-top { display: flex; flex-wrap: wrap; align-items: center; gap: 9px; }
.review-top strong { color: var(--color-text-primary); font-size: var(--text-xs); }
.review-top time { margin-left: auto; color: var(--color-text-placeholder); font-size: 9px; }
.review-main p { margin: 6px 0 5px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.75; }
.review-task { color: var(--color-text-placeholder); font-size: 9px; }

.setting-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 0;
  border-bottom: 1px solid var(--color-border-soft);
}
.setting-item:last-child { border-bottom: 0; }
.setting-item strong { display: block; color: var(--color-text-primary); font-size: var(--text-xs); }
.setting-item span { display: block; margin-top: 4px; color: var(--color-text-muted); font-size: 10px; }

.safety-list { display: grid; gap: 8px; margin: 0; padding-left: 15px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.75; }

.credit-panel { text-align: center; }
.credit-level {
  width: 62px;
  height: 62px;
  display: grid;
  place-items: center;
  margin: 4px auto 10px;
  border-radius: 14px;
  border: 2px solid #2a1b12;
  color: #fff8ec;
  background: linear-gradient(135deg, var(--color-primary-light), var(--color-primary));
  font-family: var(--font-data);
  font-size: var(--text-2xl);
  font-weight: 800;
  box-shadow: 3px 3px 0 #2a1b12;
  transform: rotate(-3deg);
}
.credit-panel p { margin: 0; color: var(--color-text-muted); font-size: 10px; line-height: 1.8; }

@media (max-width: 1180px) {
  .stats-grid { grid-template-columns: repeat(2, 1fr); }
  .profile-layout { grid-template-columns: 1fr; }
}
@media (max-width: 900px) {
  .profile-hero { flex-direction: column; align-items: flex-start; }
  .hero-side { justify-items: start; }
  .stats-grid, .form-row { grid-template-columns: 1fr; }
  .panel { padding: 16px; }
}
</style>
