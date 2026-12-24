<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Star, Location, ChatDotRound, Medal } from '@element-plus/icons-vue'
import MatchScore from './MatchScore.vue'
import LangTags from './LangTags.vue'
import { localizePerson, localizeSkill } from '../../i18n/data'
import type { Helper } from '../../mock/matching'

const props = withDefaults(defineProps<{
  helper: Helper
  score?: number
  reasons?: string[]
  best?: boolean
  showActions?: boolean
  actionText?: string
}>(), {
  score: 0,
  reasons: () => [],
  best: false,
  showActions: true,
  actionText: ''
})

const emit = defineEmits<{
  contact: [helper: Helper]
  profile: [helper: Helper]
}>()

const { t } = useI18n()
const actionLabel = computed(() => props.actionText || t('match.defaultAction'))

const facets = computed(() => [
  { label: t('match.facetSkill'), value: Math.min(99, props.score + 2) },
  { label: t('match.facetDistance'), value: Math.max(52, Math.round(100 - Number.parseFloat(props.helper.distance) * 18)) },
  { label: t('match.facetCredit'), value: Math.round(props.helper.rating * 20) }
])

// 后端/模拟数据的响应时间原文是中文，有分钟数时按当前语言重新格式化
const responseLabel = computed(() => (
  props.helper.responseMinutes != null
    ? t('matching.responseTime', { n: props.helper.responseMinutes })
    : props.helper.responseTime
))
</script>

<template>
  <article class="user-card" :class="{ best }">
    <span v-if="best" class="best-flag"><el-icon aria-hidden="true"><Medal /></el-icon> {{ t('match.bestRecommend') }}</span>

    <div class="user-main">
      <el-avatar :size="46" class="avatar-soft user-avatar" aria-hidden="true">{{ helper.avatar }}</el-avatar>
      <div class="user-info">
        <div class="user-name">
          <strong>{{ localizePerson(helper.name) }}</strong>
          <span class="rating">
            <el-icon aria-hidden="true"><Star /></el-icon><span class="sr-only">{{ t('match.ratingPrefix') }}</span>{{ helper.rating }}
          </span>
          <span class="helped">{{ t('match.helpedTimes', { n: helper.helpedCount, count: helper.helpedCount }) }}</span>
        </div>
        <p class="intro">{{ helper.intro }}</p>
        <div class="meta">
          <span><el-icon aria-hidden="true"><Location /></el-icon><span class="sr-only">{{ t('match.distancePrefix') }}</span>{{ helper.distance }}</span>
          <span>{{ responseLabel }}</span>
        </div>
        <div v-if="helper.langTags?.length || helper.langNote" class="user-langs">
          <LangTags v-if="helper.langTags?.length" :tags="helper.langTags" :max="3" size="xs" :prefix-sr="t('task.languagePrefix')" />
          <span v-if="helper.langNote" class="lang-note" :class="{ matched: helper.langMatched }">{{ helper.langNote }}</span>
        </div>
        <div class="tags">
          <el-tag v-for="skill in helper.skills" :key="skill" size="small" effect="plain">{{ localizeSkill(skill) }}</el-tag>
          <el-tag v-for="reason in reasons" :key="reason" size="small" type="success" effect="plain">{{ reason }}</el-tag>
        </div>
      </div>
    </div>

    <div class="user-side">
      <MatchScore v-if="score" :score="score" :facets="facets" :label="t('match.scoreTitle')" />
      <div v-if="showActions" class="side-actions">
        <el-button size="small" :aria-label="t('match.profileAria', { name: helper.name })" @click="emit('profile', helper)">
          {{ t('match.profile') }}
        </el-button>
        <el-button
          size="small"
          type="primary"
          :aria-label="t('match.contactAria', { action: actionLabel, name: helper.name })"
          @click="emit('contact', helper)"
        >
          <el-icon aria-hidden="true"><ChatDotRound /></el-icon>{{ actionLabel }}
        </el-button>
      </div>
    </div>
  </article>
