import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import Login from '../views/auth/Login.vue'
import UserLayout from '../layouts/UserLayout.vue'
import AdminLayout from '../layouts/AdminLayout.vue'
import Home from '../views/user/Home.vue'
import TaskHall from '../views/user/TaskHall.vue'
import PublishTask from '../views/user/PublishTask.vue'
import Matching from '../views/user/Matching.vue'
import MyTasks from '../views/user/MyTasks.vue'
import Messages from '../views/user/Messages.vue'
import Profile from '../views/user/Profile.vue'
import ErrorPage from '../views/ErrorPage.vue'
import { useUserStore } from '../stores/user'
import { currentLocale, translate } from '../i18n'

/**
 * 路由 meta 使用 titleKey / groupKey（i18n key），不再存中文标题；
 * 语言切换时由 updateDocumentTitle 重新计算 document.title。
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: Login,
    meta: { titleKey: 'auth.pageTitle', public: true }
  },
  {
    // 视障人士专用视图：免登录发布悬赏，与登录页互不干扰
    path: '/accessible/publish',
    name: 'AccessiblePublish',
    component: () => import('../views/accessible/AccessiblePublish.vue'),
    meta: { titleKey: 'accessible.pageTitle', public: true }
  },
  {
    path: '/',
    component: UserLayout,
    redirect: '/home',
    children: [
      { path: 'home', name: 'Home', component: Home, meta: { titleKey: 'nav.home' } },
      { path: 'tasks', name: 'TaskHall', component: TaskHall, meta: { titleKey: 'nav.hall' } },
      { path: 'publish', name: 'PublishTask', component: PublishTask, meta: { titleKey: 'nav.publish' } },
      { path: 'matching', name: 'Matching', component: Matching, meta: { titleKey: 'nav.matching' } },
      { path: 'my-tasks', name: 'MyTasks', component: MyTasks, meta: { titleKey: 'nav.myTasks' } },
      { path: 'messages', name: 'Messages', component: Messages, meta: { titleKey: 'nav.messages' } },
      { path: 'profile', name: 'Profile', component: Profile, meta: { titleKey: 'nav.profile' } }
    ]
  },
  {
    path: '/admin',
    component: AdminLayout,
    redirect: '/admin/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'AdminDashboard',
        component: () => import('../admin/Dashboard.vue'),
        meta: { titleKey: 'admin.nav.dashboard', groupKey: 'admin.group.overview' }
      },
      {
        path: 'users',
        name: 'AdminUsers',
        component: () => import('../admin/UserManage.vue'),
        meta: { titleKey: 'admin.nav.users', groupKey: 'admin.group.operation' }
      },
      {
        path: 'tasks',
        name: 'AdminTasks',
        component: () => import('../admin/TaskManage.vue'),
        meta: { titleKey: 'admin.nav.tasks', groupKey: 'admin.group.operation' }
      },
      {
        path: 'orders',
        name: 'AdminOrders',
        component: () => import('../admin/OrderManage.vue'),
        meta: { titleKey: 'admin.nav.orders', groupKey: 'admin.group.operation' }
      },
      {
        path: 'matches',
        name: 'AdminMatches',
        component: () => import('../admin/MatchManage.vue'),
        meta: { titleKey: 'admin.nav.matches', groupKey: 'admin.group.operation' }
      },
      {
        path: 'reviews',
        name: 'AdminReviews',
        component: () => import('../admin/EvaluationManage.vue'),
        meta: { titleKey: 'admin.nav.reviews', groupKey: 'admin.group.operation' }
      },
      {
        path: 'settings',
        name: 'AdminSettings',
        component: () => import('../admin/Settings.vue'),
        meta: { titleKey: 'admin.nav.settings', groupKey: 'admin.group.config' }
      }
    ]
  },
  {
    path: '/403',
    name: 'Forbidden',
    component: ErrorPage,
    props: { code: 403 },
    meta: { titleKey: 'error.forbiddenTitle' }
  },
  {
    path: '/500',
    name: 'ServerError',
    component: ErrorPage,
    props: { code: 500 },
    meta: { titleKey: 'error.serverTitle' }
  },
  {
    // 未匹配的任意入口同样受登录守卫保护：未登录访问会先进入登录页
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: ErrorPage,
    props: { code: 404 },
    meta: { titleKey: 'error.notFoundTitle' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

/** 同步 document.title 与 meta description（路由跳转、语言切换都会调用） */
export function updateDocumentTitle(to: { meta?: Record<string, unknown> } = router.currentRoute.value) {
  const meta = (to.meta ?? {}) as { titleKey?: string }
  const page = meta.titleKey ? translate(meta.titleKey) : ''
  const app = translate('common.appName')
  const sep = currentLocale.value === 'en-US' ? ' · ' : ' - '
  document.title = page ? `${page}${sep}${app}` : translate('meta.title')
  const desc = document.querySelector('meta[name="description"]')
  if (desc) desc.setAttribute('content', translate('meta.description'))
}

/** 统一登录重定向：保留原目标页，登录后返回 */
function toLogin(to: { fullPath: string }) {
  const target = to.fullPath && to.fullPath !== '/login' ? to.fullPath : ''
  return target
    ? { path: '/login', query: { redirect: target } }
    : { path: '/login' }
}

router.beforeEach(async (to) => {
  const userStore = useUserStore()

  // 登录页：已登录用户按现有逻辑直接回首页（先向后端确认 token 仍有效，避免循环跳转）
  if (to.path === '/login') {
    if (userStore.isLoggedIn && (await userStore.ensureSessionValid())) {
      return '/home'
    }
    return true
  }

  // 公共路由：登录页与视障免登录发布视图
  if (to.meta.public) return true

  // 其余所有入口（业务页、管理端、错误页、未匹配路径）均要求有效登录态
  if (!userStore.isLoggedIn) {
    // 清理只有 account 没有 token 等残缺登录记录，避免残留脏数据
    userStore.clearLocalSession()
    return toLogin(to)
  }
  const valid = await userStore.ensureSessionValid()
  if (!valid) {
    return toLogin(to)
  }
  return true
})

router.afterEach((to) => {
  updateDocumentTitle(to)
})

export default router
