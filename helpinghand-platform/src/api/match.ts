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
  /** 候选伙伴登记的沟通语言标签（用户原文） */
  langTags?: string[]
  /** 是否命中本次语言条件 */
  langMatched?: boolean
  /** 语言匹配说明（后端按请求语言返回） */
  langMatchNote?: string
}

export interface MatchResult {
  recordId: string
  taskId: string
  taskTitle: string
  maxDistance: number
  bestScore: number
  averageScore: number
  candidates: MatchCandidate[]
  /** 本次匹配实际使用的语言条件（请求值优先，其次任务要求；空数组表示不限） */
  langTags?: string[]
  /** 语言条件的匹配说明（后端按请求语言返回） */
  langMatchNote?: string
  /** 命中语言条件的候选人数 */
  langMatchedCount?: number
}

/**
 * 执行智能匹配。
 * 接口路径与既有参数（taskId、maxDistance）保持不变，仅追加可选的沟通语言条件 langTags。
 */
export async function runMatch(taskId: string, maxDistance = 3, langTags: string[] = []): Promise<MatchResult> {
  const { data } = await request.post<ApiResult<MatchResult>>('/match/run', { taskId, maxDistance, langTags })
  return data.data
}

export async function fetchMatchRecords(): Promise<unknown[]> {
  const { data } = await request.get<ApiResult<unknown[]>>('/match/records')
  return data.data
}