</template>

<style scoped lang="scss">
html[lang='en-US'] .helped,
html[lang='en-US'] .meta span {
  letter-spacing: 0;
}

.user-card {
  position: relative;
  display: flex;
  gap: 18px;
  padding: 18px 20px;
  border: 1.5px solid #e3d2b4;
  border-radius: 14px;
  background: linear-gradient(170deg, #fffdf7 0%, #fbf3e2 100%);
  box-shadow: var(--shadow-sm);
  transition: border-color var(--transition-base), box-shadow var(--transition-base), transform var(--transition-base);
}
.user-card:hover { border-color: var(--color-primary); box-shadow: var(--shadow-md); transform: translateY(-2px); }
.user-card.best { border-color: #e8a838; background: linear-gradient(180deg, #fbf1da 0%, #fffdf7 46%); }
.best-flag {
  position: absolute;
  top: -11px;
  left: 18px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 11px;
  border: 1.5px solid #2a1b12;
  border-radius: 8px;
  color: #fff8ec;
  background: var(--color-primary);
  font-size: 11px;
  font-weight: 800;
  box-shadow: 2px 2px 0 #2a1b12;
  transform: rotate(-2deg);
}
.user-main { display: flex; gap: 14px; flex: 1; min-width: 0; }
.user-avatar { flex-shrink: 0; }
.user-info { min-width: 0; }
.user-name { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; }
.user-name strong { color: var(--color-text-primary); font-family: var(--font-note); font-size: 16px; font-weight: 700; }
.rating { display: inline-flex; align-items: center; gap: 3px; color: #7d5a12; font-size: var(--text-xs); font-weight: 800; }
.helped { color: var(--color-text-placeholder); font-size: 11px; }
.intro { margin: 7px 0 9px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.75; }
.meta { display: flex; flex-wrap: wrap; gap: 14px; color: var(--color-text-muted); font-size: 11px; }
.meta span { display: flex; align-items: center; gap: 4px; }
.tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 10px; }
/* 沟通语言：用户原文 + 语言匹配说明（命中时为芥末黄便签） */
.user-langs { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; margin-top: 9px; min-width: 0; }
.lang-note {
  display: inline-block;
  max-width: 100%;
  padding: 1px 8px;
  border: 1.2px dashed #b08a55;
  border-radius: 7px 9px 6px 8px / 8px 6px 9px 7px;
  color: var(--color-text-muted);
  background: #fffdf7;
  font-size: 11px;
  font-weight: 700;
  line-height: 1.55;
  overflow-wrap: anywhere;
}
.lang-note.matched {
  border-style: solid;
  border-color: #5a3a17;
  color: #4a2c0c;
  background: #f6e3ad;
  box-shadow: 1.5px 1.5px 0 rgba(42, 27, 18, 0.14);
}
.user-side {
  width: 186px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-left: 18px;
  border-left: 1px solid var(--color-border-soft);
}
.side-actions { display: flex; gap: 8px; margin-top: auto; }
.side-actions .el-button { flex: 1; }

@media (max-width: 900px) {
  .user-card { flex-direction: column; }
  .user-side { width: 100%; padding-left: 0; border-left: 0; border-top: 1px solid var(--color-border-soft); padding-top: 14px; }
}
@media (max-width: 768px) {
  .user-card {
    gap: 14px;
    padding: 14px 12px;
    overflow-wrap: anywhere;
  }
  .best-flag { left: 10px; }
  .user-main { gap: 10px; }
  .user-name { gap: 6px; }
  .meta { gap: 8px 12px; }
  .user-side { padding-top: 12px; gap: 10px; }
  .side-actions { flex-wrap: wrap; gap: 8px; }
  .side-actions .el-button {
    flex: 1 1 120px;
    min-height: 44px;
    margin-left: 0 !important;
    white-space: normal;
  }
}
</style>
