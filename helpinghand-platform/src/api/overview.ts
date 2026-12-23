/* 公开概览接口：登录页与首页的数字、最新动态、平台公告，全部来自数据库实时统计 */
import request, { USE_MOCK, type ApiResult } from './request'
import type { DashboardData } from './admin'
import { communityActivities, announcements } from '../mock/home'

export interface OverviewActivity {
  name: string
  avatar: string
  action: string
  task: string
  time: string
}

export interface OverviewAnnouncement {
  tag: string
  title: string
  summary: string
  date: string
}

export interface OverviewData {
  summary: DashboardData['summary'] | null
  avgResponseMinutes: number | null
  nearestDistanceKm: number | null
  activities: OverviewActivity[]
  announcements: OverviewAnnouncement[]
}

export async function fetchOverview(): Promise<OverviewData> {
  if (USE_MOCK) {
    return {
      summary: null,
      avgResponseMinutes: null,
      nearestDistanceKm: null,
      activities: communityActivities,
      announcements
    }
  }
  const { data } = await request.get<ApiResult<OverviewData>>('/overview')
  return data.data
}
