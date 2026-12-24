export interface HelpTask {
  id: string
  title: string
  category: string
  location: string
  distance: string
  reward: number
  deadline: string
  urgency: '普通' | '紧急'
  avatar: string
  publisher: string
  description: string
  tags: string[]
  /** 沟通语言标签（用户自由填写，原文展示） */
  langTags?: string[]
  createdAt: string
  status: '招募中' | '进行中' | '已完成'
}

export const allTasks: HelpTask[] = [
  {
    id: 'DS2026001',
    title: '帮忙代取快递，物品较多',
    category: '生活帮助',
    location: '阳光社区 · 3号楼',
    distance: '0.3 km',
    reward: 15,
    deadline: '今天 15:30 前',
    urgency: '普通',
    avatar: '陈',
    publisher: '陈女士',
    description: '驿站有三个包裹，其中一个比较重（约 12kg），希望有电梯楼层的邻居顺路帮忙带到 3 号楼 502。',
    tags: ['代取快递', '约 20 分钟'],
    createdAt: '12-20 09:12',
    status: '招募中'
  },
  {
    id: 'DS2026002',
    title: '需要一位伙伴协助搬运书籍',
    category: '生活帮助',
    location: '幸福花园 · 2号楼',
    distance: '0.8 km',
    reward: 35,
    deadline: '今天 18:00 前',
    urgency: '紧急',
    avatar: '周',
    publisher: '周先生',
    description: '搬家剩余两箱书籍需要从一楼搬到六楼（无电梯），每箱约 15kg，希望两人一起完成。',
    tags: ['搬运', '力气活'],
    createdAt: '12-20 10:05',
    status: '招募中'
  },
  {
    id: 'DS2026003',
    title: '寻找英语口语交流伙伴',
    category: '学习辅导',
    location: '星河社区活动室',
    distance: '1.2 km',
    reward: 25,
    deadline: '明天 10:00',
    urgency: '普通',
    avatar: '林',
    publisher: '林同学',
    description: '准备雅思口语考试，希望找一位口语流利的伙伴每周练习两次，每次 40 分钟，可线上进行。',
    tags: ['英语口语', '线上可做'],
    createdAt: '12-20 11:30',
    status: '招募中'
  },
  {
    id: 'DS2026004',
    title: '帮忙照看猫咪两天',
    category: '陪伴关怀',
    location: '翠湖苑 · 5号楼',
    distance: '1.5 km',
    reward: 60,
    deadline: '12-23 前',
    urgency: '普通',
    avatar: '吴',
    publisher: '吴女士',
    description: '出差两天，需要邻居每天上门喂食、换水、清理猫砂，猫性格温顺。',
    tags: ['宠物照看', '上门服务'],
    createdAt: '12-19 18:40',
    status: '招募中'
  },
  {
    id: 'DS2026005',
    title: '电脑开机蓝屏，需要帮忙排查',
    category: '技能服务',
    location: '蓝湾小区 · 1号楼',
    distance: '2.1 km',
    reward: 50,
    deadline: '今天 21:00 前',
    urgency: '紧急',
    avatar: '赵',
    publisher: '赵先生',
    description: '台式机开机蓝屏，重装系统后仍无法进入桌面，希望懂电脑的邻居帮忙看一下，可远程也可以上门。',
    tags: ['电脑维修', '远程支持'],
    createdAt: '12-20 08:20',
    status: '招募中'
  },
  {
    id: 'DS2026006',
    title: '代买生活用品并送到门口',
    category: '代买代办',
    location: '阳光社区 · 8号楼',
    distance: '0.5 km',
    reward: 20,
    deadline: '今天 19:00 前',
    urgency: '普通',
    avatar: '孙',
    publisher: '孙阿姨',
    description: '腿脚不便，需要代买米、油和蔬菜，清单已整理好，费用当面结算。',
    tags: ['代买', '超市采购'],
    createdAt: '12-20 12:02',
    status: '招募中'
  },
  {
    id: 'DS2026007',
    title: '周末陪老人去医院取药',
    category: '陪伴关怀',
    location: '幸福花园 · 6号楼',
    distance: '0.9 km',
    reward: 45,
    deadline: '12-27 09:00',
    urgency: '普通',
    avatar: '郑',
    publisher: '郑先生',
    description: '希望周六上午陪同家中老人去社区医院取常规药，来回约两小时，需要耐心细致。',
    tags: ['陪同出行', '周末'],
    createdAt: '12-19 16:15',
    status: '招募中'
  },
  {
    id: 'DS2026008',
    title: '初中数学作业辅导（2 次）',
    category: '学习辅导',
    location: '星河社区 · 图书室',
    distance: '1.1 km',
    reward: 80,
    deadline: '12-26 前',
    urgency: '普通',
    avatar: '王',
    publisher: '王同学',
    description: '初二数学的几何部分有些吃力，希望找大学生或老师每周辅导一次，共两次，每次 1.5 小时。',
    tags: ['数学', '线下辅导'],
    createdAt: '12-18 20:10',
    status: '招募中'
  },
  {
    id: 'DS2026009',
    title: '帮忙给阳台绿植浇水（外出 5 天）',
    category: '生活帮助',
    location: '翠湖苑 · 2号楼',
    distance: '1.4 km',
    reward: 30,
    deadline: '12-24 前',
    urgency: '普通',
    avatar: '李',
    publisher: '李女士',
    description: '外出旅行五天，阳台十几盆绿植需要隔天浇水，钥匙可以放在物业。',
    tags: ['浇花', '简单任务'],
    createdAt: '12-18 09:35',
    status: '招募中'
  },
  {
    id: 'DS2026010',
    title: '需要人帮忙拍一组证件照',
    category: '技能服务',
    location: '阳光社区 · 活动中心',
    distance: '0.4 km',
    reward: 40,
    deadline: '明天 16:00',
    urgency: '普通',
    avatar: '钱',
    publisher: '钱女士',
    description: '需要浅色背景的证件照，手机拍摄即可，我会准备补光灯，希望有拍照经验的邻居帮忙。',
    tags: ['摄影', '证件照'],
    createdAt: '12-20 13:24',
    status: '招募中'
  }
]
