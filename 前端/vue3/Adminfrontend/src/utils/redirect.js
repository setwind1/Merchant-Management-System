/**
 * 登录后的跳转目标只允许站内路径，避免开放重定向。
 */
export function resolveRedirect(raw, fallback = '/dashboard') {
  const value = Array.isArray(raw) ? raw[0] : raw
  if (typeof value !== 'string' || !value) return fallback
  if (!value.startsWith('/') || value.startsWith('//')) return fallback
  if (value === '/login' || value.startsWith('/login?') || value.startsWith('/login#')) {
    return fallback
  }
  return value
}
