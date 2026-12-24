<script setup lang="ts">
import { computed } from 'vue'
import { WarningFilled } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'

const props = withDefaults(defineProps<{
  modelValue: boolean
  title?: string
  message?: string
  confirmText?: string
  cancelText?: string
  type?: 'warning' | 'danger' | 'info'
  loading?: boolean
}>(), {
  title: '',
  message: '',
  confirmText: '',
  cancelText: '',
  type: 'warning',
  loading: false
})

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  confirm: []
  cancel: []
}>()

const { t } = useI18n()

const dialogTitle = computed(() => props.title || t('common.confirmTitle'))
const confirmLabel = computed(() => props.confirmText || t('common.ok'))
const cancelLabel = computed(() => props.cancelText || t('common.cancel'))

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
    :title="dialogTitle"
    :show-close="false"
    @update:model-value="(value: boolean) => emit('update:modelValue', value)"
  >
    <div class="confirm-body">
      <span class="confirm-icon" :class="`is-${type}`" aria-hidden="true">
        <el-icon :size="22"><WarningFilled /></el-icon>
      </span>
      <div class="confirm-copy">
        <h3>{{ dialogTitle }}</h3>
        <p v-if="message">{{ message }}</p>
        <slot />
        <p class="sr-only" role="status" aria-live="polite">{{ loading ? t('common.processing') : '' }}</p>
      </div>
    </div>
    <template #footer>
      <div class="confirm-footer">
        <el-button :aria-label="`${cancelLabel} - ${dialogTitle}`" @click="handleCancel">{{ cancelLabel }}</el-button>
        <el-button
          :type="type === 'info' ? 'primary' : (type === 'danger' ? 'danger' : 'primary')"
          :loading="loading"
          :aria-busy="loading"
          :aria-label="`${confirmLabel} - ${dialogTitle}`"
          @click="handleConfirm"
        >{{ confirmLabel }}</el-button>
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
