<script setup lang="ts">
import { watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElConfigProvider } from 'element-plus'
import { currentLocale, elementLocale } from '@/i18n'
import { updateDocumentTitle } from '@/router'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

// 语言切换后：document.title / meta description 立即跟随，无需刷新
watch(currentLocale, () => updateDocumentTitle(route))

// 登录态兜底：任何途径导致 isLoggedIn 变为 false（退出登录、会话失效等）时，若当前在受保护页面则立即回到登录页
watch(
  () => userStore.isLoggedIn,
  (loggedIn) => {
    if (loggedIn) return
    if (route.meta.public === true || route.path === '/login') return
    router.replace('/login')
  }
)
</script>

<template>
  <el-config-provider :locale="elementLocale">
    <router-view />
  </el-config-provider>
</template>
