/* 评价接口 */
import request, { type ApiResult } from './request'

export interface Evaluation {
  id: string
  taskId: string
  taskTitle: string
  reviewerId: string
  reviewer: string
  revieweeId: string
  reviewee: string
  rating: number
  content: string
  date: string
}

export interface EvaluationPayload {
  taskId?: string
  taskTitle?: string
  reviewerId?: string
  revieweeId: string
  rating: number
  content: string
}

export async function submitEvaluation(payload: EvaluationPayload): Promise<Evaluation> {
  const { data } = await request.post<ApiResult<Evaluation>>('/evaluation', payload)
  return data.data
}

export async function fetchEvaluations(revieweeId?: string): Promise<Evaluation[]> {
  const { data } = await request.get<ApiResult<Evaluation[]>>('/evaluation/list', {
    params: revieweeId ? { revieweeId } : {}
  })
  return data.data
}
