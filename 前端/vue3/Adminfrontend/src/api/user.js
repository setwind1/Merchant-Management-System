import request from './request'

/** 用户列表 */
export function fetchUsers(params, config = {}) {
  return request.get('/api/admin/users', { ...config, params })
}

/** 用户详情（手机号仍脱敏） */
export function fetchUserDetail(id, config = {}) {
  return request.get(`/api/admin/users/${encodeURIComponent(id)}`, config)
}

/** 查看完整手机号（敏感，理由必填 ≤255）；返回手机号字符串 */
export function viewUserPhone(id, reason, config = {}) {
  return request.post(
    `/api/admin/users/${encodeURIComponent(id)}/phone/view`,
    { reason },
    config,
  )
}

/** 封禁（仅 NORMAL，理由必填）；同时阻断用户与商家身份 */
export function banUser(id, reason, config = {}) {
  return request.post(`/api/admin/users/${encodeURIComponent(id)}/ban`, { reason }, config)
}

/** 解封（仅 BANNED，理由必填） */
export function unbanUser(id, reason, config = {}) {
  return request.post(`/api/admin/users/${encodeURIComponent(id)}/unban`, { reason }, config)
}

/** 修改手机号：{ phone, reason } */
export function changeUserPhone(id, payload, config = {}) {
  return request.put(`/api/admin/users/${encodeURIComponent(id)}/phone`, payload, config)
}

/** 注销账号（仅 NORMAL / BANNED，理由必填；软删除） */
export function closeUser(id, reason, config = {}) {
  return request.post(`/api/admin/users/${encodeURIComponent(id)}/close`, { reason }, config)
}

/** 导出用户 CSV（敏感，理由必填）；filter 为 { page, size, keyword, status } */
export function exportUsers(filter, reason, config = {}) {
  return request.get('/api/admin/users/export', {
    ...config,
    params: { ...filter, reason },
    responseType: 'blob',
    raw: true,
  })
}
