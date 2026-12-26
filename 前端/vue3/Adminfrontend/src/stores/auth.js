import { computed } from 'vue'
import { defineStore } from 'pinia'
import {
  changeAdminPassword,
  loginAdmin,
  logoutAdmin,
} from '@/api/auth'
import {
  clearSession,
  readSession,
  writeSession,
} from '@/utils/session'

/**
 * 登录态管理。
 * - 初始化时从 utils/session 恢复（刷新页面不调用 /me，后端也没有该接口）；
 * - 登录/退出/改密时同步写入或清除 localStorage；
 * - 401 等未授权场景由 main.js 的监听器调用 clear()。
 */
export const useAuthStore = defineStore('auth', {
  state: () => {
    const session = readSession() || {}
    return {
      token: session.token || '',
      tokenType: session.tokenType || 'Bearer',
      expiresAt: session.expiresAt || 0,
      adminId: session.adminId || '',
      username: session.username || '',
      realName: session.realName || '',
      superAdmin: Boolean(session.superAdmin),
      modules: Array.isArray(session.modules) ? session.modules : [],
    }
  },
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
    displayName: (state) => state.realName || state.username || '管理员',
    moduleSet: (state) => new Set(state.modules),
    isModuleExpired: (state) => {
      if (!state.expiresAt) return false
      return Date.now() >= Number(state.expiresAt)
    },
  },
  actions: {
    hasModule(moduleKey) {
      if (!moduleKey) return true
      return this.moduleSet.has(moduleKey)
    },
    setSession(session) {
      const expiresIn = Number(session.expiresIn)
      const normalized = {
        token: session.token || '',
        tokenType: session.tokenType || 'Bearer',
        expiresAt:
          Number.isFinite(expiresIn) && expiresIn > 0
            ? Date.now() + expiresIn * 1000
            : 0,
        adminId: session.adminId === null || session.adminId === undefined
          ? ''
          : String(session.adminId),
        username: session.username || '',
        realName: session.realName || '',
        superAdmin: Boolean(session.superAdmin),
        modules: Array.isArray(session.modules) ? [...session.modules] : [],
      }
      this.token = normalized.token
      this.tokenType = normalized.tokenType
      this.expiresAt = normalized.expiresAt
      this.adminId = normalized.adminId
      this.username = normalized.username
      this.realName = normalized.realName
      this.superAdmin = normalized.superAdmin
      this.modules = normalized.modules
      writeSession(normalized)
    },
    async login(payload) {
      const data = await loginAdmin(payload)
      if (!data || !data.token) {
        throw new Error('登录响应缺少令牌')
      }
      this.setSession(data)
      return data
    },
    async changePassword(oldPassword, newPassword) {
      await changeAdminPassword({ oldPassword, newPassword })
    },
    async logout() {
      try {
        if (this.token) await logoutAdmin()
      } catch {
        // 退出接口失败时仍必须清理本地登录态
      } finally {
        this.clear()
      }
    },
    clear() {
      this.token = ''
      this.tokenType = 'Bearer'
      this.expiresAt = 0
      this.adminId = ''
      this.username = ''
      this.realName = ''
      this.superAdmin = false
      this.modules = []
      clearSession()
    },
  },
})

/**
 * 顶部/页面直接读响应式字段时使用；store 本身在模板里也可直接访问。
 */
export function useAuthState() {
  const auth = useAuthStore()
  return {
    auth,
    isLoggedIn: computed(() => auth.isLoggedIn),
    displayName: computed(() => auth.displayName),
    superAdmin: computed(() => auth.superAdmin),
    modules: computed(() => auth.modules),
  }
}
