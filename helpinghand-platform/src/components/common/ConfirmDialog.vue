<script setup lang="ts">
import { WarningFilled } from '@element-plus/icons-vue'

const props = withDefaults(defineProps<{
  modelValue: boolean
  title?: string
  message?: string
  confirmText?: string
  cancelText?: string
  type?: 'warning' | 'danger' | 'info'
  loading?: boolean
}>(), {
  title: '操作确认',
  message: '',
  confirmText: '确认',
  cancelText: '取消',
  type: 'warning',
  loading: false
})

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  confirm: []
  cancel: []
}>()

function close() {
  emit('update:modelValue', false)
}

function handleCancel() {
  emit('cancel')
  close()
}

function handleConfirm() {
  emit('confirm')
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    width="420px"
    align-center
    class="confirm-dialog collage-dialog"
    :show-close="false"
    @update:model-value="(value: boolean) => emit('update:modelValue', value)"
  >
    <div class="confirm-body">
      <span class="confirm-icon" :class="`is-${type}`">
        <el-icon :size="22"><WarningFilled /></el-icon>
      </span>
      <div class="confirm-copy">
        <h3>{{ title }}</h3>
        <p v-if="message">{{ message }}</p>
        <slot />
      </div>
    </div>
    <template #footer>
      <div class="confirm-footer">
        <el-button @click="handleCancel">{{ cancelText }}</el-button>
        <el-button
          :type="type === 'info' ? 'primary' : (type === 'danger' ? 'danger' : 'primary')"
          :loading="loading"
          @click="handleConfirm"
        >{{ confirmText }}</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.confirm-dialog :deep(.el-dialog__header) { display: none; }
.confirm-body { display: flex; gap: 14px; padding: 6px 2px 2px; }
.confirm-icon {
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: var(--radius-md);
  color: var(--color-warning);
  background: var(--color-warning-soft);
}
.confirm-icon.is-danger { color: var(--color-danger); background: var(--color-danger-soft); }
.confirm-icon.is-info { color: var(--color-primary); background: var(--color-primary-soft); }
.confirm-copy h3 { margin: 0 0 8px; color: var(--color-text-primary); font-size: var(--text-md); }
.confirm-copy p { margin: 0; color: var(--color-text-secondary); font-size: var(--text-sm); line-height: 1.8; }
.confirm-footer { display: flex; justify-content: flex-end; gap: 10px; }
</style>
