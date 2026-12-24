<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import { tList } from '@/i18n'
import {
  User, Location, Star, EditPen, SwitchButton, Medal,
  Connection, CircleCheck, Lock, Bell, ChatDotRound, Tickets
} from '@element-plus/icons-vue'
import PageHeader from '../../components/common/PageHeader.vue'
import StatisticCard from '../../components/common/StatisticCard.vue'
import StatusTag from '../../components/common/StatusTag.vue'
import EmptyState from '../../components/common/EmptyState.vue'
import LangTagInput from '../../components/common/LangTagInput.vue'
import LangTags from '../../components/common/LangTags.vue'
import { useUserStore } from '../../stores/user'
import { useTaskStore } from '../../stores/task'
import { fetchCurrentUser, updateUser } from '../../api/user'
import { fetchEvaluations } from '../../api/evaluation'
import { enumLabel } from '../../i18n/enums'
import { localizePerson, localizeRegion, localizeSkill } from '../../i18n/data'
import { formatMoney } from '../../utils/locale-format'

const router = useRouter()
const userStore = useUserStore()
const taskStore = useTaskStore()
const { t } = useI18n()

const editing = ref(false)
/** 个人常用沟通语言：跟随当前语言的快捷建议，点击按原文添加；用于智能匹配默认语言条件 */
const langSuggestions = computed(() => tList<string>('langTag.suggestions'))

/** 技能预设：value 保持中文原始标签（与库中已存标签一致），展示文案随当前语言切换 */
const skillPresets = computed(() => [
  { value: '代取快递', label: t('profile.skillPresets.express') },
  { value: '搬运', label: t('profile.skillPresets.heavy') },
  { value: '电脑维修', label: t('profile.skillPresets.repair') },
  { value: '陪伴聊天', label: t('profile.skillPresets.chat') },
  { value: '学习辅导', label: t('profile.skillPresets.tutoring') }
])

/** 后端存的是「平均 6 分钟响应」这类展示串：取出分钟数按当前语言重新格式化 */
const responseText = computed(() => {
  const minutes = Number(/\d+/.exec(profile.responseTime)?.[0] ?? 0)
  return minutes ? t('matching.responseTime', { n: minutes }) : profile.responseTime
})

const profile = reactive({
  nickname: '',
  phone: '',
  community: '',
  skills: [] as string[],
  langTags: [] as string[],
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
  ...taskStore.myAccepted.map((task) => ({ task, role: t('profile.roleAccepted') })),
  ...taskStore.published.map((task) => ({ task, role: t('profile.rolePublished') }))
])

const averageRating = computed(() => {
  if (reviews.value.length) {
    return (reviews.value.reduce((sum, item) => sum + item.rating, 0) / reviews.value.length).toFixed(1)
  }
  return Number(profile.rating || 0).toFixed(1)
})

const stats = computed(() => [
  { label: t('profile.statHelped'), value: profile.helpedCount, icon: CircleCheck, color: '#55633A', bg: '#EEF1E2', hint: t('profile.statHelpedHint') },
  { label: t('profile.statPublished'), value: profile.publishedCount, icon: Connection, color: '#B8432A', bg: '#FBE9E2', hint: t('profile.statPublishedHint') },
  { label: t('profile.statRating'), value: averageRating.value, suffix: ` ${t('unit.score')}`, icon: Star, color: '#8a6414', bg: '#FBF1DA', hint: t('profile.statRatingHint') },
  { label: t('profile.statPoints'), value: profile.helpedCount * 20, icon: Medal, color: '#8a5a34', bg: '#F3EADB', hint: t('profile.statPointsHint') }
])

const roleLabel = computed(() => (profile.role ? enumLabel(profile.role, 'role') : t('profile.roleDefault')))

// 信用标签按真实评分推导，加入天数按数据库 join_date 计算
const creditLabel = computed(() => {
  const rating = Number(averageRating.value) || 0
  if (rating >= 4.8) return t('profile.creditExcellent')
  if (rating >= 4.5) return t('profile.creditGood')
  return t('profile.creditFair')
})

