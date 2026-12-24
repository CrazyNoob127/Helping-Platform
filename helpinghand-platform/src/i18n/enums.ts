/**
 * 枚举多语言映射。
 * 后端/数据库里的状态、分类、紧急程度等枚举值本身是中文（保持接口与业务不变），
 * 因此由前端统一做「中文枚举值 → i18n key」映射，遇到未知值原样透出（多为 UGC 内容）。
 */
import { translate } from './index'

type EnumMap = Record<string, string>

const STATUS: EnumMap = {
  招募中: 'recruiting',
  待接单: 'pending',
  进行中: 'doing',
  待处理: 'processing',
  已完成: 'completed',
  已关闭: 'closed',
  已取消: 'cancelled',
  匹配中: 'matching'
}

const URGENCY: EnumMap = {
  普通: 'normal',
  紧急: 'urgent',
  特急: 'critical'
}

const CATEGORY: EnumMap = {
  生活帮助: 'life',
  代买代办: 'errand',
  技能服务: 'skill',
  学习辅导: 'study',
  陪伴关怀: 'company',
  其他帮助: 'other',
  其他: 'other'
}

const ROLE: EnumMap = {
  普通用户: 'user',
  帮助者: 'helper',
  管理员: 'admin',
  用户: 'user',
  邻居: 'helper',
  互助达人: 'helper'
}

const MATCH_STATE: EnumMap = {
  匹配成功: 'success',
  匹配失败: 'failed',
  匹配中: 'running',
  待匹配: 'pending',
  已匹配: 'success',
  已关闭: 'closed'
}

const MSG_TYPE: EnumMap = {
  系统通知: 'system',
  任务通知: 'task',
  订单通知: 'order',
  评价通知: 'evaluation',
  互助通知: 'task',
  平台公告: 'notice',
  平台活动: 'activity',
  规则更新: 'rule'
}

const NOTICE_TYPE: EnumMap = {
  平台公告: 'notice',
  平台活动: 'activity',
  规则更新: 'rule',
  系统通知: 'notice'
}

const USER_STATE: EnumMap = {
  正常: 'active',
  已冻结: 'frozen',
  冻结: 'frozen',
  待审核: 'pendingReview'
}

export const ENUM_MAPS = {
  status: STATUS,
  order: STATUS,
  urgency: URGENCY,
  category: CATEGORY,
  role: ROLE,
  matchState: MATCH_STATE,
  msgType: MSG_TYPE,
  noticeType: NOTICE_TYPE,
  userState: USER_STATE
} as const

export type EnumType = keyof typeof ENUM_MAPS

/** 把中文枚举值翻成当前语言；未收录的值（多为 UGC）原样返回 */
export function enumLabel(value: string | null | undefined, type: EnumType = 'status'): string {
  if (!value) return ''
  const code = ENUM_MAPS[type][value]
  return code ? translate(`enum.${type}.${code}`) : value
}

/** 生成筛选下拉选项；value 保持后端中文枚举，label 随语言变化 */
export function enumOptions(type: EnumType, values: string[]): { value: string; label: string }[] {
  return values.map((value) => ({ value, label: enumLabel(value, type) }))
}

export const ENUM_VALUES = {
  status: Object.keys(STATUS),
  urgency: Object.keys(URGENCY),
  category: Object.keys(CATEGORY),
  matchState: Object.keys(MATCH_STATE),
  msgType: Object.keys(MSG_TYPE),
  noticeType: Object.keys(NOTICE_TYPE)
} as const
