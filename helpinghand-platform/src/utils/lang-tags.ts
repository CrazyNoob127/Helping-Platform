/**
 * 沟通语言标签（用户自由填写）的前端工具：规范化、基础校验、宽松匹配。
 *
 * 与后端 com.helpinghand.common.LangTags 规则保持一致：
 * - 存储与展示保留用户原文，不做自动翻译；
 * - 最多 5 个标签，单个标签最多 16 个字符；
 * - 匹配用于「任务大厅语言筛选」与「后端不可用时的本地演示匹配」：
 *   NFKC 全半角归一 + 忽略大小写 + 去空白 + 子串包含 + 常见同义词（中英文写法互通）。
 */

export const MAX_LANG_TAGS = 5
export const MAX_LANG_TAG_LENGTH = 16

/** 非法字符：HTML/脚本符号、引号、反斜杠、等号，以及用于分隔存储的逗号 / 分号 / 顿号 */
const ILLEGAL_RE = /[<>"'`\\=,，、;；]/
const CONTROL_RE = /[\u0000-\u001f\u007f]/g
const SPACE_RE = /[\s\u3000]+/g
const TERM_SPLIT_RE = /[,，、;；]+/

/** 同义词分组：索引 0=中文，1=英语，5=中英双语（双语同时具备中文与英语能力） */
const SYNONYM_GROUPS: string[][] = [
  ['中文', '汉语', '华语', '普通话', '国语', '中文普通话', 'chinese', 'mandarin', 'zh', 'zh-cn', 'zh_cn', 'cn', 'zho', 'chi'],
  ['英语', '英文', '英语口语', '英文口语', 'english', 'en', 'en-us', 'en_us', 'eng', 'spoken english'],
  ['粤语', '广东话', '白话', 'cantonese', 'yue', 'zh-hk'],
  ['四川话', '川话', '四川方言', 'sichuanese', 'sichuan dialect'],
  ['手语', '手语翻译', '中国手语', 'sign language', 'sign', 'asl'],
  ['中英双语', '双语', '中英文', '中英', 'bilingual', 'chinese and english', 'zh-en'],
  ['日语', '日文', 'japanese', 'ja', 'jp'],
  ['韩语', '韩文', 'korean', 'ko', 'kr'],
  ['上海话', '沪语', 'shanghainese'],
  ['客家话', 'hakka'],
  ['东北话', 'dongbei']
]
const GROUP_ZH = 0
const GROUP_EN = 1
const GROUP_BILINGUAL = 5

export type LangTagIssue = '' | 'empty' | 'tooLong' | 'illegal' | 'duplicate' | 'limit'

/** 清理空白与控制符（保留用户原文的大小写与用词） */
export function cleanLangTag(raw: string): string {
  return raw.replace(CONTROL_RE, ' ').replace(SPACE_RE, ' ').trim()
}

/** 把一次输入按逗号 / 顿号 / 分号拆成多个候选标签 */
export function splitLangTagsInput(raw: string): string[] {
  return raw
    .split(TERM_SPLIT_RE)
    .map((part) => cleanLangTag(part))
    .filter(Boolean)
}

/** 匹配用的规范形式：全半角统一（NFKC）+ 小写 + 去空白 */
export function langTagKey(raw: string): string {
  const normalized = typeof raw.normalize === 'function' ? raw.normalize('NFKC') : raw
  return normalized.toLowerCase().replace(SPACE_RE, '')
}

/**
 * 校验一个待添加的标签。
 * @returns '' 合法；否则返回问题类型，由组件翻译成当前语言的提示。
 */
export function validateLangTag(
  raw: string,
  existing: string[],
  max = MAX_LANG_TAGS,
  maxLength = MAX_LANG_TAG_LENGTH
): LangTagIssue {
  const tag = cleanLangTag(raw)
  if (!tag) return 'empty'
  if (Array.from(tag).length > maxLength) return 'tooLong'
  if (ILLEGAL_RE.test(tag)) return 'illegal'
  const key = langTagKey(tag)
  if (existing.some((item) => langTagKey(item) === key)) return 'duplicate'
  if (existing.length >= max) return 'limit'
  return ''
}

function isCjk(value: string): boolean {
  return /[\u3400-\u9fff\uf900-\ufaff]/.test(value)
}

function synonymHit(value: string, syn: string): boolean {
  if (value === syn) return true
  if (isCjk(syn)) {
    return syn.length >= 2 && (value.includes(syn) || (isCjk(value) && syn.includes(value)))
  }
  // 拉丁字母 / 数字：只做精确匹配或「长词被包含」，避免 en 命中 french、chinese 命中 chineseandenglish
  return syn.length >= 5 && value.includes(syn)
}

function groupsOf(normalized: string): Set<number> {
  const groups = new Set<number>()
  if (!normalized) return groups
  SYNONYM_GROUPS.forEach((group, index) => {
    if (group.some((syn) => synonymHit(normalized, langTagKey(syn)))) groups.add(index)
  })
  if (groups.has(GROUP_BILINGUAL)) {
    groups.add(GROUP_ZH)
    groups.add(GROUP_EN)
  }
  return groups
}

/** 单个标签与单个关键词是否匹配（子串 / 忽略大小写 / 全半角 / 同义词） */
export function langTagMatches(tag: string, keyword: string): boolean {
  const a = langTagKey(tag)
  const b = langTagKey(keyword)
  if (!a || !b) return false
  if (a === b) return true
  const shorter = a.length <= b.length ? a : b
  if ((isCjk(shorter) || shorter.length >= 3) && (a.includes(b) || b.includes(a))) return true
  const groupsA = groupsOf(a)
  if (!groupsA.size) return false
  for (const group of groupsOf(b)) {
    if (groupsA.has(group)) return true
  }
  return false
}

/**
 * 任务标签集合是否命中筛选关键词。
 * 语义：包含任一 —— 关键词按逗号拆成多个词，任意词命中任意标签即为真；空关键词视为不限。
 */
export function taskMatchesLang(tags: string[] | null | undefined, query: string): boolean {
  const terms = (query || '').split(TERM_SPLIT_RE).map((s) => s.trim()).filter(Boolean)
  if (!terms.length) return true
  if (!tags || !tags.length) return false
  return terms.some((term) => tags.some((tag) => langTagMatches(tag, term)))
}

/**
 * 条件标签（wanted）中哪些被候选标签（candidateTags）满足，返回命中的条件原文（顺序与 wanted 一致）。
 * 与后端 LangTags.matchedTags 语义一致，用于本地演示匹配时的语言匹配说明。
 */
export function matchedLangTags(
  candidateTags: string[] | null | undefined,
  wanted: string[] | null | undefined
): string[] {
  if (!candidateTags?.length || !wanted?.length) return []
  return wanted.filter((condition) => Boolean(condition) && candidateTags.some((tag) => langTagMatches(tag, condition)))
}

/** 列表展示用：只取前 max 个，其余合并成 +N */
export function splitForDisplay(tags: string[] | null | undefined, max = 2): { visible: string[]; rest: number } {
  const list = (tags ?? []).filter(Boolean)
  return { visible: list.slice(0, max), rest: Math.max(0, list.length - max) }
}