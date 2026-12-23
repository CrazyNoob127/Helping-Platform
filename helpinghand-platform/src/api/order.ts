/* 订单接口：接单、开始、提交完成、确认完成、取消 */
import request, { type ApiResult } from './request'

export interface TaskOrder {
  id: string
  taskId: string
  taskTitle: string
  clientId: string
  client: string
  helperId: string
  helper: string
  amount: number
  status: '待处理' | '进行中' | '已完成' | '已取消'
  createdAt: string
  finishedAt: string
}

export async function acceptTask(taskId: string, helperId?: string): Promise<TaskOrder> {
  const { data } = await request.post<ApiResult<TaskOrder>>('/order/accept', { taskId, helperId })
  return data.data
}

export async function startOrder(id: string): Promise<TaskOrder> {
  const { data } = await request.post<ApiResult<TaskOrder>>(`/order/${id}/start`)
  return data.data
}

export async function submitOrder(id: string): Promise<TaskOrder> {
  const { data } = await request.post<ApiResult<TaskOrder>>(`/order/${id}/submit`)
  return data.data
}

export async function confirmOrder(id: string): Promise<TaskOrder> {
  const { data } = await request.post<ApiResult<TaskOrder>>(`/order/${id}/confirm`)
  return data.data
}

export async function cancelOrder(id: string): Promise<TaskOrder> {
  const { data } = await request.post<ApiResult<TaskOrder>>(`/order/${id}/cancel`)
  return data.data
}

export async function submitOrderByTask(taskId: string): Promise<TaskOrder> {
  const { data } = await request.post<ApiResult<TaskOrder>>(`/order/task/${taskId}/submit`)
  return data.data
}

export async function cancelOrderByTask(taskId: string): Promise<TaskOrder> {
  const { data } = await request.post<ApiResult<TaskOrder>>(`/order/task/${taskId}/cancel`)
  return data.data
}

export async function fetchOrders(): Promise<TaskOrder[]> {
  const { data } = await request.get<ApiResult<TaskOrder[]>>('/order/list')
  return data.data
}

export async function fetchMyOrders(role: 'client' | 'helper' = 'helper'): Promise<TaskOrder[]> {
  const { data } = await request.get<ApiResult<TaskOrder[]>>('/order/my', { params: { role } })
  return data.data
}
