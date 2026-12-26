import request from './request'

/** 管理员账号列表（仅超级管理员） */
export function fetchAdmins(params, config = {}) {
  return request.get('/api/admin/admins', { ...config, params })
}

/** 管理员模块全集（7 个模块键，供勾选项渲染） */
export function fetchAdminModuleKeys(config = {}) {
  return request.get('/api/admin/admins/modules', config)
}

/** 管理员详情 */
export function fetchAdminDetail(id, config = {}) {
  return request.get(`/api/admin/admins/${encodeURIComponent(id)}`, config)
}

/** 新增管理员：{ username, password, realName, modules } */
export function createAdmin(payload, config = {}) {
  return request.post('/api/admin/admins', payload, config)
}

/** 修改管理员：{ realName, modules }（不含 status） */
export function updateAdmin(id, payload, config = {}) {
  return request.put(`/api/admin/admins/${encodeURIComponent(id)}`, payload, config)
}

/** 启用管理员 */
export function enableAdmin(id, config = {}) {
  return request.post(
    `/api/admin/admins/${encodeURIComponent(id)}/enable`,
    undefined,
    config,
  )
}

/** 停用管理员（停用后目标管理员旧令牌立即失效） */
export function disableAdmin(id, config = {}) {
  return request.post(
    `/api/admin/admins/${encodeURIComponent(id)}/disable`,
    undefined,
    config,
  )
}

/** 重置他人密码：{ newPassword, reason } */
export function resetAdminPassword(id, payload, config = {}) {
  return request.post(
    `/api/admin/admins/${encodeURIComponent(id)}/reset-password`,
    payload,
    config,
  )
}
