/* 首页「一键智能匹配」结果同步到 /matching 页面的临时会话存储 */
import type { MatchResult } from '../api/match'

export interface HomeMatchSnapshot {
  taskId: string
  maxDistance: number
  langTags: string[]
  result: MatchResult | null
  costMs: number | null
  createdAt: number
}

const STORAGE_KEY = 'dashou-home-match'
/** 首页结果只用于紧接着的「查看匹配结果」跳转，超过 5 分钟视为过期 */
const MAX_AGE_MS = 5 * 60 * 1000

let memorySnapshot: HomeMatchSnapshot | null = null

function isValid(value: unknown): value is HomeMatchSnapshot {
  if (!value || typeof value !== 'object') return false
  const item = value as Partial<HomeMatchSnapshot>
  return typeof item.taskId === 'string' &&
    typeof item.createdAt === 'number' &&
    Array.isArray(item.langTags)
}

export function saveHomeMatchSnapshot(snapshot: HomeMatchSnapshot) {
  memorySnapshot = snapshot
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(snapshot))
  } catch {
    // 隐私模式或存储不可用时仅保留内存态
  }
}

export function readHomeMatchSnapshot(): HomeMatchSnapshot | null {
  let snapshot = memorySnapshot
  if (!snapshot) {
    try {
      const raw = sessionStorage.getItem(STORAGE_KEY)
      if (raw) {
        const parsed: unknown = JSON.parse(raw)
        if (isValid(parsed)) snapshot = parsed
      }
    } catch {
      snapshot = null
    }
  }
  if (!snapshot) return null
  if (Date.now() - snapshot.createdAt > MAX_AGE_MS) {
    clearHomeMatchSnapshot()
    return null
  }
  return {
    ...snapshot,
    langTags: [...snapshot.langTags],
    result: snapshot.result
  }
}

export function clearHomeMatchSnapshot() {
  memorySnapshot = null
  try {
    sessionStorage.removeItem(STORAGE_KEY)
  } catch {
    // 忽略存储不可用
  }
}