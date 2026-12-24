<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Service, Top, Lock, ChatDotRound, ArrowRight } from '@element-plus/icons-vue'
import { useSupportStore } from '../../stores/support'

/**
 * 「我的消息」页顶部的固定平台客服入口：
 * - 会话列表置顶、独立于分类筛选与搜索，没有删除入口；
 * - 暖色票根便签样式（陶土红 + 芥末黄 + 深棕描边 + 硬偏移阴影）；
 * - 整卡是一个原生 button，可点击、可键盘 Enter/Space 打开客服面板。
 */
const { t } = useI18n()
const store = useSupportStore()

const preview = computed(() => store.lastMessagePreview || t('support.entryEmptyPreview'))
const aria = computed(() => t('support.entryAria', { preview: preview.value }))

function open() {
  store.openPanel()
}
</script>

<template>
  <div class="support-pin">
    <div class="support-pin-label" aria-hidden="true">
      <el-icon><Top /></el-icon>
      {{ t('support.entryPinned') }}
    </div>
    <button
      type="button"
      class="support-entry"
      :aria-label="aria"
      :aria-expanded="store.open"
      :aria-controls="'support-panel-root'"
      @click="open"
    >
      <span class="se-avatar" aria-hidden="true">
        <el-icon><Service /></el-icon>
      </span>
      <span class="se-info">
        <span class="se-top">
          <strong>{{ t('support.entryTitle') }}</strong>
          <span class="se-badge">{{ t('support.entryBadge') }}</span>
          <span class="se-lock" aria-hidden="true"><el-icon><Lock /></el-icon></span>
        </span>
        <span class="se-sub">{{ t('support.entrySubtitle') }}</span>
        <span class="se-preview">
          <el-icon aria-hidden="true"><ChatDotRound /></el-icon>
          <span class="se-preview-text">{{ preview }}</span>
        </span>
      </span>
      <span class="se-go" aria-hidden="true">
        <el-icon><ArrowRight /></el-icon>
      </span>
    </button>
  </div>
</template>

<style scoped lang="scss">
.support-pin {
  position: relative;
  padding: 14px 12px 10px;
  border-bottom: 1px dashed #d8c39e;
  background:
    repeating-linear-gradient(45deg, rgba(232, 168, 56, 0.12) 0 6px, transparent 6px 12px),
    linear-gradient(180deg, #fdf3df, #fbf4e6);
}
.support-pin-label {
  position: absolute;
  top: 4px;
  left: 16px;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 1px 8px;
  border: 1px solid #8a3b22;
  border-radius: 6px 8px 5px 7px / 7px 5px 8px 6px;
  color: #8a3b22;
  background: #fbe1cc;
  font-size: 10px;
  font-weight: 800;
  letter-spacing: 0.02em;
  transform: rotate(-1.5deg);
  pointer-events: none;
  z-index: 1;
}
.support-entry {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 14px 10px 10px;
  border: 1.5px solid #2a1b12;
  border-radius: 12px 14px 12px 10px / 10px 12px 14px 12px;
  color: inherit;
  background: linear-gradient(170deg, #fffdf7, #fdf0dc);
  box-shadow: var(--shadow-sticker-sm);
  text-align: left;
  cursor: pointer;
  transition: transform var(--transition-fast), box-shadow var(--transition-fast), background var(--transition-fast);
}
.support-entry:hover {
  transform: translate(-1px, -1px);
  box-shadow: 4px 4px 0 #2a1b12;
  background: linear-gradient(170deg, #fffdf7, #fbe6c6);
}
.support-entry:active {
  transform: translate(1px, 1px);
  box-shadow: 1.5px 1.5px 0 #2a1b12;
}
.support-entry:focus-visible {
  outline: 3px solid #8a3b22;
  outline-offset: 2px;
}
.se-avatar {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border: 1.5px solid #2a1b12;
  border-radius: 50%;
  color: #fff8ec;
  background: var(--color-primary);
  box-shadow: 2px 2px 0 rgba(42, 27, 18, 0.3);
  font-size: 19px;
}
.se-info {
  display: grid;
  gap: 3px;
  min-width: 0;
  flex: 1;
}
.se-top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
  min-width: 0;
}
.se-top strong {
  color: #2a1b12;
  font-family: var(--font-slogan);
  font-size: var(--text-base);
  font-weight: 900;
}
.se-badge {
  padding: 0 6px;
  border: 1.2px solid #6b4a18;
  border-radius: 6px 8px 5px 7px / 7px 5px 8px 6px;
  color: #6f4a12;
  background: #f6e3ad;
  box-shadow: 1.5px 1.5px 0 rgba(42, 27, 18, 0.16);
  font-family: var(--font-stamp);
  font-size: 10px;
  font-weight: 800;
  line-height: 1.5;
  white-space: nowrap;
}
.se-lock {
  display: inline-flex;
  color: #8a3b22;
  font-size: 11px;
}
.se-sub {
  color: var(--color-text-muted);
  font-size: 11px;
  line-height: 1.45;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.se-preview {
  display: flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
  color: #8a3b22;
  font-size: 11px;
  font-weight: 700;
}
.se-preview-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.se-go {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: 1.2px solid #6b4a18;
  border-radius: 50%;
  color: #8a3b22;
  background: #fffdf7;
  font-size: 12px;
}
@media (max-width: 768px) {
  .support-pin { padding: 14px 8px 10px; }
  .support-entry { min-height: 56px; padding: 14px 10px 10px; gap: 8px; }
  .se-info { min-width: 0; }
  .se-sub, .se-preview { min-width: 0; }
  .se-go { display: none; }
}
@media (prefers-reduced-motion: reduce) {
  .support-entry { transition: none; }
  .support-pin-label { transform: none; }
}
</style>