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
    meta: { public: true, titleKey: 'error.forbiddenTitle' }
  },
  {
    path: '/500',
    name: 'ServerError',
    component: ErrorPage,
    props: { code: 500 },
    meta: { public: true, titleKey: 'error.serverTitle' }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: ErrorPage,
    props: { code: 404 },
    meta: { public: true, titleKey: 'error.notFoundTitle' }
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

router.beforeEach((to) => {
  const userStore = useUserStore()

  if (!to.meta.public && !userStore.isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  if (to.path === '/login' && userStore.isLoggedIn) {
    return '/home'
  }
})

router.afterEach((to) => {
  updateDocumentTitle(to)
})

export default router
