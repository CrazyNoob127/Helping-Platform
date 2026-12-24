<script setup lang="ts">
import { Location, Clock, Compass, ArrowRight, Money } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import StatusTag from './StatusTag.vue'
import LangTags from './LangTags.vue'
import type { HelpTask } from '../../mock/tasks'
import { enumLabel } from '../../i18n/enums'
import { currentLocale } from '../../i18n'
import { localizeDeadline, localizeLocation, localizePerson } from '../../i18n/data'
import { formatNumber } from '../../utils/locale-format'

const props = withDefaults(defineProps<{
  task: HelpTask
  actionText?: string
  compact?: boolean
}>(), {
  actionText: '',
  compact: false
})

const emit = defineEmits<{
  select: [task: HelpTask]
  action: [task: HelpTask]
}>()

const { t } = useI18n()
const actionLabel = () => props.actionText || t('task.viewDetail')
const rewardText = () => (currentLocale.value === 'en-US' ? `CNY ${formatNumber(props.task.reward)}` : `¥${formatNumber(props.task.reward)}`)
</script>

<template>
  <article class="task-card" :class="{ compact }">
    <!-- 整卡可点击的等价实现：透明覆盖式真实 button，Tab 可达、Enter/Space 可触发 -->
    <button
      type="button"
      class="card-hit"
      :aria-label="t('task.cardAria', { title: task.title })"
      @click="emit('select', task)"
    ></button>

    <div class="card-top">
      <el-tag size="small" effect="light" class="category-tag">
        <span class="sr-only">{{ t('task.categoryPrefix') }}</span>{{ enumLabel(task.category, 'category') }}
      </el-tag>
      <StatusTag :status="task.urgency" :dot="false" :prefix="t('task.urgencyPrefix')" />
      <StatusTag :status="task.status" class="status-right" :prefix="t('task.statusPrefix')" />
    </div>

    <h3>{{ task.title }}</h3>
    <p class="task-desc">{{ task.description }}</p>

    <ul class="meta-list">
      <li><el-icon aria-hidden="true"><Location /></el-icon><span class="sr-only">{{ t('task.locationPrefix') }}</span>{{ localizeLocation(task.location) }}</li>
      <li><el-icon aria-hidden="true"><Compass /></el-icon><span class="sr-only">{{ t('task.distancePrefix') }}</span>{{ task.distance }}</li>
      <li><el-icon aria-hidden="true"><Clock /></el-icon><span class="sr-only">{{ t('task.deadlinePrefix') }}</span>{{ localizeDeadline(task.deadline) }}</li>
    </ul>

    <!-- 沟通语言标签：用户原文展示，最多 2 个 +N，未填写显示「未指定」 -->
    <LangTags class="card-langs" :tags="task.langTags" :max="2" show-empty :prefix-sr="t('task.languagePrefix')" />

    <div class="card-foot">
      <div class="publisher">
        <el-avatar :size="28" class="avatar-soft" aria-hidden="true">{{ task.avatar }}</el-avatar>
        <div>
          <strong>{{ localizePerson(task.publisher) }}</strong>
          <small>{{ t('task.publishedAt', { time: task.createdAt }) }}</small>
        </div>
      </div>
      <div class="reward">
        <el-icon aria-hidden="true"><Money /></el-icon>
        <span class="sr-only">{{ t('task.rewardPrefix') }}</span>{{ rewardText() }}
      </div>
    </div>

    <button
      class="card-action"
      type="button"
      :aria-label="t('task.actionAria', { action: actionLabel(), title: task.title })"
      @click.stop="emit('action', task)"
    >
      {{ actionLabel() }} <el-icon aria-hidden="true"><ArrowRight /></el-icon>
    </button>
  </article>
</template>

<style scoped lang="scss">
/* 英文奖励与标签更长：奖励改等宽数字，卡片底部不换行 */
html[lang='en-US'] .reward {
  font-size: var(--text-sm);
  letter-spacing: 0;
}

.task-card {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 18px 19px 16px;
  border: 1.5px solid #e3d2b4;
  border-radius: 14px;
  background: linear-gradient(170deg, #fffdf7 0%, #fbf3e2 100%);
  box-shadow: var(--shadow-sm);
  cursor: pointer;
  transition: transform var(--transition-base), border-color var(--transition-base), box-shadow var(--transition-base);
}
.task-card:hover {
  transform: translateY(-3px);
  border-color: var(--color-primary);
  box-shadow: var(--shadow-md);
}
/* 整卡点击热区（视觉不可见、但可聚焦，焦点环画在整张卡片上） */
.card-hit {
  position: absolute;
  inset: 0;
  z-index: 1;
  width: 100%;
  height: 100%;
  padding: 0;
  border: 0;
  border-radius: 14px;
  background: transparent;
  cursor: pointer;
}
.card-hit:focus-visible {
  outline: 3px solid var(--focus-ring);
  outline-offset: 2px;
}
.card-top { display: flex; align-items: center; gap: 7px; }
.category-tag { color: var(--color-primary-dark); background: var(--color-primary-soft); border-color: #f0cdbe; font-weight: 800; }
.status-right { margin-left: auto; }
h3 {
  margin: 14px 0 8px;
  color: var(--color-text-primary);
  font-family: var(--font-note);
  font-size: 16px;
  font-weight: 700;
  line-height: 1.55;
}
.task-desc {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  margin: 0 0 13px;
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: var(--text-xs);
  line-height: 1.8;
}
.meta-list {
  display: grid;
  gap: 7px;
  margin: 0;
  padding: 0;
  list-style: none;
  color: var(--color-text-muted);
  font-size: var(--text-xs);
}
.meta-list li { display: flex; align-items: center; gap: 6px; }
.card-langs { margin-top: 9px; min-width: 0; }
.card-foot {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-top: 15px;
  padding-top: 14px;
  border-top: 1px solid var(--color-border-soft);
}
.publisher { display: flex; align-items: center; gap: 8px; min-width: 0; }
.publisher strong {
  display: block;
  color: var(--color-text-secondary);
  font-size: var(--text-xs);
  font-weight: var(--weight-medium);
}
.publisher small { color: var(--color-text-placeholder); font-size: 11px; }
.reward {
  display: flex;
  align-items: center;
  gap: 3px;
  color: var(--color-primary-dark);
  font-family: var(--font-data);
  font-size: 20px;
  font-weight: 800;
  white-space: nowrap;
}
.reward .el-icon { font-size: 14px; }
.card-action {
  position: relative;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  width: 100%;
  min-height: var(--tap-min);
  margin-top: 12px;
  padding: 0;
  border: 1.5px solid #2a1b12;
  border-radius: 10px;
  color: #fff8ec;
  background: var(--color-primary);
  box-shadow: 2px 2px 0 #2a1b12;
  font-size: var(--text-xs);
  font-weight: 800;
  cursor: pointer;
  transition: background var(--transition-fast), transform var(--transition-fast), box-shadow var(--transition-fast);
}
.card-action:hover {
  background: var(--color-primary-light);
  transform: translateY(-1px);
  box-shadow: 3px 3px 0 #2a1b12;
}
.card-action:focus-visible { outline: 3px solid var(--focus-ring-inverse); outline-offset: 2px; }
.compact .task-desc { -webkit-line-clamp: 1; }
.compact h3 { margin-top: 12px; }
.compact .card-action { display: none; }
</style>
