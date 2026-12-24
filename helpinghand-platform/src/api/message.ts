/* 消息接口：会话、未读数、已读、发送 */
import request, { type ApiResult } from './request'

export type ConversationType = 'task' | 'system'

export interface ChatMessage {
  id: string
  from: 'me' | 'other'
  text: string
  time: string
}

export interface Conversation {
  id: string
  name: string
  avatar: string
  type: ConversationType
  taskTitle: string
  unread: number
  updatedAt: string
  messages: ChatMessage[]
}

export async function fetchConversations(type?: string): Promise<Conversation[]> {
  const { data } = await request.get<ApiResult<Conversation[]>>('/message/conversations', {
    params: type && type !== 'all' ? { type } : {}
  })
  return data.data
}

export async function fetchUnreadCount(): Promise<{ total: number; task: number; system: number }> {
  const { data } = await request.get<ApiResult<{ total: number; task: number; system: number }>>(
    '/message/unread-count'
  )
  return data.data
}

export async function markConversationRead(id: string): Promise<void> {
  await request.put(`/message/${id}/read`)
}

export async function markAllRead(): Promise<void> {
  await request.put('/message/read-all')
}

/** 删除会话（仅删除当前登录用户自己的会话记录） */
export async function deleteConversation(id: string): Promise<void> {
  await request.delete(`/message/conversations/${encodeURIComponent(id)}`)
}

export async function sendMessage(conversationId: string, content: string): Promise<ChatMessage> {
  const { data } = await request.post<ApiResult<ChatMessage>>('/message/send', { conversationId, content })
  return data.data
}
