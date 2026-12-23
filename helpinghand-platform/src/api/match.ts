/* 智能匹配接口 */
import request, { type ApiResult } from './request'

export interface MatchCandidate {
  id: string
  name: string
  avatar: string
  category: string
  skills: string[]
  distance: string
  distanceKm: number
  rating: number
  helpedCount: number
  responseTime: string
  intro: string
  score: number
  skillScore: number
  creditScore: number
  distanceScore: number
  reasons: string[]
}

export interface MatchResult {
  recordId: string
  taskId: string
  taskTitle: string
  maxDistance: number
  bestScore: number
  averageScore: number
  candidates: MatchCandidate[]
}

export async function runMatch(taskId: string, maxDistance = 3): Promise<MatchResult> {
  const { data } = await request.post<ApiResult<MatchResult>>('/match/run', { taskId, maxDistance })
  return data.data
}

export async function fetchMatchRecords(): Promise<unknown[]> {
  const { data } = await request.get<ApiResult<unknown[]>>('/match/records')
  return data.data
}
