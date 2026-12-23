
export const platformStats = [
  { label: '平台用户', value: '1,286', change: '+12.8%', icon: 'User', color: '#B8432A', bg: '#FBE9E2' },
  { label: '进行中任务', value: '368', change: '+8.6%', icon: 'List', color: '#55633A', bg: '#EEF1E2' },
  { label: '累计互助', value: '2,856', change: '+16.2%', icon: 'Connection', color: '#8a6414', bg: '#FBF1DA' },
  { label: '任务完成率', value: '98.6%', change: '+2.4%', icon: 'TrendCharts', color: '#8a5a34', bg: '#F3EADB' }
]

export const categories = [
  { name: '生活帮助', icon: 'House', color: '#B8432A', bg: '#FBE9E2', count: 86 },
  { name: '代买代办', icon: 'ShoppingCart', color: '#8a6414', bg: '#FBF1DA', count: 52 },
  { name: '技能服务', icon: 'Tools', color: '#8a5a34', bg: '#F3EADB', count: 43 },
  { name: '学习辅导', icon: 'Reading', color: '#55633A', bg: '#EEF1E2', count: 31 },
  { name: '陪伴关怀', icon: 'Sunrise', color: '#B84A39', bg: '#F7E7E2', count: 28 },
  { name: '其他帮助', icon: 'MoreFilled', color: '#6B4F3A', bg: '#F3EADB', count: 19 }
]

export const nearbyTasks = [
  {
    id: 'DS2026001',
    title: '帮忙代取快递，物品较多',
    category: '生活帮助',
    location: '阳光社区 · 3号楼',
    distance: '0.3 km',
    reward: 15,
    time: '今天 15:30 前',
    urgency: '普通',
    avatar: '陈',
    publisher: '陈女士'
  },
  {
    id: 'DS2026002',
    title: '需要一位伙伴协助搬运书籍',
    category: '生活帮助',
    location: '幸福花园 · 2号楼',
    distance: '0.8 km',
    reward: 35,
    time: '今天 18:00 前',
    urgency: '紧急',
    avatar: '周',
    publisher: '周先生'
  },
  {
    id: 'DS2026003',
    title: '寻找英语口语交流伙伴',
    category: '学习辅导',
    location: '星河社区活动室',
    distance: '1.2 km',
    reward: 25,
    time: '明天 10:00',
    urgency: '普通',
    avatar: '林',
    publisher: '林同学'
  }
]

export const communityActivities = [
  { name: '王同学', action: '完成了一个互助任务', task: '帮邻居辅导数学', time: '5分钟前', avatar: '王' },
  { name: '李女士', action: '发布了新的悬赏', task: '代买生活用品', time: '18分钟前', avatar: '李' },
  { name: '赵先生', action: '收到了五星好评', task: '电脑故障协助', time: '32分钟前', avatar: '赵' }
]

export const announcements = [
  { tag: '平台公告', title: '欢迎加入搭把手互帮互助社区', date: '12-20', summary: '完善社区与技能标签，即可获得就近任务推荐与匹配评分。' },
  { tag: '使用指南', title: '如何发布一条优质的互助悬赏？', date: '12-18', summary: '写清帮什么忙、地点、时间与感谢方式，邻居接单更快。' },
  { tag: '社区活动', title: '冬日邻里互助主题活动开始啦', date: '12-15', summary: '代取快递、陪诊取药、宠物照看等暖心任务正在招募邻居。' }
]
