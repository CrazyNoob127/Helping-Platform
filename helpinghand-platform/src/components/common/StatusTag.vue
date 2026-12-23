<script setup lang="ts">
import { computed } from 'vue'

type ElTagType = 'primary' | 'success' | 'warning' | 'danger' | 'info'

const props = withDefaults(defineProps<{
  status: string
  size?: 'small' | 'default' | 'large'
  dot?: boolean
}>(), {
  size: 'small',
  dot: true
})

const MAP: Record<string, { type: ElTagType; cls: string }> = {
  招募中: { type: 'primary', cls: 'is-primary' },
  待接单: { type: 'primary', cls: 'is-primary' },
  待处理: { type: 'warning', cls: 'is-warning' },
  进行中: { type: 'warning', cls: 'is-warning' },
  匹配中: { type: 'primary', cls: 'is-primary' },
  已完成: { type: 'success', cls: 'is-success' },
  已验收: { type: 'success', cls: 'is-success' },
  已关闭: { type: 'info', cls: 'is-info' },
  已取消: { type: 'info', cls: 'is-info' },
  已拒绝: { type: 'danger', cls: 'is-danger' },
  已超时: { type: 'danger', cls: 'is-danger' },
  紧急: { type: 'danger', cls: 'is-danger' },
  普通: { type: 'info', cls: 'is-info' },
  正常: { type: 'success', cls: 'is-success' },
  冻结: { type: 'danger', cls: 'is-danger' },
  待审核: { type: 'warning', cls: 'is-warning' }
}

const current = computed(() => MAP[props.status] ?? { type: 'info' as ElTagType, cls: 'is-info' })
</script>

<template>
  <el-tag :type="current.type" :size="size" effect="light" class="status-tag" :class="current.cls">
    <span v-if="dot" class="status-dot"></span>{{ status }}
  </el-tag>
</template>

<style scoped lang="scss">
.status-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid transparent;
  border-radius: var(--radius-xs);
  font-weight: var(--weight-medium);
}
.status-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.85;
}
.is-primary { color: #b8432a; border-color: #f0cdbe; background: #fbe9e2; }
.is-success { color: #55633a; border-color: #cfd6b4; background: #eef1e2; }
.is-warning { color: #8a6414; border-color: #ead39a; background: #fbf1da; }
.is-danger { color: #b84a39; border-color: #e6c0b8; background: #f7e7e2; }
.is-info { color: #6b4f3a; border-color: #e0d2bc; background: #f3eadb; }
</style>
