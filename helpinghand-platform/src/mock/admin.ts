/* 管理端模拟数据：结构与后续 Java 接口返回保持一致，字段命名直接对应实体 */

export interface AdminUser {
  id: string
  name: string
  avatar: string
  phone: string
  community: string
  role: '普通用户' | '互助达人' | '管理员'
  skills: string[]
  rating: number
  helpedCount: number
  publishedCount: number
  status: '正常' | '冻结' | '待审核'
  joinDate: string
  /** 常用沟通语言标签（用户自由填写，原文展示） */
  langTags?: string[]
}

export interface AdminTask {
  id: string
  title: string
  publisher: string
  category: string
  community: string
  reward: number
  status: '招募中' | '进行中' | '已完成' | '已关闭'
  urgency: '普通' | '紧急'
  createdAt: string
}

export interface AdminOrder {
  id: string
  taskTitle: string
  client: string
  helper: string
  amount: number
  status: '待处理' | '进行中' | '已完成' | '已取消'
  createdAt: string
  finishedAt: string
}

export interface MatchCandidate {
  name: string
  avatar: string
  score: number
  distance: string
  skillScore: number
  creditScore: number
}

export interface AdminMatchRecord {
  id: string
  taskTitle: string
  category: string
  candidates: number
  bestScore: number
  result: '已匹配' | '匹配中' | '已关闭'
  createdAt: string
  recommended: MatchCandidate[]
}

export interface AdminEvaluation {
  id: string
  taskTitle: string
  reviewer: string
  reviewee: string
  rating: number
  content: string
  date: string
  verified?: number
}

export const dashboardStats = [
  { key: 'users', label: '用户总量', value: '1,286', change: '+12.8%', icon: 'User', color: '#2563EB', bg: '#EFF6FF' },
  { key: 'tasks', label: '悬赏任务总量', value: '2,486', change: '+9.4%', icon: 'Tickets', color: '#0D9488', bg: '#F0FDFA' },
  { key: 'done', label: '已完成任务', value: '2,102', change: '+16.2%', icon: 'CircleCheck', color: '#10B981', bg: '#ECFDF5' },
  { key: 'doing', label: '正在进行任务', value: '368', change: '+8.6%', icon: 'Loading', color: '#F59E0B', bg: '#FFFBEB' },
  { key: 'amount', label: '累计悬赏金额', value: '86,420', change: '+11.3%', icon: 'Money', color: '#7C3AED', bg: '#F5F3FF' }
]

export const taskTrend = {
  days: ['12-14', '12-15', '12-16', '12-17', '12-18', '12-19', '12-20'],
  published: [126, 148, 132, 176, 192, 168, 214],
  completed: [108, 132, 121, 158, 176, 152, 196]
}

export const categoryStats = [
  { name: '生活帮助', value: 862 },
  { name: '代买代办', value: 512 },
  { name: '技能服务', value: 436 },
  { name: '学习辅导', value: 318 },
  { name: '陪伴关怀', value: 268 },
  { name: '其他帮助', value: 90 }
]

export const completionStats = {
  labels: ['已完成', '进行中', '待接单', '已关闭'],
  values: [2102, 368, 96, 78]
}

export const latestTasks = [
  { id: 'DS2026010', title: '需要人帮忙拍一组证件照', publisher: '钱女士', category: '技能服务', reward: 40, status: '招募中', time: '4 分钟前' },
  { id: 'DS2026009', title: '帮忙给阳台绿植浇水（外出 5 天）', publisher: '李女士', category: '生活帮助', reward: 30, status: '招募中', time: '12 分钟前' },
  { id: 'DS2026008', title: '初中数学作业辅导（2 次）', publisher: '王同学', category: '学习辅导', reward: 80, status: '进行中', time: '28 分钟前' },
  { id: 'DS2026007', title: '周末陪老人去医院取药', publisher: '郑先生', category: '陪伴关怀', reward: 45, status: '招募中', time: '46 分钟前' },
  { id: 'DS2026006', title: '代买生活用品并送到门口', publisher: '孙阿姨', category: '代买代办', reward: 20, status: '已完成', time: '1 小时前' }
]

