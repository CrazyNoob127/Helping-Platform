/* 用户接口：列表、详情、修改、技能标签 */
import request, { USE_MOCK, type ApiResult } from './request'
import { adminUsers, type AdminUser } from '../mock/admin'

export interface UserQuery {
  keyword?: string
  role?: string
  status?: string
}

export async function fetchUsers(query: UserQuery = {}): Promise<AdminUser[]> {
  if (USE_MOCK) return adminUsers
  const { data } = await request.get<ApiResult<AdminUser[]>>('/user/list', { params: query })
  return data.data
}

export async function fetchUser(id: string): Promise<AdminUser> {
  const { data } = await request.get<ApiResult<AdminUser>>(`/user/${id}`)
  return data.data
}

export async function fetchCurrentUser(): Promise<AdminUser> {
  const { data } = await request.get<ApiResult<AdminUser>>('/user/me')
  return data.data
}

export async function updateUser(
  id: string,
  payload: Partial<AdminUser> & { intro?: string }
): Promise<AdminUser> {
  const { data } = await request.put<ApiResult<AdminUser>>(`/user/${id}`, payload)
  return data.data
}

export async function fetchUserSkills(id: string): Promise<string[]> {
  const { data } = await request.get<ApiResult<string[]>>(`/user/${id}/skills`)
  return data.data
}

export async function fetchAllSkills(): Promise<string[]> {
  const { data } = await request.get<ApiResult<string[]>>('/user/skills/all')
  return data.data
}
