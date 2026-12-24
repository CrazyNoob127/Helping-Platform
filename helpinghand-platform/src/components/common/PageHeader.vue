<script setup lang="ts">
import { ArrowLeft } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'

interface Crumb {
  label: string
  to?: string
}

withDefaults(defineProps<{
  title: string
  description?: string
  breadcrumb?: Crumb[]
  back?: string
}>(), {
  description: '',
  breadcrumb: () => [],
  back: ''
})

const router = useRouter()
const { t } = useI18n()
</script>

<template>
  <header class="page-header">
    <div class="header-main">
      <el-button
        v-if="back"
        text
        class="back-button"
        :aria-label="t('common.backToPrev')"
        @click="router.push(back)"
      >
        <el-icon aria-hidden="true"><ArrowLeft /></el-icon>
      </el-button>

      <div class="title-block">
        <nav v-if="breadcrumb.length" class="breadcrumb" :aria-label="t('common.breadcrumb')">
          <ol class="breadcrumb-list">
            <li v-for="(item, index) in breadcrumb" :key="item.label">
              <router-link v-if="item.to" :to="item.to">{{ item.label }}</router-link>
              <span v-else aria-current="page">{{ item.label }}</span>
              <i v-if="index < breadcrumb.length - 1" aria-hidden="true">/</i>
            </li>
          </ol>
        </nav>
        <h1>{{ title }}</h1>
        <p v-if="description">{{ description }}</p>
      </div>
    </div>

    <div v-if="$slots.actions" class="header-actions">
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped lang="scss">
.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-5);
  padding: 2px 0 2px;
}
.header-main { display: flex; align-items: flex-start; gap: 10px; }
.back-button { margin-top: 2px; color: var(--color-text-secondary); }
.breadcrumb {
  margin-bottom: 8px;
  color: var(--color-text-muted);
  font-size: var(--text-xs);
}
.breadcrumb-list {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.breadcrumb-list li { display: inline-flex; align-items: center; gap: 6px; }
.breadcrumb a { color: var(--color-text-muted); }
.breadcrumb a:hover { color: var(--color-primary-dark); text-decoration: underline; }
.breadcrumb i { font-style: normal; color: #8a6a45; }
h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-family: var(--font-slogan);
  font-size: var(--text-2xl);
  font-weight: 900;
  letter-spacing: 1px;
}
p {
  margin: 8px 0 0;
  max-width: 720px;
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
  line-height: 1.7;
}
.header-actions { display: flex; flex-shrink: 0; align-items: center; gap: 10px; }

@media (max-width: 900px) {
  .page-header { flex-direction: column; align-items: flex-start; }
  .header-actions { width: 100%; flex-wrap: wrap; }
}
</style>
