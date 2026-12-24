/* 悬赏任务接口：列表、详情、发布、我的任务 */
import request, { USE_MOCK, type ApiResult } from './request'
import { allTasks, type HelpTask } from '../mock/tasks'
import { categories } from '../mock/home'
import { taskMatchesLang } from '../utils/lang-tags'

export interface TaskQuery {
  keyword?: string
  category?: string
  community?: string
  urgency?: string
  status?: string
  /** 沟通语言关键词（包含任一，宽松匹配）；参数名避开请求层自动附加的界面语言 lang */
  langTag?: string
  page?: number
  pageSize?: number
}

export interface PageResult<T> {
  list: T[]
  total: number
  page?: number
  pageSize?: number
}

export async function fetchTasks(query: TaskQuery = {}): Promise<PageResult<HelpTask>> {
  if (USE_MOCK) {
    const key = (query.keyword ?? '').trim()
    const list = allTasks.filter((item) => {
      const matchKeyword = !key || item.title.includes(key) || item.description.includes(key)
      const matchCategory = !query.category || query.category === '全部' || item.category === query.category
      const matchCommunity = !query.community || query.community === '全部' || item.location.includes(query.community)
      const matchUrgency = !query.urgency || query.urgency === '全部' || item.urgency === query.urgency
      const matchLang = !query.langTag || taskMatchesLang(item.langTags, query.langTag)
      return matchKeyword && matchCommunity && matchCategory && matchUrgency && matchLang
    })
    return { list, total: list.length }
  }
  const params: Record<string, string | number> = {}
  Object.entries(query).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '' && value !== '全部') {
      params[key] = value as string | number
    }
  })
  const { data } = await request.get<ApiResult<PageResult<HelpTask>>>('/tasks', { params })
  return data.data
}

export async function fetchTaskDetail(id: string): Promise<HelpTask | undefined> {
  if (USE_MOCK) return allTasks.find((item) => item.id === id)
  const { data } = await request.get<ApiResult<HelpTask>>(`/tasks/${id}`)
  return data.data
}

export async function createTask(payload: Partial<HelpTask>): Promise<HelpTask> {
  if (USE_MOCK) {
    return { ...(payload as HelpTask), id: `DS${Date.now()}` }
  }
  const { data } = await request.post<ApiResult<HelpTask>>('/tasks', payload)
  return data.data
}

export async function fetchMyTasks(type: 'published' | 'accepted'): Promise<HelpTask[]> {
  if (USE_MOCK) return type === 'published' ? [] : allTasks.slice(0, 1)
  const { data } = await request.get<ApiResult<HelpTask[]>>('/tasks/my', { params: { type } })
  return data.data
}

export interface TaskCategory {
  id: number
  name: string
  icon?: string
  color?: string
  bg?: string
  count?: number
  description?: string
}

/** 任务分类来自数据库 sys_category，发布页的分类选项不再写死 */
export async function fetchCategories(): Promise<TaskCategory[]> {
  if (USE_MOCK) {
    return categories.map((item, index) => ({ id: index + 1, name: item.name, count: item.count }))
  }
  const { data } = await request.get<ApiResult<TaskCategory[]>>('/tasks/categories')
  return data.data
}
