/**
 * 登录态在 localStorage 中的唯一读写入口。
 * 请求层、router 与 Pinia 之间只通过本模块共享会话，避免循环依赖。
 */

export const SESSION_STORAGE_KEY = 'merchant_admin_auth'
export const UNAUTHORIZED_EVENT = 'admin:unauthorized'

function normalizeSession(raw) {
  if (!raw || typeof raw !== 'object') return null

  return {
    token: typeof raw.token === 'string' ? raw.token : '',
    tokenType: typeof raw.tokenType === 'string' && raw.tokenType ? raw.tokenType : 'Bearer',
    expiresAt: Number.isFinite(Number(raw.expiresAt)) ? Number(raw.expiresAt) : 0,
    adminId: raw.adminId === null || raw.adminId === undefined ? '' : String(raw.adminId),
    username: typeof raw.username === 'string' ? raw.username : '',
    realName: typeof raw.realName === 'string' ? raw.realName : '',
    superAdmin: Boolean(raw.superAdmin),
    modules: Array.isArray(raw.modules)
      ? raw.modules.filter((item) => typeof item === 'string')
      : [],
  }
}

export function readSession() {
  try {
    const text = localStorage.getItem(SESSION_STORAGE_KEY)
    if (!text) return null
    return normalizeSession(JSON.parse(text))
  } catch {
    return null
  }
}

export function getToken() {
  return readSession()?.token || ''
}

export function writeSession(session) {
  const normalized = normalizeSession(session)
  if (!normalized) return
  try {
    localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(normalized))
  } catch {
    // 本地存储不可用时不影响当前页面的内存登录态；后续以服务端 401 为准
  }
}

export function clearSession() {
  try {
    localStorage.removeItem(SESSION_STORAGE_KEY)
  } catch {
    // 忽略存储异常
  }
}
