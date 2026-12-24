export interface Helper {
  id: string
  name: string
  avatar: string
  category: string
  skills: string[]
  distance: string
  rating: number
  helpedCount: number
  responseTime: string
  /** 响应分钟数：存在时前端按当前语言格式化，responseTime 仅作为兜底原文 */
  responseMinutes?: number
  intro: string
  /** 沟通语言标签（用户自由填写，原文展示）；本地演示匹配时用于宽松匹配 */
  langTags?: string[]
  /** 是否命中本次沟通语言条件（后端 / 本地降级匹配计算） */
  langMatched?: boolean
  /** 语言匹配说明（命中时展示，随语言切换刷新） */
  langNote?: string
}

export const helpers: Helper[] = [
  {
    id: 'H001',
    name: '陈晓明',
    avatar: '陈',
    category: '生活帮助',
    skills: ['代取快递', '搬运'],
    distance: '0.3 km',
    rating: 4.9,
    helpedCount: 36,
    responseTime: '平均 6 分钟响应',
    intro: '下班时间灵活，熟悉周边驿站和超市，愿意顺路帮邻居带东西。'
  },
  {
    id: 'H002',
    name: '周雨桐',
    avatar: '周',
    category: '学习辅导',
    skills: ['英语口语', '雅思备考'],
    distance: '1.2 km',
    rating: 4.8,
    helpedCount: 21,
    responseTime: '平均 15 分钟响应',
    intro: '英语专业在读，雅思口语 7.5，习惯用话题卡片方式带练。'
  },
  {
    id: 'H003',
    name: '林一舟',
    avatar: '林',
    category: '技能服务',
    skills: ['电脑维修', '系统安装'],
    distance: '2.1 km',
    rating: 5.0,
    helpedCount: 44,
    responseTime: '平均 9 分钟响应',
    intro: '从事 IT 运维，周末可上门，蓝屏、重装、网络问题都能处理。'
  },
  {
    id: 'H004',
    name: '孙嘉宁',
    avatar: '孙',
    category: '代买代办',
    skills: ['超市采购', '代跑腿'],
    distance: '0.5 km',
    rating: 4.7,
    helpedCount: 18,
    responseTime: '平均 12 分钟响应',
    intro: '每天下午去超市采购，可以帮忙按清单代买并送到门口。'
  },
  {
    id: 'H005',
    name: '郑美玲',
    avatar: '郑',
    category: '陪伴关怀',
    skills: ['陪诊取药', '老人陪伴'],
    distance: '0.9 km',
    rating: 4.9,
    helpedCount: 27,
    responseTime: '平均 20 分钟响应',
    intro: '退休护士，熟悉社区医院流程，陪同老人就医比较有经验。'
  },
  {
    id: 'H006',
    name: '吴思远',
    avatar: '吴',
    category: '生活帮助',
    skills: ['宠物照看', '浇花'],
    distance: '1.4 km',
    rating: 4.8,
    helpedCount: 15,
    responseTime: '平均 10 分钟响应',
    intro: '家里也养猫，熟悉日常喂养，可以按约定时间上门照看宠物。'
  }
]

export const matchingTips = [
  '按分类、距离和技能标签综合计算匹配度',
  '优先推荐近期在线、响应速度快的互助伙伴',
  '演示环境使用模拟数据，不会产生真实沟通',
]
