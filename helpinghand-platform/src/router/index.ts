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
import { useUserStore } from '../stores/user'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: Login,
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    component: UserLayout,
    redirect: '/home',
    children: [
      { path: 'home', name: 'Home', component: Home, meta: { title: '首页' } },
      { path: 'tasks', name: 'TaskHall', component: TaskHall, meta: { title: '悬赏大厅' } },
      { path: 'publish', name: 'PublishTask', component: PublishTask, meta: { title: '发布悬赏' } },
      { path: 'matching', name: 'Matching', component: Matching, meta: { title: '智能匹配' } },
      { path: 'my-tasks', name: 'MyTasks', component: MyTasks, meta: { title: '我的任务' } },
      { path: 'messages', name: 'Messages', component: Messages, meta: { title: '消息中心' } },
      { path: 'profile', name: 'Profile', component: Profile, meta: { title: '个人中心' } }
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
        meta: { title: '数据驾驶舱', group: '数据驾驶舱' }
      },
      {
        path: 'users',
        name: 'AdminUsers',
        component: () => import('../admin/UserManage.vue'),
        meta: { title: '用户管理', group: '运营管理' }
      },
      {
        path: 'tasks',
        name: 'AdminTasks',
        component: () => import('../admin/TaskManage.vue'),
        meta: { title: '悬赏管理', group: '运营管理' }
      },
      {
        path: 'orders',
        name: 'AdminOrders',
        component: () => import('../admin/OrderManage.vue'),
        meta: { title: '订单管理', group: '运营管理' }
      },
      {
        path: 'matches',
        name: 'AdminMatches',
        component: () => import('../admin/MatchManage.vue'),
        meta: { title: '智能匹配管理', group: '运营管理' }
      },
      {
        path: 'reviews',
        name: 'AdminReviews',
        component: () => import('../admin/EvaluationManage.vue'),
        meta: { title: '评价管理', group: '运营管理' }
      },
      {
        path: 'settings',
        name: 'AdminSettings',
        component: () => import('../admin/Settings.vue'),
        meta: { title: '系统设置', group: '系统配置' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    redirect: '/home'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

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
  const title = typeof to.meta.title === 'string' ? to.meta.title : ''
  document.title = title ? `${title} - 搭把手互帮互助平台` : '搭把手 - 有急难，身边帮'
})

export default router