export const adminUsers: AdminUser[] = [
  { id: 'U2026001', name: '陈晓明', avatar: '陈', phone: '138****6688', community: '阳光社区', role: '互助达人', skills: ['代取快递', '搬运'], rating: 4.9, helpedCount: 36, publishedCount: 8, status: '正常', joinDate: '2025-09-12' },
  { id: 'U2026002', name: '周雨桐', avatar: '周', phone: '139****2233', community: '星河社区', role: '互助达人', skills: ['英语口语', '雅思备考'], rating: 4.8, helpedCount: 21, publishedCount: 5, status: '正常', joinDate: '2025-10-02' },
  { id: 'U2026003', name: '林一舟', avatar: '林', phone: '137****5566', community: '蓝湾小区', role: '互助达人', skills: ['电脑维修', '系统安装'], rating: 5.0, helpedCount: 44, publishedCount: 12, status: '正常', joinDate: '2025-08-21' },
  { id: 'U2026004', name: '孙嘉宁', avatar: '孙', phone: '136****8899', community: '阳光社区', role: '普通用户', skills: ['超市采购', '代跑腿'], rating: 4.7, helpedCount: 18, publishedCount: 3, status: '正常', joinDate: '2025-11-03' },
  { id: 'U2026005', name: '郑美玲', avatar: '郑', phone: '135****1122', community: '幸福花园', role: '互助达人', skills: ['陪诊取药', '老人陪伴'], rating: 4.9, helpedCount: 27, publishedCount: 6, status: '正常', joinDate: '2025-07-18' },
  { id: 'U2026006', name: '吴思远', avatar: '吴', phone: '134****3344', community: '翠湖苑', role: '普通用户', skills: ['宠物照看', '浇花'], rating: 4.8, helpedCount: 15, publishedCount: 2, status: '正常', joinDate: '2025-11-20' },
  { id: 'U2026007', name: '赵怀安', avatar: '赵', phone: '133****7788', community: '蓝湾小区', role: '普通用户', skills: ['电脑维修'], rating: 4.5, helpedCount: 9, publishedCount: 4, status: '待审核', joinDate: '2026-12-15' },
  { id: 'U2026008', name: '王思琪', avatar: '王', phone: '132****9900', community: '星河社区', role: '普通用户', skills: ['学习辅导', '数学'], rating: 4.6, helpedCount: 7, publishedCount: 3, status: '正常', joinDate: '2026-01-08' },
  { id: 'U2026009', name: '李佳怡', avatar: '李', phone: '131****4455', community: '阳光社区', role: '普通用户', skills: ['浇花', '代买'], rating: 4.4, helpedCount: 5, publishedCount: 2, status: '冻结', joinDate: '2026-02-19' },
  { id: 'U2026010', name: '钱韵如', avatar: '钱', phone: '130****6677', community: '幸福花园', role: '普通用户', skills: ['摄影', '证件照'], rating: 4.8, helpedCount: 11, publishedCount: 1, status: '正常', joinDate: '2026-03-02' },
  { id: 'U2026011', name: '周建国', avatar: '周', phone: '158****2211', community: '翠湖苑', role: '普通用户', skills: ['搬运'], rating: 4.3, helpedCount: 4, publishedCount: 2, status: '正常', joinDate: '2026-04-11' },
  { id: 'U2026012', name: '平台运营', avatar: '管', phone: '186****0001', community: '平台', role: '管理员', skills: ['审核', '客服'], rating: 5.0, helpedCount: 0, publishedCount: 0, status: '正常', joinDate: '2025-06-01' }
]

