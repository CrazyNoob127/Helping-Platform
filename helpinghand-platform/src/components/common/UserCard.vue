<script setup lang="ts">
import { computed } from 'vue'
import { Star, Location, ChatDotRound, Medal } from '@element-plus/icons-vue'
import MatchScore from './MatchScore.vue'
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
  actionText: '发起沟通'
})

const emit = defineEmits<{
  contact: [helper: Helper]
  profile: [helper: Helper]
}>()

const facets = computed(() => [
  { label: '技能匹配', value: Math.min(99, props.score + 2) },
  { label: '距离评分', value: Math.max(52, Math.round(100 - Number.parseFloat(props.helper.distance) * 18)) },
  { label: '信用评分', value: Math.round(props.helper.rating * 20) }
])
</script>

<template>
  <article class="user-card" :class="{ best }">
    <span v-if="best" class="best-flag"><el-icon><Medal /></el-icon> 最佳推荐</span>

    <div class="user-main">
      <el-avatar :size="46" class="avatar-soft user-avatar">{{ helper.avatar }}</el-avatar>
      <div class="user-info">
        <div class="user-name">
          <strong>{{ helper.name }}</strong>
          <span class="rating"><el-icon><Star /></el-icon>{{ helper.rating }}</span>
          <span class="helped">已帮助 {{ helper.helpedCount }} 次</span>
        </div>
        <p class="intro">{{ helper.intro }}</p>
        <div class="meta">
          <span><el-icon><Location /></el-icon>{{ helper.distance }}</span>
          <span>{{ helper.responseTime }}</span>
        </div>
        <div class="tags">
          <el-tag v-for="skill in helper.skills" :key="skill" size="small" effect="plain">{{ skill }}</el-tag>
          <el-tag v-for="reason in reasons" :key="reason" size="small" type="success" effect="plain">{{ reason }}</el-tag>
        </div>
      </div>
    </div>

    <div class="user-side">
      <MatchScore v-if="score" :score="score" :facets="facets" />
      <div v-if="showActions" class="side-actions">
        <el-button size="small" @click="emit('profile', helper)">主页</el-button>
        <el-button size="small" type="primary" @click="emit('contact', helper)">
          <el-icon><ChatDotRound /></el-icon>{{ actionText }}
        </el-button>
      </div>
    </div>
  </article>
</template>

<style scoped lang="scss">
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
  font-size: 10px;
  font-weight: 800;
  box-shadow: 2px 2px 0 #2a1b12;
  transform: rotate(-2deg);
}
.user-main { display: flex; gap: 14px; flex: 1; min-width: 0; }
.user-avatar { flex-shrink: 0; }
.user-info { min-width: 0; }
.user-name { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; }
.user-name strong { color: var(--color-text-primary); font-family: var(--font-note); font-size: 16px; font-weight: 700; }
.rating { display: inline-flex; align-items: center; gap: 3px; color: #c8861a; font-size: var(--text-xs); font-weight: 800; }
.helped { color: var(--color-text-placeholder); font-size: 10px; }
.intro { margin: 7px 0 9px; color: var(--color-text-secondary); font-size: var(--text-xs); line-height: 1.75; }
.meta { display: flex; flex-wrap: wrap; gap: 14px; color: var(--color-text-muted); font-size: 10px; }
.meta span { display: flex; align-items: center; gap: 4px; }
.tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 10px; }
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
</style>
