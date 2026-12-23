export interface ChatMessage {
  id: string
  from: 'me' | 'other'
  text: string
  time: string
}

export type ConversationType = 'task' | 'system'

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

export const conversations: Conversation[] = [
  {
    id: 'C001',
    name: '陈女士',
    avatar: '陈',
    type: 'task',
    taskTitle: '帮忙代取快递，物品较多',
    unread: 2,
    updatedAt: '10:42',
    messages: [
      { id: 'M1', from: 'other', text: '你好，我的快递在 3 号楼旁边的驿站，方便的话今天下午帮忙取一下。', time: '10:21' },
      { id: 'M2', from: 'me', text: '可以的，我 15:00 左右经过，三个包裹都能一起拿吗？', time: '10:26' },
      { id: 'M3', from: 'other', text: '可以的，其中有一个比较重，麻烦你了。', time: '10:31' },
      { id: 'M4', from: 'other', text: '取件码我一会儿发给你，谢谢你！', time: '10:42' }
    ]
  },
  {
    id: 'C002',
    name: '周先生',
    avatar: '周',
    type: 'task',
    taskTitle: '需要一位伙伴协助搬运书籍',
    unread: 1,
    updatedAt: '昨天',
    messages: [
      { id: 'M1', from: 'other', text: '两箱书，六楼没有电梯，麻烦你了。', time: '昨天 18:02' },
      { id: 'M2', from: 'me', text: '没问题，我六点下班后过去，大概六点半到。', time: '昨天 18:10' },
      { id: 'M3', from: 'other', text: '好的，到时候我下楼接你。', time: '昨天 18:12' }
    ]
  },
  {
    id: 'C003',
    name: '林一舟',
    avatar: '林',
    type: 'task',
    taskTitle: '电脑开机蓝屏，需要帮忙排查',
    unread: 0,
    updatedAt: '12-19',
    messages: [
      { id: 'M1', from: 'other', text: '远程看下可以吗？我这边可以共享屏幕。', time: '12-19 15:20' },
      { id: 'M2', from: 'me', text: '可以的，你先把最近的更新记录截图发我。', time: '12-19 15:26' },
      { id: 'M3', from: 'other', text: '已经发你了，麻烦了！', time: '12-19 15:31' }
    ]
  },
  {
    id: 'C004',
    name: '平台小助手',
    avatar: '搭',
    type: 'system',
    taskTitle: '系统通知',
    unread: 1,
    updatedAt: '12-19',
    messages: [
      { id: 'M1', from: 'other', text: '你已完成 1 个互助任务，获得一次「五星伙伴」评价，继续保持。', time: '12-19 20:00' },
      { id: 'M2', from: 'other', text: '提示：线下见面请优先选择公共场所，注意个人与财产安全。', time: '12-19 20:01' }
    ]
  },
  {
    id: 'C005',
    name: '运营团队',
    avatar: '运',
    type: 'system',
    taskTitle: '平台公告',
    unread: 0,
    updatedAt: '12-18',
    messages: [
      { id: 'M1', from: 'other', text: '冬日邻里互助主题活动开始啦，本周完成任务可获得双倍互助积分。', time: '12-18 09:00' },
      { id: 'M2', from: 'other', text: '活动时间：12 月 15 日 - 12 月 31 日，欢迎参与。', time: '12-18 09:01' }
    ]
  }
]

export const quickReplies = ['好的，没问题', '我大概 30 分钟后到', '麻烦发一下具体位置', '收到，谢谢！']
