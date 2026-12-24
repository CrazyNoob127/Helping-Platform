/**
 * 平台自定义词表（区域、地点、技能、时限）的中英映射。
 *
 * 约定：
 * - 数据层仍使用中文原值（后端接口契约、筛选比较都不变，接口路径与业务逻辑零改动）；
 * - 只在「展示」环节调用这里的函数，按当前语言输出；
 * - 未收录的值原样返回，兼容后续新增区域 / 技能与用户 UGC。
 */
import { currentLocale } from './index'

export const isEnglish = () => currentLocale.value === 'en-US'

/* ---------- 区域 / 小区（虚拟地理位置） ---------- */
const REGION_EN: Record<string, string> = {
  阳光社区: 'Sunshine Community',
  幸福花园: 'Joy Garden',
  星河社区: 'Star River Community',
  翠湖苑: 'Emerald Lake',
  蓝湾小区: 'Blue Bay',
  线上: 'Online',
  平台: 'Platform'
}

/* ---------- 区域内地点 ---------- */
const PLACE_EN: Record<string, string> = {
  东门: 'East Gate',
  西门: 'West Gate',
  南门: 'South Gate',
  北门: 'North Gate',
  活动中心: 'Activity Center',
  活动室: 'Activity Room',
  图书室: 'Reading Room',
  阅览室: 'Reading Room',
  操场: 'Sports Ground',
  中心花园: 'Central Garden',
  小区门口: 'Community gate',
  远程协助: 'Remote support',
  门卫室: 'Guard room'
}

/* ---------- 技能标签 ---------- */
const SKILL_EN: Record<string, string> = {
  代取快递: 'Parcel pickup',
  代收快递: 'Parcel drop',
  代取快递代寄: 'Parcel runs',
  代买: 'Grocery run',
  代买代办: 'Errands',
  代办: 'Errands',
  代跑腿: 'Errands',
  超市采购: 'Groceries',
  搬运: 'Moving',
  力气活: 'Heavy lifting',
  家具组装: 'Furniture setup',
  家电维修: 'Appliance repair',
  家电安装: 'Appliance setup',
  水暖维修: 'Plumbing',
  电脑维修: 'PC repair',
  系统安装: 'Install',
  远程支持: 'Remote support',
  宠物照看: 'Pet care',
  遛狗: 'Dog walking',
  浇花: 'Watering',
  英语: 'English',
  英语口语: 'Speaking',
  雅思备考: 'IELTS prep',
  课业辅导: 'Tutoring',
  学习辅导: 'Tutoring',
  数学: 'Math',
  作文批改: 'Essay review',
  摄影: 'Photography',
  证件照: 'ID photos',
  陪诊: 'Escort',
  陪诊取药: 'Clinic visits',
  老人陪伴: 'Elder care',
  陪同出行: 'Companionship',
  看护: 'Childcare',
  陪跑: 'Running',
  家务整理: 'Organizing',
  保洁: 'Cleaning',
  修锁: 'Lock repair',
  线上可做: 'Remote OK',
  线下辅导: 'In person',
  上门服务: 'At home',
  周末: 'Weekend',
  早晨: 'Morning',
  短时: 'Short task',
  工具: 'Tools',
  无电梯: 'No lift',
  平台: 'Platform ops',
  审核: 'Review',
  客服: 'Customer service'
}

/** 演示 / 种子账号里的人名：数据层保留中文，展示层按语言转写 */
const PERSON_EN: Record<string, string> = {
  陈晓明: 'Chen Xiaoming',
  周雨桐: 'Zhou Yutong',
  林一舟: 'Lin Yizhou',
  孙嘉宁: 'Sun Jianing',
  郑美玲: 'Zheng Meiling',
  吴思远: 'Wu Siyuan',
  赵怀安: 'Zhao Huaian',
  王思琪: 'Wang Siqi',
  李佳怡: 'Li Jiayi',
  钱韵如: 'Qian Yunru',
  周建国: 'Zhou Jianguo',
  何俊杰: 'He Junjie',
  许静怡: 'Xu Jingyi',
  罗大伟: 'Luo Dawei',
  陈女士: 'Ms. Chen',
  周先生: 'Mr. Zhou',
  林同学: 'Lin (student)',
  吴女士: 'Ms. Wu',
  赵先生: 'Mr. Zhao',
  孙阿姨: 'Mrs. Sun',
  郑先生: 'Mr. Zheng',
  王同学: 'Wang (student)',
  李女士: 'Ms. Li',
  钱女士: 'Ms. Qian',
  平台小助手: 'Assistant',
  运营团队: 'Ops team'
}

