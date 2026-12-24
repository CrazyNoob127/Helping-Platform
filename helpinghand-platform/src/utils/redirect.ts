/**
 * 登录回跳地址清洗：只允许站内相对路径，避免开放重定向与跳回登录页形成循环。
 */
export function sanitizeRedirect(raw: unknown, fallback = ''): string {
  const value = Array.isArray(raw) ? raw[0] : raw
  if (typeof value !== 'string') return fallback
  const target = value.trim()
  if (!target.startsWith('/')) return fallback
  // 协议相对地址（//evil.com）与反斜杠变体（/\evil.com）一律拒绝
  if (target.startsWith('//') || target.startsWith('/\\')) return fallback
  if (target === '/login' || target.startsWith('/login?') || target.startsWith('/login/') || target.startsWith('/login#')) {
    return fallback
  }
  return target
}