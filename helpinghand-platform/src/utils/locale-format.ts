/**
 * 与语言相关的格式化工具：日期、时间、数字、金额、距离、时长。
 * 全部基于 Intl.DateTimeFormat / Intl.NumberFormat，跟随 currentLocale 变化。
 */
import { currentLocale } from '@/i18n'

function localeTag() {
  return currentLocale.value === 'en-US' ? 'en-US' : 'zh-CN'
}

function toDate(value: string | number | Date | null | undefined): Date | null {
  if (value === null || value === undefined || value === '') return null
  if (value instanceof Date) return Number.isNaN(value.getTime()) ? null : value
  let d = new Date(value)
  if (Number.isNaN(d.getTime()) && typeof value === 'string') {
    // 兼容后端 "2026-12-24 10:00:00" 这类非标准格式
    d = new Date(value.replace(/-/g, '/').replace('T', ' '))
  }
  return Number.isNaN(d.getTime()) ? null : d
}

export function formatDate(value: string | number | Date | null | undefined): string {
  const d = toDate(value)
  if (!d) return ''
  return new Intl.DateTimeFormat(localeTag(), { year: 'numeric', month: '2-digit', day: '2-digit' }).format(d)
}

export function formatDateTime(value: string | number | Date | null | undefined): string {
  const d = toDate(value)
  if (!d) return ''
  return new Intl.DateTimeFormat(localeTag(), {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  }).format(d)
}

export function formatTime(value: string | number | Date | null | undefined): string {
  const d = toDate(value)
  if (!d) return ''
  return new Intl.DateTimeFormat(localeTag(), { hour: '2-digit', minute: '2-digit', hour12: false }).format(d)
}

export function formatNumber(value: number | null | undefined, digits = 0): string {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return ''
  return new Intl.NumberFormat(localeTag(), {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits
  }).format(Number(value))
}

/** 悬赏金额：中文显示 ¥1,200，英文显示 CNY 1,200（同为人民币，避免误解为美元） */
export function formatMoney(value: number | null | undefined): string {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return ''
  const amount = formatNumber(Number(value))
  return currentLocale.value === 'en-US' ? `CNY ${amount}` : `¥${amount}`
}

export function formatDistance(km: number | null | undefined): string {
  if (km === null || km === undefined) return ''
  if (km < 1) return `${Math.round(km * 1000)} m`
  return `${formatNumber(km, 1)} km`
}

/** 匹配计时：01:23 */
export function formatDuration(seconds: number): string {
  const m = Math.floor(seconds / 60)
  const s = seconds % 60
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

/** 发布时间等相对时间，例如「3 分钟前 / 3 min ago」 */
export function formatRelative(value: string | number | Date | null | undefined): string {
  const d = toDate(value)
  if (!d) return ''
  const diff = (Date.now() - d.getTime()) / 1000
  const rtf = new Intl.RelativeTimeFormat(localeTag(), { numeric: 'auto' })
  if (diff < 60) return rtf.format(-Math.round(diff), 'second')
  if (diff < 3600) return rtf.format(-Math.round(diff / 60), 'minute')
  if (diff < 86400) return rtf.format(-Math.round(diff / 3600), 'hour')
  if (diff < 2592000) return rtf.format(-Math.round(diff / 86400), 'day')
  return formatDate(d)
}