// 信用等级同样由真实评分与完成率推导
const creditGrade = computed(() => {
  const rating = Number(averageRating.value) || 0
  const completedRate = Number(profile.completedRate) || 0
  if (rating >= 4.8 && completedRate >= 90) return 'A'
  if (rating >= 4.5 && completedRate >= 75) return 'B'
  return 'C'
})

const creditDesc = computed(() => t(creditGrade.value === 'A' ? 'profile.creditDescA' : 'profile.creditDescB', {
  helped: profile.helpedCount,
  reviews: reviews.value.length,
  rating: averageRating.value,
  grade: creditGrade.value
}))

const joinedDays = computed(() => {
  if (!profile.joinDate) return null
  const start = new Date(profile.joinDate)
  if (Number.isNaN(start.getTime())) return null
  return Math.max(1, Math.floor((Date.now() - start.getTime()) / 86400000))
})

async function saveProfile() {
  if (!profile.nickname.trim()) {
    ElMessage.warning(t('profile.toastNicknameEmpty'))
    return
  }
  try {
    const updated = await updateUser(userStore.userId || 'U2026001', {
      name: profile.nickname.trim(),
      phone: profile.phone,
      community: profile.community,
      skills: profile.skills,
      langTags: profile.langTags,
      intro: profile.intro
    })
    profile.nickname = updated.name
    profile.skills = updated.skills ?? profile.skills
    profile.langTags = updated.langTags ?? profile.langTags
    userStore.updateProfile({ nickname: updated.name, avatar: updated.avatar })
    editing.value = false
    ElMessage.success(t('profile.toastSaved'))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('profile.toastSaveFail'))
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
    profile.langTags = (user.langTags ?? []).filter(Boolean)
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
    ElMessage.error(error instanceof Error ? error.message : t('profile.toastLoadFail'))
  }
})
</script>

