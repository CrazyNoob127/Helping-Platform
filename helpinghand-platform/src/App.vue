<script setup lang="ts">
import { watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElConfigProvider } from 'element-plus'
import { currentLocale, elementLocale } from '@/i18n'
import { updateDocumentTitle } from '@/router'

const route = useRoute()

// 语言切换后：document.title / meta description 立即跟随，无需刷新
watch(currentLocale, () => updateDocumentTitle(route))
</script>

<template>
  <el-config-provider :locale="elementLocale">
    <router-view />
  </el-config-provider>
</template>