/** 人名 → 当前语言（音译 / 称谓）；未收录原样返回，安全兼容真实用户与 UGC */
export function localizePerson(value?: string | null): string {
  if (!value) return ''
  if (!isEnglish()) return value
  return PERSON_EN[value.trim()] ?? value
}

/** 区域名（如「阳光社区」）→ 当前语言；未收录原样返回 */
export function localizeRegion(value?: string | null): string {
  if (!value) return ''
  if (!isEnglish()) return value
  const text = value.trim()
  const exact = REGION_EN[text]
  if (exact) return exact
  // 「星河社区活动室」这类「小区名 + 地点」的合并串：只翻译已知前缀
  const prefix = Object.keys(REGION_EN)
    .sort((a, b) => b.length - a.length)
    .find((key) => text.startsWith(key) && text.length > key.length)
  if (prefix) return `${REGION_EN[prefix]} ${localizeSegment(text.slice(prefix.length))}`
  return value
}

/** 片段：小区名 / 楼栋 / 地点 / 技能，逐个映射后重新拼接 */
function localizeSegment(segment: string): string {
  const trimmed = segment.trim()
  if (!trimmed) return trimmed
  const building = trimmed.match(/^(\d+)\s*号楼$/)
  if (building) return `Bldg. ${building[1]}`
  const unit = trimmed.match(/^(\d+)\s*单元$/)
  if (unit) return `Unit ${unit[1]}`
  return REGION_EN[trimmed] ?? PLACE_EN[trimmed] ?? SKILL_EN[trimmed] ?? trimmed
}

/** 地点串（如「翠湖苑 · 6号楼」）→ 当前语言，保留「 · 」分隔符 */
export function localizeLocation(value?: string | null): string {
  if (!value) return ''
  if (!isEnglish()) return value
  return value.split('·').map(localizeSegment).join(' · ')
}

/** 单个技能 / 标签 → 当前语言 */
export function localizeSkill(value?: string | null): string {
  if (!value) return ''
  if (!isEnglish()) return value
  return SKILL_EN[value.trim()] ?? value
}

/** 技能数组 / 「逗号分隔」的技能串 → 当前语言 */
export function localizeSkills(values?: string[] | string | null): string[] {
  if (!values) return []
  const list = Array.isArray(values) ? values : values.split(/[,，、/]/)
  return list.map((item) => localizeSkill(item)).filter(Boolean)
}

/** 技能串（用于表格、纯文本列）→ 逗号分隔的当前语言文本 */
export function localizeSkillText(values?: string[] | string | null, separator = ', '): string {
  return localizeSkills(values).join(separator)
}

/**
 * 时限文案（后端 / mock 里是「今天 15:30 前」「12-24 前」这类中文展示串）→ 当前语言。
 * 中文模式下原样返回；英文按固定格式重排，避免出现「Today」与「前」混排。
 */
export function localizeDeadline(value?: string | null): string {
  if (!value) return ''
  if (!isEnglish()) return value
  const text = value.trim()

  const dayTime = text.match(/^(今天|明天|后天)\s*(\d{1,2}:\d{2})\s*(前)?$/)
  if (dayTime) {
    const dayMap: Record<string, string> = { 今天: 'Today', 明天: 'Tomorrow', 后天: 'In 2 days' }
    return `${dayMap[dayTime[1]]} by ${dayTime[2]}`
  }
  const dayOnly = text.match(/^(今天|明天|后天)\s*\d{0,2}\s*:\s*\d{0,2}\s*前$/)
  if (dayOnly) {
    const dayMap: Record<string, string> = { 今天: 'Today', 明天: 'Tomorrow', 后天: 'In 2 days' }
    return `By ${dayMap[dayOnly[1]]}`
  }
  const monthDay = text.match(/^(\d{1,2}-\d{1,2})\s*(前)?$/)
  if (monthDay) return monthDay[2] ? `By ${monthDay[1]}` : monthDay[1]
  const monthDayTime = text.match(/^(\d{1,2}-\d{1,2})\s*(\d{1,2}:\d{2})$/)
  if (monthDayTime) return `${monthDayTime[1]} ${monthDayTime[2]}`
  return text.replace(/前$/, '').trim()
}