export const adminTasks: AdminTask[] = [
  { id: 'DS2026001', title: '帮忙代取快递，物品较多', publisher: '陈女士', category: '生活帮助', community: '阳光社区', reward: 15, status: '招募中', urgency: '普通', createdAt: '12-20 09:12' },
  { id: 'DS2026002', title: '需要一位伙伴协助搬运书籍', publisher: '周先生', category: '生活帮助', community: '幸福花园', reward: 35, status: '进行中', urgency: '紧急', createdAt: '12-20 10:05' },
  { id: 'DS2026003', title: '寻找英语口语交流伙伴', publisher: '林同学', category: '学习辅导', community: '星河社区', reward: 25, status: '招募中', urgency: '普通', createdAt: '12-20 11:30' },
  { id: 'DS2026004', title: '帮忙照看猫咪两天', publisher: '吴女士', category: '陪伴关怀', community: '翠湖苑', reward: 60, status: '招募中', urgency: '普通', createdAt: '12-19 18:40' },
  { id: 'DS2026005', title: '电脑开机蓝屏，需要帮忙排查', publisher: '赵先生', category: '技能服务', community: '蓝湾小区', reward: 50, status: '进行中', urgency: '紧急', createdAt: '12-20 08:20' },
  { id: 'DS2026006', title: '代买生活用品并送到门口', publisher: '孙阿姨', category: '代买代办', community: '阳光社区', reward: 20, status: '已完成', urgency: '普通', createdAt: '12-20 12:02' },
  { id: 'DS2026007', title: '周末陪老人去医院取药', publisher: '郑先生', category: '陪伴关怀', community: '幸福花园', reward: 45, status: '招募中', urgency: '普通', createdAt: '12-19 16:15' },
  { id: 'DS2026008', title: '初中数学作业辅导（2 次）', publisher: '王同学', category: '学习辅导', community: '星河社区', reward: 80, status: '进行中', urgency: '普通', createdAt: '12-18 20:10' },
  { id: 'DS2026009', title: '帮忙给阳台绿植浇水（外出 5 天）', publisher: '李女士', category: '生活帮助', community: '翠湖苑', reward: 30, status: '招募中', urgency: '普通', createdAt: '12-18 09:35' },
  { id: 'DS2026010', title: '需要人帮忙拍一组证件照', publisher: '钱女士', category: '技能服务', community: '阳光社区', reward: 40, status: '已完成', urgency: '普通', createdAt: '12-17 14:20' },
  { id: 'DS2026011', title: '搬家后需要帮忙组装书柜', publisher: '周先生', category: '技能服务', community: '幸福花园', reward: 70, status: '已关闭', urgency: '普通', createdAt: '12-16 16:40' },
  { id: 'DS2026012', title: '清晨帮忙遛狗（3 天）', publisher: '陈女士', category: '陪伴关怀', community: '阳光社区', reward: 55, status: '已完成', urgency: '普通', createdAt: '12-15 07:50' }
]

export const adminOrders: AdminOrder[] = [
  { id: 'OD2026122001', taskTitle: '帮忙代取快递，物品较多', client: '陈女士', helper: '陈晓明', amount: 15, status: '进行中', createdAt: '12-20 09:20', finishedAt: '-' },
  { id: 'OD2026122002', taskTitle: '电脑开机蓝屏，需要帮忙排查', client: '赵先生', helper: '林一舟', amount: 50, status: '进行中', createdAt: '12-20 08:35', finishedAt: '-' },
  { id: 'OD2026122003', taskTitle: '代买生活用品并送到门口', client: '孙阿姨', helper: '孙嘉宁', amount: 20, status: '已完成', createdAt: '12-20 12:10', finishedAt: '12-20 13:05' },
  { id: 'OD2026121901', taskTitle: '帮忙照看猫咪两天', client: '吴女士', helper: '吴思远', amount: 60, status: '待处理', createdAt: '12-19 19:00', finishedAt: '-' },
  { id: 'OD2026121902', taskTitle: '周末陪老人去医院取药', client: '郑先生', helper: '郑美玲', amount: 45, status: '已完成', createdAt: '12-19 17:00', finishedAt: '12-20 11:20' },
  { id: 'OD2026121801', taskTitle: '初中数学作业辅导（2 次）', client: '王同学', helper: '王思琪', amount: 80, status: '进行中', createdAt: '12-18 20:30', finishedAt: '-' },
  { id: 'OD2026121701', taskTitle: '需要人帮忙拍一组证件照', client: '钱女士', helper: '钱韵如', amount: 40, status: '已完成', createdAt: '12-17 14:40', finishedAt: '12-17 16:10' },
  { id: 'OD2026121601', taskTitle: '搬家后需要帮忙组装书柜', client: '周先生', helper: '周建国', amount: 70, status: '已取消', createdAt: '12-16 17:00', finishedAt: '-' },
  { id: 'OD2026121501', taskTitle: '清晨帮忙遛狗（3 天）', client: '陈女士', helper: '陈晓明', amount: 55, status: '已完成', createdAt: '12-15 08:10', finishedAt: '12-18 09:00' },
  { id: 'OD2026121401', taskTitle: '寻找英语口语交流伙伴', client: '林同学', helper: '周雨桐', amount: 25, status: '已完成', createdAt: '12-14 10:00', finishedAt: '12-15 10:40' }
]

