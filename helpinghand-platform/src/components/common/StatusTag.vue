<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { ENUM_MAPS } from '../../i18n/enums'

type ElTagType = 'primary' | 'success' | 'warning' | 'danger' | 'info'

const props = withDefaults(defineProps<{
  status: string
  size?: 'small' | 'default' | 'large'
  dot?: boolean
  /** 读屏前缀，用于区分“任务状态”与“紧急程度” */
  prefix?: string
}>(), {
  size: 'small',
  dot: true,
  prefix: ''
})

const { t } = useI18n()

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

/** 状态文案随语言切换；未收录的中文值（多为 UGC）原样显示 */
const label = computed(() => {
  const groups = ['status', 'matchState', 'urgency', 'userState', 'order'] as const
  for (const group of groups) {
    const code = ENUM_MAPS[group][props.status]
    if (code) return t(`enum.${group}.${code}`)
  }
  return props.status
})

const statusPrefix = computed(() => props.prefix || t('common.statusTagPrefix'))
</script>

<template>
  <el-tag :type="current.type" :size="size" effect="light" class="status-tag" :class="current.cls">
    <!-- 状态不只靠颜色：圆点仅作装饰，文字本身即状态；读屏补充“状态：”前缀 -->
    <span v-if="dot" class="status-dot" aria-hidden="true"></span>
    <span class="sr-only">{{ statusPrefix }}</span>{{ label }}
  </el-tag>
</template>

<style scoped lang="scss">
.status-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid transparent;
  border-radius: var(--radius-xs);
  font-weight: 700;
}
.status-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.85;
}
.is-primary { color: #b8432a; border-color: #eec4b3; background: #fbe9e2; }
.is-success { color: #52603a; border-color: #cfd6b4; background: #eef1e2; }
.is-warning { color: #7d5a12; border-color: #e5cc8f; background: #fbf1da; }
.is-danger { color: #a83c2c; border-color: #e0b3aa; background: #f7e7e2; }
.is-info { color: #6b4f3a; border-color: #e0d2bc; background: #f3eadb; }
</style>
