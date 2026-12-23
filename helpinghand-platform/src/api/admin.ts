/* 管理端接口占位：驾驶舱 / 用户 / 订单 / 匹配 / 评价，联调时替换为真实接口 */
import request, { USE_MOCK, type ApiResult } from './request'
import {
  dashboardStats, adminUsers, adminTasks, adminOrders, adminMatches, adminEvaluations,
  type AdminUser, type AdminOrder, type AdminMatchRecord, type AdminEvaluation, type AdminTask
} from '../mock/admin'

export interface DashboardData {
  stats: (typeof dashboardStats[number] & { hint?: string })[]
  trend?: { days: string[]; published: number[]; completed: number[] }
  categoryStats?: { name: string; value: number }[]
  completionStats?: { labels: string[]; values: number[] }
  latestTasks?: { id: string; title: string; publisher: string; category: string; reward: number; status: string; time: string }[]
  orderStats?: { name: string; value: number }[]
  amount?: { total: string; average: string; pending: string; today: string; orders: number }
  summary?: {
    userCount: number
    taskCount: number
    recruitingCount: number
    doingCount: number
    completedCount: number
    orderCount: number
    completionRate: string
    todayTaskCount: number
  }
}

export async function fetchDashboard(): Promise<DashboardData> {
  if (USE_MOCK) return { stats: dashboardStats }
  const { data } = await request.get<ApiResult<DashboardData>>('/admin/dashboard')
  return data.data
}

export async function fetchUsers(): Promise<AdminUser[]> {
  if (USE_MOCK) return adminUsers
  const { data } = await request.get<ApiResult<AdminUser[]>>('/admin/users')
  return data.data
}

export async function updateUserStatus(id: string, status: AdminUser['status']): Promise<void> {
  if (USE_MOCK) return
  await request.patch(`/admin/users/${id}/status`, { status })
}

export async function fetchAdminTasks(): Promise<AdminTask[]> {
  if (USE_MOCK) return adminTasks
  const { data } = await request.get<ApiResult<AdminTask[]>>('/admin/tasks')
  return data.data
}

export async function updateTaskStatus(id: string, status: string): Promise<void> {
  if (USE_MOCK) return
  await request.patch(`/admin/tasks/${id}/status`, { status })
}

export async function fetchOrders(): Promise<AdminOrder[]> {  if (USE_MOCK) return adminOrders
  const { data } = await request.get<ApiResult<AdminOrder[]>>('/admin/orders')
  return data.data
}

export async function fetchMatches(): Promise<AdminMatchRecord[]> {
  if (USE_MOCK) return adminMatches
  const { data } = await request.get<ApiResult<AdminMatchRecord[]>>('/admin/matches')
  return data.data
}

export async function fetchEvaluations(): Promise<AdminEvaluation[]> {
  if (USE_MOCK) return adminEvaluations
  const { data } = await request.get<ApiResult<AdminEvaluation[]>>('/admin/evaluations')
  return data.data
}

/** 管理端核验评价，verified 置 1 并落库 */
export async function verifyEvaluation(id: string): Promise<AdminEvaluation> {
  const { data } = await request.patch<ApiResult<AdminEvaluation>>(`/admin/evaluations/${id}/verify`)
  return data.data
}

/* ===== 系统设置：读写 sys_config，保存后匹配算法立即按新权重运行 ===== */
export type PlatformConfig = Record<string, string>

export async function fetchConfig(): Promise<PlatformConfig> {
  if (USE_MOCK) return {}
  const { data } = await request.get<ApiResult<PlatformConfig>>('/admin/config')
  return data.data
}

export async function saveConfig(payload: PlatformConfig): Promise<PlatformConfig> {
  const { data } = await request.put<ApiResult<PlatformConfig>>('/admin/config', payload)
  return data.data
}

export async function changeAdminPassword(oldPassword: string, newPassword: string): Promise<void> {
  await request.post('/admin/password', { oldPassword, newPassword })
}

export async function notifyUser(id: string, content: string): Promise<void> {
  await request.post(`/admin/users/${id}/notify`, { content })
}