<template>
  <div class="page-wrap">
    <PageHeader
      :title="t('profile.title')"
      :description="t('profile.desc')"
      :breadcrumb="[{ label: t('nav.home'), to: '/home' }, { label: t('profile.title') }]"
    >
      <template #actions>
        <el-button
          class="btn-sticker btn-sticker--paper btn-sticker--sm"
          :aria-label="editing ? t('profile.cancelEditAria') : t('profile.editAria')"
          :aria-pressed="editing"
          @click="editing = !editing"
        >
          <el-icon aria-hidden="true"><EditPen /></el-icon> {{ editing ? t('profile.cancelEdit') : t('profile.edit') }}
        </el-button>
        <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" :aria-label="t('action.logout')" @click="logout">
          <el-icon aria-hidden="true"><SwitchButton /></el-icon> {{ t('action.logout') }}
        </el-button>
      </template>
    </PageHeader>

    <!-- 用户概览 -->
    <section class="profile-hero" aria-labelledby="profile-hero-title">
      <div class="hero-main">
        <el-avatar :size="72" class="hero-avatar" aria-hidden="true">{{ userStore.avatarText }}</el-avatar>
        <div class="hero-info">
          <h2 id="profile-hero-title">
            {{ localizePerson(userStore.displayName) }}
            <el-tag size="small" effect="light" class="role-tag">{{ roleLabel }}</el-tag>
            <el-tag size="small" type="warning" effect="plain">{{ creditLabel }}</el-tag>
          </h2>
          <p class="hero-meta">
            <span><el-icon aria-hidden="true"><Location /></el-icon><span class="sr-only">{{ t('profile.communitySr') }}</span>{{ localizeRegion(profile.community) }}</span>
            <span v-if="joinedDays"><el-icon aria-hidden="true"><User /></el-icon>{{ t('profile.joinedDays', { n: joinedDays }) }}</span>
            <span v-if="profile.responseTime"><el-icon aria-hidden="true"><ChatDotRound /></el-icon><span class="sr-only">{{ t('profile.responseSr') }}</span>{{ responseText }}</span>
          </p>
          <div class="hero-skills">
            <el-tag v-for="skill in profile.skills" :key="skill" size="small" effect="plain">{{ localizeSkill(skill) }}</el-tag>
          </div>
          <div class="hero-langs">
            <span class="hero-langs-label">{{ t('profile.langTagsLabel') }}</span>
            <LangTags :tags="profile.langTags" :max="5" show-empty size="xs" />
          </div>
        </div>
      </div>
      <div class="hero-side">
        <div class="hero-rating">
          <strong>{{ averageRating }}</strong>
          <el-rate :model-value="Number(averageRating) || 0" disabled size="small" :aria-label="t('profile.ratingAria')" />
          <span>{{ t('profile.reviewsCount', { n: reviews.length }) }}</span>
        </div>
        <el-button type="primary" class="btn-sticker btn-sticker--sm" :aria-label="t('profile.viewMyTasksAria')" @click="router.push('/my-tasks')">
          <el-icon aria-hidden="true"><Tickets /></el-icon> {{ t('profile.viewMyTasks') }}
        </el-button>
      </div>
    </section>

    <section class="stats-grid" :aria-label="t('profile.statsAria')">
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
        <section class="panel" aria-labelledby="profile-basic-title">
          <div class="panel-head">
            <h3 id="profile-basic-title"><el-icon aria-hidden="true"><User /></el-icon> {{ t('profile.basicTitle') }}</h3>
            <span>{{ t('profile.basicHint') }}</span>
          </div>
          <el-form label-position="top" class="profile-form" :aria-label="t('profile.formAria')">
            <div class="form-row">
              <el-form-item :label="t('profile.nicknameLabel')">
                <el-input v-model="profile.nickname" :disabled="!editing" :prefix-icon="User" :aria-label="t('profile.nicknameLabel')" />
              </el-form-item>
              <el-form-item :label="t('profile.phoneLabel')">
                <el-input v-model="profile.phone" :disabled="!editing" :aria-label="t('profile.phoneLabel')" autocomplete="tel" />
              </el-form-item>
            </div>
            <el-form-item :label="t('profile.communityLabel')">
              <el-input v-model="profile.community" :disabled="!editing" :prefix-icon="Location" :aria-label="t('profile.communityLabel')" />
            </el-form-item>
            <el-form-item :label="t('profile.skillsLabel')">
              <el-select
                v-model="profile.skills"
                multiple
                filterable
                allow-create
                default-first-option
                :disabled="!editing"
                class="full"
                :aria-label="t('profile.skillsLabel')"
                :placeholder="t('profile.skillsPlaceholder')"
              >
                <el-option v-for="skill in skillPresets" :key="skill.value" :label="skill.label" :value="skill.value" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('profile.langTagsLabel')">
              <LangTagInput
                v-model="profile.langTags"
                input-id="profile-lang-tags"
                :suggestions="langSuggestions"
                :disabled="!editing"
                :aria-label="t('profile.langTagsLabel')"
              />
            </el-form-item>
            <el-form-item :label="t('profile.introLabel')">
              <el-input v-model="profile.intro" type="textarea" :rows="3" maxlength="120" show-word-limit :disabled="!editing" :aria-label="t('profile.introLabel')" />
            </el-form-item>
            <div v-if="editing" class="form-actions">
              <el-button class="btn-sticker btn-sticker--paper btn-sticker--sm" :aria-label="t('profile.cancelEditAria')" @click="editing = false">{{ t('common.cancel') }}</el-button>
              <el-button type="primary" class="btn-sticker btn-sticker--sm" :aria-label="t('profile.saveAria')" @click="saveProfile">{{ t('profile.saveProfile') }}</el-button>
            </div>
          </el-form>
        </section>

        <section class="panel" aria-labelledby="profile-history-title">
          <div class="panel-head">
            <h3 id="profile-history-title"><el-icon aria-hidden="true"><Tickets /></el-icon> {{ t('profile.historyTitle') }}</h3>
            <router-link to="/my-tasks" class="panel-link" :aria-label="t('profile.viewAllAria')">{{ t('profile.viewAll') }}</router-link>
          </div>
          <div v-if="myRows.length" class="history-list">
            <div v-for="row in myRows" :key="row.task.id" class="history-item">
              <div class="history-main">
                <strong>{{ row.task.title }}</strong>
                <span>{{ row.role }} · {{ enumLabel(row.task.category, 'category') }} · {{ row.task.createdAt }}</span>
              </div>
              <div class="history-right">
                <span class="history-amount"><span class="sr-only">{{ t('profile.amountSr') }}</span>{{ formatMoney(row.task.reward) }}</span>
                <StatusTag :status="row.task.status" />
              </div>
            </div>
          </div>
          <EmptyState
            v-else
            size="sm"
            :title="t('profile.noHistoryTitle')"
            :description="t('profile.noHistoryDesc')"
            :icon="Tickets"
          >
            <el-button size="small" type="primary" class="btn-sticker btn-sticker--sm" :aria-label="t('profile.goAcceptAria')" @click="router.push('/tasks')">{{ t('profile.goAccept') }}</el-button>
          </EmptyState>
        </section>

        <section class="panel" aria-labelledby="profile-review-title">
          <div class="panel-head">
            <h3 id="profile-review-title"><el-icon aria-hidden="true"><Star /></el-icon> {{ t('profile.reviewTitle') }}</h3>
            <span>{{ t('profile.reviewHint') }}</span>
          </div>
          <div class="review-list">
            <div v-for="item in reviews" :key="item.id" class="review-item">
              <el-avatar :size="34" class="avatar-soft" aria-hidden="true">{{ item.avatar }}</el-avatar>
              <div class="review-main">
                <div class="review-top">
                  <strong>{{ localizePerson(item.reviewer) }}</strong>
                  <el-rate :model-value="item.rating" disabled size="small" :aria-label="t('profile.reviewAria', { name: localizePerson(item.reviewer) })" />
                  <time>{{ item.date }}</time>
                </div>
                <p>{{ item.content }}</p>
                <span class="review-task">{{ item.task }}</span>
              </div>
            </div>
          </div>
        </section>
      </div>

      <aside class="side-column" :aria-label="t('profile.sideAria')">
        <section class="panel" aria-labelledby="profile-setting-title">
          <div class="panel-head">
            <h3 id="profile-setting-title"><el-icon aria-hidden="true"><Bell /></el-icon> {{ t('profile.settingTitle') }}</h3>
          </div>
          <div class="setting-item">
            <div>
              <strong>{{ t('profile.setNotify') }}</strong>
              <span>{{ t('profile.setNotifyDesc') }}</span>
            </div>
            <el-switch v-model="settings.messageNotify" :aria-label="t('profile.setNotifyAria')" />
          </div>
          <div class="setting-item">
            <div>
              <strong>{{ t('profile.setLocation') }}</strong>
              <span>{{ t('profile.setLocationDesc') }}</span>
            </div>
            <el-switch v-model="settings.locationShare" :aria-label="t('profile.setLocationAria')" />
          </div>
          <div class="setting-item">
            <div>
              <strong>{{ t('profile.setPublic') }}</strong>
              <span>{{ t('profile.setPublicDesc') }}</span>
            </div>
            <el-switch v-model="settings.publicProfile" :aria-label="t('profile.setPublicAria')" />
          </div>
        </section>

        <section class="panel" aria-labelledby="profile-safety-title">
          <div class="panel-head">
            <h3 id="profile-safety-title"><el-icon aria-hidden="true"><Lock /></el-icon> {{ t('profile.safetyTitle') }}</h3>
          </div>
          <ul class="safety-list">
            <li v-for="tip in (tList<string>('profile.safetyItems'))" :key="tip">{{ tip }}</li>
          </ul>
        </section>

        <section class="panel credit-panel" aria-labelledby="profile-credit-title">
          <div class="panel-head">
            <h3 id="profile-credit-title"><el-icon aria-hidden="true"><Medal /></el-icon> {{ t('profile.creditTitle') }}</h3>
          </div>
          <div class="credit-level">{{ creditGrade }}</div>
          <p>{{ creditDesc }}</p>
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
.hero-langs { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; margin-top: 8px; min-width: 0; }
.hero-langs-label { color: var(--color-text-muted); font-size: 11px; font-weight: 700; white-space: nowrap; }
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
.panel-head span { color: var(--color-text-muted); font-size: 11px; }
.panel-link { color: var(--color-primary-dark); font-size: var(--text-xs); font-weight: 700; }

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
.history-main span { color: var(--color-text-placeholder); font-size: 11px; }
.history-right { display: flex; align-items: center; gap: 10px; }
.history-amount { color: var(--color-primary-dark); font-family: var(--font-data); font-size: var(--text-sm); font-weight: 800; }