export const adminMatches: AdminMatchRecord[] = [
  {
    id: 'MT2026122001',
    taskTitle: '帮忙代取快递，物品较多',
    category: '生活帮助',
    candidates: 6,
    bestScore: 96,
    result: '已匹配',
    createdAt: '12-20 09:15',
    recommended: [
      { name: '陈晓明', avatar: '陈', score: 96, distance: '0.3 km', skillScore: 98, creditScore: 98 },
      { name: '孙嘉宁', avatar: '孙', score: 88, distance: '0.5 km', skillScore: 86, creditScore: 94 },
      { name: '吴思远', avatar: '吴', score: 81, distance: '1.4 km', skillScore: 78, creditScore: 96 }
    ]
  },
  {
    id: 'MT2026122002',
    taskTitle: '电脑开机蓝屏，需要帮忙排查',
    category: '技能服务',
    candidates: 4,
    bestScore: 94,
    result: '已匹配',
    createdAt: '12-20 08:25',
    recommended: [
      { name: '林一舟', avatar: '林', score: 94, distance: '2.1 km', skillScore: 99, creditScore: 100 },
      { name: '赵怀安', avatar: '赵', score: 76, distance: '2.4 km', skillScore: 82, creditScore: 90 }
    ]
  },
  {
    id: 'MT2026122003',
    taskTitle: '寻找英语口语交流伙伴',
    category: '学习辅导',
    candidates: 5,
    bestScore: 92,
    result: '匹配中',
    createdAt: '12-20 11:35',
    recommended: [
      { name: '周雨桐', avatar: '周', score: 92, distance: '1.2 km', skillScore: 96, creditScore: 96 },
      { name: '王思琪', avatar: '王', score: 74, distance: '1.8 km', skillScore: 70, creditScore: 92 }
    ]
  },
  {
    id: 'MT2026121901',
    taskTitle: '帮忙照看猫咪两天',
    category: '陪伴关怀',
    candidates: 3,
    bestScore: 87,
    result: '已匹配',
    createdAt: '12-19 18:50',
    recommended: [
      { name: '吴思远', avatar: '吴', score: 87, distance: '1.4 km', skillScore: 92, creditScore: 96 },
      { name: '李佳怡', avatar: '李', score: 68, distance: '1.1 km', skillScore: 72, creditScore: 88 }
    ]
  },
  {
    id: 'MT2026121902',
    taskTitle: '周末陪老人去医院取药',
    category: '陪伴关怀',
    candidates: 7,
    bestScore: 95,
    result: '已匹配',
    createdAt: '12-19 16:30',
    recommended: [
      { name: '郑美玲', avatar: '郑', score: 95, distance: '0.9 km', skillScore: 98, creditScore: 98 },
      { name: '陈晓明', avatar: '陈', score: 79, distance: '0.3 km', skillScore: 74, creditScore: 98 }
    ]
  },
  {
    id: 'MT2026121801',
    taskTitle: '初中数学作业辅导（2 次）',
    category: '学习辅导',
    candidates: 4,
    bestScore: 89,
    result: '已匹配',
    createdAt: '12-18 20:20',
    recommended: [
      { name: '王思琪', avatar: '王', score: 89, distance: '1.5 km', skillScore: 94, creditScore: 92 },
      { name: '周雨桐', avatar: '周', score: 77, distance: '1.2 km', skillScore: 76, creditScore: 96 }
    ]
  },
  {
    id: 'MT2026121701',
    taskTitle: '需要人帮忙拍一组证件照',
    category: '技能服务',
    candidates: 2,
    bestScore: 85,
    result: '已关闭',
    createdAt: '12-17 14:30',
    recommended: [
      { name: '钱韵如', avatar: '钱', score: 85, distance: '0.4 km', skillScore: 90, creditScore: 96 }
    ]
  },
  {
    id: 'MT2026121601',
    taskTitle: '搬家后需要帮忙组装书柜',
    category: '技能服务',
    candidates: 3,
    bestScore: 82,
    result: '匹配中',
    createdAt: '12-16 16:50',
    recommended: [
      { name: '周建国', avatar: '周', score: 82, distance: '0.8 km', skillScore: 88, creditScore: 86 }
    ]
  }
]

