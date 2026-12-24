/**
 * i18n 内核：语言检测、持久化、Element Plus 语言包联动、document.lang 同步。
 * 设计要点：
 * 1) 默认语言优先级 = 用户上次选择（localStorage） > 浏览器语言 > zh-CN
 * 2) 语言包按模块拆分在 ./modules 下，每个模块同时导出 zhCN / enUS，由 glob 自动合并
 * 3) 缺失 key 时开发环境打印警告，生产环境回退到中文（fallbackLocale），不会出现空白
 */
import { computed, ref } from 'vue'
import { createI18n } from 'vue-i18n'
import elementZhCn from 'element-plus/es/locale/lang/zh-cn'
import elementEn from 'element-plus/es/locale/lang/en'
import zhCN from './locales/zh-CN'
import enUS from './locales/en-US'

export const SUPPORTED_LOCALES = ['zh-CN', 'en-US'] as const
export type AppLocale = (typeof SUPPORTED_LOCALES)[number]

export const LOCALE_STORAGE_KEY = 'dashou-locale'
export const DEFAULT_LOCALE: AppLocale = 'zh-CN'

export function isSupportedLocale(value: unknown): value is AppLocale {
  return typeof value === 'string' && (SUPPORTED_LOCALES as readonly string[]).includes(value)
}

/** 读取上次选择，其次浏览器语言；都不匹配时回退中文 */
export function detectLocale(): AppLocale {
  try {
    const stored = localStorage.getItem(LOCALE_STORAGE_KEY)
    if (isSupportedLocale(stored)) return stored
  } catch {
    // localStorage 不可用（隐私模式）时继续走浏览器检测
  }
  const candidates = [...(navigator.languages ?? []), navigator.language].filter(Boolean)
  for (const lang of candidates) {
    const lower = String(lang).toLowerCase()
    if (lower.startsWith('zh')) return 'zh-CN'
    if (lower.startsWith('en')) return 'en-US'
  }
  return DEFAULT_LOCALE
}

export const currentLocale = ref<AppLocale>(detectLocale())

export const i18n = createI18n({
  legacy: false,
  globalInjection: true,
  locale: currentLocale.value,
  fallbackLocale: DEFAULT_LOCALE,
  messages: { 'zh-CN': zhCN, 'en-US': enUS },
  missingWarn: import.meta.env.DEV,
  fallbackWarn: import.meta.env.DEV,
  missing: (locale, key) => {
    if (import.meta.env.DEV) console.warn(`[i18n] 缺失翻译：${key} @ ${locale}`)
  },
  datetimeFormats: {
    'zh-CN': {
      short: { year: 'numeric', month: '2-digit', day: '2-digit' },
      long: { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' },
      time: { hour: '2-digit', minute: '2-digit', hour12: false }
    },
    'en-US': {
      short: { year: 'numeric', month: 'short', day: '2-digit' },
      long: { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' },
      time: { hour: '2-digit', minute: '2-digit', hour12: false }
    }
  },
  numberFormats: {
    'zh-CN': {
      currency: { style: 'currency', currency: 'CNY', currencyDisplay: 'symbol' },
      decimal: { style: 'decimal', maximumFractionDigits: 1 }
    },
    'en-US': {
      currency: { style: 'currency', currency: 'CNY', currencyDisplay: 'code' },
      decimal: { style: 'decimal', maximumFractionDigits: 1 }
    }
  }
})

/** Element Plus 组件内置文案（分页、日期选择器等）随语言切换 */
export const elementLocale = computed(() => (currentLocale.value === 'en-US' ? elementEn : elementZhCn))

/**
 * 取「数组 / 对象」类文案。
 * vue-i18n 的 t() / rt() 只能返回字符串，数组必须通过 tm() 取原始语言包内容；
 * 这里额外读取 currentLocale，保证在 computed 中使用时会随语言切换重新取值。
 */
export function tList<T = string>(key: string): T[] {
  currentLocale.value
  const value = (i18n.global as unknown as { tm: (k: string) => unknown }).tm(key)
  return Array.isArray(value) ? (value as T[]) : []
}

function syncDocumentLang(locale: AppLocale) {
  document.documentElement.lang = locale
  document.documentElement.setAttribute('data-locale', locale)
}

syncDocumentLang(currentLocale.value)

export function setLocale(next: AppLocale) {
  if (!isSupportedLocale(next)) return
  currentLocale.value = next
  i18n.global.locale.value = next
  syncDocumentLang(next)
  try {
    localStorage.setItem(LOCALE_STORAGE_KEY, next)
  } catch {
    // 忽略存储失败：本次会话内仍生效
  }
}

export function toggleLocale() {
  setLocale(currentLocale.value === 'zh-CN' ? 'en-US' : 'zh-CN')
}

/** 供非组件环境（路由守卫、工具函数）使用的翻译入口 */
const globalTranslator = i18n.global as unknown as {
  t: (key: string, named?: Record<string, unknown>) => string
}

export function translate(key: string, named?: Record<string, unknown>): string {
  // 空 key 直接返回空串，避免 intlify 反复刷 missing 警告
  if (!key) return ''
  return globalTranslator.t(key, named ?? {})
}

export default i18n