.review-list { display: grid; gap: 12px; }
.review-item { display: flex; gap: 11px; padding-bottom: 12px; border-bottom: 1px solid var(--color-border-soft); }
.review-item:last-child { padding-bottom: 0; border-bottom: 0; }
.review-main { min-width: 0; }
.review-top { display: flex; flex-wrap: wrap; align-items: center; gap: 9px; }
.review-top strong { color: var(--color-text-primary); font-size: var(--text-xs); }
.review-top time { margin-left: auto; color: var(--color-text-placeholder); font-size: 11px; }
.review-main p { margin: 6px 0 5px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.75; }
.review-task { color: var(--color-text-placeholder); font-size: 11px; }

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
.setting-item span { display: block; margin-top: 4px; color: var(--color-text-muted); font-size: 11px; }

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
.credit-panel p { margin: 0; color: var(--color-text-muted); font-size: 11px; line-height: 1.8; }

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
/* 移动端：卡片/表单单列、长文本换行、按钮与返回入口保持 44px 触控 */
@media (max-width: 768px) {
  .profile-hero { padding: 16px 12px; gap: 16px; }
  .hero-main { align-items: flex-start; gap: 12px; min-width: 0; }
  .hero-info { min-width: 0; overflow-wrap: anywhere; }
  .hero-info h2 { font-size: var(--text-md); }
  .hero-meta { gap: 8px; }
  .hero-langs-label { white-space: normal; }
  .panel { padding: 14px 12px; }
  .panel-head { flex-wrap: wrap; gap: 6px; }
  .panel-head h3 { font-size: var(--text-md); }
  .panel-link {
    display: inline-flex;
    align-items: center;
    min-height: 44px;
    padding: 0 4px;
  }
  .profile-form :deep(.el-form-item) { min-width: 0; }
  .form-actions { flex-wrap: wrap; }
  .form-actions .el-button {
    flex: 1 1 120px;
    margin-left: 0 !important;
    white-space: normal;
  }
  .history-item { flex-wrap: wrap; align-items: flex-start; gap: 8px; }
  .history-main { min-width: 0; overflow-wrap: anywhere; }
  .history-right { margin-left: auto; flex-wrap: wrap; justify-content: flex-end; }
  .review-item { min-width: 0; }
  .review-main { flex: 1; min-width: 0; }
  .review-top time { margin-left: 0; }
  .review-main p { overflow-wrap: anywhere; }
  .setting-item { gap: 10px; }
  .setting-item > div { min-width: 0; overflow-wrap: anywhere; }
  .safety-list { overflow-wrap: anywhere; }
  .credit-panel p { overflow-wrap: anywhere; }
}
</style>
