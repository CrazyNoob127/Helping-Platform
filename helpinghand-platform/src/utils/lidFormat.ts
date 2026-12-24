/**
 * 「识别的文字（语种）」统一格式工具 + LID 语种显示名映射。
 *
 * 与后端 com.helpinghand.common.TextWithLanguage、ai_service/ollama_service/prompt_builder.py 保持 1:1：
 * - 使用全角括号（）；
 * - 幂等：末尾已带同一语种后缀（全角或半角）时不重复追加；
 * - 保留用户原文里已有的括号，不转义、不改写正文。
 */

export const UNKNOWN_LANGUAGE_KEY = 'unknown'

const OPEN = '（'
const CLOSE = '）'
const SUFFIX_RE = /（([^（）]{1,24})）\s*$/
// 控制字符（保留 \t \n \r）
const CONTROL_RE = /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/g

function cleanText(raw: string | null | undefined): string {
  return (raw ?? '').replace(CONTROL_RE, '').trim()
}

/** 组装为 ``文字（语种）``；语种为空时原样返回正文 */
export function formatRecognizedText(text: string, languageName?: string | null): string {
  const body = cleanText(text)
  const name = (languageName ?? '').trim()
  if (!body || !name) return body
  if (body.endsWith(`${OPEN}${name}${CLOSE}`) || body.endsWith(`(${name})`)) return body
  return `${body}${OPEN}${name}${CLOSE}`
}

/** 解析末尾的（语种）；没有后缀时 languageName 为空串 */
export function parseRecognizedText(value: string | null | undefined): { text: string; languageName: string } {
  const raw = cleanText(value)
  const match = SUFFIX_RE.exec(raw)
  if (!match) return { text: raw, languageName: '' }
  return { text: raw.slice(0, match.index).trim(), languageName: match[1].trim() }
}

export function stripRecognizedSuffix(value: string | null | undefined): string {
  return parseRecognizedText(value).text
}

/* ------------------------------------------------------------------ */
/* LID 语种 code → 显示名（按当前界面语言） + 沟通语言建议标签            */
/* ------------------------------------------------------------------ */

interface LidLanguageEntry {
  /** 界面中文时的语种名（同时用于沟通语言标签标签） */
  zh: string
  /** 界面英文时的语种名 */
  en: string
  /** 写入「沟通语言」标签的建议值：中文界面 / 英文界面 */
  tagZh: string
  tagEn: string
}

/** 与 ai_service/lid_service/profiles.py 的语种表保持一致 */
export const LID_LANGUAGES: Record<string, LidLanguageEntry> = {
  zh: { zh: '中文', en: 'Chinese', tagZh: '中文', tagEn: 'Chinese' },
  en: { zh: '英语', en: 'English', tagZh: '英语', tagEn: 'English' },
  yue: { zh: '粤语', en: 'Cantonese', tagZh: '粤语', tagEn: 'Cantonese' },
  ja: { zh: '日语', en: 'Japanese', tagZh: '日语', tagEn: 'Japanese' },
  ko: { zh: '韩语', en: 'Korean', tagZh: '韩语', tagEn: 'Korean' },
  fr: { zh: '法语', en: 'French', tagZh: '法语', tagEn: 'French' },
  de: { zh: '德语', en: 'German', tagZh: '德语', tagEn: 'German' },
  es: { zh: '西班牙语', en: 'Spanish', tagZh: '西班牙语', tagEn: 'Spanish' },
  ru: { zh: '俄语', en: 'Russian', tagZh: '俄语', tagEn: 'Russian' },
  vi: { zh: '越南语', en: 'Vietnamese', tagZh: '越南语', tagEn: 'Vietnamese' },
  id: { zh: '印尼语', en: 'Indonesian', tagZh: '印尼语', tagEn: 'Indonesian' },
  th: { zh: '泰语', en: 'Thai', tagZh: '泰语', tagEn: 'Thai' },
  ms: { zh: '马来语', en: 'Malay', tagZh: '马来语', tagEn: 'Malay' },
  tl: { zh: '菲律宾语', en: 'Filipino', tagZh: '菲律宾语', tagEn: 'Filipino' },
  ar: { zh: '阿拉伯语', en: 'Arabic', tagZh: '阿拉伯语', tagEn: 'Arabic' },
  hi: { zh: '印地语', en: 'Hindi', tagZh: '印地语', tagEn: 'Hindi' },
  pt: { zh: '葡萄牙语', en: 'Portuguese', tagZh: '葡萄牙语', tagEn: 'Portuguese' },
  nl: { zh: '荷兰语', en: 'Dutch', tagZh: '荷兰语', tagEn: 'Dutch' },
  pl: { zh: '波兰语', en: 'Polish', tagZh: '波兰语', tagEn: 'Polish' },
  it: { zh: '意大利语', en: 'Italian', tagZh: '意大利语', tagEn: 'Italian' },
  tr: { zh: '土耳其语', en: 'Turkish', tagZh: '土耳其语', tagEn: 'Turkish' }
}

/**
 * LID 返回的 code → 展示名：
 * 1) 优先用前端的 code 映射（随界面语言切换）；
 * 2) 未知 code 回退到 LID 返回的 languageName（用户内容不自动翻译）；
 * 3) 都没有 → ''（由调用方显示 localized 的「未识别」）。
 */
export function lidDisplayName(code: string | null | undefined, fallbackName?: string | null, locale = 'zh-CN'): string {
  const key = (code ?? '').trim().toLowerCase()
  const entry = LID_LANGUAGES[key]
  if (entry) return locale === 'en-US' ? entry.en : entry.zh
  return (fallbackName ?? '').trim()
}

/** 识别结果 → 建议写入「沟通语言」的标签（中文界面写中文名，英文界面写英文名，均可被 lang-tags 同义词匹配） */
export function lidTagFor(code: string | null | undefined, locale = 'zh-CN', fallbackName?: string | null): string {
  const key = (code ?? '').trim().toLowerCase()
  const entry = LID_LANGUAGES[key]
  if (entry) return locale === 'en-US' ? entry.tagEn : entry.tagZh
  return (fallbackName ?? '').trim()
}