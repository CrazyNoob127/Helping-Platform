<script setup lang="ts">
import { Location, Clock, Compass, ArrowRight, Money } from '@element-plus/icons-vue'
import StatusTag from './StatusTag.vue'
import type { HelpTask } from '../../mock/tasks'

withDefaults(defineProps<{
  task: HelpTask
  actionText?: string
  compact?: boolean
}>(), {
  actionText: '查看详情',
  compact: false
})

const emit = defineEmits<{
  select: [task: HelpTask]
  action: [task: HelpTask]
}>()
</script>

<template>
  <article class="task-card" :class="{ compact }" @click="emit('select', task)">
    <div class="card-top">
      <el-tag size="small" effect="light" class="category-tag">{{ task.category }}</el-tag>
      <StatusTag :status="task.urgency" :dot="false" />
      <StatusTag :status="task.status" class="status-right" />
    </div>

    <h3>{{ task.title }}</h3>
    <p class="task-desc">{{ task.description }}</p>

    <div class="meta-list">
      <span><el-icon><Location /></el-icon>{{ task.location }}</span>
      <span><el-icon><Compass /></el-icon>{{ task.distance }}</span>
      <span><el-icon><Clock /></el-icon>{{ task.deadline }}</span>
    </div>

    <div class="card-foot">
      <div class="publisher">
        <el-avatar :size="28" class="avatar-soft">{{ task.avatar }}</el-avatar>
        <div>
          <strong>{{ task.publisher }}</strong>
          <small>{{ task.createdAt }} 发布</small>
        </div>
      </div>
      <div class="reward">
        <el-icon><Money /></el-icon>¥{{ task.reward }}
      </div>
    </div>

    <button class="card-action" type="button" @click.stop="emit('action', task)">
      {{ actionText }} <el-icon><ArrowRight /></el-icon>
    </button>
  </article>
</template>

<style scoped lang="scss">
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
.meta-list { display: grid; gap: 7px; color: var(--color-text-muted); font-size: var(--text-xs); }
.meta-list span { display: flex; align-items: center; gap: 6px; }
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
.publisher small { color: var(--color-text-placeholder); font-size: 10px; }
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
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  width: 100%;
  height: 36px;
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
.compact .task-desc { -webkit-line-clamp: 1; }
.compact h3 { margin-top: 12px; }
.compact .card-action { display: none; }
</style>