export const adminEvaluations: AdminEvaluation[] = [
  { id: 'EV2026122001', taskTitle: '代买生活用品并送到门口', reviewer: '孙阿姨', reviewee: '孙嘉宁', rating: 5, content: '买得很仔细，还把重的东西帮我放到厨房，非常贴心。', date: '12-20 13:20' },
  { id: 'EV2026122002', taskTitle: '电脑开机蓝屏，需要帮忙排查', reviewer: '赵先生', reviewee: '林一舟', rating: 5, content: '远程十分钟就定位到问题，还顺便帮我清了灰，专业。', date: '12-20 10:05' },
  { id: 'EV2026121901', taskTitle: '周末陪老人去医院取药', reviewer: '郑先生', reviewee: '郑美玲', rating: 5, content: '很有耐心，全程陪着排队拿药，老人回来一直夸。', date: '12-19 12:40' },
  { id: 'EV2026121902', taskTitle: '帮忙照看猫咪两天', reviewer: '吴女士', reviewee: '吴思远', rating: 4, content: '每天都有发照片，猫粮也按时添了，整体很放心。', date: '12-19 20:15' },
  { id: 'EV2026121801', taskTitle: '初中数学作业辅导（2 次）', reviewer: '王同学', reviewee: '王思琪', rating: 5, content: '讲题思路很清楚，几何部分终于弄明白了。', date: '12-18 21:30' },
  { id: 'EV2026121701', taskTitle: '需要人帮忙拍一组证件照', reviewer: '钱女士', reviewee: '钱韵如', rating: 5, content: '自带补光灯，出片很快，效果比照相馆还好。', date: '12-17 16:20' },
  { id: 'EV2026121601', taskTitle: '搬家后需要帮忙组装书柜', reviewer: '周先生', reviewee: '周建国', rating: 4, content: '组装完成，中间缺一个螺丝，第二天补送过来了。', date: '12-16 19:10' },
  { id: 'EV2026121501', taskTitle: '清晨帮忙遛狗（3 天）', reviewer: '陈女士', reviewee: '陈晓明', rating: 5, content: '连续三天准时到，狗狗很喜欢他。', date: '12-15 09:20' },
  { id: 'EV2026121401', taskTitle: '寻找英语口语交流伙伴', reviewer: '林同学', reviewee: '周雨桐', rating: 5, content: '口语练习节奏很好，给的话题素材也很实用。', date: '12-14 21:00' },
  { id: 'EV2026121301', taskTitle: '帮忙代取快递，物品较多', reviewer: '陈女士', reviewee: '孙嘉宁', rating: 4, content: '帮我把箱子搬到了门口，辛苦啦。', date: '12-13 18:30' }
]
