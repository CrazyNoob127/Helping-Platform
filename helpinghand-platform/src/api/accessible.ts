/* 视障人士免登录发布接口：对接 Spring Boot /api/accessible（无需登录，凭匿名凭证查询） */
import request, { USE_MOCK, type ApiBusinessError, type ApiResult } from './request'

export type AccessibleUrgency = '普通' | '紧急'

export interface AccessiblePublishPayload {
  title: string
  description: string
  location: string
  urgency: AccessibleUrgency
  langTags: string[]
  contact?: string
}

export interface AccessiblePublishResult {
  taskId: string
  title: string
  status: string
  credential: string
  pollIntervalMs: number
  notice: string
}

export interface AccessibleStatus {
  taskId: string
  title: string
  status: string
  accepted: boolean
  helperName: string
  acceptedAt: string
  urgency: string
  contact: string
  pollIntervalMs: number
}

const DEFAULT_POLL_MS = 3000
const MOCK_STORAGE_KEY = 'dashou-accessible-mock'

interface MockRecord extends AccessibleStatus {
  credential: string
}

function readMockRecords(): Record<string, MockRecord> {
  try {
    const raw = sessionStorage.getItem(MOCK_STORAGE_KEY)
    const parsed = raw ? (JSON.parse(raw) as Record<string, MockRecord>) : {}
    return parsed && typeof parsed === 'object' ? parsed : {}
  } catch {
    return {}
  }
}

function writeMockRecords(records: Record<string, MockRecord>) {
  try {
    sessionStorage.setItem(MOCK_STORAGE_KEY, JSON.stringify(records))
  } catch {
    // sessionStorage 不可用时仅本次内存态可用
  }
}

function makeError(messageKey: string): ApiBusinessError {
  const error = new Error(messageKey) as ApiBusinessError
  error.messageKey = messageKey
  error.apiCode = 400
  return error
}

/** 免登录发布悬赏：成功后返回任务编号 + 仅显示一次的匿名凭证 */
export async function publishAccessibleTask(payload: AccessiblePublishPayload): Promise<AccessiblePublishResult> {
  if (USE_MOCK) {
    await new Promise((resolve) => window.setTimeout(resolve, 450))
    const taskId = `DS${Date.now()}`
    const credential = `mock-${Math.random().toString(36).slice(2)}${Date.now().toString(36)}`
    const record: MockRecord = {
      taskId,
      title: payload.title,
      status: '招募中',
      accepted: false,
      helperName: '',
      acceptedAt: '',
      urgency: payload.urgency,
      contact: payload.contact ?? '',
      pollIntervalMs: DEFAULT_POLL_MS,
      credential
    }
    const records = readMockRecords()
    records[taskId] = record
    writeMockRecords(records)
    return {
      taskId,
      title: payload.title,
      status: '招募中',
      credential,
      pollIntervalMs: DEFAULT_POLL_MS,
      notice: '匿名凭证只显示这一次，请勿关闭页面；联系方式不会出现在公开任务列表中。'
    }
  }
  const { data } = await request.post<ApiResult<AccessiblePublishResult>>('/accessible/tasks', payload, {
    silent: true,
    timeout: 15000
  })
  return data.data
}

/** 凭匿名凭证查询悬赏状态（是否被接取、当前状态、帮助者） */
export async function fetchAccessibleTaskStatus(taskId: string, credential: string): Promise<AccessibleStatus> {
  if (USE_MOCK) {
    await new Promise((resolve) => window.setTimeout(resolve, 120))
    const record = readMockRecords()[taskId]
    if (!record || record.credential !== credential) {
      throw makeError('accessible.invalidCredential')
    }
    return {
      taskId: record.taskId,
      title: record.title,
      status: record.status,
      accepted: record.accepted,
      helperName: record.helperName,
      acceptedAt: record.acceptedAt,
      urgency: record.urgency,
      contact: record.contact,
      pollIntervalMs: record.pollIntervalMs || DEFAULT_POLL_MS
    }
  }
  const { data } = await request.get<ApiResult<AccessibleStatus>>(`/accessible/tasks/${encodeURIComponent(taskId)}`, {
    headers: { 'X-Anonymous-Credential': credential },
    silent: true,
    timeout: 8000
  })
  return data.data
}

/** 仅 mock 模式可用：模拟邻居接取，方便本地验证提示音 / 震动 / 播报 */
export async function mockAcceptAccessibleTask(taskId: string, credential: string, helperName = '林同学'): Promise<AccessibleStatus> {
  const records = readMockRecords()
  const record = records[taskId]
  if (!record || record.credential !== credential) {
    throw makeError('accessible.invalidCredential')
  }
  record.accepted = true
  record.status = '进行中'
  record.helperName = helperName
  record.acceptedAt = new Date().toLocaleString('zh-CN', { hour12: false })
  writeMockRecords(records)
  return fetchAccessibleTaskStatus(taskId, credential)
}